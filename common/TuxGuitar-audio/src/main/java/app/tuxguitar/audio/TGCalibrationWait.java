package app.tuxguitar.audio;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;

/**
 * How a calibration waits for the audio device's clock.
 */
interface TGCalibrationWait {

	// until the device has delivered its input up to the frame: true; false when stopped before, or when the device
	// delivers nothing more
	boolean until(TGLiveDevice device, long frame, BooleanSupplier stopped);

	// in real time; a device that delivers nothing for so many milliseconds has stopped
	static TGCalibrationWait looking(long stallMilliseconds) {
		return (device, frame, stopped) -> {
			long seen = device.getClock();
			long since = System.nanoTime();
			while (seen < frame) {
				LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(5));
				long clock = device.getClock();
				since = (clock != seen ? System.nanoTime() : since);
				seen = clock;
				if (stopped.getAsBoolean() || System.nanoTime() - since > TimeUnit.MILLISECONDS.toNanos(stallMilliseconds)) {
					return false;
				}
			}
			return !stopped.getAsBoolean();
		};
	}
}
