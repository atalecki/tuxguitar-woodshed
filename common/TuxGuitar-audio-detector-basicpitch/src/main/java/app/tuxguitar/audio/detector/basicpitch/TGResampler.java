package app.tuxguitar.audio.detector.basicpitch;

/**
 * Band-limited resampling of a mono signal from one rate to another (Smith's band-limited interpolation): each output
 * sample is the input filtered by a Kaiser-windowed sinc low-pass centred on where it falls, scaled to the lower of the
 * two rates' Nyquist frequencies, so what the lower rate cannot hold is filtered out rather than folded back
 * (anti-aliased). 64 zero crossings, the pass band to 94.76% of that Nyquist frequency, a Kaiser beta of 14.77 (about
 * 145 dB stop band): the parameters of resampy's kaiser_best. The output holds ceil(length × to ÷ from) samples.
 */
final class TGResampler {

	static final int ZERO_CROSSINGS = 64;
	static final double ROLLOFF = 0.9475937167399596;
	static final double BETA = 14.769656459379492;
	// the filter's table: this many values per zero crossing, read in between by straight lines
	private static final int PRECISION = 512;
	private static final double[] FILTER = filter();

	private TGResampler() {
	}

	// the filter's right half, from 0 to ZERO_CROSSINGS
	private static double[] filter() {
		double[] filter = new double[ZERO_CROSSINGS * PRECISION + 1];
		for (int index = 0; index < filter.length; index++) {
			double t = index / (double) PRECISION;
			filter[index] = ROLLOFF * sinc(ROLLOFF * t) * kaiser(t / ZERO_CROSSINGS);
		}
		return filter;
	}

	static double sinc(double t) {
		return (t == 0 ? 1 : Math.sin(Math.PI * t) / (Math.PI * t));
	}

	// the Kaiser window at u (from -1 to 1), none beyond
	static double kaiser(double u) {
		return (Math.abs(u) > 1 ? 0 : bessel(BETA * Math.sqrt(1 - u * u)) / bessel(BETA));
	}

	// the modified Bessel function of the first kind, order 0 (its series, to double precision)
	static double bessel(double x) {
		double sum = 1;
		double term = 1;
		for (int k = 1; term > sum * 1e-17; k++) {
			term *= (x / (2 * k)) * (x / (2 * k));
			sum += term;
		}
		return sum;
	}

	// the filter at t zero crossings from its centre (none from ZERO_CROSSINGS on)
	static double at(double t) {
		double position = Math.abs(t) * PRECISION;
		int index = (int) position;
		return (index >= FILTER.length - 1 ? 0 : FILTER[index] + (FILTER[index + 1] - FILTER[index]) * (position - index));
	}

	static float[] resample(float[] input, int from, int to) {
		if (from == to) {
			return input.clone();
		}
		float[] output = new float[(int) Math.ceil(input.length * (double) to / from)];
		double scale = Math.min(1.0, to / (double) from);
		for (int index = 0; index < output.length; index++) {
			output[index] = (float) sample(input, index * (double) from / to, scale);
		}
		return output;
	}

	// the input at the position (in input samples), low-passed at scale times its Nyquist frequency
	static double sample(float[] input, double position, double scale) {
		double reach = ZERO_CROSSINGS / scale;
		int first = Math.max(0, (int) Math.ceil(position - reach));
		int last = Math.min(input.length - 1, (int) Math.floor(position + reach));
		double sum = 0;
		for (int index = first; index <= last; index++) {
			sum += input[index] * at((position - index) * scale);
		}
		return sum * scale;
	}
}
