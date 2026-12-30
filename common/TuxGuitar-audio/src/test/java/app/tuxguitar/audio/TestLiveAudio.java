package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Properties;
import java.util.function.Function;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import app.tuxguitar.action.TGActionException;
import app.tuxguitar.action.TGActionManager;
import app.tuxguitar.audio.action.TGAddVst3EffectAction;
import app.tuxguitar.audio.action.TGRecordAction;
import app.tuxguitar.audio.action.TGRecordingVeto;
import app.tuxguitar.audio.device.TGAudioDeviceInfo;
import app.tuxguitar.audio.device.TGPortAudio;
import app.tuxguitar.audio.scoring.TGTakeScoring;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.editor.TuxGuitarMessages;
import app.tuxguitar.editor.action.SongActionFixture;
import app.tuxguitar.editor.action.transport.TGSessionRecordingChoice;
import app.tuxguitar.editor.action.transport.TGTransportPractiseAction;
import app.tuxguitar.midi.synth.TGSynthChannel;
import app.tuxguitar.midi.synth.TGDefaultSource;
import app.tuxguitar.midi.synth.TGSynthManager;
import app.tuxguitar.midi.synth.TGSynthModel;
import app.tuxguitar.midi.synth.TGSynthOutput;
import app.tuxguitar.player.base.MidiOutputPort;
import app.tuxguitar.player.base.MidiOutputPortProvider;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.player.base.MidiPlayerException;
import app.tuxguitar.player.base.MidiSynthesizer;
import app.tuxguitar.song.models.TGAudioInput;
import app.tuxguitar.song.models.TGChannel;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.thread.TGThreadManager;
import app.tuxguitar.util.log.TGLogLevel;
import app.tuxguitar.util.log.TGLogRecorder;
import app.tuxguitar.vst3.TGVst3Element;
import app.tuxguitar.vst3.TGVst3Folders;
import app.tuxguitar.vst3.TGVst3Hosting;
import app.tuxguitar.vst3.TGVst3Instance;
import app.tuxguitar.vst3.TGVst3PluginProcessor;

/**
 * The app's live audio, installed as an app does at startup, on a double of the native backend listing two devices.
 * The TuxGuitar Synthesizer's MIDI Port opens its synthesizer (at 44100 Hz, the rate the desktop's renders at) as the
 * desktop's does: through the output the synth manager gives it, else its own, which writes down that it played.
 */
class TestLiveAudio {

	private final SongActionFixture fixture = SongActionFixture.onDocument();
	private final MidiPlayer player = MidiPlayer.getInstance(this.fixture.context);
	private final TGAudioSession session = TGAudioSession.getInstance(this.fixture.context);
	private final TestBackend backend = new TestBackend(TestLiveDevice.RAMPS, 0, 300).list(0, 1,
		new TGAudioDeviceInfo(0, "Mic", "MME", 2, 0, 44100),
		new TGAudioDeviceInfo(1, "Interface", "ASIO", 8, 8, 44100));
	private final TGLiveAudio audio = TGLiveAudio.install(this.fixture.context, "refused"::equals);
	private final List<String> own = new ArrayList<String>();
	private TGSynthModel synthesizer;
	private int rendered;

	private final class Port implements MidiOutputPort {
		private TGSynthOutput output;

		public String getKey() { return TGAudioSession.SYNTHESIZER_PORT_KEY; }
		public String getName() { return "TuxGuitar Synthesizer"; }
		public void check() { }

		public void open() {
			synthesizer = LiveOutput.synthesizer(fixture.context, 44100);
			synthesizer.setListener((clock, frames) -> rendered += frames);
			this.output = TGSynthOutput.open(fixture.context, synthesizer, new TGSynthOutput() {
				public boolean play(TGSynthModel played) { return own.add("played"); }
				public void stop(TGSynthModel stopped) { own.add("stopped"); }
			});
		}

		public void close() {
			this.output.stop(synthesizer);
		}

		public MidiSynthesizer getSynthesizer() {
			return synthesizer;
		}
	}

	TestLiveAudio() throws MidiPlayerException {
		KeptSettings.install(this.fixture.context);
		List<MidiOutputPort> ports = Arrays.<MidiOutputPort>asList(new Port());
		this.player.addOutputPortProvider(new MidiOutputPortProvider() {
			public List<MidiOutputPort> listPorts() { return ports; }
			public void closeAll() { }
		});
	}

	private void openPort() {
		this.player.openOutputPort(TGAudioSession.SYNTHESIZER_PORT_KEY);
	}

	private static TGAudioSettings settings(String hostApi, String device, int inputChannels) {
		return new TGAudioSettings(hostApi, device, device, inputChannels);
	}

	// the devices chosen on the backend double
	private void open(TGAudioSettings settings) {
		this.audio.use(this.backend);
		this.audio.open(settings);
	}

	@Test
	void theInputDeviceIsNamedWhileItIsOpen() {
		String before = this.audio.getInputName();
		open(settings("ASIO", "Interface", 2));
		String opened = this.audio.getInputName();
		this.audio.close();
		assertEquals("[] [Interface (ASIO)] []", "[" + before + "] [" + opened + "] [" + this.audio.getInputName() + "]");
	}

