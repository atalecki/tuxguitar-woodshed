package app.tuxguitar.audio.features;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import app.tuxguitar.audio.scoring.TGExpectedNote;
import app.tuxguitar.audio.scoring.TGPlayedNote;

/**
 * How well a note detector heard a take whose expected notes are known (a measurement, not a verdict): each expected
 * note matched with the closest played note at its semitone (after taking away a known shift in cents) starting within
 * 50 ms (mir_eval's onset tolerance), each played note matched once; recall (expected notes matched), precision (played
 * notes matched), and of the matches the onset error in ms and the pitch error in cents (the played note's median less
 * the expected pitch and the shift).
 */
final class DetectorAccuracy {

	static final double ONSET_TOLERANCE = 0.050;

	private final List<double[]> matches = new ArrayList<double[]>();
	private final int expected;
	private final int played;

	DetectorAccuracy(List<TGExpectedNote> expected, List<TGPlayedNote> played, double shift) {
		this.expected = expected.size();
		this.played = played.size();
		List<TGPlayedNote> left = new ArrayList<TGPlayedNote>(played);
		expected.forEach(note -> this.match(note, left, shift));
	}

	private void match(TGExpectedNote note, List<TGPlayedNote> left, double shift) {
		left.stream().filter(heard -> Math.round((heard.getPitch() - shift) / 100) == Math.round(note.getCents() / 100.0))
			.filter(heard -> Math.abs(heard.getStart() - note.getStart()) <= ONSET_TOLERANCE)
			.min((a, b) -> Double.compare(Math.abs(a.getStart() - note.getStart()), Math.abs(b.getStart() - note.getStart())))
			.ifPresent(heard -> {
				left.remove(heard);
				this.matches.add(new double[] {1000 * (heard.getStart() - note.getStart()), heard.getPitch() - shift - note.getCents()});
			});
	}

	private double[] column(int index) {
		return this.matches.stream().mapToDouble(match -> match[index]).toArray();
	}

	// "recall 12/12, precision 12/13; onset ms mean +4.1 median +3.0 max |9.8|; cents mean -1.2 median |0.0| max |33.3|"
	String read() {
		double[] onsets = column(0);
		double[] cents = column(1);
		return String.format(Locale.ROOT, "recall %d/%d, precision %d/%d; onset ms mean %+.1f median %+.1f max |%.1f|; cents mean %+.1f median |%.1f| max |%.1f|",
			this.matches.size(), this.expected, this.matches.size(), this.played, mean(onsets), median(onsets), largest(onsets), mean(cents), median(absolute(cents)), largest(cents));
	}

	static double mean(double[] values) {
		return Arrays.stream(values).average().orElse(Double.NaN);
	}

	// the middle value (the mean of the two middle ones of an even count); none of none
	static double median(double[] values) {
		double[] sorted = values.clone();
		Arrays.sort(sorted);
		return (sorted.length == 0 ? Double.NaN : (sorted[(sorted.length - 1) / 2] + sorted[sorted.length / 2]) / 2);
	}

	static double[] absolute(double[] values) {
		return Arrays.stream(values).map(Math::abs).toArray();
	}

	static double largest(double[] values) {
		return Arrays.stream(values).map(Math::abs).max().orElse(Double.NaN);
	}
}
