package app.tuxguitar.practice.history;

/**
 * The band of an average score, the one place that decides it: 1 (strong) to 5 (weak), which is the weight interleaved
 * practice gives a measure by its scores, and what Progress colours it by. An average of 90 or more is band 1, 75 to
 * under 90 band 2, 60 to under 75 band 3, 45 to under 60 band 4, under 45 band 5; the average is not rounded first.
 */
public final class TGPracticeBand {

	public static final int STRONGEST = 1;
	public static final int WEAKEST = 5;

	// the lowest average of bands 1 to 4, in order
	private static final double[] FLOORS = {90, 75, 60, 45};

	private TGPracticeBand() {
	}

	// the band of the average (0 to 100)
	public static int of(double average) {
		int band = STRONGEST;
		while (band < WEAKEST && average < FLOORS[band - 1]) {
			band++;
		}
		return band;
	}
}
