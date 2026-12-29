package app.tuxguitar.audio;

import java.util.ArrayList;
import java.util.List;

import app.tuxguitar.util.TGContext;

/**
 * A calibration run headless: the live audio on a double of the native backend with the cable on it, its blocks run as
 * the calibration waits for them, faster than real time.
 */
public final class CalibrationRig {

	// silence at least this long parts two clicks
	private static final int APART = 512;

	private final TestBackend backend;
	private final TGLiveAudio audio;
	private final TGCalibration calibration;
	// every stream the backend ran
	private final List<TestBackend.Stream> streams = new ArrayList<TestBackend.Stream>();

	// reporting: the device whose latencies are reported
	public CalibrationRig(TGContext context, Cable cable, TGAudioDevice reporting) {
		this.backend = new TestBackend(cable, reporting::getInputLatency, reporting::getOutputLatency);
		this.audio = TGLiveAudio.getInstance(context);
		this.audio.use(this.backend);
		cable.hangOn(this.backend);
		this.calibration = TGCalibration.getInstance(context);
		this.calibration.setWait((device, clock, stopped) -> {
			while (device.getClock() < clock && !stopped.getAsBoolean() && this.backend.getStream().isRunning()) {
				this.run(1);
			}
			return !stopped.getAsBoolean() && device.getClock() >= clock;
		});
	}

	// on so many input channels
	public void open(int inputChannels) {
		this.audio.open(new TGAudioSettings("", "", "", inputChannels));
	}

	// the session's device is the live one again, as in the app
	public void giveToSession(TGAudioSession session) {
		this.audio.getDevice().ifPresent(session::setDevice);
	}

	public void run(int blocks) {
		if (!this.streams.contains(this.backend.getStream())) {
			this.streams.add(this.backend.getStream());
		}
		this.backend.getStream().run(blocks);
	}

	public TestBackend getBackend() {
		return this.backend;
	}

	public TGCalibration getCalibration() {
		return this.calibration;
	}

	// the clicks each stream sounded on the left, parted by silence
	public int countClicks() {
		return this.streams.stream().mapToInt(stream -> clicks(stream.getPlayed()[0])).sum();
	}

	private static int clicks(float[] samples) {
		int clicks = 0;
		int silent = APART;
		for (float sample : samples) {
			clicks += (sample != 0 && silent >= APART ? 1 : 0);
			silent = (sample != 0 ? 0 : silent + 1);
		}
		return clicks;
	}

	// the highest sample sounded, in dBFS
	public double getLoudest() {
		return 20 * Math.log10(this.streams.stream().map(stream -> stream.getPlayed()[0]).mapToDouble(left -> Meters.peak(left, 0, left.length)).max().orElse(0));
	}
}