	@Test
	void aNativeLibraryMissingFromItsFolderIsTheProblemAndOpensNothing() {
		File folder = new File("target/no-native-library");
		this.audio.load(folder);
		this.audio.open(settings("", "", 2));
		String said = "the native audio library did not load from " + folder.getAbsolutePath() + ": ";
		assertEquals("true null", this.audio.getProblem().startsWith(said) + " " + this.session.getDevice(), this.audio.getProblem());
	}

	// the Windows launcher script's library path starts empty (";lib\")
	@Test
	void theNativeFolderIsTheOneTheAppSaysElseTheFirstLibraryFolder() {
		Properties properties = new Properties();
		properties.setProperty("java.library.path", File.pathSeparator + "lib" + File.pathSeparator + "other");
		File library = TGLiveAudio.nativeFolder(properties);
		properties.setProperty(TGLiveAudio.NATIVE_PATH, "natives");
		assertEquals(new File("lib") + " " + new File("natives") + " " + new File("."), library + " " + TGLiveAudio.nativeFolder(properties) + " " + TGLiveAudio.nativeFolder(new Properties()));
	}

	// the Linux and macOS launchers' library path puts LD_LIBRARY_PATH's folders before the app's lib folder
	@Test
	void theNativeFolderIsTheFirstLibraryFolderHoldingTheNativeLibrary(@TempDir File temp) throws IOException {
		File system = new File(temp, "system");
		File lib = new File(temp, "lib");
		system.mkdirs();
		lib.mkdirs();
		Files.createFile(new File(lib, System.mapLibraryName(TGPortAudio.LIBRARY)).toPath());
		Properties properties = new Properties();
		properties.setProperty("java.library.path", system + File.pathSeparator + lib);
		assertEquals(lib, TGLiveAudio.nativeFolder(properties));
	}

	// VST3 hosting: the host process is in the native folder (even when the native audio library is not), named for the
	// system, and the plugins are those of the system's VST3 folders and TuxGuitar's own next to the native folder
	@Test
	void loadingConfiguresTheVst3HostInTheNativeFolderAndTheScannedVst3Folders() {
		File folder = new File("target/no-native-library");
		TGVst3Hosting hosting = TGVst3Hosting.getInstance(this.fixture.context);
		Map<String, String> env = Map.of("COMMONPROGRAMFILES", "/common");
		this.audio.load(folder, system("Windows 11", "/home/me"), env);
		String windows = hosting.getExecutable() + " " + hosting.getFolders();
		this.audio.load(folder, system("Linux", "/home/me"), env);
		String linux = hosting.getExecutable() + " " + hosting.getFolders();
		assertEquals(new File(folder, "tuxguitar-vst3-host.exe") + " " + TGVst3Folders.scanned("Windows 11", env, new File("/home/me"), folder) + " | " + new File(folder, "tuxguitar-vst3-host") + " " + TGVst3Folders.scanned("Linux", env, new File("/home/me"), folder), windows + " | " + linux);
	}

	// what the scan of the VST3 folders found (TGPluginScan), for the log and kept for the app to show: nothing before the
	// first scan; the NAM captures in the folders counted; a scan that fails says why. Read as an English user reads it
	@Test
	void scanningTheVst3FoldersSaysWhatItFound(@TempDir File captures) throws Exception {
		TGVst3Hosting hosting = TestPluginHosting.host(this.fixture.context);
		try {
			Files.createFile(new File(captures, "Lead.nam").toPath());
			List<File> folders = Arrays.asList(hosting.getFolders().get(0), captures);
			String failed = "TuxGuitar audio: The VST3 folders could not be scanned: the VST3 host did not start";
			assertEquals("The VST3 folders have not been scanned yet. | TuxGuitar audio: VST3 effects found: 8. VST3 instruments found: 3. | NAM captures found: 1."
				+ " | Folders scanned: " + folders.get(0) + ", " + captures + " | 3 | " + failed,
				TuxGuitarMessages.english(() -> this.scanned(hosting, folders, failed.length())));
		} finally {
			hosting.close();
		}
	}

	// what the scans say: before the first, the first lines of one that finds the plugins and the captures in the
	// folders, then the start of one that fails (as long as the failure expected)
	// why the scan failed, as the language TuxGuitar shows says it (a made-up German): the host did not start
	@Test
	void aScanWhoseHostDidNotStartSaysWhyInTuxGuitarsLanguage() {
		File missing = new File("target/no-vst3-host.exe");
		File plugins = new File(new File(System.getProperty("tg.vst3.native"), "VST3"), "Release");
		TGVst3Hosting.getInstance(this.fixture.context).configure(missing, Arrays.asList(plugins));
		Map<String, String> german = Map.of("audio.scan.failed", "Die VST3-Ordner ließen sich nicht durchsuchen: {0}",
			"audio.vst3-host.not-started", "der VST3-Host ließ sich nicht starten: {0}");
		assertEquals("Die VST3-Ordner ließen sich nicht durchsuchen: der VST3-Host ließ sich nicht starten: " + missing,
			TuxGuitarMessages.said(german, () -> {
				this.audio.scanPlugins();
				return this.audio.getPluginScan().toString();
			}));
	}

