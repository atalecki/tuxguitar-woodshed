package app.tuxguitar.audio.features;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.DoubleUnaryOperator;
import java.util.function.LongToDoubleFunction;

/**
 * The tones the player (the scenario's musician) plays, on the audio device's clock: each a sine of 0.4 (0.1 quiet) from phase 0,
 * from its first sample for a number of samples, its pitch moment by moment in cents (A4 = 6900) as a function of the
 * seconds since it started. Their sum is what reaches the input. What the player played is kept, so the Test Detector
 * can tell, from a take's samples alone, which tones it holds.
 */
final class PlayerTones {

	static final double LEVEL = 0.4;
	static final double QUIET = 0.1;

	/** One tone, its samples rendered (the phase follows its pitch). */
	static final class Tone {

		private final long start;
		private final double[] samples;
		private final DoubleUnaryOperator cents;
		private final double level;

		Tone(long start, int count, DoubleUnaryOperator cents, int sampleRate) {
			this(start, count, cents, sampleRate, LEVEL);
		}

		Tone(long start, int count, DoubleUnaryOperator cents, int sampleRate, double level) {
			this.start = start;
			this.cents = cents;
			this.level = level;
			this.samples = new double[Math.max(count, 0)];
			double phase = 0;
			for (int sample = 0; sample < this.samples.length; sample++) {
				this.samples[sample] = level * Math.sin(phase);
				phase += 2 * Math.PI * frequency(cents.applyAsDouble(sample / (double) sampleRate)) / sampleRate;
			}
		}

		long start() {
			return this.start;
		}

		long end() {
			return this.start + this.samples.length;
		}

		double level() {
			return this.level;
		}

		// its pitch, the seconds given since it started
		double cents(double seconds) {
			return this.cents.applyAsDouble(seconds);
		}

		// none before it or after it (a clock before it is, counted unsigned from its start, past its length)
		double at(long clock) {
			long index = clock - this.start;
			return (Long.compareUnsigned(index, this.samples.length) < 0 ? this.samples[(int) index] : 0);
		}
	}

	private final List<Tone> tones = new ArrayList<Tone>();

	static double frequency(double cents) {
		return 440 * Math.pow(2, (cents - 6900) / 1200);
	}

	void add(Tone tone) {
		this.tones.add(tone);
	}

	// the other's tones played too
	void addAll(PlayerTones other) {
		this.tones.addAll(other.tones);
	}

	List<Tone> tones() {
		return Collections.unmodifiableList(this.tones);
	}

	// the value at a sample of the device's clock: the sum of the tones
	double at(long clock) {
		double sum = 0;
		for (Tone tone : this.tones) {
			sum += tone.at(clock);
		}
		return sum;
	}

	// the tones that start before the clock (the player stopped there), then the other's
	PlayerTones until(long clock, PlayerTones then) {
		PlayerTones played = new PlayerTones();
		this.tones.stream().filter(tone -> tone.start() < clock).forEach(played::add);
		then.tones.forEach(played::add);
		return played;
	}

	LongToDoubleFunction signal() {
		return this::at;
	}
}
