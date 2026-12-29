package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.TreeSet;

import org.junit.jupiter.api.Test;

import app.tuxguitar.audio.device.TGAudioDeviceInfo;
import app.tuxguitar.util.TGContext;

/**
 * What an older TuxGuitar kept for a device whose name ends with a space, as Windows (MME) cuts long names: still that
 * device's once TuxGuitar starts, now that the name goes without the space.
 */
class TestKeptDeviceNames {

	private static final String NAME = "Line (Interface with a long";
	private static final String OLD_OFFSET = "audio.recording-offset.MME/" + NAME + " / " + NAME + " ";
	private static final String OLD_CHANNEL = "audio.record.input-channel." + NAME + "  (MME)";

	private final TGContext context = new TGContext();
	private final TGLiveAudio audio = TGLiveAudio.getInstance(this.context);

	TestKeptDeviceNames() {
		KeptSettings.install(this.context);
		this.audio.use(new TestBackend(new SilentDevice(), 0, 0).list(0, 0, new TGAudioDeviceInfo(0, NAME + " ", "MME", 2, 2, 44100)));
	}

	private void keep(String key, int value) {
		TGAudioConfig.keep(this.context, config -> config.setValue(key, value));
	}

	// "<offset in use> <whether to calibrate> <input channel to record from, of 2>", TuxGuitar started
	private String started() {
		this.audio.openKept();
		return TGAudioSession.getInstance(this.context).getRecordingOffset() + " " + this.audio.needsCalibration() + " " + new TGRecordInputs(this.context).get(this.audio.getInputName(), 2);
	}

	@Test
	void theOffsetAndTheInputChannelAreStillTheDevices() {
		this.keep(OLD_OFFSET, 273);
		this.keep(OLD_CHANNEL, 2);
		assertEquals("273 false OptionalInt[2] | 273 false OptionalInt[2]", this.started() + " | " + this.started());
	}

	// the one input device kept before each had its own
	@Test
	void theOneChannelKeptBeforeIsStillThatDevices() {
		TGAudioConfig.keep(this.context, config -> {
			config.setValue("audio.record.input-device", NAME + "  (MME)");
			config.setValue("audio.record.input-channel", 2);
		});
		assertEquals("0 true OptionalInt[2]", this.started());
	}

	@Test
	void whatWasKeptSinceIsNotReplaced() {
		this.keep(OLD_OFFSET, 273);
		this.keep(OLD_CHANNEL, 2);
		new TGRecordingOffsets(this.context).set(new TGAudioDevices("MME", NAME, NAME), 50);
		new TGRecordInputs(this.context).set(NAME + " (MME)", 1);
		assertEquals("50 false OptionalInt[1]", this.started());
	}

	// their own keys are as they were, a name's inner spaces and parentheses too, and so are other settings
	@Test
	void everythingElseStaysAsItIs() {
		this.keep(OLD_OFFSET, 273);
		this.keep("audio.recording-offset.WASAPI//Out  (a%2F b) ", 1);
		this.keep("audio.recording-offset.WASAPI/In  1 (x)/Out", 2);
		this.keep("audio.record.input-channel.In  1 (x) (WASAPI)", 1);
		this.keep("audio.other /  (x) ", 3);
		this.started();
		assertEquals("[audio.other /  (x) , audio.record.input-channel.In  1 (x) (WASAPI), audio.recording-offset.MME/" + NAME + "/" + NAME
			+ ", audio.recording-offset.WASAPI//Out  (a%2F b), audio.recording-offset.WASAPI/In  1 (x)/Out]", new TreeSet<>(TGAudioConfig.read(this.context).getProperties().getStringKeys()).toString());
	}
}
