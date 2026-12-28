package app.tuxguitar.audio.scoring;

import java.util.Locale;

import app.tuxguitar.util.TGMessagesManager;

/**
 * Told how far the note detector's download has got (bytes of the whole), from none to the whole, never going back;
 * its answer is whether to go on: false cancels the download. Told once when it has ended, however it ended. The
 * app's download dialog shows it and has a Cancel.
 */
public interface TGDownloadWatch {

	// headless, with no one watching: it goes on
	TGDownloadWatch ON = (bytes, total) -> true;

	boolean got(long bytes, long total);

	// the download has ended, done, failed or cancelled (the download dialog closes): nothing, unless the watch says
	default void ended() {
	}

	// "12.3 of 48.8 MB", in TuxGuitar's language (a MB is 1048576 bytes, one decimal)
	static String reading(long bytes, long total) {
		return TGMessagesManager.getProperty("audio.scoring.download.progress", new Object[] {megabytes(bytes), megabytes(total)});
	}

	static String megabytes(long bytes) {
		return String.format(Locale.ROOT, "%.1f", bytes / TGDetectorPins.MEGABYTE);
	}
}
