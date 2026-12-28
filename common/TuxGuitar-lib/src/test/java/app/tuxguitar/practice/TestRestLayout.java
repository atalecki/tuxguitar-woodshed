package app.tuxguitar.practice;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

/**
 * The lines of the rest over the main window laid down it (TGRestLayout): the time left (the second line) has its
 * middle at the overlay's, "Rest" sits on it, and each line after it under the one before, touching. Heights and
 * middles in the overlay's units, from its top.
 */
public class TestRestLayout {

	@Test
	public void threeLinesStackAroundTheTimeLeft() {
		assertEquals("[60.0, 100.0, 135.0]", Arrays.toString(TGRestLayout.middles(100f, new float[] {20f, 60f, 10f})));
	}

	// the last pass's score, once one is scored, under what comes next
	@Test
	public void aFourthLineGoesUnderTheThird() {
		assertEquals("[60.0, 100.0, 135.0, 150.0]", Arrays.toString(TGRestLayout.middles(100f, new float[] {20f, 60f, 10f, 20f})));
	}

	// each line's font height as a share of the overlay's unit: "Rest", the time left large, what comes next and the
	// last score small, alike
	@Test
	public void theTimeLeftIsLargestTheLinesUnderItAlike() {
		assertEquals("0.08 0.3 0.05 0.05", IntStream.range(0, TGRestLayout.lines()).mapToObj(line -> String.valueOf(TGRestLayout.share(line))).collect(Collectors.joining(" ")));
	}
}
