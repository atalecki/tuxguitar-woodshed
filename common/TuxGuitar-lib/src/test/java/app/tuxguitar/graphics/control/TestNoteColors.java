package app.tuxguitar.graphics.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.ui.resource.UIColor;
import app.tuxguitar.ui.resource.UIColorModel;
import app.tuxguitar.ui.resource.UIInset;

/**
 * A note in a colour of its own (TGController.getNoteColor: a take's verdict while its result is shown): its tablature
 * value, by path or as text, and its score note head are painted in it, over the note's style, unless it is playing
 * (then the play colour shows); a note without one keeps its style. Fret 5 on string 3, painted alone at (40, 20).
 */
public class TestNoteColors {

	private static final String GREEN = "rgb(0,255,0)";
	private static final String BLACK = "rgb(0,0,0)";
	private static final String RED = "rgb(255,0,0)";

	private final LayoutHarness harness = new LayoutHarness();
	private final TGNoteImpl note = harness.note(0, TGDuration.QUARTER, 0, 3, 5);
	private final UIColor green = new FakeResourceFactory().createColor(new UIColorModel(0, 255, 0));

	public TestNoteColors() {
		harness.styles.setPlayNoteColor(new UIColorModel(255, 0, 0));
		harness.noteColors = painted -> (painted == note ? green : null);
	}

	// the colours the note value is painted in (setForeground and setBackground after its background box)
	private String path(boolean running) {
		harness.styles.setTabNotePathRendererEnabled(true);
		TGLayout layout = harness.update(LayoutHarness.TAB);
		harness.painter.clear();
		note.paintTablatureNoteValue(layout, harness.painter, new UIInset(), 40, 20, running);
		return String.join(" | ", harness.painter.calls().subList(4, 8));
	}

	@Test
	public void aTabNotePaintedByPathIsInItsOwnColourOverItsStyle() {
		assertEquals("setForeground " + BLACK + " | setBackground " + BLACK + " | setForeground " + GREEN + " | setBackground " + GREEN, path(false));
	}

	@Test
	public void aPlayingNoteShowsThePlayColourNotItsOwn() {
		assertEquals("setForeground " + RED + " | setBackground " + RED, path(true).substring(0, path(true).indexOf(" | initPath")));
	}

	@Test
	public void aTabNoteAsTextHasItsTextInItsOwnColourOnTheBackground() {
		harness.styles.setTabNotePathRendererEnabled(false);
		TGLayout layout = harness.update(LayoutHarness.TAB);
		harness.painter.clear();
		note.paintTablatureNoteValueTextMode(layout, harness.painter, new UIInset(), 40, 20, false);
		String drawing = String.join(" | ", harness.painter.calls());
		assertTrue(drawing.contains("setForeground " + GREEN + " | drawString '5'"), drawing);
		assertFalse(drawing.contains("setBackground " + GREEN), drawing);
	}

	@Test
	public void aNoteWithoutAColourOfItsOwnKeepsItsStyle() {
		harness.noteColors = painted -> null;
		assertEquals("setForeground " + BLACK + " | setBackground " + BLACK, path(false).substring(0, path(false).indexOf(" | initPath")));
	}

	@Test
	public void aScoreNoteHeadIsInItsOwnColour() {
		harness.screen(LayoutHarness.SCORE);
		assertTrue(harness.painter.calls().contains("setForeground " + GREEN), String.join(" | ", harness.painter.calls()));
		harness.painter.clear();
		harness.noteColors = painted -> null;
		harness.screen(LayoutHarness.SCORE);
		assertFalse(harness.painter.calls().contains("setForeground " + GREEN));
	}
}
