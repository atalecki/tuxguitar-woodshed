package app.tuxguitar.audio;

import java.util.Optional;

/**
 * The click a calibration plays: 6 ms swept from 1 to 5 kHz, faded in and out, a shape no tone, knock or noise has, so
 * it is found to the sample in what an input delivered, quieter, noisy or upside down.
 */
final class TGCalibrationClick {

	private static final double SECONDS = 0.006;
	private static final double LOWEST = 1000;
	private static final double HIGHEST = 5000;
	// how much of what is heard must be the click's shape (1: all of it, 0: none)
	private static final double LIKENESS = 0.4;

	// at 0 dBFS: its highest sample is 1
	private final double[] shape;
	private final double energy;

	TGCalibrationClick(int sampleRate) {
		this.shape = peakingAtOne(swept((int) Math.round(SECONDS * sampleRate), sampleRate));
		this.energy = energy(this.shape);
	}

	private static double[] swept(int length, int sampleRate) {
		double[] samples = new double[length];
		for (int i = 0; i < length; i++) {
			double seconds = i / (double) sampleRate;
			double turns = (LOWEST + (HIGHEST - LOWEST) * seconds / (2 * SECONDS)) * seconds;
			samples[i] = Math.sin(2 * Math.PI * turns) * (1 - Math.cos(2 * Math.PI * i / (length - 1))) / 2;
		}
		return samples;
	}

	private static double[] peakingAtOne(double[] samples) {
		double peak = 0;
		for (double sample : samples) {
			peak = Math.max(peak, Math.abs(sample));
		}
		for (int i = 0; i < samples.length; i++) {
			samples[i] /= peak;
		}
		return samples;
	}

	private static double energy(double[] samples) {
		double energy = 0;
		for (double sample : samples) {
			energy += sample * sample;
		}
		return energy;
	}

	int length() {
		return this.shape.length;
	}

	// its samples at the level, in dBFS
	float[] at(double level) {
		double gain = Math.pow(10, level / 20);
		float[] samples = new float[this.shape.length];
		for (int i = 0; i < samples.length; i++) {
			samples[i] = (float) (gain * this.shape[i]);
		}
		return samples;
	}

	// the loudest place the samples hold it whole, at the least level or above (1: full scale); none where they do not
	Optional<Heard> find(float[] samples, double least) {
		Heard loudest = null;
		double around = 0;
		for (int end = 0; end < samples.length; end++) {
			around += samples[end] * (double) samples[end];
			int at = end - this.shape.length + 1;
			if (at >= 0) {
				double level = this.levelAt(samples, at);
				if (level >= least && level > (loudest == null ? 0 : loudest.level) && this.isLike(level, around)) {
					loudest = new Heard(at, level);
				}
				around -= samples[at] * (double) samples[at];
			}
		}
		return Optional.ofNullable(loudest);
	}

	// how loud the click is there, if it is the click
	private double levelAt(float[] samples, int at) {
		double match = 0;
		for (int i = 0; i < this.shape.length; i++) {
			match += samples[at + i] * this.shape[i];
		}
		return Math.abs(match) / this.energy;
	}

	// whether the click at the level makes up enough of the energy of what is there
	private boolean isLike(double level, double around) {
		return level * level * this.energy >= LIKENESS * LIKENESS * around;
	}

	/** The click heard: where it starts in the samples, and how loud (1: full scale). */
	static final class Heard {

		private final int at;
		private final double level;

		private Heard(int at, double level) {
			this.at = at;
			this.level = level;
		}

		int getAt() {
			return this.at;
		}

		double getLevel() {
			return this.level;
		}
	}
}
