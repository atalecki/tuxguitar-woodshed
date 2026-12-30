package app.tuxguitar.audio;

import java.util.function.BooleanSupplier;

/**
 * One opening of the audio device as a calibration has it to itself: it plays what the calibration asks for, and is
 * waited for by its own clock. Every wait ends the measure (TGCalibrationStopped) once that, or the device, was stopped.
 */
final class TGCalibrationDevice {

	// seconds: silence before the first click, the last part of it measured as noise
	private static final double SETTLE = 0.5;
	private static final double NOISE = 0.25;

	private final TGLiveDevice device;
	private final TGCalibrationPlayer player;
	private final TGCalibrationWait wait;
	private final BooleanSupplier stopped;

	TGCalibrationDevice(TGLiveDevice device, TGCalibrationPlayer player, TGCalibrationWait wait, BooleanSupplier stopped) {
		this.device = device;
		this.player = player;
		this.wait = wait;
		this.stopped = stopped;
	}

	int getSampleRate() {
		return this.device.getSampleRate();
	}

	int getInputChannels() {
		return this.device.getInputChannels();
	}

	int frames(double seconds) {
		return (int) (seconds * this.getSampleRate());
	}

	// what the device says a sound takes from the output's clock to the input's, in frames
	int getReportedDelay() {
		return this.device.getInputLatency() + this.device.getOutputLatency();
	}

	void waitUntil(long frame) throws TGCalibrationStopped {
		if (!this.wait.until(this.device, frame, this.stopped)) {
			throw new TGCalibrationStopped();
		}
	}

	// waits for silence, then takes each input channel's noise (RMS), channel 1 first
	double[] settle() throws TGCalibrationStopped {
		long end = this.device.getClock() + this.frames(SETTLE);
		this.waitUntil(end);
		int count = this.frames(NOISE);
		double[] noise = new double[this.getInputChannels()];
		for (int c = 0; c < noise.length; c++) {
			noise[c] = loudness(this.capture(c + 1, end - count, count));
		}
		return noise;
	}

	// RMS
	private static double loudness(float[] samples) {
		double energy = 0;
		for (float sample : samples) {
			energy += sample * (double) sample;
		}
		return Math.sqrt(energy / samples.length);
	}

	// plays the samples: the frame of the device's clock they start at
	long play(float[] samples) throws TGCalibrationStopped {
		this.player.play(samples);
		while (!this.player.hasStarted()) {
			this.waitUntil(this.device.getClock() + 1);
		}
		return this.player.getStart();
	}

	float[] capture(int channel, long from, int count) {
		return this.device.capture(channel, from, count);
	}

	/** The calibration was stopped, or the audio device was. */
	static final class TGCalibrationStopped extends Exception {
		private static final long serialVersionUID = 1L;
	}
}
