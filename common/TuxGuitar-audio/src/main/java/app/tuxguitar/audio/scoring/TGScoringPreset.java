package app.tuxguitar.audio.scoring;

/**
 * How strictly takes are scored: the on-time window and the early/late limit, in milliseconds as heard either way; the
 * pitch tolerance in cents; and the length range, as shares of the written length. Bounds belong to the inside.
 */
public enum TGScoringPreset {

	RELAXED("Relaxed", 80, 250, 50, 0.60, 1.50),
	NORMAL("Normal", 50, 150, 50, 0.75, 1.25),
	STRICT("Strict", 30, 100, 30, 0.85, 1.15);

	private final String name;
	private final double onTime;
	private final double limit;
	private final double tolerance;
	private final double shortest;
	private final double longest;

	TGScoringPreset(String name, double onTime, double limit, double tolerance, double shortest, double longest) {
		this.name = name;
		this.onTime = onTime;
		this.limit = limit;
		this.tolerance = tolerance;
		this.shortest = shortest;
		this.longest = longest;
	}

	// as the score reading names it
	public String getName() {
		return this.name;
	}

	public double getOnTime() {
		return this.onTime;
	}

	public double getLimit() {
		return this.limit;
	}

	public double getTolerance() {
		return this.tolerance;
	}

	public double getShortest() {
		return this.shortest;
	}

	public double getLongest() {
		return this.longest;
	}
}
