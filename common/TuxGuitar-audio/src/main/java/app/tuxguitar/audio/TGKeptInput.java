package app.tuxguitar.audio;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * The input a live recording keeps from the device, apart from the device's own last seconds: each block of every input
 * channel in turn, one after the other from the device's frame the first starts on, read back as a device reads its
 * input (silence where none is kept), and let go of once no take needs it. One thread (the device's).
 */
final class TGKeptInput implements TGAudioDevice {

	private final int sampleRate;
	private final Deque<float[][]> blocks = new ArrayDeque<float[][]>();
	// the device's frame the first block kept starts on
	private long first;

	TGKeptInput(int sampleRate) {
		this.sampleRate = sampleRate;
	}

	public int getSampleRate() {
		return this.sampleRate;
	}

	// the block (one array per input channel) the device delivered from its frame, after the ones kept before it
	void keep(long frame, float[][] block) {
		if (this.blocks.isEmpty()) {
			this.first = frame;
		}
		this.blocks.addLast(block);
	}

	// the blocks that end before the frame are let go of
	void dropBefore(long frame) {
		while (!this.blocks.isEmpty() && this.first + length(this.blocks.peekFirst()) <= frame) {
			this.first += length(this.blocks.removeFirst());
		}
	}

	private static int length(float[][] block) {
		return block[0].length;
	}

	public float[] capture(int inputChannel, long from, int count) {
		float[] samples = new float[count];
		long start = this.first;
		for (float[][] block : this.blocks) {
			copy(block[inputChannel - 1], start, samples, from);
			start += length(block);
		}
		return samples;
	}

	// what of the channel's block, from the frame, falls among the samples from theirs
	private static void copy(float[] block, long start, float[] samples, long from) {
		long begin = Math.max(start, from);
		long end = Math.min(start + block.length, from + samples.length);
		if (begin < end) {
			System.arraycopy(block, (int) (begin - start), samples, (int) (begin - from), (int) (end - begin));
		}
	}
}
