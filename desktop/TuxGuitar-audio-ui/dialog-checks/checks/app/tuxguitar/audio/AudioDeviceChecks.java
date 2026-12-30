package app.tuxguitar.audio;

import java.util.OptionalInt;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.eclipse.swt.widgets.Shell;

import app.tuxguitar.app.TuxGuitar;
import app.tuxguitar.audio.device.TGAudioDeviceInfo;
import app.tuxguitar.audio.ui.TGAudioSettingsDialog;
import app.tuxguitar.util.TGContext;

/**
 * Audio Device and the calibration it opens, used in the running app on simulated devices with a cable. Every button of
 * the dialogs shown is to be pressed by a check: the last check names those that were not.
 */
public final class AudioDeviceChecks implements Callable<Boolean> {

	private static final String SETTINGS = "Audio Device";
	private static final String CALIBRATION = "Calibrate the Recording Offset";
	private static final String ERROR = "Error";
	private static final String ECHO = "Cable or microphone (most exact)";
	private static final String PLAY_ALONG = "Play along on my guitar";

	// the drop-downs and the number fields of Audio Device, from the top
	private static final int HOST_API = 0;
	private static final int INPUT = 1;
	private static final int OUTPUT = 2;
	private static final int CHANNELS = 0;
	private static final int OFFSET = 1;

	private static final TGAudioDevices A = new TGAudioDevices("Test", "A", "A");
	private static final TGAudioDevices B = new TGAudioDevices("Test", "B", "B");

	// what the devices report; longer than a block, or no click comes back
	private static final int INPUT_LATENCY = 840;
	private static final int OUTPUT_LATENCY = 60;

	private final TGContext context = TuxGuitar.getInstance().getContext();
	private final TGLiveAudio audio = TGLiveAudio.getInstance(this.context);
	private final DialogDriver driver = new DialogDriver(this.context);
	private final TestBackend backend;
	// how much later than reported the clicks come back: what a calibration finds
	private volatile int late;
	private final Strummer strummer = new Strummer(new SilentDevice(), () -> INPUT_LATENCY + OUTPUT_LATENCY + this.late);
	private final Cable cable = new Cable(this.strummer, () -> INPUT_LATENCY + OUTPUT_LATENCY + this.late);
	private boolean passed = true;

	public AudioDeviceChecks() {
		CalibrationRig rig = new CalibrationRig(this.context, this.cable, new SilentDevice() {
			@Override
			public int getInputLatency() {
				return INPUT_LATENCY;
			}

			@Override
			public int getOutputLatency() {
				return OUTPUT_LATENCY;
			}
		});
		this.backend = rig.getBackend();
		this.strummer.hangOn(rig);
		this.cable.carry(1);
		this.backend.list(0, 0, device(0, "Test", "A", 2), device(1, "Test", "B", 2), device(2, "Dead", "Mic", 0));
	}

	private static TGAudioDeviceInfo device(int index, String hostApi, String name, int outputs) {
		return new TGAudioDeviceInfo(index, name, hostApi, 2, outputs, 44100);
	}

	@Override
	public Boolean call() {
		this.checkOk();
		this.checkCancel();
		this.checkUnplugged();
		this.checkUse();
		this.checkPlayAlong();
		this.checkDefaultHostApi();
		this.checkConnected();
		this.check("every button shown was pressed", "[]", () -> this.driver.getUnpressed().toString());
		return this.passed;
	}

