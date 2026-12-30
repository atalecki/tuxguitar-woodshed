package app.tuxguitar.audio;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import app.tuxguitar.audio.TGCalibrationDevice.TGCalibrationStopped;

/**
 * One play-along: steady clicks, a few to give the tempo and then those the player hits the strings on. Each hit is
 * listened for on every input channel, over the beat around where it is to arrive by the latencies the device reports:
 * how far off it is, is what it asks the recording offset to be. A hit more than half a beat late counts for the next
 * click: the first one is missing then and one follows the last click, and nothing is found.
 */
final class TGPlayAlongRun {

	// the clicks to hit, after those that give the tempo
	static final int CLICKS = 16;
	private static final int COUNT_IN = 4;
	// seconds from click to click
	private static final double BEAT = 0.75;
	// dBFS
	private static final double LEVEL = -10;
	// a hit is so many times louder than the noise (18 dB), and at least so loud (-50 dBFS)
	private static final double ABOVE_NOISE = 8;
	private static final double LEAST = 0.00316;
	// so many of the hits must be heard, and so many of them be so many seconds from the middle one at most
	private static final int ENOUGH = 12;
	private static final int AGREEING = 10;
	private static final double CLOSE = 0.03;

	private final TGCalibrationDevice device;
	private final int beat;
	// of each input channel, channel 1 first
	private final List<Hits> channels;

	TGPlayAlongRun(TGCalibrationDevice device) {
		this.device = device;
		this.beat = device.frames(BEAT);
		this.channels = IntStream.rangeClosed(1, device.getInputChannels()).mapToObj(Hits::new).collect(Collectors.toList());
	}

	// told each hit heard
	void play(Runnable heard) throws TGCalibrationStopped {
		double[] settled = this.device.settle();
		long start = this.device.play(this.clicks());
		long first = start + COUNT_IN * this.beat + this.device.getReportedDelay() - this.beat / 2;
		this.device.waitUntil(first);
		// strings may ring on from before: what fades while the tempo is given is no noise
		double[] noise = this.device.quietest(settled, start, first);
		// the beat after the last click too
		for (int click = 0; click <= CLICKS; click++) {
			long from = first + click * (long) this.beat;
			this.device.waitUntil(from + this.beat);
			if (this.listen(click, from, noise) && click < CLICKS) {
				heard.run();
			}
		}
	}

	private float[] clicks() {
		float[] click = new TGCalibrationClick(this.device.getSampleRate()).at(LEVEL);
		float[] clicks = new float[(COUNT_IN + CLICKS) * this.beat];
		for (int at = 0; at < clicks.length; at += this.beat) {
			System.arraycopy(click, 0, clicks, at, click.length);
		}
		return clicks;
	}

	// whether a hit was heard over the beat from there, the one around that click, on any channel
	private boolean listen(int click, long from, double[] noise) {
		boolean heard = false;
		for (Hits hits : this.channels) {
			double least = Math.max(LEAST, ABOVE_NOISE * noise[hits.channel - 1]);
			Optional<TGPlayedHit> hit = TGPlayedHit.find(this.device.capture(hits.channel, from, this.beat), least, this.device.getSampleRate());
			hit.ifPresent(found -> hits.add(click, found.getAt() - this.beat / 2, found.getLevel()));
			heard |= hit.isPresent();
		}
		return heard;
	}

	// by the hits on the channel that heard them loudest; before: the recording offset takes had
	TGCalibrationFinding find(int before) {
		return this.channels.stream().max(Comparator.comparingDouble(hits -> hits.loudness)).map(hits -> this.find(hits, before)).get();
	}

	private TGCalibrationFinding find(Hits hits, int before) {
		if (hits.offsets.size() < ENOUGH) {
			return TGCalibrationFinding.nothing(TGCalibrationFinding.Problem.TOO_FEW_HITS);
		}
		int offset = middle(hits.offsets);
		List<Integer> off = hits.offsets.stream().map(each -> Math.abs(each - offset)).collect(Collectors.toList());
		if (off.stream().filter(each -> each <= this.device.frames(CLOSE)).count() < AGREEING) {
			return TGCalibrationFinding.nothing(TGCalibrationFinding.Problem.UNEVEN_HITS);
		}
		if (hits.mayBeLate()) {
			return TGCalibrationFinding.nothing(TGCalibrationFinding.Problem.LATE_HITS);
		}
		return TGCalibrationFinding.played(new TGCalibrationFinding.Heard(hits.channel, hits.offsets.size(), this.device.getSampleRate()), offset, before, middle(off));
	}

	// halfway between the two in the middle of an even number
	private static int middle(List<Integer> values) {
		List<Integer> sorted = values.stream().sorted().collect(Collectors.toList());
		return (int) Math.round((sorted.get((sorted.size() - 1) / 2) + sorted.get(sorted.size() / 2)) / 2.0);
	}

	/** The hits heard on an input channel: the offset each asks for, in frames, and how loud they were together. */
	private static final class Hits {
		private final int channel;
		private final List<Integer> offsets = new ArrayList<Integer>();
		private double loudness;
		private boolean first;
		private boolean afterLast;

		Hits(int channel) {
			this.channel = channel;
		}

		// one after the last click is no hit asked for
		void add(int click, int offset, double level) {
			if (click == CLICKS) {
				this.afterLast = true;
				return;
			}
			this.first |= (click == 0);
			this.offsets.add(offset);
			this.loudness += level;
		}

		// whether each may be that of the click before
		boolean mayBeLate() {
			return this.afterLast && !this.first;
		}
	}
}
