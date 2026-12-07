package app.tuxguitar.practice.progress;

import java.util.Locale;

/**
 * One mark of what Progress shows, for an app to paint as it is: a filled rectangle, a rectangle's outline, a line
 * through points, a filled dot or a text, each with the role that says in which colour (TGProgressPalette). Positions
 * are in the app's units from the picture's top left. A text is placed by a point: its start, middle or end across
 * (its align), its middle line down. Immutable.
 */
public final class TGProgressMark {

	public enum Kind {
		// a filled rectangle: x, y, width, height
		FILL,
		// the outline of a rectangle, FRAME_WIDTH wide, inside it: x, y, width, height
		FRAME,
		// a line LINE_WIDTH wide through its points
		PATH,
		// a filled circle: its centre x, y, and (its width) its diameter
		DOT,
		// a text at x, y
		TEXT
	}

	public enum Role {
		// the background, and what separates marks that touch
		SURFACE,
		// texts and what shows the selection
		INK,
		// axis and legend texts
		MUTED,
		GRID,
		AXIS,
		// a measure never scored
		NEVER,
		// a measure's band, 1 (strong) to 5 (weak)
		BAND_1, BAND_2, BAND_3, BAND_4, BAND_5,
		// a text on a dark fill, on a light fill
		ON_DARK, ON_LIGHT,
		// the series of the trend
		SCORE, TEMPO, MINUTES
	}

	public enum Align {
		START, MIDDLE, END
	}

	public static final float FRAME_WIDTH = 2f;
	public static final float LINE_WIDTH = 2f;

	private final Kind kind;
	private final Role role;
	private final float[] numbers;
	private final String text;
	private final Align align;

	private TGProgressMark(Kind kind, Role role, float[] numbers, String text, Align align) {
		this.kind = kind;
		this.role = role;
		this.numbers = numbers;
		this.text = text;
		this.align = align;
	}

	static TGProgressMark fill(Role role, float x, float y, float width, float height) {
		return new TGProgressMark(Kind.FILL, role, new float[] {x, y, width, height}, null, null);
	}

	static TGProgressMark frame(Role role, float x, float y, float width, float height) {
		return new TGProgressMark(Kind.FRAME, role, new float[] {x, y, width, height}, null, null);
	}

	// through the points: x, y, x, y...
	static TGProgressMark path(Role role, float[] points) {
		return new TGProgressMark(Kind.PATH, role, points.clone(), null, null);
	}

	static TGProgressMark dot(Role role, float x, float y, float diameter) {
		return new TGProgressMark(Kind.DOT, role, new float[] {x, y, diameter}, null, null);
	}

	static TGProgressMark text(Role role, String text, float x, float y, Align align) {
		return new TGProgressMark(Kind.TEXT, role, new float[] {x, y}, text, align);
	}

	public Kind getKind() {
		return this.kind;
	}

	public Role getRole() {
		return this.role;
	}

	public float getX() {
		return this.numbers[0];
	}

	public float getY() {
		return this.numbers[1];
	}

	// a rectangle's width, a dot's diameter
	public float getWidth() {
		return this.numbers[2];
	}

	public float getHeight() {
		return this.numbers[3];
	}

	// a path's points: x, y, x, y...
	public float[] getPoints() {
		return this.numbers.clone();
	}

	// a text's text; null for any other mark
	public String getText() {
		return this.text;
	}

	// how a text lies across its point; null for any other mark
	public Align getAlign() {
		return this.align;
	}

	// a whole number without its ".0", any other to a tenth
	private static String read(float number) {
		return (number == Math.rint(number) ? String.valueOf((long) number) : String.format(Locale.ROOT, "%.1f", number));
	}

	private String at(int index) {
		return read(this.numbers[index]) + "," + read(this.numbers[index + 1]);
	}

	// "FILL BAND_4 36,4 28x24", "FRAME INK 35,3 30x26", "PATH SCORE 40,10 60,20", "DOT SCORE 40,10 8",
	// "TEXT ON_DARK '4' 50,16 MIDDLE": a reading for tests and logs
	public String toString() {
		StringBuilder read = new StringBuilder(this.kind + " " + this.role + (this.text != null ? " '" + this.text + "'" : ""));
		for (int index = 0; index + 1 < this.numbers.length; index += 2) {
			read.append(" ").append(this.kind == Kind.PATH || index == 0 ? this.at(index) : read(this.numbers[index]) + "x" + read(this.numbers[index + 1]));
		}
		if (this.kind == Kind.DOT) {
			read.append(" ").append(read(this.numbers[2]));
		}
		return read + (this.align != null ? " " + this.align : "");
	}
}