	private String scanned(TGVst3Hosting hosting, List<File> folders, int failed) {
		String before = this.audio.getPluginScan().toString();
		hosting.configure(hosting.getExecutable(), folders);
		String found = this.audio.scanPlugins();
		List<String> kept = this.audio.getPluginScan().getLines();
		hosting.configure(new File("target/no-vst3-host.exe"), folders);
		String refused = this.audio.scanPlugins();
		return before + " | " + found.substring(0, found.indexOf('\n')) + " | " + kept.get(1).substring(0, kept.get(1).indexOf('.') + 1) + " | " + kept.get(2) + " | " + kept.size()
			+ " | " + refused.substring(0, Math.min(refused.length(), failed));
	}

	private static Properties system(String os, String home) {
		Properties system = new Properties();
		system.setProperty("os.name", os);
		system.setProperty("user.home", home);
		return system;
	}

	// what a track's input channels are picked from: the channels opened on the input device; none without a device
	@Test
	void theInputChannelsAreThoseOpenedOnTheDevice() {
		int none = this.audio.countInputChannels();
		this.open(settings("ASIO", "Interface", 4));
		assertEquals("0 4", none + " " + this.audio.countInputChannels());
	}

	@Test
	void theSynthesizerPlaysThroughTheDeviceTheSettingsChooseAtItsOwnRate() {
		this.open(settings("ASIO", "Interface", 4));
		openPort();
		this.backend.getStream().run(2);
		assertEquals("1 x4 to 1 at 44100 1024", this.backend.getStream().getOpened() + " " + this.rendered);
		assertEquals(300, this.synthesizer.getSoundingDelay() - this.synthesizer.getLatency());
		assertTrue(this.own.isEmpty(), "it played through its own output");
	}

	@Test
	void theDeviceIsTheSessionsWithTheRecordingOffsetKeptForIt() {
		this.open(settings("ASIO", "Interface", 4));
		this.audio.useRecordingOffset(-12);
		this.session.setRecordingOffset(0);
		this.open(settings("ASIO", "Interface", 4));
		assertEquals("44100 -12", this.session.getDevice().getSampleRate() + " " + this.session.getRecordingOffset());
	}

	// calibrating opens the devices selected in the settings window, and Cancel gives them up; as they are, they stay open
	@Test
	void devicesOnlyTriedGiveWayToThoseKept() {
		TGAudioSettings kept = settings("ASIO", "Interface", 4);
		TGAudioConfig.keep(this.fixture.context, kept::write);
		this.open(kept);
		int openings = this.backend.countOpenings();
		this.audio.reopenKept();
		String same = (this.backend.countOpenings() - openings) + " x" + this.audio.countInputChannels();
		this.open(settings("ASIO", "Interface", 2));
		String tried = "x" + this.audio.countInputChannels();
		this.audio.reopenKept();
		String channels = "x" + this.audio.countInputChannels();
		this.audio.open(new TGAudioSettings("MME", "", "", 4));
		boolean none = this.audio.isOpen();
		this.audio.reopenKept();
		assertEquals("0 x4, x2, x4, false, true", same + ", " + tried + ", " + channels + ", " + none + ", " + this.audio.isOpen());
	}

	// Windows cuts a long device name, at a space too, and the settings are read back without it: OK opens the device
	// once, closing the window leaves it open, and it opens again as TuxGuitar starts
	@Test
	void aDeviceWhoseNameEndsWithASpaceStaysOpenAndOpensAtTheNextStart() {
		this.backend.list(1, 1, new TGAudioDeviceInfo(0, "Line (Interface with a long ", "MME", 2, 2, 44100), new TGAudioDeviceInfo(1, "Headset", "MME", 2, 2, 44100));
		this.audio.use(this.backend);
		TGAudioSettings selected = new TGAudioSettings("MME", this.audio.getInputs("MME").get(0), this.audio.getOutputs("MME").get(0), 2);
		TGAudioConfig.keep(this.fixture.context, selected::write);
		this.audio.open(selected);
		int openings = this.backend.countOpenings();
		this.audio.reopenKept();
		String closed = (this.backend.countOpenings() - openings) + " more, " + this.backend.getStream().getOpened();
		this.audio.openKept();
		assertEquals("0 more, 0 x2 to 0 at 44100; 0 x2 to 0 at 44100", closed + "; " + this.backend.getStream().getOpened());
	}

