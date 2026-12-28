package app.tuxguitar.audio.scoring;

import app.tuxguitar.song.models.TGNoteVerdict;

/**
 * The colour a tab note is shown in for its verdict (README, Verdict colour): green right, earning all its points; amber
 * played at its pitch but early, late or short, earning part of its timing or length points; red a wrong pitch or
 * missed, earning none; none for a note not scored.
 */
public enum TGVerdictColour {

	NONE, GREEN, AMBER, RED;

	public static TGVerdictColour of(TGNoteVerdict verdict) {
		switch (verdict.getKind()) {
		case PLAYED:
			return (isRight(verdict) ? GREEN : AMBER);
		case NOT_SCORED:
			return NONE;
		default:
			return RED;
		}
	}

	// played at its pitch with nothing off: on time and long enough (its verdict reads "right")
	static boolean isRight(TGNoteVerdict verdict) {
		return (verdict.getTimingCredit() >= 1 && verdict.getLengthCredit() >= 1);
	}
}
