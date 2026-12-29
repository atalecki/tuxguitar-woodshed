package app.tuxguitar.audio;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.IntSupplier;

/**
 * A cable from the audio device's output to an input channel (none until carried): what the left side sounded arrives
 * there as late as it takes, quieter, upside down, with an echo, or some clicks late, as set; noise is on every input
 * channel, over what else is played on it. The stream it hangs on is the backend's newest.
 */
public final class Cable implements TGAudioDevice {

	private static final int CLICKS = 8;
	// silence at least this long parts two clicks
	private static final int APART = 2048;

	private final TGAudioDevice played;
	private final IntSupplier late;
	private final Random random = new Random(5);
	private TestBackend backend;
	private int channel;
	private double gain = 1;
	private double echo;
	private int echoLate;
	private double noise;
	private int spoilt;
	private int spoiltLate;
	// where the clicks the stream sounded start, as far as looked
	private TestBackend.Stream stream;
	private final List<Long> clicks = new ArrayList<Long>();
	private long looked;
	private long sounded;

	// played: what else each input channel delivers
	public Cable(TGAudioDevice played, IntSupplier late) {
		this.played = played;
		this.late = late;
	}

	void hangOn(TestBackend backend) {
		this.backend = backend;
	}

	public void carry(int channel) {
		this.channel = channel;
	}

	// negative: upside down
	public void setGain(double gain) {
		this.gain = gain;
	}

	public void setEcho(double gain, int late) {
		this.echo = gain;
		this.echoLate = late;
	}

	// its level (RMS)
	public void setNoise(double noise) {
		this.noise = noise;
	}

	// so many of each 8 clicks arrive that much later
	public void spoil(int clicks, int late) {
		this.spoilt = clicks;
		this.spoiltLate = late;
	}

	public int getSampleRate() {
		return this.played.getSampleRate();
	}

	public float[] capture(int inputChannel, long from, int count) {
		float[] samples = this.played.capture(inputChannel, from, count);
		for (int i = 0; i < count; i++) {
			samples[i] += (float) (this.noise * this.random.nextGaussian());
			if (inputChannel == this.channel) {
				samples[i] += (float) (this.gain * (this.arriving(from + i) + this.echo * this.arriving(from + i - this.echoLate)));
			}
		}
		return samples;
	}

	// what arrives at the frame: what was sounded as long before as the cable takes, a spoilt click later
	private float arriving(long frame) {
		long sounded = frame - this.late.getAsInt();
		if (this.spoilt == 0) {
			return this.backend.getStream().playedAt(0, sounded);
		}
		return (this.isSpoilt(sounded) ? 0f : this.backend.getStream().playedAt(0, sounded))
			+ (this.isSpoilt(sounded - this.spoiltLate) ? this.backend.getStream().playedAt(0, sounded - this.spoiltLate) : 0f);
	}

	private boolean isSpoilt(long frame) {
		this.look(frame);
		long before = this.clicks.stream().filter(start -> start <= frame).count();
		return before > 0 && (before - 1) % CLICKS < this.spoilt;
	}

	private void look(long to) {
		if (this.stream != this.backend.getStream()) {
			this.stream = this.backend.getStream();
			this.clicks.clear();
			this.looked = 0;
			this.sounded = -APART;
		}
		for (; this.looked <= to; this.looked++) {
			if (this.stream.playedAt(0, this.looked) != 0) {
				if (this.looked - this.sounded >= APART) {
					this.clicks.add(this.looked);
				}
				this.sounded = this.looked;
			}
		}
	}
}
