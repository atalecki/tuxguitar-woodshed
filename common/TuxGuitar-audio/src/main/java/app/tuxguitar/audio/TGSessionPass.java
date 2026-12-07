package app.tuxguitar.audio;

/**
 * A whole pass of a practice session played live (TGSessionPasses): the played measures of its timeline from the
 * first to the last (a turn of the timeline: its Count In and the break before it are none of them), and the input
 * that holds them, as many frames of the device's input from the frame given (a round trip after they played).
 * Immutable.
 */
final class TGSessionPass {

	private final TGTimeline timeline;
	private final int first;
	private final int last;
	private final long from;
	private final int count;

	TGSessionPass(TGTimeline timeline, int first, int last, long from, int count) {
		this.timeline = timeline;
		this.first = first;
		this.last = last;
		this.from = from;
		this.count = count;
	}

	TGTimeline getTimeline() {
		return this.timeline;
	}

	int getFirst() {
		return this.first;
	}

	int getLast() {
		return this.last;
	}

	// the device's frame its input starts on
	long getFrom() {
		return this.from;
	}

	// the frames of its input
	int getCount() {
		return this.count;
	}
}