	// the settings window sets what its field holds: left as it was, the devices stay without an offset of their own
	@Test
	void anOffsetSetByHandIsTheDevicesOnceTheyOpenAndOneLeftAsItWasSetsNone() {
		TGAudioSettings settings = settings("ASIO", "Interface", 4);
		TGRecordingOffsets kept = new TGRecordingOffsets(this.fixture.context);
		TGAudioDevices devices = new TGAudioDevices("ASIO", "Interface", "Interface");
		this.open(settings);
		this.audio.keepRecordingOffset(settings, 0);
		OptionalInt left = kept.get(devices);
		this.audio.keepRecordingOffset(settings, 31);
		this.open(settings);
		assertEquals("OptionalInt.empty OptionalInt[31] 31", left + " " + kept.get(devices) + " " + this.session.getRecordingOffset());
	}

	private static final TGAudioDeviceInfo HEADSET = new TGAudioDeviceInfo(0, "Headset", "MME", 2, 2, 44100);
	private static final TGAudioDeviceInfo SPARK = new TGAudioDeviceInfo(1, "Spark", "MME", 1, 2, 44100);

	// the Spark kept, TuxGuitar started with the devices listed, the Spark connected since
	private void startBeforeTheSpark(TGAudioDeviceInfo... listed) {
		TGAudioConfig.keep(this.fixture.context, settings("MME", "Spark", 2)::write);
		int first = (listed.length > 0 ? 0 : -1);
		this.audio.use(this.backend.list(first, first, listed));
		this.audio.openKept();
		this.backend.connect(0, 0, HEADSET, SPARK);
	}

	// what is open, the input missing, and whether looking again is worth it
	private String found() {
		return (this.audio.isOpen() ? this.audio.getInputName() : "none") + ", missing " + this.audio.getMissingInput().orElse("nothing") + ", " + this.audio.isWorthLooking();
	}

	@Test
	void lookingAgainOpensTheDeviceKeptOnceItIsConnected() {
		this.startBeforeTheSpark(HEADSET);
		openPort();
		String standIn = this.found();
		TestBackend.Stream first = this.backend.getStream();
		this.audio.lookAgain();
		this.backend.getStream().run(1);
		assertEquals("Headset (MME), missing Spark, true / Spark (MME), missing nothing, false, [Headset, Spark], first false, 512 rendered",
			standIn + " / " + this.found() + ", " + this.audio.getInputs("MME") + ", first " + first.isRunning() + ", " + this.rendered + " rendered");
	}

	@Test
	void lookingAgainOpensADeviceWhereThereWasNone() {
		this.startBeforeTheSpark();
		String none = this.found();
		this.audio.lookForInput();
		assertEquals("none, missing Spark, true / Spark (MME), missing nothing, false", none + " / " + this.found());
	}

	// it says why in the log, and that there is no device now
	@Test
	void whenLookingAgainFailsThereIsNoDeviceAndTheLogSaysWhy() {
		this.startBeforeTheSpark(HEADSET);
		this.backend.breakDown();
		List<String> log = logged(this.audio::lookAgain);
		assertTrue(log.stream().anyMatch(line -> line.startsWith("WARN audio devices could not be looked for again: Unanticipated host error")), log.toString());
		assertEquals("none, missing Spark, true", this.found());
	}

	// with the input kept open, Record does not look: nothing stops sounding
	@Test
	void theInputIsLookedForOnlyWhileItIsMissing() {
		this.startBeforeTheSpark(HEADSET);
		this.audio.lookForInput();
		int openings = this.backend.countOpenings();
		this.audio.lookForInput();
		assertEquals("0 more, Spark (MME), missing nothing, false", (this.backend.countOpenings() - openings) + " more, " + this.found());
	}

	// as far as the player knows: the thread that would sound it is held
	private void playTheSong() throws MidiPlayerException {
		TGThreadManager.getInstance(this.fixture.context).setThreadHandler(new SessionStartDevices.Threads(new ArrayList<Runnable>()));
		this.player.play();
	}

	// a song that plays is stopped to look for the input to record from, as Record plays it anew anyway
	@Test
	void theSongIsStoppedToLookForTheInput() throws MidiPlayerException {
		this.startBeforeTheSpark(HEADSET);
		this.playTheSong();
		this.audio.lookAgain();
		String playing = this.found() + ", " + this.player.isRunning();
		this.audio.lookForInput();
		assertEquals("Headset (MME), missing Spark, true, true / Spark (MME), missing nothing, false, false", playing + " / " + this.found() + ", " + this.player.isRunning());
	}

	// with nothing to look for it plays on
	@Test
	void theSongPlaysOnWhileTheInputIsThere() throws MidiPlayerException {
		this.startBeforeTheSpark(HEADSET, SPARK);
		this.playTheSong();
		this.audio.lookForInput();
		boolean running = this.player.isRunning();
		this.player.stop();
		assertEquals("Spark (MME), missing nothing, false, true", this.found() + ", " + running);
	}

	// a recording is never stopped to look
	@Test
	void whatIsRecordedGoesOnThoughTheInputIsLookedFor() {
		this.startBeforeTheSpark(HEADSET);
		this.session.setRecording(true);
		this.audio.lookForInput();
		assertEquals("Headset (MME), missing Spark, true", this.found());
	}

