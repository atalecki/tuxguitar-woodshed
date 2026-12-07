package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

/**
 * The input a live recording keeps (TGKeptInput): blocks of every input channel one after the other from the device's
 * frame the first starts on (here input channel 1 delivers its frame number, channel 2 its negative, blocks of 4 frames
 * from frame 10), read back over any frames (silence where none is kept), and let go of before a frame.
 */
public class TestKeptInput {

	private final TGKeptInput kept = new TGKeptInput(44100);

	// a block of 4 frames from the frame
	private void keep(long from) {
		float[][] block = new float[2][4];
		for (int i = 0; i < 4; i++) {
			block[0][i] = from + i;
			block[1][i] = -(from + i);
		}
		this.kept.keep(from, block);
	}

	private String capture(int channel, long from, int count) {
		return Arrays.toString(this.kept.capture(channel, from, count));
	}

	@Test
	public void theFramesKeptAreReadBackAcrossBlocksSilenceElsewhere() {
		keep(10);
		keep(14);
		keep(18);

		assertEquals("[0.0, 10.0, 11.0] [12.0, 13.0, 14.0, 15.0, 16.0] [-20.0, -21.0, 0.0] 44100",
			capture(1, 9, 3) + " " + capture(1, 12, 5) + " " + capture(2, 20, 3) + " " + this.kept.getSampleRate());
	}

	// let go of before frame 15: the blocks wholly before it (10 to 13) are gone, the one it falls in is kept
	@Test
	public void theBlocksBeforeAFrameAreLetGo() {
		keep(10);
		keep(14);
		keep(18);
		this.kept.dropBefore(15);

		assertEquals("[0.0, 0.0, 14.0, 15.0] [18.0]", capture(1, 12, 4) + " " + capture(1, 18, 1));
	}
}
