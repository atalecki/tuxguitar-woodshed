package app.tuxguitar.practice.progress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.ZoneOffset;
import java.util.List;
import java.util.OptionalDouble;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import app.tuxguitar.practice.PracticeSongs;
import app.tuxguitar.practice.history.TGPracticeHistory;
import app.tuxguitar.practice.history.TGScoreAverages;
import app.tuxguitar.song.models.TGSong;

/**
 * How the song map and its legend look (TGProgressMapLook, TGProgressLegend), as the marks an app paints, and what a
 * point of the map is. A cell is 28 by 24, cells stand 2 apart, rows start at 36 after their first measure's number,
 * a title's row is 22 high, groups stand 6 apart, the map keeps 4 from its edges. Texts are 7 wide per character.
 */
public class TestProgressMapLook {

	// wide enough for 4 cells in a row, not for 5: 36 + 4 x 30 - 2 + 4
	private static final float FOUR = 158f;

	private final TGSong song = PracticeSongs.song(6);

	// the map of the song, the measures given scored at the averages given: measure, average, measure, average...
	private TGProgressMap map(double... scored) {
		TGScoreAverages averages = (measure, count) -> {
			for (int index = 0; index < scored.length; index += 2) {
				if (scored[index] == measure) {
					return OptionalDouble.of(scored[index + 1]);
				}
			}
			return OptionalDouble.empty();
		};
		return TGProgressMap.of(this.song, averages, 3);
	}

	private static TGProgressMapLook look(TGProgressMap map, TGProgressSelection selected, float width) {
		return TGProgressMapLook.of(map, selected, width, ProgressTexts.WIDTH);
	}

	private static String read(List<TGProgressMark> marks) {
		return marks.stream().map(String::valueOf).collect(Collectors.joining(" | "));
	}

	// each row after its first measure's number; a cell never scored is a grey fill with nothing on it
	@Test
	public void theMeasuresLieInRowsOfAsManyCellsAsTheWidthHolds() {
		TGProgressMapLook look = look(this.map(), TGProgressSelection.song(6), FOUR);
		assertEquals("TEXT MUTED '1' 30,16 END | FILL NEVER 36,4 28x24 | FILL NEVER 66,4 28x24 | FILL NEVER 96,4 28x24 | FILL NEVER 126,4 28x24 | "
			+ "TEXT MUTED '5' 30,42 END | FILL NEVER 36,30 28x24 | FILL NEVER 66,30 28x24", read(look.getMarks()));
		assertEquals(60f, look.getHeight());
	}

	@Test
	public void aRowHoldsAsManyCellsAsFitAfterTheGutterOneAtLeast() {
		assertEquals("4 5 1 1 1 2 20", TGProgressMapLook.perRow(FOUR) + " " + TGProgressMapLook.perRow(FOUR + 30) + " " + TGProgressMapLook.perRow(0) + " "
			+ TGProgressMapLook.perRow(68) + " " + TGProgressMapLook.perRow(97.9f) + " " + TGProgressMapLook.perRow(98) + " " + TGProgressMapLook.perRow(638));
	}

	// a long song makes the map higher, its cells stay as they are: 300 measures in rows of 20
	@Test
	public void aLongSongMakesTheMapHigherNotItsCellsSmaller() {
		TGProgressMapLook look = look(TGProgressMap.of(PracticeSongs.song(300), TGScoreAverages.NONE, 3), TGProgressSelection.song(300), 638);
		assertEquals(4 + 15 * 26 + 4f, look.getHeight());
		assertEquals("FILL NEVER 606,368 28x24", look.getMarks().get(look.getMarks().size() - 1).toString());
		assertEquals("TEXT MUTED '281' 30,380 END", look.getMarks().get(look.getMarks().size() - 21).toString());
	}

	// a full last row adds no empty row under it
	@Test
	public void aFullLastRowEndsTheMap() {
		assertEquals(4 + 2 * 26 + 4f, look(TGProgressMap.of(PracticeSongs.song(8), TGScoreAverages.NONE, 3), null, FOUR).getHeight());
	}