	// what sounds, or is recorded, goes on
	@Test
	void whileTheDeviceIsBusyItDoesNotLook() {
		this.startBeforeTheSpark(HEADSET);
		this.session.setRecording(true);
		this.audio.lookAgain();
		boolean running = this.backend.getStream().isRunning();
		assertEquals("Headset (MME), missing Spark, true, running true", this.found() + ", running " + running);
	}

	// nothing to look with: the library did not load
	@Test
	void withoutABackendLookingAgainIsNotWorthIt() {
		this.audio.fail("the native library is missing");
		this.audio.lookAgain();
		assertEquals("none, missing nothing, false, the native library is missing", this.found() + ", " + this.audio.getProblem());
	}

	// to choose from while the host API is left at its default; none without a backend
	@Test
	void theDefaultHostApiIsTheBackends() {
		String none = this.audio.getDefaultHostApi();
		this.audio.use(this.backend);
		assertEquals("[] [ASIO]", "[" + none + "] [" + this.audio.getDefaultHostApi() + "]");
	}

	// the backend's default output is not one it lists: it does not open
	@Test
	void withoutADeviceTheSynthesizerPlaysThroughItsOwnOutputAndTheProblemIsSaid() {
		this.backend.list(0, 5, new TGAudioDeviceInfo(0, "Mic", "MME", 2, 0, 44100));
		String problem = this.problemOf(settings("", "", 2));
		openPort();
		assertEquals("[played] no output device 5: input Mic (MME), output none", this.own + " " + problem);
		assertNull(this.session.getDevice());
	}

	// the backend's default output is another host API's: it is not opened instead
	@Test
	void aHostApiWithoutAnOutputDeviceOpensNoneAndSaysSo() {
		assertEquals("no output device was found", this.problemOf(settings("MME", "", 2)));
		assertNull(this.backend.getStream());
	}

	// no native library, so no device: Record is refused with an armed track and the synthesizer's port open, and
	// nothing changes (no take, nothing plays, no recording under way)
	@Test
	void withoutADeviceRecordingIsRefused() {
		this.audio.load(new File("target/no-native-library"));
		this.audio.open(settings("", "", 2));
		openPort();
		TGTrack track = this.fixture.songManager.addAudioTrack(this.fixture.song, TGAudioInput.mono(1));
		this.session.arm(track);
		this.fixture.actionContext.setAttribute(TGRecordAction.ATTRIBUTE_START, 960L);
		this.fixture.execute(new TGRecordAction(this.fixture.context));
		Object takes = this.fixture.actionContext.getAttribute(TGRecordAction.ATTRIBUTE_TAKES);
		assertEquals(" null false false", this.fixture.outcome() + " " + takes + " " + this.player.isRunning() + " " + this.session.isRecording());
	}

	@Test
	void aBackendThatDidNotLoadIsAProblemToo() {
		this.audio.fail("the native library is missing");
		assertEquals("the native library is missing", this.audio.getProblem());
	}

	// the devices chosen again: the first stream closes and the open port's synthesizer plays through the next one
	@Test
	void choosingAgainMovesTheSynthesizerOntoTheNewDevice() {
		this.open(settings("", "", 2));
		openPort();
		TestBackend.Stream first = this.backend.getStream();
		this.open(settings("ASIO", "Interface", 2));
		this.backend.getStream().run(1);
		assertFalse(first.isRunning(), "the first device still runs");
		assertEquals("1 x2 to 1 at 44100 512 []", this.backend.getStream().getOpened() + " " + this.rendered + " " + this.own);
		assertTrue(this.problemIsNone());
	}

	// why the devices chosen did not open, as an English user reads it
	private String problemOf(TGAudioSettings settings) {
		return TuxGuitarMessages.english(() -> {
			this.open(settings);
			return this.audio.getProblem();
		});
	}

	private boolean problemIsNone() {
		return this.audio.getProblem() == null;
	}

	// a song channel the synthesizer had open before it moved is open on it again
	@Test
	void theSongsChannelsAreOpenAgainOnTheMovedSynthesizer() throws MidiPlayerException {
		this.open(settings("", "", 2));
		openPort();
		this.player.updateChannels();
		this.open(settings("ASIO", "Interface", 2));
		int channel = this.fixture.song.getChannel(0).getChannelId();
		assertTrue(this.player.getChannelRouter().getMidiChannel(channel) instanceof TGSynthChannel);
	}

