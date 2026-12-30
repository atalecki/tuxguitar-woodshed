package app.tuxguitar.audio.action;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import app.tuxguitar.action.TGActionErrorEvent;
import app.tuxguitar.action.TGActionException;
import app.tuxguitar.audio.KeptSettings;
import app.tuxguitar.audio.SessionStartDevices;
import app.tuxguitar.audio.TGAudioConfig;
import app.tuxguitar.audio.TGAudioSession;
import app.tuxguitar.audio.TGAudioSettings;
import app.tuxguitar.audio.TGLiveAudio;
import app.tuxguitar.audio.TGScoringQueue;
import app.tuxguitar.audio.TestBackend;
import app.tuxguitar.audio.device.TGAudioDeviceInfo;
import app.tuxguitar.audio.scoring.DetectorTestSite;
import app.tuxguitar.audio.scoring.TGComputer;
import app.tuxguitar.audio.scoring.TGDetectorInstall;
import app.tuxguitar.audio.scoring.TGDetectorPins;
import app.tuxguitar.audio.scoring.TGScoringAnswer;
import app.tuxguitar.audio.scoring.TGTakeScoring;
import app.tuxguitar.document.TGDocumentManager;
import app.tuxguitar.editor.TuxGuitarMessages;
import app.tuxguitar.editor.action.SongActionFixture;
import app.tuxguitar.editor.action.transport.TGSessionRecordingChoice;
import app.tuxguitar.editor.action.transport.TGTransportPractiseAction;
import app.tuxguitar.event.TGEventManager;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.player.impl.sequencer.MidiSequencerImpl;
import app.tuxguitar.practice.TGPracticeSettings;
import app.tuxguitar.song.models.TGAudioInput;
import app.tuxguitar.song.models.TGChannel;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.thread.TGThreadManager;

/**
 * The start of interleaved practice with "Record and score this session" on (TGSessionStart), headless, apart from what
 * plays: the document's song has 4 measures, a guitar track (track 1) and an audio track (track 2) armed; the MIDI Port
 * is the TuxGuitar Synthesizer; the note detector is given (it hears nothing); messages in English. A start is read
 * "<outcome> | <practising> <recording>": the refusal's message or "started" (which a start that waits for an answer
 * reads too), whether the player holds a session, and whether a session records. The threads it starts wait for finish.
 */
public class TestSessionStart {

	private final SongActionFixture fixture = SongActionFixture.onDocument();
	private final MidiPlayer player = MidiPlayer.getInstance(fixture.context);
	private final TGAudioSession session = TGAudioSession.getInstance(fixture.context);
	private final TGTakeScoring scoring = TGTakeScoring.getInstance(fixture.context);
	private final TGSessionRecordingChoice choice = TGSessionRecordingChoice.getInstance(fixture.context);
	// the questions asked, the downloads offered, and the refusals told once a start has waited
	private final List<String> asked = new ArrayList<String>();
	private final List<Runnable> threads = new ArrayList<Runnable>();
	private TGScoringAnswer tab;

	private static final String NO_DEVICE = "Interleaved practice cannot record this session: there is no audio device to record from. Choose one in Tools > Audio Device, or turn off Record and score this session.";

	public TestSessionStart() throws Exception {
		TuxGuitarMessages.speak(Map.of());
		fixture.measureCount(4);
		session.arm(fixture.songManager.addAudioTrack(fixture.song, TGAudioInput.mono(1)));
		player.loadSequencer(new MidiSequencerImpl(fixture.context));
		SessionStartDevices.openPorts(player);
		player.openOutputPort(TGAudioSession.SYNTHESIZER_PORT_KEY);
		scoring.setDetector((samples, sampleRate) -> new ArrayList<>());
		scoring.setQuestion((offered, first, answer) -> {
			asked.add("tab track?");
			tab = answer;
		});
		TGThreadManager.getInstance(fixture.context).setThreadHandler(new SessionStartDevices.Threads(threads));
		fixture.giveContexts();
		fixture.map(new TGArmTrackAction(fixture.context), new TGAddRecordTrackAction(fixture.context));
		TGSessionStart.install(fixture.context);
		TGEventManager.getInstance(fixture.context).addListener(TGActionErrorEvent.EVENT_TYPE,
			event -> asked.add(event.<Throwable>getAttribute(TGActionErrorEvent.PROPERTY_ACTION_ERROR).getMessage()));
		choice.choose(true);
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
		return outcome + " | " + now();
	}

	private String now() {
		return player.isPractising() + " " + session.isPracticeRecording();
	}

	// the threads started since run here, and those they start, until the player plays (its own are left)
	private String finish() {
		while (!threads.isEmpty() && !player.isRunning()) {
			threads.remove(0).run();
		}
		return now();
	}

	private interface Live {
		void on() throws Exception;
	}

