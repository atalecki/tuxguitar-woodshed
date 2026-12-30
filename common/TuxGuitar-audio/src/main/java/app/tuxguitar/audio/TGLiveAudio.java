package app.tuxguitar.audio;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Properties;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import app.tuxguitar.audio.action.TGRecordingVeto;
import app.tuxguitar.audio.action.TGSessionStart;
import app.tuxguitar.audio.device.TGAudioBackend;
import app.tuxguitar.audio.device.TGAudioDeviceException;
import app.tuxguitar.audio.device.TGAudioDeviceInfo;
import app.tuxguitar.audio.device.TGPortAudio;
import app.tuxguitar.midi.synth.TGAudioBuffer;
import app.tuxguitar.midi.synth.TGSynthAudioExporter;
import app.tuxguitar.midi.synth.TGSynthManager;
import app.tuxguitar.midi.synth.TGSynthModel;
import app.tuxguitar.midi.synth.TGSynthOutput;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.TGMessagesManager;
import app.tuxguitar.util.log.TGLog;
import app.tuxguitar.util.singleton.TGSingletonUtil;
import app.tuxguitar.vst3.TGVst3Exception;
import app.tuxguitar.vst3.TGVst3Folders;
import app.tuxguitar.vst3.TGVst3Hosting;
import app.tuxguitar.vst3.TGVst3Plugin;
import app.tuxguitar.vst3.TGVst3Processors;

/**
 * The app's live audio, one per context: the live audio device opened on the devices the settings choose, at the rate
 * the TuxGuitar Synthesizer renders at, is the session's device, its armed tracks metered and kept monitored
 * (TGLiveInput), and the synthesizer plays through it (it is the output the synth manager gives the synthesizer once
 * installed). Without a device (the backend did not load, or the devices did not open) the synthesizer plays through
 * its own output and getProblem says why. When the devices are chosen again, the TuxGuitar Synthesizer's MIDI Port, if
 * open, is opened again so its synthesizer plays through the new device, with the song's channels open.
 */
public final class TGLiveAudio implements TGSynthOutput {

	// the module TuxGuitar keeps its audio settings under
	public static final String MODULE = "tuxguitar-audio";
	// the system property an app gives the folder of the native libraries with
	public static final String NATIVE_PATH = "tuxguitar.audio.native.path";

	private static final TGLog LOG = TGLog.get(TGLiveAudio.class);
	// the description, in TuxGuitar's language: the device open ({0} the output, {1} the sample rate, {2} and {3} the
	// input and output latency in frames), or none ({0} why)
	private static final String OPEN = "audio.device.open";
	private static final String NONE = "audio.device.none";
	// why the devices did not open: {0} the reason, {1} and {2} the input and the output device; or no output was found
	private static final String REFUSED = "audio.device.refused";
	private static final String NO_OUTPUT = "audio.device.no-output";

	private final TGContext context;
	private final TGRecordingOffsets offsets;
	private TGAudioBackend backend;
	// the devices open; null while there are none
	private Opened opened;
	// the settings opened last
	private TGAudioSettings settings;
	private String problem;
	// an app's windows read it many times a second: known as the devices open, not read from the settings each time
	private volatile boolean uncalibrated;
	// the input chosen by name that was not found as the devices were opened; null when none is missing
	private volatile String missingInput;
	private boolean installed;
	// what the last scan of the VST3 folders found (a scan runs off the app's UI thread, which reads it)
	private volatile TGPluginScan pluginScan = TGPluginScan.NONE;

	private TGLiveAudio(TGContext context) {
		this.context = context;
		this.offsets = new TGRecordingOffsets(context);
	}

	public static TGLiveAudio getInstance(TGContext context) {
		return TGSingletonUtil.getInstance(context, TGLiveAudio.class.getName(), TGLiveAudio::new);
	}

