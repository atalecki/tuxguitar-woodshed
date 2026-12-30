package app.tuxguitar.audio;

import java.util.Arrays;
import java.util.function.BooleanSupplier;
import java.util.stream.IntStream;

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
	int getReportedRoundTrip() {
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
		return this.noise(end - this.frames(NOISE));
	}

	private double[] noise(long from) {
		return IntStream.rangeClosed(1, this.getInputChannels()).mapToDouble(channel -> loudness(this.capture(channel, from, this.frames(NOISE)))).toArray();
	}

	// each input channel's noise where it was least: that taken before, or any between the two frames
	double[] quietest(double[] before, long from, long to) {
		double[] least = before.clone();
		int count = this.frames(NOISE);
		for (long at = from; at + count <= to; at += count) {
			double[] noise = this.noise(at);
			Arrays.setAll(least, c -> Math.min(least[c], noise[c]));
		}
		return least;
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