	private void checkOk() {
		this.check("OK keeps and opens what is selected, once", "Test|B|B|1, open 1 x1 to 1, offset 55 in use 55, 1 opened", () -> {
			Shell dialog = this.open(A, OptionalInt.empty());
			this.pickB(dialog);
			this.driver.type(dialog, CHANNELS, 1);
			this.driver.type(dialog, OFFSET, 55);
			int before = this.backend.countOpenings();
			this.driver.press(dialog, "OK");
			return this.state(B) + ", " + (this.backend.countOpenings() - before) + " opened";
		});
		this.check("OK after Calibrate on other devices keeps those", "Test|B|B|2, open 1 x2 to 1, offset 60 in use 60", () -> {
			Shell dialog = this.open(A, OptionalInt.empty());
			this.pickB(dialog);
			this.calibrate(dialog, this.press("Cancel"));
			this.driver.type(dialog, OFFSET, 60);
			this.driver.press(dialog, "OK");
			return this.state(B);
		});
		this.check("OK on devices that cannot open says so", "Dead|||2", () -> {
			Shell dialog = this.open(A, OptionalInt.empty());
			this.driver.pick(dialog, HOST_API, "Dead");
			this.driver.press(dialog, "OK");
			this.driver.press(this.driver.await(ERROR), "OK");
			return this.kept();
		});
		this.check("OK with an offset of 0 left as it was sets none", "Test|A|A|2, open 0 x2 to 0, offset none in use 0, uncalibrated true", () -> {
			this.driver.press(this.open(A, OptionalInt.empty()), "OK");
			return this.state(A) + ", uncalibrated " + this.audio.needsCalibration();
		});
	}

	private void checkCancel() {
		this.checkLeft("Cancel", dialog -> this.driver.press(dialog, "Cancel"));
		this.checkLeft("closing the window", dialog -> this.driver.ui(dialog::close));
		this.check("an offset used stays after Cancel", "Test|A|A|2, open 0 x2 to 0, offset 273 in use 273", () -> {
			Shell dialog = this.open(A, OptionalInt.empty());
			this.calibrate(dialog, this.measure(273).andThen(this.press("Use")));
			this.driver.type(dialog, OFFSET, 300);
			this.driver.press(dialog, "Cancel");
			return this.state(A);
		});
	}

	private void checkLeft(String way, Consumer<Shell> leave) {
		this.check(way + " after Calibrate puts the devices kept back", "Test|A|A|2, open 0 x2 to 0, offset none in use 0", () -> {
			Shell dialog = this.open(A, OptionalInt.empty());
			this.pickB(dialog);
			this.calibrate(dialog, this.press("Cancel"));
			this.driver.type(dialog, OFFSET, 60);
			leave.accept(dialog);
			return this.state(A);
		});
	}

	private void checkUnplugged() {
		TGAudioDevices gone = new TGAudioDevices("Test", "Gone", "Gone");
		this.check("OK keeps the devices kept unplugged, the default ones standing in", "Gone (not connected) Gone (not connected), Test|Gone|Gone|2, open 0 x2 to 0, offset none in use 0", () -> {
			Shell dialog = this.open(gone, OptionalInt.empty());
			String shown = this.driver.picked(dialog, INPUT) + " " + this.driver.picked(dialog, OUTPUT);
			this.driver.press(dialog, "OK");
			return shown + ", " + this.state(A);
		});
		this.check("the default input picked forgets the one kept unplugged", "Test||Gone|2, open 0 x2 to 0", () -> this.picked(gone, INPUT, "(default)"));
		this.check("OK with another output, the input kept unplugged", "Test|Gone|B|2, open 0 x2 to 1, offset none in use 0", () -> {
			Shell dialog = this.open(gone, OptionalInt.empty());
			this.driver.pick(dialog, OUTPUT, "B");
			this.driver.press(dialog, "OK");
			return this.state(A);
		});
		this.check("Calibrate with the devices kept unplugged", "273 shown, Test|Gone|Gone|2, open 0 x2 to 0, offset 273 in use 273", () -> this.calibrated(this.open(gone, OptionalInt.empty()), this.measure(273).andThen(this.press("Use"))));
		this.check("with the host API kept gone, OK keeps it and says that nothing opened", "Vanished (not connected), Vanished|Gone|Gone|2, open none", () -> {
			Shell dialog = this.open(new TGAudioDevices("Vanished", "Gone", "Gone"), OptionalInt.empty());
			String shown = this.driver.picked(dialog, HOST_API);
			this.driver.press(dialog, "OK");
			this.driver.press(this.driver.await(ERROR), "OK");
			return shown + ", " + this.kept() + ", open " + this.opened();
		});
	}

