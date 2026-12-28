package app.tuxguitar.graphics.control.print;

import static app.tuxguitar.graphics.control.LayoutHarness.TAB;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import app.tuxguitar.graphics.control.FakeResourceFactory;
import app.tuxguitar.graphics.control.LayoutHarness;
import app.tuxguitar.graphics.control.TGMeasureImpl;
import app.tuxguitar.ui.resource.UISize;

/**
 * Pins which measures go on which printed line (TGPrintLayout.getTempLines): the measures of the printed range,
 * as many as the page is wide for, starting a new line where a measure asks for it.
 *
 * The song has 5 empty measures; a line is read back as the numbers of its measures, lines are "/" separated.
 */
public class TestPrintLines {

	private static final float MARGINS = 40f;
	// the width the layout keeps free on the right, at scale 1
	private static final float RESERVED = 1f;

	private float pageWidth = 550f;

	private final LayoutHarness harness = new LayoutHarness() {
		public UISize getSize() {
			return new UISize(pageWidth, 800);
		}
	};

	public TestPrintLines() {
		for (int i = 1; i < 5; i++) {
			harness.songManager.addNewMeasureBeforeEnd(harness.song);
		}
	}

	private String lines(int fromMeasure, int toMeasure) {
		TGPrintLayout layout = new TGPrintLayout(
			new TGPrintController(harness.song, harness.songManager, new FakeResourceFactory(), harness.styles),
			new TGPrintSettings(TGPrintSettings.ALL_TRACKS, fromMeasure, toMeasure, TAB));
		layout.loadStyles(1f);
		layout.updateSong();
		layout.makeDocument(harness);

		StringBuilder lines = new StringBuilder();
		for (int i = 0; i < 5; i++) {
			TGMeasureImpl measure = harness.measure(i);
			// a measure left out was never placed on a staff
			if (measure.getTs() != null) {
				lines.append(lines.length() > 0 && measure.isFirstOfLine() ? "/ " : "").append(measure.getNumber()).append(' ');
			}
		}
		return lines.toString().trim();
	}

	// the page exactly as wide as the first measures printed
	private void fitPageTo(int measures) {
		lines(1, 5);
		pageWidth = MARGINS + RESERVED;
		for (int i = 0; i < measures; i++) {
			pageWidth += harness.measure(i).getWidth(harness.update(TAB));
		}
	}

	@Test
	public void onlyTheMeasuresOfThePrintedRangeArePrinted() {
		assertEquals("2 3 4", lines(2, 4));
	}

	@Test
	public void aLineHoldsTheMeasuresThePageIsWideFor() {
		assertEquals("1 2 3 4 5", lines(1, 5));
		fitPageTo(3);
		pageWidth += 0.5f;
		assertEquals("1 2 3 / 4 5", lines(1, 5));
	}

	@Test
	public void aMeasureEndingExactlyAtTheMarginGoesOnTheNextLine() {
		fitPageTo(3);
		assertEquals("1 2 / 3 4 5", lines(1, 5));
	}

	@Test
	public void aMeasureWiderThanThePageHasItsOwnLine() {
		pageWidth = 60f;
		assertEquals("1 / 2 / 3 / 4 / 5", lines(1, 5));
	}

	@Test
	public void aMeasureAskingForALineBreakStartsANewLine() {
		harness.song.getMeasureHeader(2).setLineBreak(true);
		assertEquals("1 2 / 3 4 5", lines(1, 5));
	}
}
