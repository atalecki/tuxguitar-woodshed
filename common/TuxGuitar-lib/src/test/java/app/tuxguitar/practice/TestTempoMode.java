package app.tuxguitar.practice;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * A practice tempo is given in percent of the written tempo or in bpm against it; a tempo given one way reads the other
 * way as the nearest whole value, never below 1 (a tempo is above 0).
 */
public class TestTempoMode {

	// the value given in one mode as the other reads it, against the written bpm
	private static int convert(int value, TGTempoMode from, TGTempoMode to, int writtenBpm) {
		return to.value(from.scale(value, writtenBpm), writtenBpm);
	}

	// at 120 bpm: 80% is 96 bpm, 96 bpm is 80%, 90 bpm is 75%; at 97: 50% is 48.5, read as 49 bpm
	@Test
	public void aTempoReadsTheOtherWayAsTheNearestWholeValue() {
		assertEquals("96 80 75 49", convert(80, TGTempoMode.PERCENT, TGTempoMode.BPM, 120) + " " + convert(96, TGTempoMode.BPM, TGTempoMode.PERCENT, 120) + " "
			+ convert(90, TGTempoMode.BPM, TGTempoMode.PERCENT, 120) + " " + convert(50, TGTempoMode.PERCENT, TGTempoMode.BPM, 97));
	}

	@Test
	public void aTempoReadsTheSameWayAsItself() {
		assertEquals("65 72", convert(65, TGTempoMode.PERCENT, TGTempoMode.PERCENT, 97) + " " + convert(72, TGTempoMode.BPM, TGTempoMode.BPM, 97));
	}

	// 1 bpm against 240 is 0.42%, 1% of 40 bpm is 0.4 bpm: both read as 1
	@Test
	public void aTempoNeverReadsBelowOne() {
		assertEquals("1 1", convert(1, TGTempoMode.BPM, TGTempoMode.PERCENT, 240) + " " + convert(1, TGTempoMode.PERCENT, TGTempoMode.BPM, 40));
	}
}
