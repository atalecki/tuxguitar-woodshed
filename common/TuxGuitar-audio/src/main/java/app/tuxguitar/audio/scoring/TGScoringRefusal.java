package app.tuxguitar.audio.scoring;

import app.tuxguitar.util.TGMessagesManager;

/**
 * Why a take cannot be scored, in TuxGuitar's language (the translation files' audio.scoring.refusal.*): there is no
 * tab track, the tab track has no notes where the take is, or there is no note detector to hear the take with; the
 * note detector could not be installed (its folder cannot be written, the download site cannot be reached, a download
 * is damaged, the download is cancelled, its files are in use until TuxGuitar restarts) or loaded, or does not
 * run on this computer.
 */
public final class TGScoringRefusal extends Exception {

	private static final long serialVersionUID = 1L;

	static final String NO_TAB_TRACK = "audio.scoring.refusal.no-tab-track";
	// {0} the tab track's number, {1} the take's
	static final String NO_NOTES = "audio.scoring.refusal.no-notes";
	static final String NO_DETECTOR = "audio.scoring.refusal.no-detector";
	static final String UNSUPPORTED = "audio.scoring.refusal.detector-unsupported";
	// {0} the folder
	static final String FOLDER = "audio.scoring.refusal.detector-folder";
	static final String UNREACHABLE = "audio.scoring.refusal.download-unreachable";
	static final String DAMAGED = "audio.scoring.refusal.download-damaged";
	static final String CANCELLED = "audio.scoring.refusal.download-cancelled";
	static final String IN_USE = "audio.scoring.refusal.detector-in-use";
	// {0} what went wrong
	static final String NOT_LOADED = "audio.scoring.refusal.detector-not-loaded";

	private TGScoringRefusal(String message) {
		super(message);
	}

	static TGScoringRefusal of(String key, Object... arguments) {
		return new TGScoringRefusal(TGMessagesManager.getProperty(key, arguments));
	}
}
