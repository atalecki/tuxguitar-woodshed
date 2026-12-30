package app.tuxguitar.audio;

import java.util.OptionalInt;
import java.util.Random;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;

/**
 * A player who hits muted strings along with a play-along calibration's clicks, over what else is played on the inputs:
 * the first one hit is the one after those that give the tempo. Each hit arrives as late as the audio device takes, and as the player is.
 */
public final class Strummer implements TGAudioDevice {

	private static final int RATE = 44100;
	private static final int BEAT = (int) (RATE * TGPlayAlongRun.BEAT);
	// one more than asked for: who plays along does not stop at once
	private static final int HITS = TGPlayAlongRun.CLICKS + 1;
	private static final float[] HIT = hit();
	// how loud strings ring on
	private static final float RINGING = 0.1f;

	private final TGAudioDevice played;
	private final IntSupplier late;
	private TestBackend backend;
	private int channel;
	// how many of the clicks that give the tempo are hit too
	private int early;
	private double others;
	private long ringsUntil;
	private IntFunction<OptionalInt> lateness = click -> OptionalInt.empty();
	// where the clicks sounded last start, as far as looked
	private TestBackend.Stream stream;
	private long looked;
	private long sounded;
	private long start;

	public Strummer(TGAudioDevice played, IntSupplier late) {
		this.played = played;
		this.late = late;
	}

	// a burst of noise that dies away within a tenth of a second, loudest where it starts
	private static float[] hit() {
		Random random = new Random(7);
		float[] samples = new float[RATE / 10];
		for (int i = 0; i < samples.length; i++) {
			samples[i] = (float) (0.3 * Math.exp(-i / (0.01 * RATE)) * (i == 0 ? 1 : 2 * random.nextDouble() - 1));
		}
		return samples;
	}

	public void hangOn(CalibrationRig rig) {
		this.backend = rig.getBackend();
	}

	// lateness: samples after each click, the first one hit being 0; none where it is missed
	public void strum(int channel, IntFunction<OptionalInt> lateness) {
		this.channel = channel;
		this.lateness = lateness;
	}

	// the last clicks that give the tempo are hit too, so many of them
	void startEarly(int clicks) {
		this.early = clicks;
	}

	// how much of each hit the other input channels hear
	void reachOthers(double gain) {
		this.others = gain;
	}

	// strings still sounding on every input channel, up to that frame of the device's clock
	void ringOn(long until) {
		this.ringsUntil = until;
	}

	public int getSampleRate() {
		return this.played.getSampleRate();
	}

	public float[] capture(int inputChannel, long from, int count) {
		float[] samples = this.played.capture(inputChannel, from, count);
		for (int i = 0; i < count && from + i < this.ringsUntil; i++) {
			samples[i] += RINGING;
		}
		this.look(from + count);
		for (int click = -this.early; click < HITS; click++) {
			this.add(samples, from, click, inputChannel == this.channel ? 1 : this.others);
		}
		return samples;
	}

	private void add(float[] samples, long from, int click, double gain) {
		OptionalInt lateness = this.lateness.apply(click);
		if (this.start >= 0 && lateness.isPresent()) {
			long at = this.start + (TGPlayAlongRun.COUNT_IN + click) * (long) BEAT + this.late.getAsInt() + lateness.getAsInt();
			for (long i = Math.max(at, from); i < Math.min(at + HIT.length, from + samples.length); i++) {
				samples[(int) (i - from)] += (float) (gain * HIT[(int) (i - at)]);
			}
		}
	}

	// a click after more than a beat of silence starts new ones
	private void look(long to) {
		if (this.stream != this.backend.getStream()) {
			this.stream = this.backend.getStream();
			this.looked = 0;
			this.sounded = -3 * BEAT;
			this.start = -1;
		}
		for (; this.looked < this.stream.countPlayed() && this.looked < to; this.looked++) {
			if (this.stream.playedAt(0, this.looked) != 0) {
				this.start = (this.looked - this.sounded > BEAT + Cable.APART ? this.looked - 1 : this.start);
				this.sounded = this.looked;
			}
		}
	}
}
