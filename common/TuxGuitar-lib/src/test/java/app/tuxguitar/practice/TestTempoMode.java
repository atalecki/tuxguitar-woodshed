package app.tuxguitar.practice;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

/**
 * A practice tempo is given in percent of the written tempo or in bpm against it; a tempo given one way reads the other
 * way as the nearest whole value, the same way as itself, and never below 1 (a tempo is above 0).
 */
public class TestTempoMode {

	// each case: the tempo as given ("80%", "96 bpm"), the mode to read it in, the written bpm, and how it reads
	@TestFactory
	public Stream<DynamicTest> aTempoReadsInEitherModeAsTheNearestWholeValueAtLeast1() {
		return Stream.of(
			reads("80%", TGTempoMode.BPM, 120, "96 bpm"),
			reads("96 bpm", TGTempoMode.PERCENT, 120, "80%"),
			reads("90 bpm", TGTempoMode.PERCENT, 120, "75%"),
			// 48.5 bpm
			reads("50%", TGTempoMode.BPM, 97, "49 bpm"),
			reads("65%", TGTempoMode.PERCENT, 97, "65%"),
			reads("72 bpm", TGTempoMode.BPM, 97, "72 bpm"),
			// 0.42%, 0.4 bpm
			reads("1 bpm", TGTempoMode.PERCENT, 240, "1%"),
			reads("1%", TGTempoMode.BPM, 40, "1 bpm"));
	}

	private static DynamicTest reads(String given, TGTempoMode to, int writtenBpm, String expected) {
		TGTempoMode from = (given.endsWith("%") ? TGTempoMode.PERCENT : TGTempoMode.BPM);
		int value = Integer.parseInt(given.replaceAll("\\D", ""));
		return DynamicTest.dynamicTest(given + " at " + writtenBpm + " bpm", () -> assertEquals(expected, to.reading(to.value(from.scale(value, writtenBpm), writtenBpm))));
	}
}
