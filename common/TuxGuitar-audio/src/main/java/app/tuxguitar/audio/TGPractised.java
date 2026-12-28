package app.tuxguitar.audio;

import app.tuxguitar.practice.TGPracticeSink;

/**
 * What playing on a timeline leaves in the practice history (README, Practised measure): told to a practice sink,
 * measure by measure, each as long as it lasted at the tempo it sounded at (TGPracticeSink.sounded). A practice
 * session played offline counts each measure a turn played to the end of what its span plays of it; a recording counts
 * each measure it recorded to the measure's end. A Count In and a break are no measure of a timeline, and a measure
 * the timeline was cut in (Stop) did not reach its end. The song just playing, or exported, is told to no sink.
 */
public final class TGPractised {

	private TGPractised() {
	}

	// a practice session's timeline, as far as it played: each played measure of a unit's turn that reaches the end of
	// what the turn's span plays of its measure
	public static void session(TGTimeline played, TGPracticeSink sink) {
		for (int index = 0; index < played.count(); index++) {
			TGPlayedMeasure measure = played.get(index);
			long ticks = measure.getTo() - measure.getFrom();
			if (played.spanOf(index).filter(span -> span.ticksIn(measure.getHeader()) == ticks).isPresent()) {
				sink.sounded(measure.getHeader(), ticks, measure.getScale());
			}
		}
	}

	// a take recorded over the played measures from first to last of the timeline: each of them played to its
	// measure's end, for as long as it was recorded (a take that starts inside its first measure counts the rest of it)
	public static void take(TGTimeline timeline, int first, int last, TGPracticeSink sink) {
		for (int index = first; index <= last; index++) {
			TGPlayedMeasure measure = timeline.get(index);
			if (measure.getTo() == measure.getHeader().getLength()) {
				sink.sounded(measure.getHeader(), measure.getTo() - measure.getFrom(), measure.getScale());
			}
		}
	}
}
