package app.tuxguitar.audio.detector.basicpitch;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Resampling: the length, a tone below the new Nyquist frequency kept (level and phase), one above it filtered out, and
 * the filter's parts.
 */
public class TestResampler {

	private static float[] sine(double frequency, int rate, int count) {
		float[] sine = new float[count];
		for (int index = 0; index < count; index++) {
			sine[index] = (float) (0.5 * Math.sin(2 * Math.PI * frequency * index / rate));
		}
		return sine;
	}

	// the largest difference between the two in the middle half (clear of the edges, where the filter runs out)
	private static double largestDifference(float[] a, float[] b) {
		double largest = 0;
		for (int index = a.length / 4; index < a.length * 3 / 4; index++) {
			largest = Math.max(largest, Math.abs(a[index] - b[index]));
		}
		return largest;
	}

	@Test
	public void atTheSameRateItIsACopy() {
		float[] input = {0.1f, -0.2f, 0.3f};
		float[] output = TGResampler.resample(input, 44100, 44100);
		assertArrayEquals(input, output);
		assertNotSame(input, output);
	}

	@Test
	public void theOutputHoldsTheInputsLengthAtTheNewRateRoundedUp() {
		assertEquals(22050, TGResampler.resample(new float[44100], 44100, 22050).length);
		assertEquals(501, TGResampler.resample(new float[1001], 44100, 22050).length);
		assertEquals(22050, TGResampler.resample(new float[48000], 48000, 22050).length);
		assertEquals(4, TGResampler.resample(new float[2], 11025, 22050).length);
	}

	@Test
	public void aToneBelowTheNewNyquistFrequencyIsKeptAsItIs() {
		assertTrue(largestDifference(TGResampler.resample(sine(1000, 44100, 44100), 44100, 22050), sine(1000, 22050, 22050)) < 1e-4);
		assertTrue(largestDifference(TGResampler.resample(sine(440, 48000, 48000), 48000, 22050), sine(440, 22050, 22050)) < 1e-4);
		assertTrue(largestDifference(TGResampler.resample(sine(9000, 44100, 44100), 44100, 22050), sine(9000, 22050, 22050)) < 1e-3);
		assertTrue(largestDifference(TGResampler.resample(sine(1000, 11025, 11025), 11025, 22050), sine(1000, 22050, 22050)) < 1e-4);
	}

	@Test
	public void aToneAboveTheNewNyquistFrequencyIsFilteredOutNotFoldedBack() {
		float[] output = TGResampler.resample(sine(15000, 44100, 44100), 44100, 22050);
		assertTrue(largestDifference(output, new float[output.length]) < 1e-4);
		float[] justAbove = TGResampler.resample(sine(11800, 44100, 44100), 44100, 22050);
		assertTrue(largestDifference(justAbove, new float[justAbove.length]) < 1e-4);
	}

	@Test
	public void theFilterIsAKaiserWindowedSinc() {
		assertEquals(1, TGResampler.sinc(0));
		assertEquals(0, TGResampler.sinc(1), 1e-15);
		assertEquals(2 / Math.PI, TGResampler.sinc(0.5), 1e-15);
		assertEquals(1, TGResampler.bessel(0));
		assertEquals(11.301921952136330, TGResampler.bessel(4), 1e-12);
		assertEquals(1, TGResampler.kaiser(0));
		assertEquals(1 / TGResampler.bessel(TGResampler.BETA), TGResampler.kaiser(1), 1e-18);
		assertEquals(0, TGResampler.kaiser(1.01));
		assertEquals(TGResampler.ROLLOFF, TGResampler.at(0), 1e-12);
		assertEquals(TGResampler.at(0.3), TGResampler.at(-0.3));
		assertEquals(0, TGResampler.at(TGResampler.ZERO_CROSSINGS + 1));
		assertEquals(0, TGResampler.at(TGResampler.ZERO_CROSSINGS));
		assertEquals(0, TGResampler.at(TGResampler.ZERO_CROSSINGS + 0.002));
		assertTrue(TGResampler.at(TGResampler.ZERO_CROSSINGS - 0.001) != 0);
		assertEquals(TGResampler.ROLLOFF * TGResampler.sinc(TGResampler.ROLLOFF * 0.25) * TGResampler.kaiser(0.25 / 64), TGResampler.at(0.25), 1e-9);
	}

	@Test
	public void theFirstAndLastSamplesOfTheInputCount() {
		float[] first = new float[1000];
		first[0] = 1;
		assertEquals(0.5 * TGResampler.at(0), TGResampler.resample(first, 44100, 22050)[0], 1e-7);
		float[] last = new float[1000];
		last[999] = 1;
		assertEquals(TGResampler.at(0), TGResampler.sample(last, 999, 1), 1e-12);
		assertEquals(0.5 * TGResampler.at(0.5), TGResampler.sample(first, 1, 0.5), 1e-12);
	}

	@Test
	public void aSampleIsTheInputFilteredAroundWhereItFalls() {
		float[] impulse = new float[1000];
		impulse[500] = 1;
		assertEquals(TGResampler.at(0), TGResampler.sample(impulse, 500, 1), 1e-12);
		assertEquals(0.5 * TGResampler.at(0.5 * 0.5), TGResampler.sample(impulse, 500.5, 0.5), 1e-12);
		assertEquals(TGResampler.at(3.25), TGResampler.sample(impulse, 503.25, 1), 1e-12);
		assertEquals(0, TGResampler.sample(impulse, 400, 1));
	}
}
