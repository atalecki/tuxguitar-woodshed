package app.tuxguitar.audio.scoring;

import java.util.Arrays;

/**
 * A note the note detector hears in a take: its start and end, in seconds from the take's first sample, its pitch
 * moment by moment, in cents (A4 = 6900), one value per hop from its start (at least one), its loudness (0 to 1), and
 * whether that pitch is only the contour's (a third of a semitone a step: its fine pitch is to be read from the take,
 * TGFinePitch) or fine. Immutable.
 */
public final class TGPlayedNote {

	private final double start;
	private final double end;
	private final double[] cents;
	private final double loudness;
	private final boolean contour;

	// a fine note at full loudness
	public TGPlayedNote(double start, double end, double[] cents) {
		this(start, end, cents, 1, false);
	}

	public TGPlayedNote(double start, double end, double[] cents, double loudness, boolean contour) {
		if (cents.length == 0) {
			throw new IllegalArgumentException("a played note has a pitch");
		}
		this.start = start;
		this.end = end;
		this.cents = cents.clone();
		this.loudness = loudness;
		this.contour = contour;
	}

	// the same note, its pitch moment by moment the fine one given
	public TGPlayedNote withPitch(double[] fine) {
		return new TGPlayedNote(this.start, this.end, fine, this.loudness, false);
	}

	public double getLoudness() {
		return this.loudness;
	}

	public boolean isContour() {
		return this.contour;
	}

	// its pitch moment by moment
	double[] getCents() {
		return this.cents.clone();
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

	// the mean of its pitch over its moments from one share of it to another (0 its first moment, 1 its last); the
	// moment nearest the first share when none lies between them
	public double getMean(double from, double to) {
		int last = this.cents.length - 1;
		double sum = 0;
		int count = 0;
		for (int moment = 0; moment <= last; moment++) {
			double share = (last == 0 ? 0 : (double) moment / last);
			if (share >= from && share <= to) {
				sum += this.cents[moment];
				count++;
			}
		}
		return (count > 0 ? sum / count : this.cents[(int) Math.round(from * last)]);
	}

	// the middle value (the mean of the two middle ones of an even count); none of none
	static double median(double[] values) {
		double[] sorted = values.clone();
		Arrays.sort(sorted);
		int middle = sorted.length / 2;
		return (sorted.length % 2 == 1 ? sorted[middle] : (sorted[middle - 1] + sorted[middle]) / 2);
	}
}