	// what an app installs at startup: audio tracks sound their takes (TGLiveTakes), entering a note sounds it
	// (TGNoteEntry), songs save their takes and plugin states (TGAudioSaving), editing actions are refused during a
	// recording, those of the app's rule too (desktop: those it disables while playing), the synthesizer plays through
	// the live device and runs VST3 effects and instruments (TGVst3Processors), the app's audio export writes through
	// TGAudioExport, Play stopping its wait for a plugin still loading gives a hint (TGLoadingHint), and a channel without
	// an instrument of its own plays the default instrument of its kind (TGDefaultInstrumentSource: none until the app
	// gives the defaults of its settings), and the start of a practice session to be recorded is checked, the
	// session recorded (TGSessionStart)
	public static synchronized TGLiveAudio install(TGContext context, Predicate<String> refused) {
		TGLiveAudio audio = getInstance(context);
		if (!audio.installed) {
			TGLiveTakes.install(context);
			TGNoteEntry.install(context);
			TGAudioSaving.install(context);
			TGRecordingVeto.getInstance(context).refuse(refused);
			TGSynthManager.getInstance(context).addExtension(TGSynthOutput.class, audio);
			TGSynthManager.getInstance(context).addExtension(TGSynthAudioExporter.class, new TGAudioExport(context));
			TGVst3Processors.install(context);
			TGLoadingHint.install(context);
			TGDefaultInstrumentSource.install(context);
			TGSessionStart.install(context);
			audio.installed = true;
		}
		return audio;
	}

	// a line for the log and the settings, in TuxGuitar's language: the device open, or why there is none (the reason as
	// it was given)
	public synchronized String describe() {
		if (this.opened == null) {
			return TGMessagesManager.getProperty(NONE, new Object[] {this.problem});
		}
		TGLiveDevice device = this.opened.device;
		return TGMessagesManager.getProperty(OPEN, new Object[] {this.opened.output, device.getSampleRate(), device.getInputLatency(), device.getOutputLatency()});
	}

	// to choose from: the backend's host APIs, and the devices of one with inputs, or outputs; none without a backend
	public synchronized List<String> getHostApis() {
		return (this.backend != null ? this.backend.getHostApis() : Collections.<String>emptyList());
	}

	public synchronized List<String> getInputs(String hostApi) {
		return (this.backend != null ? TGAudioSettings.inputs(this.backend, hostApi) : Collections.<String>emptyList());
	}

	public synchronized List<String> getOutputs(String hostApi) {
		return (this.backend != null ? TGAudioSettings.outputs(this.backend, hostApi) : Collections.<String>emptyList());
	}

	// the host API whose devices are listed for one left at its default (""); "" without a backend
	public synchronized String getDefaultHostApi() {
		return (this.backend != null ? TGAudioSettings.getDefaultHostApi(this.backend) : "");
	}

	// the folder of the native libraries: the one the app gives (NATIVE_PATH), else the first folder Java loads
	// libraries from that holds the native audio library, else the first of them (empty entries skipped)
	public static File nativeFolder(Properties system) {
		List<String> folders = Arrays.stream(system.getProperty("java.library.path", "").split(Pattern.quote(File.pathSeparator))).filter(folder -> !folder.isEmpty()).collect(Collectors.toList());
		String library = System.mapLibraryName(TGPortAudio.LIBRARY);
		String holding = folders.stream().filter(folder -> new File(folder, library).isFile()).findFirst().orElse(folders.stream().findFirst().orElse("."));
		return new File(system.getProperty(NATIVE_PATH, holding));
	}

	// the native audio backend, from the folder; if it does not load, that is the problem. VST3 plugins are hosted by the
	// host process in the folder, from the system's VST3 folders and TuxGuitar's own next to the folder
	public void load(File folder) {
		this.load(folder, System.getProperties(), System.getenv());
	}

	// on the system the properties and the environment describe
	synchronized void load(File folder, Properties system, Map<String, String> env) {
		String os = system.getProperty("os.name", "");
		TGVst3Hosting.getInstance(this.context).configure(TGVst3Hosting.executable(folder, os), TGVst3Folders.scanned(os, env, new File(system.getProperty("user.home", ".")), folder));
		try {
			this.use(TGPortAudio.load(folder));
			LOG.info("audio backend loaded from " + folder.getAbsolutePath() + ": host APIs " + this.backend.getHostApis() + ", " + this.backend.getDevices().size() + " devices");
		} catch (TGAudioDeviceException | LinkageError e) {
			String problem = "the native audio library did not load from " + folder.getAbsolutePath() + ": " + e.getMessage();
			LOG.warn(problem, e);
			this.fail(problem);
		}
	}

