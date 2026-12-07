package app.tuxguitar.audio;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The whole passes of a practice session as it plays live (README, Session takes), followed a stretch at a time: what
 * plays on one timeline, without a stop or a new start between, is a run, the timeline's samples on the device's
 * frames from where the run puts its sample 0. A pass (a session's turn of the timeline, its measures: its Count In and
 * the break before it in none) the run played from its first measure's start to its last's end is whole; its input is
 * what the device delivered one round trip later, over as many frames, due once the device has delivered it. A pass the
 * run started after its first measure started, or left before its end (Stop, Pause, a new start: Play after Pause,
 * Repeat step, Previous step), is in none. One thread (the device's).
 */
final class TGSessionPasses {

	// the run under way (null: none), and the whole passes whose input is not all delivered yet, in the order played
	private Run run;
	private final List<TGSessionPass> due = new ArrayList<TGSessionPass>();

	// the frames from the device's frame given play, as followed, on the timeline from its sample at the position on;
	// on the run under way when they go on with it, else on a new one; what plays then reaches the device's input the
	// round trip later. The passes they make whole are due
	void played(TGTimeline timeline, boolean goesOn, long frame, long position, int frames, int roundTrip) {
		if (!goesOn || this.run == null) {
			this.run = new Run(frame - position, roundTrip, firstAfter(timeline, position));
		}
		this.run.played(timeline, position + frames, this.due);
	}

	// nothing plays: the run under way ends, a pass it left before its end in none
	void stopped() {
		this.run = null;
	}

	// the passes due whose input the device has delivered before the frame, in the order played: no longer due
	List<TGSessionPass> delivered(long upTo) {
		List<TGSessionPass> delivered = new ArrayList<TGSessionPass>();
		while (!this.due.isEmpty() && this.due.get(0).getFrom() + this.due.get(0).getCount() <= upTo) {
			delivered.add(this.due.remove(0));
		}
		return delivered;
	}

	// the first frame of the device's input a pass may still need: of the first pass due, or of the run's next pass;
	// none (Long.MAX_VALUE) without either
	long neededFrom() {
		if (!this.due.isEmpty()) {
			return this.due.get(0).getFrom();
		}
		return (this.run != null ? this.run.nextFrom() : Long.MAX_VALUE);
	}

	// whether no run is under way and no pass due
	boolean isIdle() {
		return this.run == null && this.due.isEmpty();
	}

	// the first turn of the timeline whose measures start at the sample or after
	private static int firstAfter(TGTimeline timeline, long sample) {
		int turn = 0;
		while (turn < timeline.turns() && timeline.start(timeline.firstOf(turn)) < sample) {
			turn++;
		}
		return turn;
	}

	/** What plays on one timeline without a stop or a new start. */
	private static final class Run {

		// the device's frame the timeline's sample 0 is on, and the round trip of what plays on it
		private final long origin;
		private final int roundTrip;
		private TGTimeline timeline;
		// the next turn of the timeline that may be a whole pass
		private int next;

		Run(long origin, int roundTrip, int next) {
			this.origin = origin;
			this.roundTrip = roundTrip;
			this.next = next;
		}

		// played on the timeline (the run's, or the same with turns laid after it) up to its sample: each turn it made
		// whole, a session's with measures, is due
		void played(TGTimeline timeline, long upTo, List<TGSessionPass> due) {
			this.timeline = timeline;
			for (; this.next < timeline.turns() && this.ends(this.next) <= upTo; this.next++) {
				this.pass(this.next).ifPresent(due::add);
			}
		}

		// where the turn's last measure ends (where its measures start, without any)
		private long ends(int turn) {
			int last = this.timeline.firstOf(turn + 1) - 1;
			return (last < this.timeline.firstOf(turn) ? this.timeline.start(this.timeline.firstOf(turn)) : this.timeline.end(last));
		}

		// the turn as a pass: none for one without measures or not a session's
		private Optional<TGSessionPass> pass(int turn) {
			int first = this.timeline.firstOf(turn);
			int last = this.timeline.firstOf(turn + 1) - 1;
			if (last < first || !this.timeline.spanOf(first).isPresent()) {
				return Optional.empty();
			}
			long start = this.timeline.start(first);
			return Optional.of(new TGSessionPass(this.timeline, first, last, this.origin + start + this.roundTrip, (int) (this.timeline.end(last) - start)));
		}

		// the frame the input of its next pass starts on
		long nextFrom() {
			return this.origin + this.timeline.start(this.timeline.firstOf(this.next)) + this.roundTrip;
		}
	}
}