	// the band's number on its fill, white on the dark fills, near black on the light ones
	@Test
	public void aScoredMeasureIsFilledAsItsBandWithTheBandsNumberOnIt() {
		String marks = read(look(this.map(1, 95, 2, 80, 3, 70, 4, 50, 5, 10), null, 400).getMarks());
		assertEquals("TEXT MUTED '1' 30,16 END | FILL BAND_1 36,4 28x24 | TEXT ON_DARK '1' 50,16 MIDDLE | FILL BAND_2 66,4 28x24 | TEXT ON_DARK '2' 80,16 MIDDLE | "
			+ "FILL BAND_3 96,4 28x24 | TEXT ON_LIGHT '3' 110,16 MIDDLE | FILL BAND_4 126,4 28x24 | TEXT ON_LIGHT '4' 140,16 MIDDLE | "
			+ "FILL BAND_5 156,4 28x24 | TEXT ON_DARK '5' 170,16 MIDDLE | FILL NEVER 186,4 28x24", marks);
	}

	// a group with a title has it above its cells; the measures before the first marker have none; groups stand apart
	@Test
	public void eachGroupLiesUnderItsTitle() {
		PracticeSongs.marker(this.song, 2, "Intro");
		PracticeSongs.marker(this.song, 4, "Lick");
		TGProgressMapLook look = look(this.map(), TGProgressSelection.song(6), FOUR);
		assertEquals("TEXT MUTED '1' 30,16 END | FILL NEVER 36,4 28x24 | "
			+ "TEXT INK 'Intro' 4,47 START | TEXT MUTED '2' 30,70 END | FILL NEVER 36,58 28x24 | FILL NEVER 66,58 28x24 | "
			+ "TEXT INK 'Lick' 4,101 START | TEXT MUTED '4' 30,124 END | FILL NEVER 36,112 28x24 | FILL NEVER 66,112 28x24 | FILL NEVER 96,112 28x24",
			read(look.getMarks()));
		assertEquals(142f, look.getHeight());
	}

	private static String framed(TGProgressMapLook look) {
		return look.getMarks().stream().filter(mark -> mark.getKind() == TGProgressMark.Kind.FRAME).map(String::valueOf).collect(Collectors.joining(" | "));
	}

	// a frame 1 around the selected measure's cell, 3 beside and 1 inside the selected section's title; none for the song
	@Test
	public void whatIsSelectedHasAFrameAroundIt() {
		PracticeSongs.marker(this.song, 2, "Intro");
		PracticeSongs.marker(this.song, 4, "Lick");
		TGProgress progress = TGProgress.of(this.song, TGPracticeHistory.EMPTY, 3, ZoneOffset.UTC);
		assertEquals("FRAME INK 65,57 30x26", framed(look(progress.getMap(), TGProgressSelection.measure(3), FOUR)));
		assertEquals("FRAME INK 1,91 34x20", framed(look(progress.getMap(), progress.section("Lick").get(), FOUR)));
		assertEquals("", framed(look(progress.getMap(), progress.song(), FOUR)) + framed(look(progress.getMap(), null, FOUR)));
	}

	// the frame of a selected cell comes after its fill and its number, so it is painted over them
	@Test
	public void theFrameOfASelectedCellIsPaintedLast() {
		TGProgressMapLook look = look(this.map(6, 95), TGProgressSelection.measure(6), FOUR);
		assertEquals("FILL BAND_1 66,30 28x24 | TEXT ON_DARK '1' 80,42 MIDDLE | FRAME INK 65,29 30x26", read(look.getMarks().subList(look.getMarks().size() - 3, look.getMarks().size())));
	}

	private static String at(TGProgressMapLook look, float x, float y) {
		return look.at(x, y).map(String::valueOf).orElse("nothing") + look.cellAt(x, y).map(cell -> " (" + cell.getMeasure() + ": " + cell + ")").orElse("");
	}

