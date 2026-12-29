package app.tuxguitar.audio;

/**
 * What the audio device sounds during a calibration, instead of the TuxGuitar Synthesizer: each click asked for, on both
 * sides, from the next block on, and silence. Each opening of the device has its own, as its clock starts again.
 */
final class TGCalibrationPlayer implements TGLiveDevice.Source {

	private static final long NOT_STARTED = -1;

	// the one asked for last: replaced by the measuring thread only
	private volatile Click click = new Click(new float[0]);

	void play(float[] samples) {
		this.click = new Click(samples);
	}

	// whether the click asked for last has started
	boolean hasStarted() {
		return this.click.start != NOT_STARTED;
	}

	// the frame of the device's clock it started at
	long getStart() {
		return this.click.start;
	}

	// on the device's thread, which waits for no other
	public void fill(long clock, float[][] block) {
		Click click = this.click;
		if (click.start == NOT_STARTED) {
			click.start = clock;
		}
		for (int i = 0; i < block[0].length; i++) {
			long at = clock + i - click.start;
			float sample = (at < click.samples.length ? click.samples[(int) at] : 0f);
			block[0][i] = sample;
			block[1][i] = sample;
		}
	}

	/** A click asked for, and where it started. */
	private static final class Click {
		private final float[] samples;
		// written by the device's thread only
		private volatile long start = NOT_STARTED;

		Click(float[] samples) {
			this.samples = samples;
		}
	}
}
