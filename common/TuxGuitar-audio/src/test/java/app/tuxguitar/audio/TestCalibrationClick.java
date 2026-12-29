package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Locale;
import java.util.Random;
import java.util.function.IntToDoubleFunction;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

/**
 * The click a calibration plays, and finding it in what an input delivered.
 */
class TestCalibrationClick {

	private static final int RATE = 44100;
	private static final double LEAST = 0.001;

	private final TGCalibrationClick click = new TGCalibrationClick(RATE);

	// a second of silence with the click at the sample, times the gain
	private float[] with(int at, double gain) {
		float[] samples = new float[RATE];
		float[] shape = this.click.at(0);
		IntStream.range(0, shape.length).forEach(i -> samples[at + i] = (float) (gain * shape[i]));
		return samples;
	}

	private static float[] add(float[] samples, IntToDoubleFunction signal) {
		IntStream.range(0, samples.length).forEach(i -> samples[i] += (float) signal.applyAsDouble(i));
		return samples;
	}

	// "<sample> <level>", "none"
	private String found(float[] samples, double least) {
		return this.click.find(samples, least).map(heard -> heard.getAt() + " " + String.format(Locale.ROOT, "%.3f", heard.getLevel())).orElse("none");
	}

	// its level is its highest sample's, in dBFS; it lasts 6 ms and starts and ends in silence
	@Test
	void itPeaksAtItsLevelAndLastsSixMilliseconds() {
		float[] samples = this.click.at(-20);
		assertEquals("265 0.100", samples.length + " " + String.format(Locale.ROOT, "%.3f", Meters.peak(samples, 0, samples.length)));
		assertEquals(1, Meters.peak(this.click.at(0), 0, 265), 0.000001);
		assertArrayEquals(new float[] {0f, 0f}, new float[] {samples[0], samples[samples.length - 1]}, 0.0001f);
	}

	// 6 turns in its first half, 1 to 3 kHz for 3 ms, and 12 in its second, 3 to 5 kHz: it crosses zero twice a turn
	@Test
	void itRisesFromOneToFiveKilohertz() {
		float[] samples = this.click.at(0);
		assertEquals("12 23", this.crossings(samples, 1, 135) + " " + this.crossings(samples, 135, 264));
	}

	private long crossings(float[] samples, int from, int to) {
		return IntStream.range(from, to).filter(i -> (samples[i] < 0) != (samples[i + 1] < 0)).count();
	}

	// so it starts and ends without a crack
	@Test
	void itFadesInAndOut() {
		float[] samples = this.click.at(0);
		double in = Meters.peak(samples, 0, 33);
		double out = Meters.peak(samples, 232, 265);
		assertTrue(in > 0.05 && in < 0.16 && out > 0.05 && out < 0.16, in + " " + out);
	}

	@Test
	void itIsFoundWhereItStartsAtItsLevelEitherWayUp() {
		assertEquals("0 0.500 | 12345 0.250 | 777 0.250 | 43835 0.250", this.found(this.with(0, 0.5), LEAST) + " | " + this.found(this.with(12345, 0.25), LEAST) + " | " + this.found(this.with(777, -0.25), LEAST)
			+ " | " + this.found(this.with(RATE - 265, 0.25), LEAST));
	}

	@Test
	void theLoudestOfTwoIsFound() {
		float[] louder = this.with(9000, 0.5);
		float[] quieter = this.with(20000, 0.1);
		assertEquals("9000 0.500", this.found(add(add(this.with(3000, 0.25), i -> louder[i]), i -> quieter[i]), LEAST));
	}

	@Test
	void itIsNotFoundInSilenceNorBelowTheLeastLevelNorInLessThanItself() {
		assertEquals("none | none | 100 0.010 | none", this.found(new float[RATE], 0) + " | " + this.found(this.with(100, 0.01), 0.011) + " | " + this.found(this.with(100, 0.01), 0.0099)
			+ " | " + this.found(new float[10], LEAST));
	}

	// a tone, or a knock (one full sample), however loud, is not the click
	@Test
	void anotherSoundIsNotTheClick() {
		float[] knock = new float[RATE];
		knock[5000] = 1f;
		assertEquals("none none", this.found(add(new float[RATE], i -> 0.5 * Math.sin(2 * Math.PI * 440 * i / RATE)), LEAST) + " " + this.found(knock, LEAST));
	}

	@Test
	void inNoiseTwelveDecibelsQuieterItIsFoundWithinASample() {
		Random random = new Random(5);
		int at = this.click.find(add(this.with(20000, 0.04), i -> 0.01 * random.nextGaussian()), LEAST).get().getAt();
		assertTrue(Math.abs(at - 20000) <= 1, "found at " + at);
	}
}
