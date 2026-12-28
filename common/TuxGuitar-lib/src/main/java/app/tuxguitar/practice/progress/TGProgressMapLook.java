package app.tuxguitar.practice.progress;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.ToDoubleFunction;

import app.tuxguitar.practice.progress.TGProgressMark.Align;
import app.tuxguitar.practice.progress.TGProgressMark.Role;

/**
 * How the song map looks at a given width, as marks an app only paints (TGProgressMark), and what lies where on it.
 * Each group under its title (a group without one has none), its measures in rows of as many cells as the width
 * holds, never narrower than a cell: a long song makes the map higher (getHeight; the app scrolls it), not its cells
 * smaller. A cell is filled in its band's colour with the band's number written on it, so the band shows without
 * colour; a measure never scored is a grey cell with nothing on it. Before each row, the number of its first measure.
 * Cells stand apart by a gap. What is selected has a frame around it: a measure's cell, a section's title (the whole
 * song: nothing). A point on a cell is that measure, on a title that section.
 */
public final class TGProgressMapLook {

	static final float PAD = 4f;
	// the room before a row for its first measure's number, which ends NUMBER before the row
	static final float GUTTER = 36f;
	static final float NUMBER = 6f;
	static final float CELL_WIDTH = 28f;
	static final float CELL_HEIGHT = 24f;
	static final float GAP = 2f;
	static final float TITLE = 22f;
	static final float GROUP_GAP = 6f;
	// how far around what is selected its frame lies
	static final float AROUND = 1f;
	static final float AROUND_TITLE = 3f;

	// a rectangle of the map and what it is: a title (no cell) or a cell
	private static final class Spot {

		private final float x;
		private final float y;
		private final float width;
		private final float height;
		private final TGProgressSelection selection;
		private final TGProgressMap.Cell cell;

		Spot(float x, float y, float width, float height, TGProgressSelection selection, TGProgressMap.Cell cell) {
			this.x = x;
			this.y = y;
			this.width = width;
			this.height = height;
			this.selection = selection;
			this.cell = cell;
		}

		boolean holds(float x, float y) {
			return (x >= this.x && x < this.x + this.width && y >= this.y && y < this.y + this.height);
		}
	}

	private final List<TGProgressMark> marks = new ArrayList<TGProgressMark>();
	private final List<Spot> spots = new ArrayList<Spot>();
	private final TGProgressSelection selected;
	private final int perRow;
	private final float height;

	private TGProgressMapLook(TGProgressMap map, TGProgressSelection selected, float width, ToDoubleFunction<String> textWidth) {
		this.selected = selected;
		this.perRow = perRow(width);
		float y = PAD;
		for (TGProgressMap.Group group : map.getGroups()) {
			y = this.cells(group, this.title(group, y, textWidth)) + GROUP_GAP;
		}
		this.height = y - GROUP_GAP + PAD;
	}

	// the map with that selected (the song, a section, a measure), as wide as given; texts are as wide as the function
	// says
	public static TGProgressMapLook of(TGProgressMap map, TGProgressSelection selected, float width, ToDoubleFunction<String> textWidth) {
		return new TGProgressMapLook(map, selected, width, textWidth);
	}

	// how many cells a row holds at that width: as many as fit after the gutter, one at least
	static int perRow(float width) {
		return Math.max(1, (int) ((width - GUTTER - PAD + GAP) / (CELL_WIDTH + GAP)));
	}

	// the group's title at that height, if it has one; where its cells start
	private float title(TGProgressMap.Group group, float y, ToDoubleFunction<String> textWidth) {
		Optional<TGProgressSelection> section = group.getSelection();
		if (!section.isPresent()) {
			return y;
		}
		float wide = (float) textWidth.applyAsDouble(group.getTitle());
		this.marks.add(TGProgressMark.text(Role.INK, group.getTitle(), PAD, y + TITLE / 2, Align.START));
		this.spots.add(new Spot(PAD, y, wide, TITLE, section.get(), null));
		if (section.get().equals(this.selected)) {
			this.marks.add(TGProgressMark.frame(Role.INK, PAD - AROUND_TITLE, y + AROUND, wide + 2 * AROUND_TITLE, TITLE - AROUND - AROUND));
		}
		return y + TITLE;
	}

	// the group's cells in rows from that height; where the rows end
	private float cells(TGProgressMap.Group group, float y) {
		List<TGProgressMap.Cell> cells = group.getCells();
		for (int index = 0; index < cells.size(); index++) {
			float top = y + (index / this.perRow) * (CELL_HEIGHT + GAP);
			if (index % this.perRow == 0) {
				this.marks.add(TGProgressMark.text(Role.MUTED, String.valueOf(cells.get(index).getMeasure()), GUTTER - NUMBER, top + CELL_HEIGHT / 2, Align.END));
			}
			this.cell(cells.get(index), GUTTER + (index % this.perRow) * (CELL_WIDTH + GAP), top);
		}
		return y + ((cells.size() + this.perRow - 1) / this.perRow) * (CELL_HEIGHT + GAP);
	}

	private void cell(TGProgressMap.Cell cell, float x, float y) {
		TGProgressSelection measure = TGProgressSelection.measure(cell.getMeasure());
		this.marks.add(TGProgressMark.fill(TGProgressPalette.band(cell.getBand()), x, y, CELL_WIDTH, CELL_HEIGHT));
		if (cell.getBand() != TGProgressMap.NEVER) {
			this.marks.add(TGProgressMark.text(TGProgressPalette.onBand(cell.getBand()), String.valueOf(cell.getBand()), x + CELL_WIDTH / 2, y + CELL_HEIGHT / 2, Align.MIDDLE));
		}
		this.spots.add(new Spot(x, y, CELL_WIDTH, CELL_HEIGHT, measure, cell));
		if (measure.equals(this.selected)) {
			this.marks.add(TGProgressMark.frame(Role.INK, x - AROUND, y - AROUND, CELL_WIDTH + AROUND + AROUND, CELL_HEIGHT + AROUND + AROUND));
		}
	}

	public List<TGProgressMark> getMarks() {
		return Collections.unmodifiableList(this.marks);
	}

	// how high the map is at its width
	public float getHeight() {
		return this.height;
	}

	private Optional<Spot> spot(float x, float y) {
		return this.spots.stream().filter(spot -> spot.holds(x, y)).findFirst();
	}

	// what a click at that point selects: a cell's measure, a title's section; nothing elsewhere
	public Optional<TGProgressSelection> at(float x, float y) {
		return this.spot(x, y).map(spot -> spot.selection);
	}

	// the cell at that point; none on a title or elsewhere
	public Optional<TGProgressMap.Cell> cellAt(float x, float y) {
		return this.spot(x, y).map(spot -> spot.cell);
	}
}
