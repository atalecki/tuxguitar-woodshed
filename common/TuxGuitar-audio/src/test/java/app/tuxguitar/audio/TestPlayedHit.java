package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

/**
 * Where a hit on the strings starts in what an input delivered over a beat. At 1000 Hz a sample is a millisecond.
 */
class TestPlayedHit {

	private static final double LEAST = 0.01;

	// a beat of silence with the samples at the place
	private static float[] with(int at, double... samples) {
		return add(new float[750], at, samples);
	}

	private static float[] add(float[] beat, int at, double... samples) {
		IntStream.range(0, samples.length).forEach(i -> beat[at + i] = (float) samples[i]);
		return beat;
	}

	// "<sample> <level>", "none"
	private static String found(float[] samples, int sampleRate) {
		return found(samples, LEAST, sampleRate);
	}

	private static String found(float[] samples, double least, int sampleRate) {
		return TGPlayedHit.find(samples, least, sampleRate).map(hit -> hit.getAt() + " " + String.format(Locale.ROOT, "%.2f", hit.getLevel())).orElse("none");
	}

	private static String found(float[] samples) {
		return found(samples, 1000);
	}

	@Test
	void itStartsWhereTheSoundRisesNotWhereItIsLoudest() {
		assertEquals("300 0.80", found(with(300, 0.3, -0.5, 0.8, 0.4, 0.1)));
	}

	// a string brushed before the hit, a quarter as loud, is part of it; anything quieter is not
	@Test
	void whatIsAQuarterAsLoudAsItsLoudestIsPartOfIt() {
		assertEquals("300 0.80 | 301 0.80", found(with(300, 0.2, 0.8)) + " | " + found(with(300, 0.19, 0.8)));
	}

	// a strum reaches its strings one after the other, up to 30 ms apart; a sound longer before is another
	@Test
	void theStringsOfAStrumAreOneHit() {
		assertEquals("300 0.80 | 331 0.80", found(add(with(300, 0.4), 330, 0.8)) + " | " + found(add(with(300, 0.4), 331, 0.8)));
	}

	@Test
	void itIsHeardFromTheLeastLevelOn() {
		assertEquals("300 0.25 | none | none", found(with(300, 0.25), 0.25, 1000) + " | " + found(with(300, 0.2499), 0.25, 1000) + " | " + found(new float[750]));
	}

	// what is quieter than the least level is noise, though a quarter as loud as the hit
	@Test
	void noiseBeforeAQuietHitIsNotItsStart() {
		assertEquals("300 0.02", found(with(290, 0.008, 0.008, 0.008, 0.008, 0.008, 0.008, 0.008, 0.008, 0.008, 0.008, 0.02)));
	}

	// strings that ring on from before the beat say nothing about when they were hit
	@Test
	void aSoundThatWasThereAlreadyIsNoHit() {
		float[] ringing = new float[750];
		Arrays.fill(ringing, 0.5f);
		String always = found(ringing);
		Arrays.fill(ringing, 0, 100, 0f);
		assertEquals("none | 100 0.50", always + " | " + found(ringing));
	}

	// in the first 30 ms a string may have sounded before: the strum's other strings are not in the samples
	@Test
	void aHitInTheFirstThirtyMillisecondsMayHaveStartedBefore() {
		assertEquals("30 0.50 | none | none | none", found(with(30, 0.5)) + " | " + found(with(29, 0.5)) + " | " + found(add(with(0, 0.4), 30, 0.4, 0.5)) + " | " + found(add(with(0, 0.6), 300, 0.5)));
	}

	@Test
	void itIsFoundToTheSampleAtTheDevicesRate() {
		float[] beat = new float[33075];
		assertEquals("20011 0.60", found(add(add(beat, 20011, 0.5), 20100, -0.6), 44100));
	}

	@Test
	void aHitInTheLastMillisecondIsFound() {
		assertEquals("749 0.50", found(with(749, 0.5)));
	}
}
