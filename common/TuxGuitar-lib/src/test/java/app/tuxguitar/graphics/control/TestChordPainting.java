package app.tuxguitar.graphics.control;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.ui.resource.UIImage;

/**
 * Pins what a chord paints (TGChordImpl.update then paint, as the chord list does): its diagram, drawn on the
 * painter or, with a resource buffer, once into an image; and its name, below the diagram.
 *
 * The chord is an open A minor on a guitar in standard tuning, painted at 101,202: strings 10 apart, frets 12
 * apart, notes 4 wide, the first-fret number on a margin of 8. Colors: foreground 1, background 2, lines 3,
 * notes 4, tonic (A) 5. A result ends with the size of the chord.
 */
public class TestChordPainting {

	private static final int DIAGRAM = TGLayout.DISPLAY_CHORD_DIAGRAM;
	private static final int NAME = TGLayout.DISPLAY_CHORD_NAME;
	private static final int TONIC_A = 9;
	private static final int TONIC_C = 0;
	private static final int NO_TONIC = -1;

	private final FakeResourceFactory factory = new FakeResourceFactory();
	private final TGResourceBuffer buffer = new TGResourceBuffer();
	private final RecordingPainter painter = new RecordingPainter();
	private final TGChordImpl chord = chord(0, 1, 2, 2, 0, -1);

	// a chord by its frets, from the first string on (-1: not played)
	private TGChordImpl chord(int... frets) {
		TGChordImpl chord = new TGChordImpl(frets.length);
		for (int string = 0; string < frets.length; string++) {
			chord.addFretValue(string, frets[string]);
		}
		chord.setBeat(new LayoutHarness().beatAt(0));
		chord.setName("Am");
		chord.setTonic(TONIC_A);
		chord.setForegroundColor(factory.createColor(1, 1, 1));
		chord.setBackgroundColor(factory.createColor(2, 2, 2));
		chord.setColor(factory.createColor(3, 3, 3));
		chord.setNoteColor(factory.createColor(4, 4, 4));
		chord.setTonicColor(factory.createColor(5, 5, 5));
		chord.setFont(factory.createFont("Sans", 10f, false, false));
		chord.setFirstFretSpacing(8);
		chord.setStringSpacing(10);
		chord.setFretSpacing(12);
		chord.setNoteSize(4);
		chord.setLineWidth(1);
		chord.setEditing(true);
		chord.setPosX(100);
		chord.setPosY(200);
		return chord;
	}

	private String paint(TGChordImpl chord, int style, TGResourceBuffer resourceBuffer) {
		chord.setStyle(style);
		chord.update(painter, factory, resourceBuffer);
		painter.clear();
		chord.paint(painter, 1, 2);
		return painter.joined(0, "\n") + "\n" + chord.getWidth() + "x" + chord.getHeight();
	}

	// the calls painting the circles of a diagram, each fretted note after its color
	private String notes(TGChordImpl chord) {
		paint(chord, DIAGRAM, null);
		List<String> calls = painter.calls();
		StringBuilder notes = new StringBuilder();
		// the first setBackground is that of the diagram
		for (String call : calls.subList(1, calls.size())) {
			if (call.startsWith("setBackground") || call.startsWith("addCircle")) {
				notes.append(call).append('\n');
			}
		}
		return notes.toString();
	}

	private RecordingPainter bufferedDiagram() {
		return (RecordingPainter) buffer.<UIImage>getResource(chord).createPainter();
	}

	// ---- the diagram ----

