package app.tuxguitar.audio;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.Collectors;

import app.tuxguitar.audio.TGCalibrationDevice.TGCalibrationStopped;

/**
 * One opening of the audio device measured by the clicks' echo: clicks played one at a time, each listened for on the input channels until
 * it is heard, or for a second. How long each took is counted in frames from where the output's clock played it to where
 * the input's delivered it: the device's real round trip.
 */
final class TGEchoRun {

	static final int CLICKS = 8;
	// how loud a click is at first, by how much it gets louder, and at most (dBFS)
	private static final double QUIETEST = -40;
	private static final double STEP = 6;
	private static final double LOUDEST = -10;
	// a click is heard so many times louder than the noise (12 dB), taken as at least so loud (-78 dBFS)
	private static final double ABOVE_NOISE = 4;
	private static final double LEAST_NOISE = 0.000125;
	// so many clicks must take the same time, give or take so many seconds
	private static final int AGREEING = 6;
	static final double SAME = 0.001;
	// seconds: how long a click is listened for; silence after one heard
	private static final double LISTEN = 1;
	private static final double AFTER = 0.2;
	// frames between two looks for a click
	private static final int LOOK = 8 * TGBlocks.FRAMES;

	private final TGCalibrationDevice device;
	private final TGCalibrationClick click;
	// how loud a click must be on each input channel, channel 1 first
	private double[] least;
	private double level = QUIETEST;
	// frames each click counted took, of those heard
	private final List<Integer> delays = new ArrayList<Integer>();

	TGEchoRun(TGCalibrationDevice device) {
		this.device = device;
		this.click = new TGCalibrationClick(device.getSampleRate());
	}

	// waits for silence, then takes how loud a click must be over each input channel's noise
	void settle() throws TGCalibrationStopped {
		this.least = Arrays.stream(this.device.settle()).map(noise -> ABOVE_NOISE * Math.max(LEAST_NOISE, noise)).toArray();
	}

	// clicks louder and louder until one is heard: the input channel it is loudest on; none when the loudest is not heard
	OptionalInt findChannel() throws TGCalibrationStopped {
		for (this.level = QUIETEST; ; this.level += STEP) {
			Optional<Echo> heard = this.play(1, this.least.length);
			if (heard.isPresent()) {
				return OptionalInt.of(heard.get().channel);
			}
			if (this.level >= LOUDEST) {
				return OptionalInt.empty();
			}
		}
	}

	double getLevel() {
		return this.level;
	}

	// as loud as another run found
	void setLevel(double level) {
		this.level = level;
	}

	// the clicks counted, listened for on the channel; told each one heard
	void count(int channel, Runnable heard) throws TGCalibrationStopped {
		for (int i = 0; i < CLICKS; i++) {
			this.play(channel, channel).ifPresent(echo -> {
				this.delays.add(echo.delay);
				heard.run();
			});
		}
	}

	int countHeard() {
		return this.delays.size();
	}

	int getSampleRate() {
		return this.device.getSampleRate();
	}

	// the recording offset the clicks ask for: what they took over the latencies the device reports; none when too few
	// took the same time
	Optional<Integer> getOffset() {
		return this.getDelay().map(delay -> delay - this.device.getReportedRoundTrip());
	}

	// why it asks for none
	TGCalibrationFinding.Problem getProblem() {
		return (this.countHeard() < AGREEING ? TGCalibrationFinding.Problem.TOO_FEW : TGCalibrationFinding.Problem.DISAGREEING);
	}

	// frames the clicks took: those that took the same time as the middle one
	private Optional<Integer> getDelay() {
		List<Integer> sorted = new ArrayList<Integer>(this.delays);
		Collections.sort(sorted);
		List<Integer> agreeing = sorted.stream().filter(delay -> Math.abs(delay - sorted.get(sorted.size() / 2)) <= this.device.frames(SAME)).collect(Collectors.toList());
		return (agreeing.size() < AGREEING ? Optional.empty() : Optional.of(agreeing.get(agreeing.size() / 2)));
	}

	// one click played, and heard on one of the channels, first to last
	private Optional<Echo> play(int first, int last) throws TGCalibrationStopped {
		long start = this.device.play(this.click.at(this.level));
		int listened = this.device.frames(LISTEN) + this.click.length();
		Optional<Echo> heard = Optional.empty();
		for (int count = LOOK; !heard.isPresent() && count < listened + LOOK; count += LOOK) {
			this.device.waitUntil(start + count);
			heard = this.listen(start, Math.min(count, listened), first, last);
		}
		if (heard.isPresent()) {
			// it may have been heard in part only, where the look ended: listened to again, and what follows it let pass
			int count = heard.get().delay + this.click.length() + this.device.frames(AFTER);
			this.device.waitUntil(start + count);
			heard = this.listen(start, count, first, last);
		}
		return heard;
	}

	private Optional<Echo> listen(long start, int count, int first, int last) {
		Echo loudest = null;
		for (int channel = first; channel <= last; channel++) {
			Optional<TGCalibrationClick.Heard> heard = this.click.find(this.device.capture(channel, start, count), this.least[channel - 1]);
			if (heard.isPresent() && (loudest == null || heard.get().getLevel() > loudest.level)) {
				loudest = new Echo(channel, heard.get().getAt(), heard.get().getLevel());
			}
		}
		return Optional.ofNullable(loudest);
	}

	/** A click heard: on which channel, how many frames after it was played, how loud. */
	private static final class Echo {
		private final int channel;
		private final int delay;
		private final double level;

		Echo(int channel, int delay, double level) {
			this.channel = channel;
			this.delay = delay;
			this.level = level;
		}
	}
}
