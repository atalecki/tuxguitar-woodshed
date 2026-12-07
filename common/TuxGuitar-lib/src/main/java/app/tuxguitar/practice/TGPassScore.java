package app.tuxguitar.practice;

/**
 * The score of a pass a practice session recorded and scored: the plan of the turn it was a pass of (what names its
 * section) and its score, rounded (0 to 100). The app shows the last one during the session (TGPracticeWording).
 * Immutable.
 */
public final class TGPassScore {

	private final TGPracticePlan plan;
	private final int score;

	public TGPassScore(TGPracticePlan plan, int score) {
		this.plan = plan;
		this.score = score;
	}

	// the plan of the turn the pass played
	public TGPracticePlan getPlan() {
		return this.plan;
	}

	public int getScore() {
		return this.score;
	}
}
