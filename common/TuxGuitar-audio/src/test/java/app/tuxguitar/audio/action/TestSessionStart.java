package app.tuxguitar.audio.action;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import app.tuxguitar.action.TGActionException;
import app.tuxguitar.audio.SessionStartDevices;
import app.tuxguitar.audio.TGAudioSession;
import app.tuxguitar.audio.scoring.TGTakeScoring;
import app.tuxguitar.editor.TuxGuitarMessages;
import app.tuxguitar.editor.action.SongActionFixture;
import app.tuxguitar.editor.action.transport.TGArmedTracks;
import app.tuxguitar.editor.action.transport.TGTransportPractiseAction;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.player.impl.sequencer.MidiSequencerImpl;
import app.tuxguitar.practice.TGPracticeSettings;
import app.tuxguitar.song.models.TGAudioInput;
import app.tuxguitar.song.models.TGChannel;
import app.tuxguitar.song.models.TGTrack;

/**
 * The start of interleaved practice with a track armed (TGSessionStart), headless, apart from what plays: the document's
 * song has 4 measures, a guitar track (track 1) and an audio track (track 2) armed; the note detector is given (it hears
 * nothing); messages in English. A start is read "<outcome> | <practising> <recording>": the refusal's message or "started", whether the
 * player holds a session, and whether a session records.
 */
public class TestSessionStart {

	private final SongActionFixture fixture = SongActionFixture.onDocument();
	private final MidiPlayer player = MidiPlayer.getInstance(fixture.context);
	private final TGAudioSession session = TGAudioSession.getInstance(fixture.context);
	private final List<String> asked = new ArrayList<String>();

	private static final String NO_DEVICE = "Interleaved practice records the armed tracks, but there is no audio device to record from: choose one in Tools > Audio Device, or disarm the tracks.";

	public TestSessionStart() {
		TuxGuitarMessages.speak(Map.of());
		fixture.measureCount(4);
		TGTrack audio = fixture.songManager.addAudioTrack(fixture.song, TGAudioInput.mono(1));
		session.arm(audio);
		player.loadSequencer(new MidiSequencerImpl(fixture.context));
		TGTakeScoring scoring = TGTakeScoring.getInstance(fixture.context);
		scoring.setDetector((samples, sampleRate) -> new ArrayList<>());
		scoring.setQuestion((offered, first, answer) -> asked.add("asked"));
		TGSessionStart.install(fixture.context);
	}

	@AfterEach
	public void stop() {
		player.stop();
	}

	// starts measures from..to for 2 turns
	private String start(int from, int to) {
		TGPracticeSettings settings = new TGPracticeSettings();
		settings.setPool(from, to);
		settings.setTurns(2);
		fixture.actionContext.setAttribute(TGTransportPractiseAction.ATTRIBUTE_SETTINGS, settings);
		String outcome;
		try {
			fixture.execute(new TGTransportPractiseAction(fixture.context));
			outcome = "started";
		} catch (TGActionException refused) {
			outcome = refused.getMessage();
		}
		return outcome + " | " + player.isPractising() + " " + session.isPracticeRecording();
	}

	// a session that records needs the live audio device to record from: with none (the native library did not load,
	// or the devices did not open), or one that is not live, the start is refused before any question
	@Test
	public void withoutALiveAudioDeviceTheStartIsRefused() {
		String none = start(1, 2);
		session.setDevice(new SessionStartDevices.Silent());

		assertEquals(NO_DEVICE + " | false false / " + NO_DEVICE + " | false false []", none + " / " + start(1, 2) + " " + asked);
	}

	@Test
	public void withNoTabTrackTheStartIsRefused() throws Exception {
		fixture.songManager.getChannel(fixture.song, fixture.song.getTrack(0).getChannelId()).setBank(TGChannel.DEFAULT_PERCUSSION_BANK);

		try (SessionStartDevices.Live live = SessionStartDevices.live(session)) {
			assertEquals("There is no tab track to score against. | false false", start(1, 2));
		}
	}

	// with two tab tracks the question is asked, and the start waits for the answer (here none)
	@Test
	public void withTwoTabTracksTheStartWaitsForTheAnswer() throws Exception {
		fixture.songManager.addTrack(fixture.song);

		try (SessionStartDevices.Live live = SessionStartDevices.live(session)) {
			assertEquals("started | false false [asked]", start(1, 2) + " " + asked);
		}
	}

	// installed, it counts the armed tracks for the UI, which cannot ask the audio session (the Click-Up panel offers
	// "Adapt to my scores" only with one)
	@Test
	public void theArmedTracksAreCountedForTheUi() {
		TGArmedTracks armed = TGArmedTracks.getInstance(fixture.context);
		int one = armed.count(fixture.song);
		session.disarm(fixture.song.getTrack(1));

		assertEquals("1 0", one + " " + armed.count(fixture.song));
	}

	// a start that fails once it records (a pool past the song) records nothing: the live recording is let go
	@Test
	public void aStartThatFailsRecordsNothing() throws Exception {
		try (SessionStartDevices.Live live = SessionStartDevices.live(session)) {
			assertEquals("The pool reaches past the song's 4 measures. | false false", start(3, 9));
		}
	}
}
