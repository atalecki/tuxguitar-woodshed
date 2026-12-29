package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import app.tuxguitar.util.TGContext;

/**
 * The input channel chosen to record from, kept per input device.
 */
class TestRecordInputs {

	private final TGContext context = new TGContext();
	private final TGRecordInputs inputs = new TGRecordInputs(this.context);

	TestRecordInputs() {
		KeptSettings.install(this.context);
	}

	private String on(String device, int channels) {
		return this.inputs.get(device, channels).isPresent() ? "" + this.inputs.get(device, channels).getAsInt() : "asked";
	}

	@Test
	void eachDeviceIsAskedOnce() {
		String before = this.on("Scarlett (ASIO)", 2) + " " + this.on("", 2);
		this.inputs.set("Scarlett (ASIO)", 2);
		this.inputs.set("Headset = 1: d\u00e9 (MME)", 1);
		assertEquals("asked asked | 2 1 asked", before + " | " + this.on("Scarlett (ASIO)", 2) + " " + this.on("Headset = 1: d\u00e9 (MME)", 2) + " " + this.on("Scarlett (MME)", 2));
	}

	@Test
	void aChannelServesWhileTheDeviceHasIt() {
		this.inputs.set("Scarlett", 2);
		assertEquals("2 2 asked", this.on("Scarlett", 2) + " " + this.on("Scarlett", 4) + " " + this.on("Scarlett", 1));
	}

	// only the last device's was kept before: it is not asked again, until another channel is chosen on it
	@Test
	void theOneChoiceKeptBeforeIsStillThatDevices() {
		TGAudioConfig.keep(this.context, config -> {
			config.setValue("audio.record.input-device", "Scarlett");
			config.setValue("audio.record.input-channel", 2);
		});
		String before = this.on("Scarlett", 2) + " " + this.on("Headset", 2);
		this.inputs.set("Scarlett", 1);
		assertEquals("2 asked | 1", before + " | " + this.on("Scarlett", 2));
	}
}
