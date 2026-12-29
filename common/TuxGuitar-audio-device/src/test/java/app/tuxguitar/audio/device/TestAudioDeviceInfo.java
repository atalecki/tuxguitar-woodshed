package app.tuxguitar.audio.device;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TestAudioDeviceInfo {

	@Test
	void aNameCutAtASpaceIsWithoutIt() {
		TGAudioDeviceInfo device = new TGAudioDeviceInfo(3, " Line (Interface with a long ", "MME", 2, 4, 44100);
		assertEquals("Line (Interface with a long", device.getName());
		assertEquals("MME: Line (Interface with a long (2 in, 4 out, 44100.0 Hz)", device.toString());
	}
}