	@Test
	public void aDiagramShowsTheGridThenOpenFrettedAndMutedStringsFromTheFirstStringOnTheRight() {
		assertEquals(""
			+ "setBackground rgb(2,2,2)\n"
			+ "setLineWidth 1.0\n"
			+ "initPath 2\n"
			+ "addRectangle 62.0 202.0 70.0 84.0\n"
			+ "closePath\n"
			+ "setForeground rgb(3,3,3)\n"
			// the strings
			+ "initPath\n"
			+ "setAntialias false\n"
			+ "moveTo 72.0 214.0\n"
			+ "lineTo 72.0 274.0\n"
			+ "moveTo 82.0 214.0\n"
			+ "lineTo 82.0 274.0\n"
			+ "moveTo 92.0 214.0\n"
			+ "lineTo 92.0 274.0\n"
			+ "moveTo 102.0 214.0\n"
			+ "lineTo 102.0 274.0\n"
			+ "moveTo 112.0 214.0\n"
			+ "lineTo 112.0 274.0\n"
			+ "moveTo 122.0 214.0\n"
			+ "lineTo 122.0 274.0\n"
			+ "closePath\n"
			// the frets
			+ "initPath\n"
			+ "setAntialias false\n"
			+ "moveTo 72.0 214.0\n"
			+ "lineTo 122.0 214.0\n"
			+ "moveTo 72.0 226.0\n"
			+ "lineTo 122.0 226.0\n"
			+ "moveTo 72.0 238.0\n"
			+ "lineTo 122.0 238.0\n"
			+ "moveTo 72.0 250.0\n"
			+ "lineTo 122.0 250.0\n"
			+ "moveTo 72.0 262.0\n"
			+ "lineTo 122.0 262.0\n"
			+ "moveTo 72.0 274.0\n"
			+ "lineTo 122.0 274.0\n"
			+ "closePath\n"
			// open
			+ "initPath\n"
			+ "addCircle 122.0 204.0 4.0\n"
			+ "closePath\n"
			// 1st fret
			+ "setBackground rgb(4,4,4)\n"
			+ "initPath 2\n"
			+ "addCircle 112.0 220.0 5.0\n"
			+ "closePath\n"
			// 2nd fret, the tonic
			+ "setBackground rgb(5,5,5)\n"
			+ "initPath 2\n"
			+ "addCircle 102.0 232.0 5.0\n"
			+ "closePath\n"
			// 2nd fret
			+ "setBackground rgb(4,4,4)\n"
			+ "initPath 2\n"
			+ "addCircle 92.0 232.0 5.0\n"
			+ "closePath\n"
			// open
			+ "initPath\n"
			+ "addCircle 82.0 204.0 4.0\n"
			+ "closePath\n"
			// muted
			+ "initPath\n"
			+ "moveTo 70.0 202.0\n"
			+ "lineTo 74.0 206.0\n"
			+ "moveTo 74.0 202.0\n"
			+ "lineTo 70.0 206.0\n"
			+ "closePath\n"
			+ "70.0x84.0"
			, paint(chord, DIAGRAM, null));
	}

	@Test
	public void notesArePlacedFromTheFirstFretOfTheDiagram() {
		assertEquals(""
			+ "setBackground rgb(5,5,5)\n"
			+ "addCircle 122.0 220.0 5.0\n"
			+ "setBackground rgb(4,4,4)\n"
			+ "addCircle 112.0 220.0 5.0\n"
			+ "setBackground rgb(4,4,4)\n"
			+ "addCircle 102.0 220.0 5.0\n"
			+ "setBackground rgb(5,5,5)\n"
			+ "addCircle 92.0 244.0 5.0\n"
			+ "setBackground rgb(4,4,4)\n"
			+ "addCircle 82.0 244.0 5.0\n"
			+ "setBackground rgb(5,5,5)\n"
			+ "addCircle 72.0 220.0 5.0\n"
			, notes(chord(5, 5, 5, 7, 7, 5)));
	}

	@Test
	public void aFirstFretAlreadyChosenIsKept() {
		TGChordImpl fretted = chord(3, -1, -1, -1, -1, -1);
		fretted.setFirstFret(1);

		notes(fretted);

		assertEquals("[addCircle 122.0 244.0 5.0]", painter.callsStartingWith("addCircle").toString());
	}

	@Test
	public void theTonicMayBeAC() {
		chord.setTonic(TONIC_C);
		assertEquals(""
			+ "addCircle 122.0 204.0 4.0\n"
			+ "setBackground rgb(5,5,5)\n"
			+ "addCircle 112.0 220.0 5.0\n"
			+ "setBackground rgb(4,4,4)\n"
			+ "addCircle 102.0 232.0 5.0\n"
			+ "setBackground rgb(4,4,4)\n"
			+ "addCircle 92.0 232.0 5.0\n"
			+ "addCircle 82.0 204.0 4.0\n"
			, notes(chord));
	}

	@Test
	public void withoutTonicEveryNoteHasTheNoteColor() {
		TGChordImpl fretted = chord(5, 5, 5, 7, 7, 5);
		fretted.setTonic(NO_TONIC);

		notes(fretted);

		assertEquals(0, painter.callsStartingWith("setBackground rgb(5,5,5)").size());
		assertEquals(6, painter.callsStartingWith("setBackground rgb(4,4,4)").size());
	}

	@Test
	public void aNoteOnAStringTheTrackDoesNotHaveIsNeverTheTonic() {
		assertEquals(""
			+ "setBackground rgb(4,4,4)\n"
			+ "addCircle 67.0 220.0 5.0\n"
			, notes(chord(-1, -1, -1, -1, -1, -1, 5)));
	}

