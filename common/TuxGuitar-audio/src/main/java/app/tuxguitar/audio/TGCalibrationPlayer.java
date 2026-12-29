package app.tuxguitar.audio;

/**
 * What the audio device sounds during a calibration, instead of the TuxGuitar Synthesizer: each click asked for, on both
 * sides, from the next block on, and silence. Each opening of the device has its own, as its clock starts again.
 */
final class TGCalibrationPlayer implements TGLiveDevice.Source {

	private static final long NOT_STARTED = -1;

	private float[] click = new float[0];
	private long start = NOT_STARTED;

	synchronized void play(float[] click) {
		this.click = click;
		this.start = NOT_STARTED;
	}

	// whether the click asked for last has started
	synchronized boolean hasStarted() {
		return this.start != NOT_STARTED;
	}

	// the frame of the device's clock it started at
	synchronized long getStart() {
		return this.start;
	}

	// on the device's thread
	public synchronized void fill(long clock, float[][] block) {
		if (this.start == NOT_STARTED) {
			this.start = clock;
		}
		for (int i = 0; i < block[0].length; i++) {
			long at = clock + i - this.start;
			float sample = (at < this.click.length ? this.click[(int) at] : 0f);
			block[0][i] = sample;
			block[1][i] = sample;
		}
	}
}
