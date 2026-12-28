package app.tuxguitar.audio.scoring;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The fine pitch of contour notes (the README's "Fine pitch"): a note the note detector pitched only by its contour (a
 * third of a semitone a step) is read again from the take's own samples, at the take's rate, by YIN (de Cheveigné and
 * Kawahara, 2002): at each moment the contour gives, the cumulative mean normalised difference of WINDOW seconds of
 * samples around it, its lowest dip among the lags within REACH cents of the contour there, read between lags by a
 * parabola. A note is read only while it sounds alone: until half a window before another played note starts (a string
 * rings on into the next note). A moment read locks when that dip is below LOCK and lower than the lags beside it; any
 * other moment takes the pitch of the nearest that locked. A note keeps the contour's pitch when two or more expected
 * notes sound at once while it sounds alone (a chord, notes let ring together: YIN hears one pitch), or when fewer than
 * half the moments read lock (or none can be read). A pure function.
 */
public final class TGFinePitch {

	static final double WINDOW = 0.030;
	static final double LOCK = 0.15;
	static final double REACH = 100;
	// expected notes sound at once when they overlap by more than this, in seconds (one after the other, rounding may
	// overlap them by a hair)
	static final double AT_ONCE = 0.001;

	private final float[] samples;
	private final int rate;

	private TGFinePitch(float[] samples, int rate) {
		this.samples = samples;
		this.rate = rate;
	}

	// the played notes, each contour note read finely unless it keeps the contour
	public static List<TGPlayedNote> refine(float[] samples, int rate, List<TGExpectedNote> expected, List<TGPlayedNote> played) {
		TGFinePitch fine = new TGFinePitch(samples, rate);
		return played.stream().map(note -> fine.refine(note, expected, alone(played, note))).collect(Collectors.toList());
	}

	// the moment until which the note sounds alone: when the first played note to start after it, while it sounds, starts
	static double alone(List<TGPlayedNote> played, TGPlayedNote note) {
		return played.stream().mapToDouble(TGPlayedNote::getStart).filter(start -> start > note.getStart() && start < note.getEnd()).min().orElse(note.getEnd());
	}

	// whether two or more expected notes sound at once (overlap by more than AT_ONCE) between the moments
	static boolean atOnce(List<TGExpectedNote> expected, double from, double to) {
		List<TGExpectedNote> during = expected.stream().filter(sounding -> overlap(sounding, from, to)).collect(Collectors.toList());
		return during.stream().anyMatch(one -> during.stream().anyMatch(other -> other != one && overlap(other, one.getStart() + AT_ONCE, one.getStart() + one.getLength() - AT_ONCE)));
	}

	// whether the expected note sounds between the moments
	private static boolean overlap(TGExpectedNote note, double from, double to) {
		return note.getStart() < to && from < note.getStart() + note.getLength();
	}

	// a contour note read finely, unless two or more expected notes sound at once while it sounds alone (until the moment
	// given); any other note as it is
	private TGPlayedNote refine(TGPlayedNote note, List<TGExpectedNote> expected, double until) {
		return (note.isContour() && !atOnce(expected, note.getStart(), until) ? this.refine(note, until) : note);
	}

	// the note read finely, moment by moment, until the moment given; as it is when fewer than half the moments read lock
	private TGPlayedNote refine(TGPlayedNote note, double until) {
		double[] contour = note.getCents();
		double step = note.getHeld() / contour.length;
		int read = (int) Math.ceil((until - WINDOW / 2 - note.getStart()) / step);
		double[] fine = IntStream.range(0, contour.length).mapToDouble(moment -> (moment < read ? this.at(note.getStart() + moment * step, contour[moment]) : Double.NaN)).toArray();
		long locked = IntStream.range(0, fine.length).filter(moment -> !Double.isNaN(fine[moment])).count();
		return (locked * 2 >= Math.max(read, 1) ? note.withPitch(filled(fine)) : note);
	}

	// each moment that did not lock (NaN) takes the pitch of the nearest that did (the earlier of two as near)
	static double[] filled(double[] fine) {
		return IntStream.range(0, fine.length).mapToDouble(moment -> fine[nearestLocked(fine, moment)]).toArray();
	}

	private static int nearestLocked(double[] fine, int moment) {
		return IntStream.range(0, fine.length).filter(other -> !Double.isNaN(fine[other])).boxed()
			.min((a, b) -> Integer.compare(Math.abs(a - moment), Math.abs(b - moment))).get();
	}

	// the pitch in cents at the moment, by YIN within REACH of the contour's; NaN when it does not lock (or the take is
	// too short to hold a window and the longest lag)
	double at(double moment, double cents) {
		int shortest = (int) Math.floor(this.rate / frequency(cents + REACH));
		int longest = (int) Math.ceil(this.rate / frequency(cents - REACH));
		int window = (int) Math.round(WINDOW * this.rate);
		int from = Math.max(0, Math.min(this.samples.length - window - longest - 1, (int) Math.round(moment * this.rate) - window / 2));
		if (from + window + longest + 1 > this.samples.length) {
			return Double.NaN;
		}
		double[] dips = this.normalised(from, window, longest + 1);
		int best = IntStream.rangeClosed(shortest, longest).boxed().min((a, b) -> Double.compare(dips[a], dips[b])).get();
		return (locks(dips, best, shortest, longest) ? cents(this.rate / between(best, dips[best - 1], dips[best], dips[best + 1])) : Double.NaN);
	}

	// below LOCK, inside the lags looked at, and lower than the lags beside it
	static boolean locks(double[] dips, int best, int shortest, int longest) {
		return best > shortest && best < longest && dips[best] < LOCK && dips[best] < dips[best - 1] && dips[best] < dips[best + 1];
	}

	// YIN's cumulative mean normalised difference of the window from the sample given, for each lag from 0 (1) to the
	// longest given; a silent window's is 1 throughout
	double[] normalised(int from, int window, int longest) {
		double[] dips = new double[longest + 1];
		dips[0] = 1;
		double sum = 0;
		for (int lag = 1; lag <= longest; lag++) {
			double difference = this.difference(from, window, lag);
			sum += difference;
			dips[lag] = (sum > 0 ? difference * lag / sum : 1);
		}
		return dips;
	}

	private double difference(int from, int window, int lag) {
		double difference = 0;
		for (int index = from; index < from + window; index++) {
			double step = this.samples[index] - this.samples[index + lag];
			difference += step * step;
		}
		return difference;
	}

	// the lowest point of the parabola through the dips at the lag before, the lag and the lag after
	static double between(int lag, double before, double at, double after) {
		return lag + 0.5 * (before - after) / (before - 2 * at + after);
	}

	static double frequency(double cents) {
		return 440 * Math.pow(2, (cents - 6900) / 1200);
	}

	static double cents(double frequency) {
		return 6900 + 1200 * Math.log(frequency / 440) / Math.log(2);
	}
}
