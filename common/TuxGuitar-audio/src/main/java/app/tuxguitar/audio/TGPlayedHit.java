package app.tuxguitar.audio;

import java.util.Comparator;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * A hit on the strings in what an input delivered over a beat: the sample it starts at, and how loud it gets. It starts
 * where the sound that leads up to its loudest place begins: the strings of a strum sound one after the other.
 */
final class TGPlayedHit {

	// milliseconds: a strum's strings sound this far apart at most
	private static final int APART = 30;
	// what is so much of its loudest belongs to it (12 dB below)
	private static final double PART = 0.25;

	private final int at;
	private final double level;

	private TGPlayedHit(int at, double level) {
		this.at = at;
		this.level = level;
	}

	int getAt() {
		return this.at;
	}

	// its highest sample (1: full scale)
	double getLevel() {
		return this.level;
	}

	// the loudest one, at the least level or above; none without one, nor when it sounded before the samples start
	static Optional<TGPlayedHit> find(float[] samples, double least, int sampleRate) {
		int loudest = loudest(samples);
		double level = Math.abs(samples[loudest]);
		if (level < least) {
			return Optional.empty();
		}
		int apart = APART * sampleRate / 1000;
		int at = start(samples, loudest, Math.max(least, PART * level), apart);
		return (at < apart ? Optional.empty() : Optional.of(new TGPlayedHit(at, level)));
	}

	private static int loudest(float[] samples) {
		return IntStream.range(0, samples.length).boxed().max(Comparator.comparingDouble(i -> Math.abs(samples[i]))).get();
	}

	// back from the loudest sample, as long as the sound is that loud again within so many samples; so near the first one
	// that it may have sounded before, where exactly does not matter
	private static int start(float[] samples, int loudest, double part, int apart) {
		int start = loudest;
		for (int i = loudest; start >= apart && start - i <= apart; i--) {
			start = (Math.abs(samples[i]) >= part ? i : start);
		}
		return start;
	}
}