	private void live(Live test) throws Exception {
		try (SessionStartDevices.Live live = SessionStartDevices.live(session)) {
			test.on();
		}
	}

	private void drum(int track) {
		fixture.songManager.getChannel(fixture.song, fixture.song.getTrack(track).getChannelId()).setBank(TGChannel.DEFAULT_PERCUSSION_BANK);
	}

	private TGTrack audio() {
		return fixture.song.getTrack(1);
	}

	// nothing installed, on a computer the note detector runs on; the download offered is answered so
	private void noDetector(DetectorTestSite site, boolean accept) throws Exception {
		scoring.setDetector(null);
		scoring.setComputer(new TGComputer("Windows 11", "amd64"));
		scoring.setInstall(new TGDetectorInstall(site.getPins(), Files.createTempDirectory("tuxguitar-").resolve("note-detector"), (runtime, model) -> (samples, sampleRate) -> new ArrayList<>()));
		scoring.setOffer(offer -> {
			asked.add("download?");
			return accept;
		});
	}

	@Test
	public void theAudioFeatureOffersToRecordSessions() {
		assertEquals(true, choice.isOffered());
	}

	@Test
	public void turnedOnTheArmedTracksAreRecordedAtOnce() throws Exception {
		live(() -> assertEquals("started | true true []", start(1, 2) + " " + asked));
	}

	// Record leaves its track armed: that alone records no session, and needs no device
	@Test
	public void turnedOffNothingIsRecordedWhateverIsArmed() {
		choice.choose(false);
		assertEquals("started | true false []", start(1, 2) + " " + asked);
	}

	// a session that records needs the live audio device to record from: with none (the native library did not load,
	// or the devices did not open), or one that is not live, the start is refused before any question
	@Test
	public void withoutALiveAudioDeviceTheStartIsRefused() {
		String none = start(1, 2);
		session.setDevice(new SessionStartDevices.Silent());

		assertEquals(NO_DEVICE + " | false false / " + NO_DEVICE + " | false false", none + " / " + start(1, 2));
	}

	private static TGAudioDeviceInfo device(int index, String name) {
		return new TGAudioDeviceInfo(index, name, "MME", 2, 2, 44100);
	}

	// started with the Spark kept as the input and a headset standing in for it; these are connected since
	private String startWithout(TGAudioDeviceInfo... connected) {
		return startWithoutAfter(() -> { }, connected);
	}

	private String startWithoutAfter(Runnable before, TGAudioDeviceInfo... connected) {
		KeptSettings.install(fixture.context);
		TGLiveAudio audio = TGLiveAudio.getInstance(fixture.context);
		TGAudioConfig.keep(fixture.context, new TGAudioSettings("MME", "Spark", "", 2)::write);
		TestBackend backend = new TestBackend(new SessionStartDevices.Silent(), 0, 0).list(0, 0, device(0, "Headset"));
		audio.use(backend);
		audio.openKept();
		backend.connect(0, 0, connected);
		try {
			before.run();
			return start(1, 2) + " / " + finish() + " " + audio.getInputName() + " " + asked;
		} finally {
			player.stop();
			audio.close();
		}
	}

	// the amplifier switched on after TuxGuitar started: looked for where the app opens devices, then the start runs
	@Test
	public void anInputConnectedMeanwhileIsFoundAndTheSessionRecorded() {
		assertEquals("started | false false / true true Spark (MME) []", startWithout(device(0, "Headset"), device(1, "Spark")));
	}

	// a session that is not recorded plays: it ends, as another start ends it, and the input is found
	@Test
	public void aSessionThatPlaysEndsToLookForTheInput() {
		Runnable unrecorded = () -> {
			choice.choose(false);
			start(3, 4);
			choice.choose(true);
			threads.clear();
		};
		assertEquals("started | false false / true true Spark (MME) []", startWithoutAfter(unrecorded, device(0, "Headset"), device(1, "Spark")));
	}

	// a stand-in is never recorded from; it is looked for once
	@Test
	public void anInputStillMissingRefusesTheStartAndIsNamed() {
		assertEquals("started | false false / false false Headset (MME) [Spark was not found: connect it, or choose another input in Tools > Audio Device]", startWithout(device(0, "Headset")));
	}

	// with nothing else to open there is no device at all: the input is named all the same
	@Test
	public void anInputStillMissingWithoutAnyDeviceIsNamedToo() {
		assertEquals("started | false false / false false  [Spark was not found: connect it, or choose another input in Tools > Audio Device]", startWithout());
	}

	@Test
	public void onAnotherMidiPortTheStartIsRefused() throws Exception {
		player.openOutputPort(SessionStartDevices.OTHER_PORT);
		live(() -> assertEquals("Choose the TuxGuitar Synthesizer as the MIDI Port to record | false false", start(1, 2)));
	}

