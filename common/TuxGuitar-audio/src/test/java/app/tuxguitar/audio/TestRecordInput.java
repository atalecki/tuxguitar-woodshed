package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.configuration.TGConfigManager;
import app.tuxguitar.util.properties.TGPropertiesManager;

/**
 * The input channel Record remembers for the device it was chosen on.
 */
class TestRecordInput {

	private final TGConfigManager config = config();

	private static TGConfigManager config() {
		TGContext context = new TGContext();
		TGPropertiesManager.getInstance(context).setPropertiesFactory(MapProperties::new);
		return new TGConfigManager(context, "tuxguitar-audio");
	}

	private static String on(TGRecordInput input, String device, int channels) {
		return input.on(device, channels).isPresent() ? "" + input.on(device, channels).getAsInt() : "asked";
	}

	@Test
	void noneIsRememberedAtFirst() {
		assertEquals("asked asked", on(TGRecordInput.read(this.config), "Scarlett", 2) + " " + on(TGRecordInput.read(this.config), "", 2));
	}

	@Test
	void itIsReadBackAsWritten() {
		new TGRecordInput("Scarlett", 2).write(this.config);
		TGRecordInput read = TGRecordInput.read(this.config);
		assertEquals("Scarlett 2", read.getDevice() + " " + read.getChannel());
	}

	@Test
	void itServesItsDeviceWhileItHasThatChannel() {
		TGRecordInput input = new TGRecordInput("Scarlett", 2);
		assertEquals("2 2 asked asked", on(input, "Scarlett", 2) + " " + on(input, "Scarlett", 4) + " " + on(input, "Scarlett", 1) + " " + on(input, "Headset", 2));
	}
}