	// a cell from its left and top edge to just before its right and bottom edge; the gaps and the gutter are nothing
	@Test
	public void aPointOnACellIsItsMeasure() {
		TGProgressMapLook look = look(this.map(2, 54), null, FOUR);
		assertEquals("MEASURE 1-1 (1: -) | MEASURE 1-1 (1: -) | nothing | nothing | MEASURE 2-2 (2: 54 4x) | MEASURE 6-6 (6: -)", at(look, 36, 4) + " | " + at(look, 63.9f, 27.9f)
			+ " | " + at(look, 64, 10) + " | " + at(look, 40, 28) + " | " + at(look, 66, 4) + " | " + at(look, 70, 40));
		assertEquals("nothing | nothing | nothing | nothing", at(look, 35.9f, 10) + " | " + at(look, 40, 3.9f) + " | " + at(look, 100, 40) + " | " + at(look, 40, 54));
	}

	// a title, as wide as it is written and as high as its row, is its section and no cell
	@Test
	public void aPointOnATitleIsItsSection() {
		PracticeSongs.marker(this.song, 2, "Intro");
		TGProgressMapLook look = look(this.map(), null, FOUR);
		assertEquals("SECTION Intro 2-6 | SECTION Intro 2-6 | nothing | nothing | nothing | nothing", at(look, 4, 36) + " | " + at(look, 38.9f, 57.9f) + " | " + at(look, 39, 40)
			+ " | " + at(look, 3.9f, 40) + " | " + at(look, 10, 35.9f) + " | " + at(look, 10, 58));
	}

	private static TGProgressLegend legend(float width) {
		return TGProgressLegend.of(ProgressTexts.MESSAGES, ProgressTexts.WIDTH, width);
	}

	// a swatch 16 wide per band with its number on it, its text 4 after; entries stand 14 apart; a row is 22 high
	@Test
	public void theLegendSaysEachBandAndTheMeasuresNeverScored() {
		TGProgressLegend legend = legend(1000);
		assertEquals("FILL BAND_1 4,3 16x16 | TEXT ON_DARK '1' 12,11 MIDDLE | TEXT MUTED 'legend.1' 24,11 START | "
			+ "FILL BAND_2 94,3 16x16 | TEXT ON_DARK '2' 102,11 MIDDLE | TEXT MUTED 'legend.2' 114,11 START | "
			+ "FILL BAND_3 184,3 16x16 | TEXT ON_LIGHT '3' 192,11 MIDDLE | TEXT MUTED 'legend.3' 204,11 START | "
			+ "FILL BAND_4 274,3 16x16 | TEXT ON_LIGHT '4' 282,11 MIDDLE | TEXT MUTED 'legend.4' 294,11 START | "
			+ "FILL BAND_5 364,3 16x16 | TEXT ON_DARK '5' 372,11 MIDDLE | TEXT MUTED 'legend.5' 384,11 START | "
			+ "FILL NEVER 454,3 16x16 | TEXT MUTED 'legend.0' 474,11 START", read(legend.getMarks()));
		assertEquals(22f, legend.getHeight());
	}

	private static String swatches(TGProgressLegend legend) {
		return legend.getMarks().stream().filter(mark -> mark.getKind() == TGProgressMark.Kind.FILL).map(mark -> (int) mark.getX() + "," + (int) mark.getY())
			.collect(Collectors.joining(" "));
	}

	// an entry is 76 wide: two fit in 4 + 76 + 14 + 76 + 4, not in less; one per row when not even one fits
	@Test
	public void theLegendGoesOnInTheNextRowWhereTheWidthEnds() {
		assertEquals("4,3 94,3 4,25 94,25 4,47 94,47 / 66.0", swatches(legend(174)) + " / " + legend(174).getHeight());
		assertEquals("4,3 4,25 4,47 4,69 4,91 4,113 / 132.0", swatches(legend(173.9f)) + " / " + legend(173.9f).getHeight());
		assertEquals("4,3 4,25 4,47 4,69 4,91 4,113", swatches(legend(10)));
	}

	@Test
	public void theMarksCannotBeChangedByWhatReadsThem() {
		assertThrows(UnsupportedOperationException.class, () -> legend(1000).getMarks().clear());
		assertThrows(UnsupportedOperationException.class, () -> look(this.map(), null, FOUR).getMarks().clear());
	}
}
