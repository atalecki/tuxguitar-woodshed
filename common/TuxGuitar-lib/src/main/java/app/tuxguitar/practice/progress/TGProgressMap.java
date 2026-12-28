package app.tuxguitar.practice.progress;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import app.tuxguitar.practice.TGPracticeSections;
import app.tuxguitar.practice.TGPracticeUnit;
import app.tuxguitar.practice.history.TGPracticeBand;
import app.tuxguitar.practice.history.TGScoreAverages;
import app.tuxguitar.song.models.TGSong;

/**
 * The song map of Progress: every measure of the song in order, each by the average of its last scores that count (as
 * many as the scores averaged, as an automatic weight takes them) and that average's band (TGPracticeBand), or never
 * scored; grouped under the markers' titles as marked sections are (TGPracticeSections), the measures before the first
 * marker first in a group without a title; one group without a title in a song without a marker. It reads as the
 * measures joined by ", ", each "54 4x" (the average rounded, halves up) or "-", the groups joined by " | ", each
 * after its title and ": ". As the song and its averages were when it was made. Immutable.
 */
public final class TGProgressMap {

	// the band of a measure never scored
	public static final int NEVER = 0;

	public static final class Cell {

		private final int measure;
		private final OptionalDouble average;

		Cell(int measure, OptionalDouble average) {
			this.measure = measure;
			this.average = average;
		}

		// the measure's number, from 1
		public int getMeasure() {
			return this.measure;
		}

		// the average of its last scores that count; none when it was never scored
		public OptionalDouble getAverage() {
			return this.average;
		}

		// the band of its average, 1 (strong) to 5 (weak); NEVER when it was never scored
		public int getBand() {
			return (this.average.isPresent() ? TGPracticeBand.of(this.average.getAsDouble()) : NEVER);
		}

		// "54 4x", or "-" when never scored
		public String toString() {
			return (this.average.isPresent() ? Math.round(this.average.getAsDouble()) + " " + this.getBand() + "x" : "-");
		}
	}

	public static final class Group {

		private final String title;
		private final List<Cell> cells;

		Group(String title, List<Cell> cells) {
			this.title = title;
			this.cells = Collections.unmodifiableList(cells);
		}

		// its marker's title; null for the measures under no marker
		public String getTitle() {
			return this.title;
		}

		public int getFirst() {
			return this.cells.get(0).getMeasure();
		}

		public int getLast() {
			return this.cells.get(this.cells.size() - 1).getMeasure();
		}

		public List<Cell> getCells() {
			return this.cells;
		}

		// the group as what Progress shows the trend of: a marker's section; none for the measures under no marker
		public Optional<TGProgressSelection> getSelection() {
			return Optional.ofNullable(this.title).map(title -> TGProgressSelection.section(title, this.getFirst(), this.getLast()));
		}

		// "Intro: -, 80 2x", without a title "-, 80 2x"
		public String toString() {
			return (this.title != null ? this.title + ": " : "") + this.cells.stream().map(Cell::toString).collect(Collectors.joining(", "));
		}
	}

	private final List<Group> groups;

	private TGProgressMap(List<Group> groups) {
		this.groups = Collections.unmodifiableList(groups);
	}

	// the map of the song, each measure by the average of its last so many scores
	public static TGProgressMap of(TGSong song, TGScoreAverages averages, int scoresAveraged) {
		List<TGPracticeUnit> sections = TGPracticeSections.of(song);
		int untitled = (sections.isEmpty() ? song.countMeasureHeaders() : sections.get(0).getFirst() - 1);
		List<Group> groups = new ArrayList<Group>();
		if (untitled > 0) {
			groups.add(group(null, 1, untitled, averages, scoresAveraged));
		}
		sections.forEach(section -> groups.add(group(section.getTitle(), section.getFirst(), section.getLast(), averages, scoresAveraged)));
		return new TGProgressMap(groups);
	}

	private static Group group(String title, int first, int last, TGScoreAverages averages, int scoresAveraged) {
		return new Group(title, IntStream.rangeClosed(first, last).mapToObj(measure -> new Cell(measure, averages.of(measure, scoresAveraged))).collect(Collectors.toList()));
	}

	// the groups in score order; none for a song without a measure
	public List<Group> getGroups() {
		return this.groups;
	}

	public int countMeasures() {
		return this.groups.stream().mapToInt(group -> group.getCells().size()).sum();
	}

	// "-, - | Intro: -, 80 2x | Lick: -, -, -, -"
	public String toString() {
		return this.groups.stream().map(Group::toString).collect(Collectors.joining(" | "));
	}
}
