package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * What a calibration sounds: silence until a click is asked for, then the click once, on both sides, from the block that
 * follows on.
 */
class TestCalibrationPlayer {

	private final TGCalibrationPlayer player = new TGCalibrationPlayer();

	// a block of 4 frames at the clock, full of what sounded before
	private float[][] block(long clock) {
		float[][] block = {{9, 9, 9, 9}, {9, 9, 9, 9}};
		this.player.fill(clock, block);
		return block;
	}

	@Test
	void aClickSoundsOnceOnBothSidesAcrossBlocks() {
		assertArrayEquals(new float[][] {{0, 0, 0, 0}, {0, 0, 0, 0}}, this.block(100));
		this.player.play(new float[] {1, 2, 3, 4, 5, 6});
		boolean asked = this.player.hasStarted();
		assertArrayEquals(new float[][] {{1, 2, 3, 4}, {1, 2, 3, 4}}, this.block(104));
		assertArrayEquals(new float[][] {{5, 6, 0, 0}, {5, 6, 0, 0}}, this.block(108));
		assertEquals("false true 104", asked + " " + this.player.hasStarted() + " " + this.player.getStart());
	}
}