	@Test
	public void aFirstFretFontAddsTheNumberOfTheFirstFretOnTheLeft() {
		TGChordImpl fretted = chord(-1, -1, -1, 7, 7, 5);
		fretted.setFirstFretFont(factory.createFont("Sans", 7f, true, false));

		String painted = paint(fretted, DIAGRAM, null);

		assertEquals(""
			+ "setBackground rgb(2,2,2)\n"
			+ "setLineWidth 1.0\n"
			+ "initPath 2\n"
			+ "addRectangle 58.0 202.0 78.0 84.0\n"
			+ "closePath\n"
			+ "setForeground rgb(3,3,3)\n"
			+ "setFont font(7.0,bold)\n"
			+ "drawString '5' 62.0 224.0\n"
			+ "initPath\n"
			+ "setAntialias false\n"
			+ "moveTo 76.0 214.0"
			, String.join("\n", painter.calls().subList(0, 11)));
		assertEquals("78.0x84.0", painted.substring(painted.lastIndexOf('\n') + 1));
	}

	// ---- the buffered diagram ----

	@Test
	public void aBufferedDiagramIsDrawnOnceIntoAnImageThenPaintedAsThatImage() {
		String painted = paint(chord, DIAGRAM, buffer);
		int drawn = bufferedDiagram().calls().size();
		String repainted = paint(chord, DIAGRAM, buffer);

		assertEquals("drawImage 62.0 202.0\n70.0x84.0", painted);
		assertEquals(painted, repainted);
		assertEquals("image(70.0x84.0)", buffer.getResource(chord).toString());
		assertEquals("[addRectangle 0.0 0.0 70.0 84.0]", bufferedDiagram().callsStartingWith("addRectangle").toString());
		assertEquals("[addCircle 60.0 2.0 4.0, addCircle 50.0 18.0 5.0, addCircle 40.0 30.0 5.0, addCircle 30.0 30.0 5.0, addCircle 20.0 2.0 4.0]"
			, bufferedDiagram().callsStartingWith("addCircle").toString());
		assertEquals(drawn, bufferedDiagram().calls().size());
	}

	// ---- the name ----

	@Test
	public void theNameIsCentredBelowTheDiagram() {
		assertEquals(""
			+ "drawImage 62.0 202.0\n"
			+ "setFont font(10.0)\n"
			+ "setForeground rgb(1,1,1)\n"
			+ "setBackground rgb(2,2,2)\n"
			+ "drawString 'Am' 97.0 288.0\n"
			+ "70.0x92.0"
			, paint(chord, DIAGRAM | NAME, buffer));
	}

	@Test
	public void theNameAloneTakesItsOwnSize() {
		assertEquals(""
			+ "setFont font(10.0)\n"
			+ "setForeground rgb(1,1,1)\n"
			+ "setBackground rgb(2,2,2)\n"
			+ "drawString 'Am' 97.0 204.0\n"
			+ "8.0x8.0"
			, paint(chord, NAME, null));
	}

	@Test
	public void aChordWithoutNamePaintsItsDiagramOnly() {
		chord.setName(null);
		String withoutName = paint(chord, DIAGRAM | NAME, buffer);
		chord.setName("");
		String withEmptyName = paint(chord, DIAGRAM | NAME, buffer);

		assertEquals("drawImage 62.0 202.0\n70.0x84.0", withoutName);
		assertEquals("drawImage 62.0 202.0\n70.0x84.0", withEmptyName);
	}

	@Test
	public void aChordShowingNothingTakesNoRoom() {
		String neitherShown = paint(chord, 0, null);
		chord.setName(null);

		assertEquals("\n0.0x0.0", neitherShown);
		assertEquals("\n0.0x0.0", paint(chord, NAME, null));
	}

	// ---- in the score ----

	@Test
	public void theLayoutPaintsTheChordAtItsBeatScaled() {
		LayoutHarness harness = new LayoutHarness();
		harness.scale = 2f;
		TGNoteImpl note = harness.note(0, TGDuration.QUARTER, 0, 3, 5);
		TGChordImpl played = (TGChordImpl) harness.factory.newChord(6);
		played.setName("Am");
		note.getBeatImpl().setChord(played);
		TGLayout layout = harness.screen(LayoutHarness.TAB | LayoutHarness.CHORDS);

		harness.painter.clear();
		played.paint(layout, harness.painter, 30, 40);

		assertEquals(90f, note.getBeatImpl().getPosX());
		assertEquals("[drawString 'Am' 124.0 42.0]", harness.painter.callsStartingWith("drawString").toString());
	}
}
