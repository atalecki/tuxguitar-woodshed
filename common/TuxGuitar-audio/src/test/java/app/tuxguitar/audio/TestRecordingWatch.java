package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import app.tuxguitar.util.TGContext;

/**
 * What watches the session's recording (the Takes window, which greys its buttons while a recording is under way) is
 * told each time a recording starts and each time it ends, and reads then whether one is under way; once it stops
 * watching it is told nothing.
 */
public class TestRecordingWatch {

	private final TGAudioSession session = TGAudioSession.getInstance(new TGContext());
	// whether a recording was under way, each time the watcher was told
	private final List<Boolean> told = new ArrayList<Boolean>();
	private final Runnable watcher = () -> told.add(session.isRecording());

	@Test
	public void aWatcherIsToldWhenARecordingStartsAndWhenItEnds() {
		session.addRecordingWatcher(watcher);

		session.setRecording(true);
		session.setRecording(false);

		assertEquals(List.of(true, false), told);
	}

	@Test
	public void aWatcherThatStoppedWatchingIsToldNothing() {
		session.addRecordingWatcher(watcher);
		session.removeRecordingWatcher(watcher);

		session.setRecording(true);

		assertEquals(List.of(), told);
	}
}
