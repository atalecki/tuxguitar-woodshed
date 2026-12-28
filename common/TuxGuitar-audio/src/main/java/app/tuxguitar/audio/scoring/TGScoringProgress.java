package app.tuxguitar.audio.scoring;

import app.tuxguitar.util.TGMessagesManager;

/**
 * The scoring progress reading, in TuxGuitar's language (README, Scoring in the background): which take is being heard
 * and how far the job has got, the score of the take kept last, or why nothing was scored.
 */
public final class TGScoringProgress {

	// before any job, and after one that kept nothing
	public static final String NONE = "";

	private TGScoringProgress() {
	}

	// "Scoring take 3… 40%": the take being heard, the share of the job done rounded down
	public static String scoring(int take, double share) {
		return TGMessagesManager.getProperty("audio.scoring.progress.scoring", new Object[] {take, (int) Math.floor(share * 100 + 1e-9)});
	}

	// "Scored take 3: 96"
	public static String scored(TGScoredTake scored) {
		return TGMessagesManager.getProperty("audio.scoring.progress.scored", new Object[] {scored.getTake().getNumber(), TGScoreReadings.whole(TGScoreTotals.score(scored.getScore()))});
	}

	// "Not scored: <reason>"
	public static String refused(String reason) {
		return TGMessagesManager.getProperty("audio.scoring.progress.refused", new Object[] {reason});
	}
}
