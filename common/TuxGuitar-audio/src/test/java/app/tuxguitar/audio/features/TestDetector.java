package app.tuxguitar.audio.features;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import app.tuxguitar.audio.scoring.TGNoteDetector;
import app.tuxguitar.audio.scoring.TGPlayedNote;

/**
 * The note detector of the scenarios: it hears the clean tones the player plays, exactly. Given only a take's samples,
 * it finds where they sit in what the player played (a take is the dry input, so it matches the player's signal sample
 * for sample from where it starts), then reports each tone that sounds in it, in the take's seconds (cut to the take),
 * its pitch every 5 ms.
 */
final class TestDetector implements TGNoteDetector {

	private static final double HOP = 0.005;

	private final Supplier<PlayerTones> played;

	TestDetector(Supplier<PlayerTones> played) {
		this.played = played;
	}

	public List<TGPlayedNote> detect(float[] samples, int sampleRate) {
		PlayerTones tones = this.played.get();
		long at = where(tones, samples);
		List<TGPlayedNote> notes = new ArrayList<TGPlayedNote>();
		for (PlayerTones.Tone tone : tones.tones()) {
			long start = Math.max(tone.start(), at);
			long end = Math.min(tone.end(), at + samples.length);
			if (at != Long.MIN_VALUE && start < end) {
				notes.add(note(tone, start - at, end - at, (start - tone.start()) / (double) sampleRate, sampleRate));
			}
		}
		notes.sort((a, b) -> Double.compare(a.getStart(), b.getStart()));
		return notes;
	}

	// from the take's sample to the other, its pitch every hop from where the take hears it start
	private static TGPlayedNote note(PlayerTones.Tone tone, long start, long end, double into, int sampleRate) {
		double seconds = (end - start) / (double) sampleRate;
		double[] cents = new double[Math.max(1, (int) Math.ceil(seconds / HOP))];
		for (int hop = 0; hop < cents.length; hop++) {
			cents[hop] = tone.cents(into + hop * HOP);
		}
		return new TGPlayedNote(start / (double) sampleRate, end / (double) sampleRate, cents);
	}

	// the sample of the device's clock the take's first sample is, or Long.MIN_VALUE when it holds nothing played: its
	// first sound must be in a tone, and from there every sample must match
	private static long where(PlayerTones tones, float[] samples) {
		int first = 0;
		while (first < samples.length && samples[first] == 0) {
			first++;
		}
		for (PlayerTones.Tone tone : (first < samples.length ? tones.tones() : new ArrayList<PlayerTones.Tone>())) {
			for (long clock = tone.start(); clock < tone.end(); clock++) {
				if ((float) tones.at(clock) == samples[first] && matches(tones, samples, clock - first)) {
					return clock - first;
				}
			}
		}
		return Long.MIN_VALUE;
	}

	private static boolean matches(PlayerTones tones, float[] samples, long at) {
		for (int sample = 0; sample < samples.length; sample++) {
			if ((float) tones.at(at + sample) != samples[sample]) {
				return false;
			}
		}
		return true;
	}
}
