package app.tuxguitar.audio.features;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.LongStream;

import app.tuxguitar.audio.scoring.TGNoteDetector;
import app.tuxguitar.audio.scoring.TGPlayedNote;

/**
 * The note detector of the scenarios: it hears the clean tones the player plays, exactly. Given only a take's samples,
 * it finds where they sit in what the player played (a take is the dry input, so it matches the player's signal sample
 * for sample from where it starts), then reports each tone that sounds in it, in the take's seconds (cut to the take),
 * its loudness the tone's level, its pitch as it hears: EXACTLY, every 5 ms (fine notes), or BY_THE_CONTOUR, as the real
 * detector pitches notes: every 11.6 ms, rounded to a third of a semitone (contour notes). It says it has heard half a
 * take once, halfway.
 */
final class TestDetector implements TGNoteDetector {

	/** How the Test Detector pitches a tone: how often, rounded how, and whether that is the contour's. */
	enum Hearing {
		EXACTLY(0.005, cents -> cents, false),
		BY_THE_CONTOUR(256.0 / 22050, cents -> Math.round(cents / (100 / 3.0)) * (100 / 3.0), true);

		final double hop;
		final java.util.function.DoubleUnaryOperator pitch;
		final boolean contour;

		Hearing(double hop, java.util.function.DoubleUnaryOperator pitch, boolean contour) {
			this.hop = hop;
			this.pitch = pitch;
			this.contour = contour;
		}
	}

	private final Supplier<PlayerTones> played;
	private final Hearing hearing;

	TestDetector(Supplier<PlayerTones> played, Hearing hearing) {
		this.played = played;
		this.hearing = hearing;
	}

	// it says it has heard half the take once, halfway
	public List<TGPlayedNote> detect(float[] samples, int sampleRate, java.util.function.DoubleConsumer heard) {
		heard.accept(0.5);
		return this.detect(samples, sampleRate);
	}

	public List<TGPlayedNote> detect(float[] samples, int sampleRate) {
		PlayerTones tones = this.played.get();
		OptionalLong at = where(tones, samples);
		return (at.isPresent() ? this.heard(tones, at.getAsLong(), samples.length, sampleRate) : new ArrayList<TGPlayedNote>());
	}

	// the tones that sound in the take, its first sample the device's clock given, in the order they start
	private List<TGPlayedNote> heard(PlayerTones tones, long at, int length, int sampleRate) {
		return tones.tones().stream().filter(tone -> Math.max(tone.start(), at) < Math.min(tone.end(), at + length))
			.map(tone -> this.note(tone, Math.max(tone.start(), at), Math.min(tone.end(), at + length), at, sampleRate))
			.sorted(Comparator.comparingDouble(TGPlayedNote::getStart)).collect(Collectors.toList());
	}

	// from a sample of the device's clock to another, the take's first sample at the clock given, in the take's seconds:
	// its pitch every hop from where the take hears it start
	private TGPlayedNote note(PlayerTones.Tone tone, long start, long end, long at, int sampleRate) {
		double into = (start - tone.start()) / (double) sampleRate;
		double hop = this.hearing.hop;
		double[] cents = IntStream.range(0, Math.max(1, (int) Math.ceil((end - start) / (double) sampleRate / hop))).mapToDouble(moment -> this.hearing.pitch.applyAsDouble(tone.cents(into + moment * hop))).toArray();
		return new TGPlayedNote((start - at) / (double) sampleRate, (end - at) / (double) sampleRate, cents, tone.level(), this.hearing.contour);
	}

	// the sample of the device's clock the take's first sample is, none when it holds nothing played: its first sound
	// must be in a tone, and from there every sample must match
	private static OptionalLong where(PlayerTones tones, float[] samples) {
		OptionalInt first = IntStream.range(0, samples.length).filter(sample -> samples[sample] != 0).findFirst();
		return tones.tones().stream().flatMapToLong(tone -> LongStream.range(tone.start(), tone.end()))
			.filter(clock -> first.isPresent() && fits(tones, samples, first.getAsInt(), clock)).map(clock -> clock - first.getAsInt()).findFirst();
	}

	// whether the take's first sound is at the clock, and every sample around it matches
	private static boolean fits(PlayerTones tones, float[] samples, int first, long clock) {
		return (float) tones.at(clock) == samples[first] && matches(tones, samples, clock - first);
	}

	private static boolean matches(PlayerTones tones, float[] samples, long at) {
		return IntStream.range(0, samples.length).allMatch(sample -> (float) tones.at(at + sample) == samples[sample]);
	}
}
