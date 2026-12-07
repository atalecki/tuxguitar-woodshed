package app.tuxguitar.practice.history;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.stream.Collectors;
import java.util.stream.DoubleStream;

import org.junit.jupiter.api.Test;

/**
 * The band of an average score, 1x (strong) to 5x (weak): 90 or more 1x, 75 to under 90 2x, 60 to under 75 3x, 45 to
 * under 60 4x, under 45 5x. The average is not rounded first.
 */
public class TestPracticeBand {

	private static String bands(double... averages) {
		return DoubleStream.of(averages).mapToObj(average -> String.valueOf(TGPracticeBand.of(average))).collect(Collectors.joining(" "));
	}

	@Test
	public void anAverageFallsInItsBand() {
		assertEquals("1 1 2 2 3 3 4 4 5 5", bands(100, 90, 89.99, 75, 74.99, 60, 59.99, 45, 44.99, 0));
	}
}
