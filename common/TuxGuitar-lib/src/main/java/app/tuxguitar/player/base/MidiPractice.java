package app.tuxguitar.player.base;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.ToIntBiFunction;

import app.tuxguitar.practice.TGPracticeCourse;
import app.tuxguitar.practice.TGPracticePlan;
import app.tuxguitar.practice.TGPracticeSink;
import app.tuxguitar.practice.TGPracticeSpan;
import app.tuxguitar.practice.TGPracticeSteps;
import app.tuxguitar.practice.TGPracticeTurn;
import app.tuxguitar.practice.TGTempoScale;
import app.tuxguitar.song.models.TGSong;

/**
 * A practice session as the player plays it live: its course's turns one after the other in the sequence's ticks,
 * from where it starts, each its passes as the course plans it (MidiPracticeTurn: the first after the break the turn
 * before planned, each its Count In, if any, then what its plan plays: its span), each at the tempo scale its plan gives
 * it. A turn is planned ahead and laid, all its passes, once the turn before it has started (the first one when the
 * session starts); a turn starts with its break, and the course is told then (random practice: so a flag set before
 * then counts from its cycle when it opens one); after the turn planned last the sequence ends. A course with steps
 * (interleaved click-up's) can go back to one (replay), which then plays from its Count In.
 */
final class MidiPractice {

	private static final long SECOND = 1000000L;

	private final TGPracticeCourse course;
	private final TGSong song;
	// the passes in the sequence, from its first
	private final List<MidiPracticeTurn> turns = new ArrayList<MidiPracticeTurn>();
	// the same, as read by other threads: a copy made each time a turn is laid (the player's thread lays them)
	private volatile List<MidiPracticeTurn> laid = Collections.emptyList();
	// the plans of the turns laid, in order
	private final List<TGPracticePlan> plans = new ArrayList<TGPracticePlan>();
	// adds a pass to the sequence; true for its first
	private BiConsumer<MidiPracticeTurn, Boolean> sequence;
	// what is told the measures that have sounded, and the tick of the sequence up to which it was told
	private final TGPracticeSink sink;
	private long told;

	// the course's turns, one plan each, each Count In as many clicks as the course says; one course for the session, so
	// a pause does not count in its time
	MidiPractice(TGPracticeCourse course, TGSong song) {
		this(course, song, TGPracticeSink.NONE);
	}

	// as above, the sink told each measure a pass has sounded to the end of what it plays of it (sounded)
	MidiPractice(TGPracticeCourse course, TGSong song, TGPracticeSink sink) {
		this.course = course;
		this.song = song;
		this.sink = sink;
	}

	TGPracticeCourse getCourse() {
		return this.course;
	}

	// the session's first turn, from the tick, into the sequence
	void start(long tick, BiConsumer<MidiPracticeTurn, Boolean> sequence) {
		this.sequence = sequence;
		this.add(tick);
	}

	// from the tick, into a new sequence: the session's first turn or, after a pause, the pass the tick played was in and
	// those laid after it, as they were laid
	void play(long paused, long tick, BiConsumer<MidiPracticeTurn, Boolean> sequence) {
		if (this.turns.isEmpty()) {
			this.start(tick, sequence);
		} else {
			this.resume(paused, tick, sequence);
		}
	}

	// the paused pass again after a Count In (when the course counts in), without the rest of a break it was paused in
	private void resume(long paused, long tick, BiConsumer<MidiPracticeTurn, Boolean> sequence) {
		int from = this.indexAt(paused);
		List<MidiPracticeTurn> again = new ArrayList<MidiPracticeTurn>(this.turns.subList(from, this.turns.size()));
		this.turns.clear();
		this.sequence = sequence;
		this.told = tick;
		MidiPracticeTurn first = again.get(0);
		this.lay(first.again(tick, this.course.clicks(first.getFirst())));
		for (MidiPracticeTurn turn : again.subList(1, again.size())) {
			this.lay(turn.from(this.last().getEnd()));
		}
		this.publish();
	}

	// the sequence has sounded up to the tick: the sink is told each measure a pass played, since it was last told, to
	// the end of what it plays of it (MidiPracticeTurn.sounded). A measure cut short (Stop, Pause, a move of the
	// position) never gets there; a paused pass plays again in a new sequence, told from its start
	void sounded(long tick) {
		for (MidiPracticeTurn pass : this.turns) {
			pass.sounded(this.told, tick, this.sink);
		}
		this.told = Math.max(this.told, tick);
	}

	// the sequence has sounded to its end: to the end of the pass laid last
	void soundedToTheEnd() {
		this.sounded(this.last().getEnd());
	}

	// the sequence has played up to the tick: once the last turn laid has started (the course told), the next is laid,
	// unless that was the last
	void follow(long tick) {
		if (tick >= this.opening().getStart()) {
			this.course.started();
			this.addAfter();
		}
	}

	private void addAfter() {
		if (!this.lastPlan().isLast()) {
			this.add(this.last().getEnd());
		}
	}

	// the first pass in the sequence of the last turn laid
	private MidiPracticeTurn opening() {
		int turn = this.last().getTurn();
		return this.turns.stream().filter(pass -> pass.getTurn() == turn).findFirst().get();
	}

