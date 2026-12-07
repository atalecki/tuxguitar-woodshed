package app.tuxguitar.graphics.control;

import static app.tuxguitar.graphics.control.LayoutHarness.QUARTER;
import static app.tuxguitar.graphics.control.LayoutHarness.SCORE;
import static app.tuxguitar.graphics.control.LayoutHarness.TAB;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.ui.resource.UIColorModel;

/**
 * The play cursor (TGLayout.paintPlayCursor): a vertical line in the play color over the score and tablature of the
 * played measure, at the play position. It stands on a beat when that beat starts and glides to the next one while the
 * beat lasts; during the last beat it glides to the barline. Shown only with the PLAY_CURSOR style.
 *
 * The song has one 4/4 measure, drawn from x 15 to its end barline at 170, with quarter notes on beats 1, 2 and 3 (their
 * fret numbers drawn at x 75, 95 and 115) and the rest the layout fills in on beat 4 (at x 135). The line is listed as "x y1-y2 width in color";
 * over the tablature alone it runs from a string spacing above the first string (at 25) to one below the sixth (at 65).
 */
public class TestPlayCursor {

	private static final String RED = " 2.0 in rgb(255,0,0)";
	private static final String OVER_TAB = " 17.0-73.0" + RED;

	private final LayoutHarness harness = new LayoutHarness();

	public TestPlayCursor() {
		harness.styles.setPlayNoteColor(new UIColorModel(255, 0, 0));
	}

	@Test
	public void theLineIsDrawnOnlyWithTheStyle() {
		harness.quarterNotes(0, 1, 2);

		assertEquals("", cursorAt(TAB, 0));
		assertEquals("75.0" + OVER_TAB, cursorAt(TAB | TGLayout.PLAY_CURSOR, 0));
	}

	@Test
	public void atABeatsStartTheLineStandsOnThatBeat() {
		harness.quarterNotes(0, 1, 2);

		assertEquals("95.0" + OVER_TAB, cursorAt(TAB | TGLayout.PLAY_CURSOR, QUARTER));
		assertEquals("115.0" + OVER_TAB, cursorAt(TAB | TGLayout.PLAY_CURSOR, 2 * QUARTER));
	}

	@Test
	public void betweenTwoBeatsTheLineIsInProportionToTheTimePassed() {
		harness.quarterNotes(0, 1, 2);

		assertEquals("80.0" + OVER_TAB, cursorAt(TAB | TGLayout.PLAY_CURSOR, QUARTER / 4));
		assertEquals("85.0" + OVER_TAB, cursorAt(TAB | TGLayout.PLAY_CURSOR, QUARTER / 2));
	}

	@Test
	public void duringTheLastBeatTheLineGlidesToTheBarline() {
		harness.quarterNotes(0, 1, 2);

		assertEquals("135.0" + OVER_TAB, cursorAt(TAB | TGLayout.PLAY_CURSOR, 3 * QUARTER));
		assertEquals("152.5" + OVER_TAB, cursorAt(TAB | TGLayout.PLAY_CURSOR, 3 * QUARTER + QUARTER / 2));
	}

	@Test
	public void aPositionOutsideTheMeasureIsHeldAtItsEdges() {
		harness.quarterNotes(0, 1, 2);

		assertEquals("75.0" + OVER_TAB, cursorAt(TAB | TGLayout.PLAY_CURSOR, -QUARTER));
		assertEquals("170.0" + OVER_TAB, cursorAt(TAB | TGLayout.PLAY_CURSOR, 5 * QUARTER));
	}

	@Test
	public void theLineFollowsTheBeatsAcrossAWiderMeasure() {
		harness.quarterNotes(0, 1, 2);
		TGLayout layout = harness.screen(TAB | TGLayout.PLAY_CURSOR);
		harness.measure().setSpacing(40f);

		assertEquals("105.0" + OVER_TAB, cursorAt(layout, QUARTER));
		assertEquals("210.0" + OVER_TAB, cursorAt(layout, 4 * QUARTER));
	}

	@Test
	public void theLineSpansTheScoreAndTheTablature() {
		harness.quarterNotes(0, 1, 2);

		assertEquals("111.0 18.0-134.625" + RED, cursorAt(SCORE | TAB | TGLayout.PLAY_CURSOR, 0));
	}

	// the cursor painted with the play position at the given offset (in TGDuration ticks) from the measure's start
	private String cursorAt(int style, long offset) {
		return cursorAt(harness.screen(style), offset);
	}

	private String cursorAt(TGLayout layout, long offset) {
		harness.painter.clear();
		TGMeasureImpl measure = harness.measure();
		layout.paintPlayCursor(harness.painter, measure, measure.getStart() + toTicks(offset));
		return lineCalls();
	}

	private static long toTicks(long preciseOffset) {
		return TGDuration.toTime(preciseOffset);
	}

	// the vertical line drawn: its x, its top and bottom, its width and its color (nothing drawn: empty)
	private String lineCalls() {
		String color = "";
		String width = "";
		String from = null;
		for (String call : harness.painter.calls()) {
			String[] parts = call.split(" ");
			if (parts[0].equals("setForeground")) {
				color = parts[1];
			} else if (parts[0].equals("setLineWidth")) {
				width = parts[1];
			} else if (parts[0].equals("moveTo")) {
				from = parts[1] + " " + parts[2];
			} else if (parts[0].equals("lineTo")) {
				return from.split(" ")[0] + " " + from.split(" ")[1] + "-" + parts[2] + " " + width + " in " + color;
			}
		}
		return "";
	}
}
