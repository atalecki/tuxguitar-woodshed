package app.tuxguitar.song.models;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.OptionalLong;

/**
 * One recording on an audio track: its number, given in recording order and never changed, and its samples, as the
 * audio device delivered them (32-bit float, at the device's sample rate): one channel for a mono take, two (left,
 * then right) for a stereo one, all of the same length. A take made by pasting has no samples of its own: its clips
 * play the samples of the takes that played where it was copied. Immutable: the samples never change once recorded, so
 * a cloned track, a pasted measure or an undo snapshot shares the take instead of copying it. A take whose entry in
 * the file could not be read has no samples (it plays silence where it was) and keeps that entry's bytes as they were,
 * so saving the song writes them back unchanged. A recorded take knows when it was recorded (the computer's clock when
 * its recording ended, in milliseconds since 1970 UTC); a take made by pasting, or read from a file that did not keep
 * it, does not. A take kept aside (a practice session's kept take) plays only where a measure chose it; any other take
 * plays where it is the newest too.
 */
public final class TGTake {

	private static final int UNREADABLE_RATE = 48000;

	private final int number;
	private final float[][] samples;
	private final int sampleRate;
	// the file entry of a take that could not be read, as it was; none for any other take
	private final byte[] unread;
	private final OptionalLong recordedAt;
	private final boolean aside;

	// a mono take
	public TGTake(int number, float[] samples, int sampleRate) {
		this(number, new float[][] {samples}, sampleRate);
	}

	// the samples are copied once, here, so no one keeps a way to change them
	public TGTake(int number, float[][] samples, int sampleRate) {
		this(sampleRate, number, copy(samples));
	}

	// a take recorded at that moment
	public TGTake(int number, float[][] samples, int sampleRate, long recordedAt) {
		this(sampleRate, number, copy(samples), null, OptionalLong.of(recordedAt));
	}

	// the samples become the take's
	private TGTake(int sampleRate, int number, float[][] samples) {
		this(sampleRate, number, samples, null, OptionalLong.empty());
	}

	private TGTake(int sampleRate, int number, float[][] samples, byte[] unread, OptionalLong recordedAt) {
		this(sampleRate, number, samples, unread, recordedAt, false);
	}

	private TGTake(int sampleRate, int number, float[][] samples, byte[] unread, OptionalLong recordedAt, boolean aside) {
		this.aside = aside;
		this.number = number;
		this.samples = samples;
		this.sampleRate = sampleRate;
		this.unread = unread;
		this.recordedAt = recordedAt;
	}

	private static float[][] copy(float[][] samples) {
		float[][] copy = new float[samples.length][];
		for (int channel = 0; channel < samples.length; channel++) {
			copy[channel] = samples[channel].clone();
		}
		return copy;
	}

	// a take of the samples as they are, not copied: for one who made them and keeps no other way to change them (a
	// file reader), so a long take is not held twice
	public static TGTake adopt(int number, float[][] samples, int sampleRate) {
		return new TGTake(sampleRate, number, samples);
	}

	// a take whose file entry could not be read: no samples, the entry's bytes become the take's (a file reader keeps
	// no other way to change them); the rate is any, as there is nothing to play at it
	public static TGTake unreadable(byte[] entry) {
		return new TGTake(UNREADABLE_RATE, 0, new float[][] {new float[0]}, entry, OptionalLong.empty());
	}

	// the same samples (or unread entry) under another number: shared, as they never change
	public TGTake renumbered(int number) {
		return new TGTake(this.sampleRate, number, this.samples, this.unread, this.recordedAt, this.aside);
	}

	// the same take, recorded at that moment (a file reader gives it the time the file kept)
	public TGTake recordedAt(long recordedAt) {
		return new TGTake(this.sampleRate, this.number, this.samples, this.unread, OptionalLong.of(recordedAt), this.aside);
	}

	// when it was recorded; none for a take made by pasting, or read from a file that did not keep it
	public OptionalLong getRecordedAt() {
		return this.recordedAt;
	}

	// the file entry this take could not be read from, as it was; none for a take that was read or recorded
	public InputStream getUnreadEntry() {
		return (this.unread != null ? new ByteArrayInputStream(this.unread) : null);
	}

	// the audio device's sample rate it was recorded at
	public int getSampleRate() {
		return this.sampleRate;
	}

	public int getNumber() {
		return this.number;
	}

	public int countChannels() {
		return this.samples.length;
	}

	public int countSamples() {
		return this.samples[0].length;
	}

	public float getSample(int channel, int index) {
		return this.samples[channel][index];
	}

	// the same take, kept aside: it plays only where a measure chose it (a practice session's kept take, see
	// TGTakePlayback)
	public TGTake aside() {
		return new TGTake(this.sampleRate, this.number, this.samples, this.unread, this.recordedAt, true);
	}

	public boolean isAside() {
		return this.aside;
	}
}
