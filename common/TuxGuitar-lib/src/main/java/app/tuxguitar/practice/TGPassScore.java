package app.tuxguitar.practice;

/**
 * The score of a pass a practice session recorded and scored: the plan of the turn it was a pass of (what names its
 * section) and its score, rounded (0 to 100); or that the pass was not scored (scoring it failed, or took too long:
 * the app says so in place of a score). The app shows the last one during the session (TGPracticeWording).
 * Immutable.
 */
public final class TGPassScore {

	private final TGPracticePlan plan;
	private final int score;
	private final boolean scored;

	public TGPassScore(TGPracticePlan plan, int score) {
		this(plan, score, true);
	}

	private TGPassScore(TGPracticePlan plan, int score, boolean scored) {
		this.plan = plan;
		this.score = score;
		this.scored = scored;
	}

	// a pass of the plan's turn that was not scored
	public static TGPassScore notScored(TGPracticePlan plan) {
		return new TGPassScore(plan, 0, false);
	}

	// whether it has a score (else getScore is 0)
	public boolean isScored() {
		return this.scored;
	}

	// the plan of the turn the pass played
	public TGPracticePlan getPlan() {
		return this.plan;
	}

	public int getScore() {
		return this.score;
	}
}