	@Test
	public void onADeviceWithoutAnInputTheStartIsRefused() throws Exception {
		try (SessionStartDevices.Live live = SessionStartDevices.live(session, 0)) {
			assertEquals("Choose an input device to record from | false false", start(1, 2));
		}
	}

	@Test
	public void withNoTabTrackTheStartIsRefused() throws Exception {
		drum(0);

		live(() -> assertEquals("There is no tab track to score against. | false false", start(1, 2)));
	}

	// with two tab tracks the question is asked, and the start waits for the answer
	@Test
	public void withTwoTabTracksTheStartWaitsForTheAnswer() throws Exception {
		fixture.songManager.addTrack(fixture.song);

		live(() -> {
			String waits = start(1, 2) + " " + finish();
			tab.chosen(fixture.song.getTrack(0));
			assertEquals("started | false false false false [tab track?] true true", waits + " " + asked + " " + finish());
		});
	}

	// both tab tracks made drum tracks before the question could be asked
	@Test
	public void aSongLeftWithoutATabTrackBeforeTheQuestionRefusesTheStart() throws Exception {
		fixture.songManager.addTrack(fixture.song);
		List<Runnable> later = new ArrayList<Runnable>();
		TGScoringQueue.getInstance(fixture.context).setSongThread(later::add);

		live(() -> {
			start(1, 2);
			drum(0);
			drum(2);
			later.forEach(Runnable::run);
			assertEquals("false false [There is no tab track to score against.]", finish() + " " + asked);
		});
	}

	@Test
	public void aStartThatWaitedDoesNotStartOnAnotherSongOpenedMeanwhile() throws Exception {
		fixture.songManager.addTrack(fixture.song);

		live(() -> {
			start(1, 2);
			TGDocumentManager.getInstance(fixture.context).setSong(fixture.songManager.newSong());
			tab.chosen(fixture.song.getTrack(0));
			assertEquals("0 threads, false false", threads.size() + " threads, " + finish());
		});
	}

	@Test
	public void withNothingArmedTheSongsAudioTrackIsArmed() throws Exception {
		session.disarm(audio());

		live(() -> {
			String waits = start(1, 2);
			assertEquals("started | false false / true true, armed true of 2 tracks", waits + " / " + finish() + ", armed " + session.isArmed(audio()) + " of " + fixture.song.countTracks() + " tracks");
		});
	}

	@Test
	public void withoutAnAudioTrackOneIsAddedOnTheInputChosen() throws Exception {
		fixture.songManager.removeTrack(fixture.song, audio());

		live(() -> {
			start(1, 2);
			assertEquals("true true, armed true", finish() + ", armed " + session.isArmed(audio()));
		});
	}

	// a start without a note detector, its download answered so: then whether scoring my takes is on
	private String offered(boolean accept) throws Exception {
		try (DetectorTestSite site = new DetectorTestSite(TGDetectorPins.PRODUCTION); SessionStartDevices.Live live = SessionStartDevices.live(session)) {
			noDetector(site, accept);
			return start(1, 2) + " / " + finish() + " " + asked + " " + scoring.isOn();
		}
	}

	@Test
	public void theNoteDetectorsDownloadIsOfferedDecliningStartsNothingAndAcceptingStartsTheSession() throws Exception {
		String declined = offered(false);
		assertEquals("started | false false / false false [download?] false, started | false false / true true [download?, download?] false", declined + ", " + offered(true));
	}

	// the start that waited is refused as any other: the app shows its error message; the next start offers it again
	@Test
	public void aDownloadThatFailsRefusesTheStartSayingWhy() throws Exception {
		DetectorTestSite site = new DetectorTestSite(TGDetectorPins.PRODUCTION);
		noDetector(site, true);
		site.close();
		String unreachable = "The note detector could not be installed: the download site cannot be reached.";
		live(() -> {
			start(1, 2);
			String first = finish() + " " + asked;
			start(1, 2);
			assertEquals("false false [download?, " + unreachable + "] / false false [download?, " + unreachable + ", download?, " + unreachable + "]", first + " / " + finish() + " " + asked);
		});
	}

	@Test
	public void onAComputerWithoutTheNoteDetectorTheStartIsRefused() throws Exception {
		scoring.setDetector(null);
		scoring.setComputer(new TGComputer("Mac OS X", "x86_64"));
		live(() -> assertEquals("Interleaved practice cannot record and score this session: the note detector is not available on this computer. Turn off Record and score this session to practise. | false false", start(1, 2)));
	}

	// a start that fails once it records (a pool past the song) records nothing: the live recording is let go
	@Test
	public void aStartThatFailsRecordsNothing() throws Exception {
		live(() -> assertEquals("The pool reaches past the song's 4 measures. | false false", start(3, 9)));
	}
}