	// the VST3 folders scanned for plugins, and for NAM captures (it takes a while: an app runs it off its UI thread);
	// what it found is kept (getPluginScan), and is the text for the log
	public String scanPlugins() {
		this.pluginScan = scan(TGVst3Hosting.getInstance(this.context));
		return "TuxGuitar audio: " + this.pluginScan;
	}

	// as an app starts: the scan, then the default instruments applied at once (TGDefaultInstrumentSource.applyNow), so
	// the song's channels play them before the first Play
	public String startPlugins() {
		String scanned = this.scanPlugins();
		TGDefaultInstrumentSource.install(this.context).applyNow();
		return scanned;
	}

	// Scan again (the Sound Chain dialog, off the UI thread): the scan, then the default instruments applied at once
	// unless the song plays (TGDefaultInstrumentSource.applyWhenStopped), so a default installed meanwhile is heard
	public String scanAgain() {
		String scanned = this.scanPlugins();
		TGDefaultInstrumentSource.install(this.context).applyWhenStopped();
		return scanned;
	}

	private static TGPluginScan scan(TGVst3Hosting hosting) {
		try {
			List<TGVst3Plugin> plugins = hosting.scan();
			return TGPluginScan.of(hosting.getFolders(), plugins, hosting.getSkipped(), TGVst3Folders.find(hosting.getFolders(), TGPluginScan.CAPTURE));
		} catch (TGVst3Exception e) {
			return TGPluginScan.failed(e.getLocalizedMessage());
		}
	}

	public TGPluginScan getPluginScan() {
		return this.pluginScan;
	}

	// devices are chosen on this backend from now on
	public synchronized void use(TGAudioBackend backend) {
		this.backend = backend;
	}

	// as an app starts: the devices of the settings kept, which an older TuxGuitar's recording offset goes to; what it kept
	// for a device whose name ended with a space is that device's still
	public synchronized void openKept() {
		TGKeptDeviceNames.trim(this.context);
		TGAudioSettings settings = TGAudioSettings.read(TGAudioConfig.read(this.context));
		this.offsets.adopt(settings.getNamedDevices().or(() -> this.choose(settings).filter(settings::areThoseNamed)));
		this.open(settings);
	}

	// looks for the devices connected now, and opens those of the settings kept again: what sounds stops for a moment, so
	// not while the device is busy (playing, recording, practising, calibrating). Where the app opens devices
	public synchronized void lookAgain() {
		if (this.backend != null && !TGCalibration.getInstance(this.context).getBusy().isPresent()) {
			this.close();
			this.refresh();
			this.openKept();
		}
	}

	private void refresh() {
		try {
			this.backend.refresh();
			LOG.info("audio devices looked for again: " + this.backend.getDevices().size() + " devices");
		} catch (TGAudioDeviceException e) {
			LOG.warn("audio devices could not be looked for again: " + e.getMessage(), e);
		}
	}

	// whether looking again may find what a recording lacks: no device is open, or the input chosen was not found
	public synchronized boolean isWorthLooking() {
		return this.backend != null && (this.opened == null || this.missingInput != null);
	}

	// before a recording: looks again if that may find what it lacks
	public synchronized void lookForInput() {
		if (this.isWorthLooking()) {
			this.lookAgain();
		}
	}

	// the input chosen by name that was not found, whether or not a default one stands in for it; null when none is missing
	public String getMissingInput() {
		return this.missingInput;
	}

	private Optional<TGAudioDevices> choose(TGAudioSettings settings) {
		return Optional.ofNullable(this.backend).flatMap(settings::chooseDevices);
	}

	// the recording offset of the devices the settings choose: 0 until one is set or found
	public synchronized int getRecordingOffset(TGAudioSettings settings) {
		return this.offsetOf(this.choose(settings)).orElse(0);
	}

	private OptionalInt offsetOf(Optional<TGAudioDevices> devices) {
		return devices.map(this.offsets::get).orElse(OptionalInt.empty());
	}

