package app.tuxguitar.practice.progress;

import java.util.Objects;

/**
 * What of a song Progress shows the trend of: the whole song, a marker's section (named by its title) or one measure,
 * as the measures it holds, first to last (from 1). Two are the same when they select the same. Immutable.
 */
public final class TGProgressSelection {

	public enum Kind {
		SONG, SECTION, MEASURE
	}

	private final Kind kind;
	private final int first;
	private final int last;
	private final String title;

	private TGProgressSelection(Kind kind, int first, int last, String title) {
		this.kind = kind;
		this.first = first;
		this.last = last;
		this.title = title;
	}

	// the whole of a song of so many measures
	public static TGProgressSelection song(int measures) {
		return new TGProgressSelection(Kind.SONG, 1, measures, null);
	}

	// the section of that title, holding the measures first to last
	public static TGProgressSelection section(String title, int first, int last) {
		return new TGProgressSelection(Kind.SECTION, first, last, title);
	}

	public static TGProgressSelection measure(int measure) {
		return new TGProgressSelection(Kind.MEASURE, measure, measure, null);
	}

	public Kind getKind() {
		return this.kind;
	}

	public int getFirst() {
		return this.first;
	}

	public int getLast() {
		return this.last;
	}

	// a section's title; null for the song and for a measure
	public String getTitle() {
		return this.title;
	}

	public boolean equals(Object other) {
		if (!(other instanceof TGProgressSelection)) {
			return false;
		}
		TGProgressSelection selection = (TGProgressSelection) other;
		return (this.kind == selection.kind && this.first == selection.first && this.last == selection.last && Objects.equals(this.title, selection.title));
	}

	public int hashCode() {
		return Objects.hash(this.kind, this.first, this.last, this.title);
	}

	// "SECTION Lick 5-8": a reading for tests and logs
	public String toString() {
		return this.kind + (this.title != null ? " " + this.title : "") + " " + this.first + "-" + this.last;
	}
}
