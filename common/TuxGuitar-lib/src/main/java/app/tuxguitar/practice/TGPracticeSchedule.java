package app.tuxguitar.practice;

import java.util.function.ToIntFunction;

import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.song.models.TGSong;

/**
 * Plans a session's turns, one by one as they are chosen: the one place that decides how many passes a turn plays and
 * which turn is the last. Without the interval clock a turn plays its block its plays per turn, for the number of turns set. With it
 * (TGPracticeClock), a turn's Count In and pass (TGPracticeSpan: a beat's with its joint) last as long as their
 * measures take at their own tempos, at the turn's tempo scale (the session's tempo read against the turn's first
 * measure: a bpm plays that measure at that bpm), and the session's time counts every turn
 * and break planned so far. One per play of a session, planned on the one thread that lays the turns.
 */
public final class TGPracticeSchedule {

	private final TGPracticeSession session;
	private final TGSong song;
	private final ToIntFunction<TGMeasureHeader> clicks;
	private int planned;
	// with the clock, when the next turn starts, from the session's first turn's start (microseconds)
	private long next;

	TGPracticeSchedule(TGPracticeSession session, TGSong song, ToIntFunction<TGMeasureHeader> clicks) {
		this.session = session;
		this.song = song;
		this.clicks = clicks;
	}

	// the next turn, which plays the block at the session's tempo, read against the block's first measure
	public TGPracticePlan plan(TGPracticeBlock block) {
		this.planned++;
		TGPracticeSpan span = TGPracticeSpan.of(this.song, block.getFrom(), block.getTo());
		TGTempoScale scale = this.session.scaleOf(span.getFirst());
		return this.session.getClock().map(clock -> this.timed(clock, block, span, scale)).orElseGet(() -> this.counted(block, scale));
	}

	private TGPracticePlan counted(TGPracticeBlock block, TGTempoScale scale) {
		return new TGPracticePlan(block.getFrom(), block.getTo(), scale, this.session.getPlays(), this.session.isCountInEveryPass(), 0, this.planned >= this.session.getTurns());
	}

	private TGPracticePlan timed(TGPracticeClock clock, TGPracticeBlock block, TGPracticeSpan span, TGTempoScale scale) {
		TGMeasureHeader first = span.getFirst();
		long countIn = this.clicks(first) * scale.micros(first.getTimeSignature().getDenominator().getTime(), first.getTempo());
		long pass = span.headers().stream().mapToLong(header -> scale.micros(span.ticksIn(header), header.getTempo())).sum();
		long end = this.next + clock.length(countIn, pass);
		boolean last = !clock.follows(end);
		this.next = clock.after(end);
		return new TGPracticePlan(block.getFrom(), block.getTo(), scale, clock.passes(countIn, pass), clock.isCountInEveryPass(), (last ? 0 : clock.getBreakSeconds()), last);
	}

	// the Count In clicks before a turn whose first measure is the header: with Count In before each turn on, as the
	// function given says now; none with it off
	int clicks(TGMeasureHeader header) {
		return (this.session.isCountInEachTurn() ? this.clicks.applyAsInt(header) : 0);
	}
}