	// the passes in the sequence, from its first: read without the player's lock
	List<MidiPracticeTurn> getLaid() {
		return this.laid;
	}

	// where the session starts in the sequence
	long getStart() {
		return this.turns.get(0).getStart();
	}

	// the session's turn the tick of the sequence is in, from 1
	int turnAt(long tick) {
		return this.turns.get(this.indexAt(tick)).getTurn();
	}

	// the sequence's pass the tick is in, from 0
	private int indexAt(long tick) {
		int index = 0;
		while (index + 1 < this.turns.size() && this.turns.get(index + 1).getStart() <= tick) {
			index++;
		}
		return index;
	}

	// the session's turn the tick of the sequence is in, as planned; without the interval clock, which of its plays it is
	// in; with it, the seconds left to its end, or in the break before it
	TGPracticeTurn turn(long tick) {
		int index = this.indexAt(tick);
		MidiPracticeTurn pass = this.turns.get(index);
		TGPracticePlan plan = this.plans.get(pass.getTurn() - 1);
		if (!this.course.isTimed()) {
			return new TGPracticeTurn(pass.getTurn(), this.course.getTurns(), plan, this.play(index));
		}
		if (pass.rests(tick)) {
			return TGPracticeTurn.inBreak(pass.getTurn(), plan, seconds(pass.micros(tick, pass.getCountIn())));
		}
		long left = this.turns.stream().filter(laid -> laid.getTurn() == pass.getTurn()).mapToLong(laid -> laid.micros(tick, laid.getEnd())).sum();
		return TGPracticeTurn.timed(pass.getTurn(), plan, seconds(left));
	}

	// which play of its turn (from 1) the pass laid at the index is: its turn's passes lie together, in order
	private int play(int index) {
		int turn = this.turns.get(index).getTurn();
		return (int) this.turns.subList(0, index + 1).stream().filter(laid -> laid.getTurn() == turn).count();
	}

	// whole seconds, rounded up
	private static int seconds(long micros) {
		return (int) ((micros + SECOND - 1) / SECOND);
	}

	// the tempo scale the tick of the sequence plays at: its pass's
	TGTempoScale scaleAt(long tick) {
		return this.turns.get(this.indexAt(tick)).getScale();
	}

	// the song's tick the tick of the sequence plays (see MidiPracticeTurn.songTick)
	long songTick(long tick) {
		return this.turns.get(this.indexAt(tick)).songTick(tick);
	}

	private MidiPracticeTurn last() {
		return this.turns.get(this.turns.size() - 1);
	}

	private TGPracticePlan lastPlan() {
		return this.plans.get(this.plans.size() - 1);
	}

	// the next turn, as the course plans it, laid from the tick
	private void add(long start) {
		this.plan(start).forEach(this::lay);
		this.publish();
	}

	// the next turn, as the course plans it, from the tick: its passes, the first after the break the turn before planned
	private List<MidiPracticeTurn> plan(long start) {
		int rest = (this.plans.isEmpty() ? 0 : this.lastPlan().getBreakSeconds());
		TGPracticePlan plan = this.course.ahead();
		this.plans.add(plan);
		int turn = this.plans.size();
		TGPracticeSpan span = plan.span(this.song);
		int clicks = this.course.clicks(span.getFirst());
		List<MidiPracticeTurn> passes = new ArrayList<MidiPracticeTurn>();
		passes.add(MidiPracticeTurn.afterBreak(span, start, rest, plan.getScale(), clicks, turn).of(plan));
		for (int pass = 1; pass < plan.getPasses(); pass++) {
			passes.add(new MidiPracticeTurn(span, passes.get(pass - 1).getEnd(), 0, (plan.isCountInEveryPass() ? clicks : 0), turn, plan.getScale()).of(plan));
		}
		return passes;
	}

	// Repeat step or Previous step during the turn the tick is in: the course's steps choose a step, whose passes take
	// the place of those laid, its first from the tick, so that play() plays it again from its Count In, as after a
	// pause (without a break), then the steps after it; the plans from its turn on are dropped (a course's turns are its steps). False,
	// and nothing changes, when the course has no steps
	boolean replay(long tick, ToIntBiFunction<TGPracticeSteps, Integer> choice) {
		Optional<TGPracticeSteps> steps = this.course.getSteps();
		steps.ifPresent(chosen -> this.replay(tick, choice.applyAsInt(chosen, this.turnAt(tick))));
		return steps.isPresent();
	}

	private void replay(long tick, int step) {
		this.plans.subList(step - 1, this.plans.size()).clear();
		List<MidiPracticeTurn> passes = this.plan(tick);
		this.turns.clear();
		this.turns.addAll(passes);
	}

	private void lay(MidiPracticeTurn turn) {
		this.turns.add(turn);
		this.sequence.accept(turn, this.turns.size() == 1);
	}

	// the passes laid, for other threads to read: a turn's all at once
	private void publish() {
		this.laid = Collections.unmodifiableList(new ArrayList<MidiPracticeTurn>(this.turns));
	}
}