	// the recording offset set by hand for the devices the settings choose; the one they have already, left as it is, sets
	// none. They take it when they open
	public synchronized void keepRecordingOffset(TGAudioSettings settings, int samples) {
		if (samples != this.getRecordingOffset(settings)) {
			this.choose(settings).ifPresent(devices -> this.offsets.set(devices, samples));
		}
	}

	// the recording offset of the devices open, from now on
	public synchronized void useRecordingOffset(int samples) {
		this.getOpenDevices().ifPresent(devices -> this.offsets.set(devices, samples));
		this.uncalibrated = false;
		TGAudioSession.getInstance(this.context).setRecordingOffset(samples);
	}

	// the way the recording offset used last on the devices open was found; the clicks' echo before, and without devices
	synchronized TGCalibrationWay getCalibrationWay() {
		return this.getOpenDevices().map(new TGCalibrationWays(this.context)::get).orElse(TGCalibrationWay.ECHO);
	}

	synchronized void keepCalibrationWay(TGCalibrationWay way) {
		this.getOpenDevices().ifPresent(devices -> new TGCalibrationWays(this.context).set(devices, way));
	}

	private Optional<TGAudioDevices> getOpenDevices() {
		return Optional.ofNullable(this.opened).flatMap(open -> open.devices);
	}

	// whether calibration is worth offering: the devices open have an input to hear its clicks on, and no recording offset
	// of their own was ever set or found
	public boolean needsCalibration() {
		return this.uncalibrated;
	}

	// whether there is a device
	public synchronized boolean isOpen() {
		return this.opened != null;
	}

	// the devices the settings choose on the backend, instead of those open; none without a backend
	public synchronized void open(TGAudioSettings settings) {
		this.close();
		TGAudioSession.getInstance(this.context).setRecordingOffset(this.getRecordingOffset(settings));
		this.settings = settings;
		this.tryStart();
		this.reopenSynthesizer();
	}

	// the devices of the settings kept again, when others were opened only to try them
	public synchronized void reopenKept() {
		TGAudioSettings kept = TGAudioSettings.read(TGAudioConfig.read(this.context));
		if (!kept.isSameAs(this.settings)) {
			this.open(kept);
		}
	}

	private void tryStart() {
		this.missingInput = Optional.ofNullable(this.backend).flatMap(this.settings::findMissingInput).orElse(null);
		try {
			this.start(this.backend, this.settings);
		} catch (TGAudioDeviceException e) {
			this.problem = e.getMessage();
			LOG.warn("audio devices did not open: " + this.problem);
		}
	}

	synchronized Optional<TGLiveDevice> getDevice() {
		return Optional.ofNullable(this.opened).map(open -> open.device);
	}

	// the source sounds on the device open instead of the synthesizer; null: the synthesizer does again
	synchronized void takeOver(TGLiveDevice.Source source) {
		this.getDevice().ifPresent(open -> open.takeOver(source));
	}

	// the same devices closed, unless they are, and opened again, the source sounding from the start, the synthesizer playing through them
	// as before; none when they do not open: then it plays through its own output
	synchronized Optional<TGLiveDevice> reopen(TGLiveDevice.Source source) {
		TGSynthModel synthesizer = this.getDevice().map(TGLiveDevice::getSynthesizer).orElse(null);
		this.close();
		this.tryStart();
		this.takeOver(source);
		if (this.opened != null && synthesizer != null) {
			this.opened.device.play(synthesizer);
		} else {
			this.reopenSynthesizer();
		}
		return this.getDevice();
	}

	private void start(TGAudioBackend backend, TGAudioSettings settings) throws TGAudioDeviceException {
		if (backend == null) {
			throw new TGAudioDeviceException(this.problem);
		}
		int input = settings.chooseInput(backend);
		int output = settings.chooseOutput(backend);
		TGLiveDevice device = open(backend, input, settings.countInputChannels(backend, input), output);
		this.opened = new Opened(device, TGLiveInput.install(this.context, device), settings.chooseDevices(backend), named(backend, input), named(backend, output));
		this.uncalibrated = (device.getInputChannels() > 0 && !this.offsetOf(this.opened.devices).isPresent());
		TGAudioSession.getInstance(this.context).setDevice(device);
		this.problem = null;
		LOG.info("audio devices opened: input " + this.opened.input + ", " + device.getInputChannels() + " channels; output "
				+ this.opened.output + "; " + device.getSampleRate() + " Hz, blocks of " + device.getBlock() + " frames, latency in "
				+ device.getInputLatency() + " out " + device.getOutputLatency() + " frames");
	}

