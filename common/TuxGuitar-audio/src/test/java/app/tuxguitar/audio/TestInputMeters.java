package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import app.tuxguitar.midi.synth.TGLevelTap;

/**
 * The level of each input channel of the live device, before any track is armed: channel 1 delivers silence, channel 2
 * half of full scale.
 */
class TestInputMeters {

	private final TestBackend backend = new TestBackend(new SilentDevice() {
		public float[] capture(int inputChannel, long from, int count) {
			float[] samples = new float[count];
			Arrays.fill(samples, inputChannel == 2 ? 0.5f : 0f);
			return samples;
		}
	}, 0, 0);

	private static String levels(TGInputMeters meters) {
		return meters.getLevels().stream().map(level -> TGMeterScale.number(level.getLevel())).collect(Collectors.joining(" "));
	}

	@Test
	void eachChannelReadsItsOwnLevelUntilClosed() throws Exception {
		try (TGLiveDevice device = TGLiveDevice.open(this.backend, 0, 2, 0)) {
			TGInputMeters meters = TGInputMeters.listen(device);
			String before = levels(meters);
			this.backend.getStream().run(1);
			String heard = levels(meters);
			meters.close();
			long blocks = meters.getLevels().get(1).getTap().read(0, new float[TGLevelTap.SIDES]);
			this.backend.getStream().run(1);
			assertEquals("-inf -inf | -inf -6.0 | 0", before + " | " + heard + " | " + (meters.getLevels().get(1).getTap().read(0, new float[TGLevelTap.SIDES]) - blocks));
		}
	}

	@Test
	void aDeviceThatIsNotLiveHasALevelPerChannelReadingSilence() {
		assertEquals("-inf", levels(TGInputMeters.listen(new SilentDevice())));
	}
}
