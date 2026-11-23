package app.tuxguitar.audio.scoring;

import app.tuxguitar.util.TGMessagesManager;

/**
 * Why a take cannot be scored, in TuxGuitar's language (the translation files' audio.scoring.refusal.*): there is no
 * tab track, the tab track has no notes where the take is, or there is no note detector to hear the take with.
 */
public final class TGScoringRefusal extends Exception {

	private static final long serialVersionUID = 1L;

	static final String NO_TAB_TRACK = "audio.scoring.refusal.no-tab-track";
	// {0} the tab track's number, {1} the take's
	static final String NO_NOTES = "audio.scoring.refusal.no-notes";
	static final String NO_DETECTOR = "audio.scoring.refusal.no-detector";

	private TGScoringRefusal(String message) {
		super(message);
	}

	static TGScoringRefusal of(String key, Object... arguments) {
		return new TGScoringRefusal(TGMessagesManager.getProperty(key, arguments));
	}
}
