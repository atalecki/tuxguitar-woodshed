package app.tuxguitar.player.base;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.ToIntBiFunction;

import app.tuxguitar.practice.TGPracticeAdapting;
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
	// in microseconds: how far ahead of where the sequence has been sent up to a turn decided in the gap is laid, and how
	// far at least the gap holds the sequence on
	static final long LEAD = 50000L;
	static final long HOLD = SECOND;
	// the seconds a turn may stay undecided after its end has sounded
	static final int OVERDUE = 20;

	/** Where a session's passes go: the sequence the player plays. */
	interface Sequence {

		// the pass added to the sequence; true for the first laid into it
		void lay(MidiPracticeTurn pass, boolean first);

		// the sequence goes on, silent, after the pass at least to the tick (the gap), at the tempo the pass ends at
		default void holdAfter(MidiPracticeTurn pass, long tick) {
		}

		// the sequence held goes on, silent, at least to the tick
		default void holdTo(long tick) {
		}
	}

	private final TGPracticeCourse course;
	private final TGSong song;
	// the passes in the sequence, from its first
	private final List<MidiPracticeTurn> turns = new ArrayList<MidiPracticeTurn>();
	// the same, as read by other threads: a copy made each time a turn is laid (the player's thread lays them)
	private volatile List<MidiPracticeTurn> laid = Collections.emptyList();
	// the plans of the turns laid, in order
	private final List<TGPracticePlan> plans = new ArrayList<TGPracticePlan>();
	// where the passes go, where the sequence starts, and whether none is laid into it yet
	private Sequence sequence;
	private long start;
	private boolean fresh;
	// how far the gap holds the sequence on (0: not held)
	private long held;
	// what is told the measures that have sounded, and the tick of the sequence up to which it was told
	private final TGPracticeSink sink;
	private long told;
	// told the plan of a turn still undecided OVERDUE seconds after its end sounded
	private final Consumer<TGPracticePlan> overdue;

	// the course's turns, one plan each, each Count In as many clicks as the course says; one course for the session, so
	// a pause does not count in its time
	MidiPractice(TGPracticeCourse course, TGSong song) {
		this(course, song, TGPracticeSink.NONE);
	}

	// as above, the sink told each measure a pass has sounded to the end of what it plays of it (sounded)
	MidiPractice(TGPracticeCourse course, TGSong song, TGPracticeSink sink) {
		this(course, song, sink, plan -> {
		});
	}

	// as above, the plan of a turn still undecided OVERDUE seconds after its end sounded told the one given
	MidiPractice(TGPracticeCourse course, TGSong song, TGPracticeSink sink, Consumer<TGPracticePlan> overdue) {
		this.course = course;
		this.song = song;
		this.sink = sink;
		this.overdue = overdue;
	}

	TGPracticeCourse getCourse() {
		return this.course;
	}

	// the session's first turn, from the tick, into the sequence
	void start(long tick, Sequence sequence) {
		this.into(tick, sequence);
		this.add(tick);
	}

	// a new sequence from the tick, nothing laid into it yet
	private void into(long tick, Sequence sequence) {
		this.sequence = sequence;
		this.start = tick;
		this.fresh = true;
		this.held = 0;
	}

	// from the tick, into a new sequence: the session's first turn or, after a pause, the pass the tick played was in and
	// those laid after it, as they were laid
	void play(long paused, long tick, Sequence sequence) {
		if (this.turns.isEmpty()) {
			this.start(tick, sequence);
		} else {
			this.resume(paused, tick, sequence);
		}
	}

	// the paused pass again after a Count In (when the course counts in), without the rest of a break it was paused in;
	// paused in the gap, the passes laid after it, or else the turn decided, from a Count In at once, or else the gap again
	private void resume(long paused, long tick, Sequence sequence) {
		int from = this.indexAt(paused);
		boolean gap = this.inTheGap(paused, this.turns.get(from));
		List<MidiPracticeTurn> again = new ArrayList<MidiPracticeTurn>(this.turns.subList(gap ? from + 1 : from, this.turns.size()));
		MidiPracticeTurn played = this.turns.get(from);
		this.turns.clear();
		this.into(tick, sequence);
		this.told = tick;
		if (again.isEmpty()) {
			this.turns.add(played.endingAt(tick));
			this.addAfter(tick, tick);
			this.publish();
			return;
		}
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
	// unless that was the last; while an adapting course has not decided it, the gap holds the sequence on
	void follow(long tick) {
		if (tick >= this.opening().getStart()) {
			this.course.started();
			this.addAfter(tick, this.nextStart(tick));
		}
	}

	// where the next turn starts, the sequence played up to the tick: where the last laid ends; adapting, it may be in
	// the gap, LEAD after the tick
	private long nextStart(long tick) {
		long end = this.last().getEnd();
		return (this.course.getAdapting().isPresent() ? Math.max(end, tick + this.last().ticksAfter(LEAD)) : end);
	}

	// the sequence played up to the tick: the next turn laid from the other, or the gap held on while it is not decided
	private void addAfter(long tick, long at) {
		Optional<TGPracticeAdapting> adapting = this.course.getAdapting();
		if (this.lastPlan().isLast() || adapting.map(TGPracticeAdapting::isClimbed).orElse(false)) {
			return;
		}
		if (adapting.map(TGPracticeAdapting::isDecided).orElse(true)) {
			this.add(at);
		} else {
			this.hold(tick, adapting.get());
		}
	}

	// the gap: the sequence held on at least HOLD ahead of the tick; OVERDUE seconds after the turn's end the course is
	// told that its passes not yet scored count as made
	private void hold(long tick, TGPracticeAdapting adapting) {
		MidiPracticeTurn played = this.last();
		if (tick >= played.getEnd() + played.ticksAfter(OVERDUE * SECOND)) {
			adapting.overdue(this.lastPlan());
			this.overdue.accept(this.lastPlan());
			return;
		}
		long ahead = played.ticksAfter(HOLD);
		if (this.held == 0) {
			this.held = tick + 2 * ahead;
			this.sequence.holdAfter(played, this.held);
		} else if (this.held < tick + ahead) {
			this.held = tick + 2 * ahead;
			this.sequence.holdTo(this.held);
		}
	}

	// whether the session is over at the tick: the course decided that no turn follows the last laid, and its end has
	// sounded
	boolean isOver(long tick) {
		return this.course.getAdapting().map(TGPracticeAdapting::isClimbed).orElse(false) && tick >= this.last().getEnd();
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
		return this.start;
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
		if (this.inTheGap(tick, pass)) {
			return TGPracticeTurn.scoring(pass.getTurn(), this.course.getTurns(), plan);
		}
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

	// whether the tick is in the gap after the pass: past its end, the course adapting (the gap is the sequence held on)
	private boolean inTheGap(long tick, MidiPracticeTurn pass) {
		return this.course.getAdapting().isPresent() && tick >= pass.getEnd();
	}

	// whole seconds, rounded up
	private static int seconds(long micros) {
		return (int) ((micros + SECOND - 1) / SECOND);
	}

	// the tempo scale the tick of the sequence plays at: its pass's
	TGTempoScale scaleAt(long tick) {
		return this.turns.get(this.indexAt(tick)).getScale();
	}

	// the song's tick the tick of the sequence plays (see MidiPracticeTurn.songTick); in the gap, the first measure's of
	// the turn just played
	long songTick(long tick) {
		MidiPracticeTurn pass = this.turns.get(this.indexAt(tick));
		return (this.inTheGap(tick, pass) ? pass.getSpan().getStart() : pass.songTick(tick));
	}

	private MidiPracticeTurn last() {
		return this.turns.get(this.turns.size() - 1);
	}

	private TGPracticePlan lastPlan() {
		return this.plans.get(this.plans.size() - 1);
	}

	// the next turn, as the course plans it, laid from the tick (the gap after it not held yet)
	private void add(long start) {
		this.held = 0;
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

	// Repeat step or Previous step during the turn the tick is in (or the gap after it): the course's steps choose a
	// step and the turn it is planned as (TGPracticeSteps: for steps as written, the step's own; adapting, the turn it
	// was chosen during), whose passes take the place of those laid, its first from the tick, so that play() plays it
	// again from its Count In, as after a pause (without a break), then the turns after it; the plans from that turn on
	// are dropped. False, and nothing changes, when the course has no steps
	boolean replay(long tick, ToIntBiFunction<TGPracticeSteps, Integer> choice) {
		Optional<TGPracticeSteps> steps = this.course.getSteps();
		steps.ifPresent(chosen -> this.replay(tick, choice.applyAsInt(chosen, this.turnAt(tick))));
		return steps.isPresent();
	}

	private void replay(long tick, int turn) {
		this.plans.subList(turn - 1, this.plans.size()).clear();
		List<MidiPracticeTurn> passes = this.plan(tick);
		this.turns.clear();
		this.turns.addAll(passes);
	}

	private void lay(MidiPracticeTurn turn) {
		this.turns.add(turn);
		this.sequence.lay(turn, this.fresh);
		this.fresh = false;
	}

	// the passes laid, for other threads to read: a turn's all at once
	private void publish() {
		this.laid = Collections.unmodifiableList(new ArrayList<MidiPracticeTurn>(this.turns));
	}
}