	// the devices open, or refused with a problem that names them
	private static TGLiveDevice open(TGAudioBackend backend, int input, int inputChannels, int output) throws TGAudioDeviceException {
		if (output == TGAudioBackend.NONE) {
			throw new TGAudioDeviceException(TGMessagesManager.getProperty(NO_OUTPUT));
		}
		try {
			return TGLiveDevice.open(backend, input, inputChannels, output, TGAudioBuffer.SAMPLE_RATE);
		} catch (TGAudioDeviceException e) {
			throw new TGAudioDeviceException(TGMessagesManager.getProperty(REFUSED, new Object[] {e.getMessage(), named(backend, input), named(backend, output)}));
		}
	}

	// the backend's device "<name> (<host API>)"; "none" for an index that is no device (no default input, say)
	static String named(TGAudioBackend backend, int index) {
		List<TGAudioDeviceInfo> devices = backend.getDevices();
		if (index < 0 || index >= devices.size()) {
			return "none";
		}
		return devices.get(index).getName() + " (" + devices.get(index).getHostApi() + ")";
	}

	private void reopenSynthesizer() {
		MidiPlayer player = MidiPlayer.getInstance(this.context);
		if (player.isOutputPortOpen(TGAudioSession.SYNTHESIZER_PORT_KEY)) {
			player.closeOutputPort();
			player.openOutputPort(TGAudioSession.SYNTHESIZER_PORT_KEY);
			player.resetChannels();
		}
	}

	// no device: the backend did not load, for that reason
	public synchronized void fail(String problem) {
		this.close();
		this.problem = problem;
	}

	public synchronized void close() {
		if (this.opened != null) {
			this.opened.live.close();
			this.opened.device.close();
			TGAudioSession.getInstance(this.context).setDevice(null);
			this.uncalibrated = false;
			LOG.info("audio devices closed: " + this.opened.output);
			this.opened = null;
		}
	}

	// why there is no device; null while there is one
	public synchronized String getProblem() {
		return this.problem;
	}

	// the input channels opened on the device, which tracks record from; none without a device
	public synchronized int countInputChannels() {
		return (this.opened != null ? this.opened.device.getInputChannels() : 0);
	}

	// the input device open: "<name> (<host API>)"; "" without a device
	public synchronized String getInputName() {
		return (this.opened != null ? this.opened.input : "");
	}

	// the synthesizer opening plays through the device, if there is one; either way its chains' plugins are the live
	// plugins (TGLivePlugins hears each change of them), and its levels the live levels (the meters')
	public synchronized boolean play(TGSynthModel synthesizer) {
		synthesizer.addChannelListener(TGLivePlugins.getInstance(this.context));
		TGLiveLevels.getInstance(this.context).play(synthesizer.getLevels());
		if (this.opened == null) {
			LOG.info("the TuxGuitar Synthesizer plays through its own output (Java Sound on the desktop): " + this.problem);
			return false;
		}
		this.opened.device.play(synthesizer);
		LOG.info("the TuxGuitar Synthesizer plays through " + this.opened.output + " at " + this.opened.device.getSampleRate() + " Hz");
		return true;
	}

	public synchronized void stop(TGSynthModel synthesizer) {
		if (this.opened != null) {
			this.opened.device.stop(synthesizer);
		}
	}

	/** The devices open, all known from their opening to their closing. */
	private static final class Opened {
		private final TGLiveDevice device;
		private final TGLiveInput live;
		// the combination a recording offset is kept for
		private final Optional<TGAudioDevices> devices;
		// the input and the output device: "<name> (<host API>)"
		private final String input;
		private final String output;

		Opened(TGLiveDevice device, TGLiveInput live, Optional<TGAudioDevices> devices, String input, String output) {
			this.device = device;
			this.live = live;
			this.devices = devices;
			this.input = input;
			this.output = output;
		}
	}
}