	// with or without a device: the VST3 plugins of the synthesizer's chains are the live plugins (whose editors open)
	@Test
	void theOpenedSynthesizersPluginsAreTheLivePlugins() throws Exception {
		TGVst3Hosting hosting = TestPluginHosting.host(this.fixture.context);
		TGLivePlugins live = TGLivePlugins.getInstance(this.fixture.context);
		try {
			TGChannel guitar = this.fixture.song.getChannel(0);
			this.fixture.actionContext.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_CHANNEL, guitar);
			this.fixture.actionContext.setAttribute(TGAddVst3EffectAction.ATTRIBUTE_PLUGIN, hosting.find("Test Gain"));
			this.fixture.execute(new TGAddVst3EffectAction(this.fixture.context));
			openPort();
			TGSynthChannel played = TestPluginHosting.play(this.synthesizer, this.fixture.songManager, this.fixture.song, guitar);
			TGVst3Instance running = ((TGVst3PluginProcessor) played.getProcessor().getAudioProcessor(played.getProgram().getOutput(0))).getInstance();
			assertTrue(running != null && running == live.find(guitar.getChannelId(), "effect-1"));
		} finally {
			live.close();
			hosting.close();
		}
	}

	// with or without a device: the opened synthesizer's levels are the live levels (the meters'), until it closes
	@Test
	void theOpenedSynthesizersLevelsAreTheLiveLevelsUntilItCloses() {
		TGLiveLevels live = TGLiveLevels.getInstance(this.fixture.context);
		openPort();
		TGSynthModel opened = this.synthesizer;
		assertSame(opened.getLevels(), live.get());
		this.player.closeOutputPort();
		assertNull(live.get());
		this.open(settings("ASIO", "Interface", 2));
		openPort();
		assertSame(this.synthesizer.getLevels(), live.get());
		this.player.closeOutputPort();
		assertNull(live.get());
	}

	// what an app installs gives the synthesizer VST3 effects and instruments to run
	@Test
	void installedTheSynthesizerRunsVst3EffectsAndInstruments() {
		TGSynthManager manager = TGSynthManager.getInstance(this.fixture.context);
		assertEquals("true true", (manager.findAudioProcessorFactory(TGVst3Element.EFFECT) != null) + " " + (manager.findMidiProcessorFactory(TGVst3Element.INSTRUMENT) != null));
	}

	// what an app installs has the synthesizer's channels without an instrument of their own play the default instrument
	// of their kind, from one source, installed once however often the app installs
	@Test
	void installedChannelsPlayTheDefaultInstrumentsOfOneSource() {
		TGLiveAudio.install(this.fixture.context, id -> false);
		List<TGDefaultSource> sources = new ArrayList<TGDefaultSource>(TGSynthManager.getInstance(this.fixture.context).getExtensions(TGDefaultSource.class));
		assertEquals(Arrays.asList(TGDefaultInstrumentSource.install(this.fixture.context)), sources);
	}

	private List<String> logged(Runnable code) {
		return TGLogRecorder.during(TGLogLevel.INFO, code).recorded();
	}

	@Test
	void aBackendThatDoesNotLoadIsLoggedWithWhy() {
		File folder = new File("target/no-native-library");
		List<String> logged = logged(() -> this.audio.load(folder));
		assertEquals(1, logged.size(), logged.toString());
		assertTrue(logged.get(0).startsWith("WARN the native audio library did not load from " + folder.getAbsolutePath() + ": "), logged.get(0));
	}

	@Test
	void theDevicesOpenedAreLoggedWithTheirRateBlockAndLatencies() {
		assertEquals(Arrays.asList("INFO audio devices opened: input Interface (ASIO), 4 channels; output Interface (ASIO); 44100 Hz, blocks of 512 frames, latency in 0 out 300 frames"),
				logged(() -> this.open(settings("ASIO", "Interface", 4))));
	}

	@Test
	void devicesThatDoNotOpenAreLoggedWithWhy() {
		this.backend.list(0, 5, new TGAudioDeviceInfo(0, "Mic", "MME", 2, 0, 44100));
		assertEquals(Arrays.asList("WARN audio devices did not open: no output device 5: input Mic (MME), output none"), logged(() -> this.problemOf(settings("", "", 2))));
	}

	@Test
	void whatTheSynthesizerPlaysThroughIsLogged() {
		this.open(settings("ASIO", "Interface", 4));
		List<String> live = logged(this::openPort);
		this.player.closeOutputPort();
		this.backend.list(0, 5, new TGAudioDeviceInfo(0, "Mic", "MME", 2, 0, 44100));
		this.problemOf(settings("", "", 2));
		List<String> own = logged(this::openPort);

		assertEquals(Arrays.asList("INFO the TuxGuitar Synthesizer plays through Interface (ASIO) at 44100 Hz"), live);
		assertEquals(Arrays.asList("INFO the TuxGuitar Synthesizer plays through its own output (Java Sound on the desktop): no output device 5: input Mic (MME), output none"), own);
	}

	@Test
	void aClosedDeviceIsLogged() {
		this.open(settings("ASIO", "Interface", 4));
		assertEquals(Arrays.asList("INFO audio devices closed: Interface (ASIO)"), logged(this.audio::close));
		assertEquals(Arrays.asList(), logged(this.audio::close));
	}

	@Test
	void aRefusedRecordingIsLoggedWithWhy() {
		assertEquals("[WARN recording refused: no track is armed] | [WARN recording refused: the MIDI port is not the TuxGuitar Synthesizer]"
			+ " | [WARN recording refused: no live audio device] | null", this.refusedRecordings(record -> logged(record).toString()));
	}

	// Record refused three times (no armed track, then no MIDI port, then no device), what each press tells (told:
	// pressing it, given how), then whether the action succeeded
	private String refusedRecordings(Function<Runnable, String> told) {
		TGTrack track = this.unarmedWithoutDevice();
		Runnable record = this::record;
		String unarmed = told.apply(record);
		this.session.arm(track);
		String portless = told.apply(record);
		openPort();
		String deviceless = told.apply(record);
		return String.join(" | ", unarmed, portless, deviceless, String.valueOf(this.fixture.actionContext.<Boolean>getAttribute(TGRecordAction.ATTRIBUTE_SUCCESS)));
	}

	// no live audio device (the native library did not load), an audio track, not armed, and Record set to start at 960
	private TGTrack unarmedWithoutDevice() {
		this.audio.load(new File("target/no-native-library"));
		this.audio.open(settings("", "", 2));
		this.fixture.actionContext.setAttribute(TGRecordAction.ATTRIBUTE_START, 960L);
		return this.fixture.songManager.addAudioTrack(this.fixture.song, TGAudioInput.mono(1));
	}

	// Record pressed, as the app presses it
	private void record() {
		this.fixture.execute(new TGRecordAction(this.fixture.context));
	}

	// the hint goes as soon as its cause no longer holds, before its 5 seconds are up: here once the track is armed
	@Test
	void aRefusalsHintGoesOnceItsCauseNoLongerHolds() {
		TGStatusHint hint = TGStatusHint.getInstance(this.fixture.context);
		TGTrack track = this.unarmedWithoutDevice();
		String refused = TuxGuitarMessages.english(() -> {
			this.record();
			return hint.getText();
		});
		this.session.arm(track);
		assertEquals("Arm a track to record | null", refused + " | " + hint.getText());
	}

	// what the user is told each time Record is refused, in TuxGuitar's language (said): what the app showed before the
	// press (shown), then the hint it shows on its status line after it; the action does not fail (no error message)
	private String toldOfRefusedRecordings(Map<String, String> said, Supplier<String> shown) {
		TGStatusHint hint = TGStatusHint.getInstance(this.fixture.context);
		return TuxGuitarMessages.said(said, () -> this.refusedRecordings(record -> {
			String before = shown.get();
			record.run();
			return before + hint.getText();
		}));
	}

	@Test
	void aRefusedRecordingSaysWhatToDoOnTheStatusLine() {
		assertEquals("Arm a track to record | Choose the TuxGuitar Synthesizer as the MIDI Port to record | Choose an audio device to record | null",
			this.toldOfRefusedRecordings(Map.of(), () -> ""));
	}

	// as the language TuxGuitar shows says it (a made-up German)
	@Test
	void aRefusedRecordingSaysWhatToDoInTuxGuitarsLanguage() {
		Map<String, String> german = Map.of("audio.record.refusal.no-armed-track", "Zum Aufnehmen eine Spur scharf schalten",
			"audio.record.refusal.midi-port", "Zum Aufnehmen den TuxGuitar-Synthesizer als MIDI-Port wählen",
			"audio.record.refusal.no-device", "Zum Aufnehmen ein Audiogerät wählen");
		assertEquals("Zum Aufnehmen eine Spur scharf schalten | Zum Aufnehmen den TuxGuitar-Synthesizer als MIDI-Port wählen | Zum Aufnehmen ein Audiogerät wählen | null",
			this.toldOfRefusedRecordings(german, () -> ""));
	}

	// here there is no device all along
	@Test
	void recordIsNotGreyedOutForWhatItSaysToPutRight() {
		assertEquals("not greyed out: Arm a track to record | not greyed out: Choose the TuxGuitar Synthesizer as the MIDI Port to record"
			+ " | not greyed out: Choose an audio device to record | null",
			this.toldOfRefusedRecordings(Map.of(), () -> (TGAudioStatus.of(this.fixture.context).canRecord() ? "not greyed out: " : "greyed out: ")));
	}

	@Test
	void aDeviceIsNamedWithItsHostApiAndNoDeviceIsNone() {
		assertEquals("Mic (MME) Interface (ASIO) none none", TGLiveAudio.named(this.backend, 0) + " " + TGLiveAudio.named(this.backend, 1) + " "
				+ TGLiveAudio.named(this.backend, -1) + " " + TGLiveAudio.named(this.backend, 2));
	}

	@Test
	void anActionRefusedDuringARecordingIsLogged() {
		this.session.setRecording(true);
		TGRecordingVeto veto = TGRecordingVeto.getInstance(this.fixture.context);
		assertEquals(Arrays.asList("INFO action refused refused: a recording is under way"), logged(() -> veto.intercept("refused", null)));
		assertEquals(Arrays.asList(), logged(() -> veto.intercept("allowed", null)));
	}

	@Test
	void closedTheDeviceStopsAndTheSessionHasNone() {
		this.open(settings("", "", 2));
		this.audio.close();
		assertFalse(this.backend.getStream().isRunning());
		assertNull(this.session.getDevice());
	}

	// what an app installs: audio tracks sound their takes, the actions given are refused while recording too; installed
	// again (a plugin connected again), nothing is installed twice
	@Test
	void installedTakesSoundAndTheActionsGivenAreRefusedWhileRecordingOnce() {
		TGLiveAudio.install(this.fixture.context, id -> false);
		this.session.setRecording(true);
		boolean refused = TGRecordingVeto.getInstance(this.fixture.context).intercept("refused", null);
		int outputs = TGSynthManager.getInstance(this.fixture.context).getExtensions(TGSynthOutput.class).size();
		assertEquals("true true 1", (TGSynthManager.getInstance(this.fixture.context).findMidiProcessorFactory(TGSynthChannel.TAKES) != null) + " " + refused + " " + outputs);
	}

	// what an app installs checks the start of a practice session to be recorded (TGSessionStart): here, with no
	// device open, it is refused, saying why
	@Test
	void installedAPracticeStartToBeRecordedIsChecked() {
		TGSessionRecordingChoice.getInstance(this.fixture.context).choose(true);
		TGTakeScoring.getInstance(this.fixture.context).setDetector((samples, sampleRate) -> new ArrayList<>());
		TGActionException refused = assertThrows(TGActionException.class, () -> TuxGuitarMessages.english(() -> {
			TGActionManager.getInstance(this.fixture.context).intercept(TGTransportPractiseAction.NAME, this.fixture.actionContext);
			return null;
		}));
		assertTrue(refused.getMessage().startsWith("Interleaved practice cannot record this session: there is no audio device"), refused.getMessage());
	}

	// the port closed, its synthesizer plays through the device no more
	@Test
	void aClosedPortsSynthesizerIsNotPlayed() {
		this.open(settings("", "", 2));
		openPort();
		this.backend.getStream().run(1);
		this.player.closeOutputPort();
		this.backend.getStream().run(1);
		assertEquals(512, this.rendered);
	}

	// what the log and the settings say, as an English user reads it
	@Test
	void itDescribesTheDeviceOrWhyThereIsNone() {
		this.open(settings("ASIO", "Interface", 2));
		assertEquals("TuxGuitar audio: Interface (ASIO) at 44100 Hz, latency in 0 out 300 frames | TuxGuitar audio: no device (no library), the TuxGuitar Synthesizer plays through Java Sound",
			TuxGuitarMessages.english(this::openThenFailed));
	}

	// as the language TuxGuitar shows says it (a made-up German); the reason there is none stays as it was given
	@Test
	void itDescribesTheDeviceOrWhyThereIsNoneInTuxGuitarsLanguage() {
		this.open(settings("ASIO", "Interface", 2));
		Map<String, String> german = Map.of("audio.device.open", "TuxGuitar-Audio: {0} mit {1} Hz, Latenz {2} ein und {3} aus",
			"audio.device.none", "TuxGuitar-Audio: kein Gerät ({0}), der TuxGuitar-Synthesizer spielt über Java Sound");
		assertEquals("TuxGuitar-Audio: Interface (ASIO) mit 44100 Hz, Latenz 0 ein und 300 aus | TuxGuitar-Audio: kein Gerät (no library), der TuxGuitar-Synthesizer spielt über Java Sound",
			TuxGuitarMessages.said(german, this::openThenFailed));
	}

	// the description of the device open, then of none for want of a library
	private String openThenFailed() {
		String open = this.audio.describe();
		this.audio.fail("no library");
		return open + " | " + this.audio.describe();
	}

	// offered while the devices open have an input and no offset of their own, one of 0 included
	@Test
	void calibrationIsOfferedUntilTheDevicesOpenHaveAnOffsetOfTheirOwn() {
		TGAudioSettings settings = settings("ASIO", "Interface", 2);
		boolean without = this.audio.needsCalibration();
		this.open(settings);
		boolean open = this.audio.needsCalibration();
		this.audio.useRecordingOffset(0);
		boolean kept = this.audio.needsCalibration();
		this.open(settings);
		assertEquals("false true false false", without + " " + open + " " + kept + " " + this.audio.needsCalibration());
	}

	@Test
	void calibrationIsNotOfferedForDevicesWithoutAnInputNorOnceTheyClose() {
		this.open(settings("ASIO", "Interface", 0));
		boolean noInput = this.audio.needsCalibration();
		this.open(settings("ASIO", "Interface", 1));
		boolean input = this.audio.needsCalibration();
		this.audio.close();
		assertEquals("false true false", noInput + " " + input + " " + this.audio.needsCalibration());
	}

	// what the settings offer: the backend's host APIs and the devices of one; nothing without a backend
	@Test
	void theHostApisAndDevicesToChooseFrom() {
		String none = this.audio.getHostApis() + " " + this.audio.getInputs("MME") + " " + this.audio.getOutputs("ASIO");
		this.audio.use(this.backend);
		assertEquals("[] [] [] | [MME, ASIO] [Mic] [Interface]", none + " | " + this.audio.getHostApis() + " " + this.audio.getInputs("MME") + " " + this.audio.getOutputs("ASIO"));
	}
}