	// the host API left at its default lists its devices; one picked chooses it too
	private void checkDefaultHostApi() {
		TGAudioDevices none = new TGAudioDevices("", "", "");
		this.check("an input picked under the default host API", "Test|B||2, open 1 x2 to 0", () -> this.picked(none, INPUT, "B"));
		this.check("an output picked under the default host API", "Test||B|2, open 0 x2 to 1", () -> this.picked(none, OUTPUT, "B"));
		this.check("the default input picked again leaves the default host API", "|||2, open 0 x2 to 0", () -> this.picked(none, INPUT, "(default)"));
	}

	// the amplifier switched on after TuxGuitar started
	private void checkConnected() {
		this.check("a device connected since is there to pick as the window opens", "Test|Spark||2, open 3 x2 to 0", () -> {
			this.backend.connect(0, 0, device(0, "Test", "A", 2), device(1, "Test", "B", 2), device(2, "Dead", "Mic", 0), device(3, "Test", "Spark", 2));
			return this.picked(new TGAudioDevices("Test", "", ""), INPUT, "Spark");
		});
	}

	// what is kept and open after OK
	private String picked(TGAudioDevices kept, int field, String name) {
		Shell dialog = this.open(kept, OptionalInt.empty());
		this.driver.pick(dialog, field, name);
		this.driver.press(dialog, "OK");
		return this.kept() + ", open " + this.opened();
	}

	private void checkUse() {
		this.checkTyped("Use shows the offset used, also the one kept already", OptionalInt.of(273), 300, this.measure(273).andThen(this.press("Use")), 273);
		this.checkTyped("Use shows an offset of 0, with none kept", OptionalInt.empty(), 50, this.measure(0).andThen(this.press("Use")), 0);
		this.checkTyped("Use after Measure again takes the later offset", OptionalInt.empty(), 50, this.measure(273).andThen(this.measureAgain(100)).andThen(this.press("Use")), 100);
		this.checkTyped("without Use, a number typed in stays", OptionalInt.of(273), 300, this.measure(100).andThen(this.press("Cancel")), 300);
	}

	// an input only the guitar reaches: the way chosen shows its own steps and starts anew, and once used is offered first
	private void checkPlayAlong() {
		this.check("playing along is chosen, measured and used", "true false, 273 shown, Test|A|A|2, open 0 x2 to 0, offset 273 in use 273", () -> {
			Shell dialog = this.open(A, OptionalInt.empty());
			StringBuilder said = new StringBuilder();
			String state = this.calibrated(dialog, calibration -> {
				this.cable.carry(0);
				this.strummer.strum(1, click -> OptionalInt.of(0));
				this.driver.choose(calibration, PLAY_ALONG);
				said.append(this.driver.says(calibration, "Hit the strings once")).append(" ").append(this.driver.says(calibration, "Plug a cable"));
				this.measure(273).andThen(this.press("Use")).accept(calibration);
			});
			return said + ", " + state;
		});
		this.check("the way used last is offered first, and the other forgets what was found", ECHO + " / " + ECHO + " / " + PLAY_ALONG + ", true false " + ECHO + " false", () -> {
			StringBuilder seen = new StringBuilder();
			Shell dialog = this.open(A, OptionalInt.empty());
			for (String leave : new String[] {"Cancel", "Use"}) {
				this.calibrate(dialog, calibration -> {
					seen.append(this.driver.chosen(calibration)).append(" / ");
					this.driver.choose(calibration, PLAY_ALONG);
					this.measure(100).andThen(this.press(leave)).accept(calibration);
				});
			}
			this.calibrate(dialog, calibration -> {
				seen.append(this.driver.chosen(calibration)).append(", ");
				this.measure(100).accept(calibration);
				seen.append(this.driver.isEnabled(calibration, "Use"));
				this.driver.choose(calibration, ECHO);
				seen.append(" ").append(this.driver.isEnabled(calibration, "Use")).append(" ").append(this.driver.chosen(calibration)).append(" ").append(this.driver.says(calibration, "hits heard"));
				this.driver.press(calibration, "Cancel");
			});
			return seen.toString();
		});
		this.strummer.strum(1, click -> OptionalInt.empty());
		this.cable.carry(1);
	}

