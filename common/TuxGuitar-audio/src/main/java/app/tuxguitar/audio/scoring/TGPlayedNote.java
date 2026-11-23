package app.tuxguitar.audio.scoring;

import java.util.Arrays;

/**
 * A note the note detector hears in a take: its start and end, in seconds from the take's first sample, and its pitch
 * moment by moment, in cents (A4 = 6900), one value per hop from its start (at least one). Immutable.
 */
public final class TGPlayedNote {

	private final double start;
	private final double end;
	private final double[] cents;

	public TGPlayedNote(double start, double end, double[] cents) {
		if (cents.length == 0) {
			throw new IllegalArgumentException("a played note has a pitch");
		}
		this.start = start;
		this.end = end;
		this.cents = cents.clone();
	}

	public double getStart() {
		return this.start;
	}

	public double getEnd() {
		return this.end;
	}

	// end minus start
	public double getHeld() {
		return this.end - this.start;
	}

	// its pitch: the median of its pitch moment by moment
	public double getPitch() {
		return median(this.cents);
	}

	// its pitch where it starts
	public double getStartPitch() {
		return this.cents[0];
	}

	// the highest it reaches, or the lowest
	public double getFurthest(boolean up) {
		double furthest = this.cents[0];
		for (double value : this.cents) {
			furthest = (up ? Math.max(furthest, value) : Math.min(furthest, value));
		}
		return furthest;
	}

	// the middle value (the mean of the two middle ones of an even count); none of none
	static double median(double[] values) {
		double[] sorted = values.clone();
		Arrays.sort(sorted);
		int middle = sorted.length / 2;
		return (sorted.length % 2 == 1 ? sorted[middle] : (sorted[middle - 1] + sorted[middle]) / 2);
	}
}