	private void checkTyped(String name, OptionalInt kept, int typed, Consumer<Shell> use, int wanted) {
		this.check(name, wanted + " shown, Test|A|A|2, open 0 x2 to 0, offset " + wanted + " in use " + wanted, () -> {
			Shell dialog = this.open(A, kept);
			this.driver.type(dialog, OFFSET, typed);
			return this.calibrated(dialog, use);
		});
	}

	private void check(String name, String wanted, Supplier<String> use) {
		String got = this.result(use) + this.driver.takeError();
		boolean right = got.equals(wanted);
		this.passed &= right;
		System.out.println((right ? "PASS " : "FAIL ") + name + "\n     got    " + got + "\n     wanted " + wanted);
	}

	private String result(Supplier<String> use) {
		try {
			return use.get();
		} catch (RuntimeException e) {
			return e.toString();
		}
	}

	// the dialog, opened with these devices kept and open, and with this offset of A
	private Shell open(TGAudioDevices kept, OptionalInt offset) {
		this.driver.closeAll();
		this.awaitCalibrationEnd();
		TGAudioConfig.keep(this.context, config -> {
			config.clear();
			new TGAudioSettings(kept.getHostApi(), kept.getInput(), kept.getOutput(), 2).write(config);
		});
		offset.ifPresent(samples -> new TGRecordingOffsets(this.context).set(A, samples));
		this.driver.ui(this.audio::openKept);
		this.driver.ui(() -> new TGAudioSettingsDialog(this.context).open());
		return this.driver.await(SETTINGS);
	}

	private void pickB(Shell dialog) {
		this.driver.pick(dialog, INPUT, "B");
		this.driver.pick(dialog, OUTPUT, "B");
	}

	// used until it closes
	private void calibrate(Shell dialog, Consumer<Shell> use) {
		this.driver.press(dialog, "Calibrate...");
		Shell calibration = this.driver.await(CALIBRATION);
		use.accept(calibration);
		this.awaitCalibrationEnd();
	}

	// and the dialog told, on the UI thread
	private void awaitCalibrationEnd() {
		this.driver.until("the end of the calibration", () -> !TGCalibration.getInstance(this.context).isUnderWay());
		DialogDriver.pause(200);
	}

	private Consumer<Shell> press(String button) {
		return dialog -> this.driver.press(dialog, button);
	}

	private Consumer<Shell> measure(int found) {
		return this.measureWith("Measure", found);
	}

	private Consumer<Shell> measureAgain(int found) {
		return this.measureWith("Measure again", found);
	}

	// it can be measured again once something was found
	private Consumer<Shell> measureWith(String button, int found) {
		return calibration -> {
			this.late = found;
			this.driver.press(calibration, button);
			this.driver.awaitEnabled(calibration, "Measure again");
		};
	}

	private String calibrated(Shell dialog, Consumer<Shell> use) {
		this.calibrate(dialog, use);
		return this.confirmed(dialog);
	}

	private String confirmed(Shell dialog) {
		int offset = this.driver.read(dialog, OFFSET);
		this.driver.press(dialog, "OK");
		return offset + " shown, " + this.state(A);
	}

	private String kept() {
		TGAudioSettings kept = TGAudioSettings.read(TGAudioConfig.read(this.context));
		return kept.getHostApi() + "|" + kept.getInput() + "|" + kept.getOutput() + "|" + kept.getInputChannels();
	}

	// what is kept, what is open (the devices by index: 0 is A, 1 is B), and the offset of these devices
	private String state(TGAudioDevices devices) {
		OptionalInt offset = new TGRecordingOffsets(this.context).get(devices);
		return this.kept() + ", open " + this.opened()
			+ ", offset " + (offset.isPresent() ? offset.getAsInt() : "none") + " in use " + TGAudioSession.getInstance(this.context).getRecordingOffset();
	}

	// "<input> x<input channels> to <output>"
	private String opened() {
		return (this.audio.isOpen() ? this.backend.getStream().getOpened().replaceAll(" at .*", "") : "none");
	}
}
