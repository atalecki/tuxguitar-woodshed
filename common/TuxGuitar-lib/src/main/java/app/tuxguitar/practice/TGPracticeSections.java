package app.tuxguitar.practice;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.song.models.TGSong;

/**
 * The marked sections of a song, such as the licks of a collection, each under its own marker: a section runs from a
 * marker's measure to the measure before the next marker, the last to the song's end, so each is as long as it is
 * written; the measures before the first marker are in no section. Sections are numbered from 1 in score order and
 * titled as their marker is, one without a title by its measure ("#27", as a Loop Range lists it). The one place that
 * decides what a section is.
 */
public final class TGPracticeSections {

	private TGPracticeSections() {
	}

	// the song's sections, in score order; none without a marker
	public static List<TGPracticeUnit> of(TGSong song) {
		int[] marked = IntStream.rangeClosed(1, song.countMeasureHeaders()).filter(number -> header(song, number).hasMarker()).toArray();
		return IntStream.range(0, marked.length)
			.mapToObj(index -> TGPracticeUnit.section(index + 1, title(header(song, marked[index])), marked[index], lastOf(song, marked, index)))
			.collect(Collectors.toList());
	}

	// the kinds of unit the song can be practised in: every kind, a marked section only when the song has one
	public static List<TGPracticeUnitKind> kinds(TGSong song) {
		return (of(song).isEmpty() ? TGPracticeUnitKind.sized() : Arrays.asList(TGPracticeUnitKind.values()));
	}

	// the sections that the measures from one to the other (from 1) reach into, whole, in score order; none for an
	// empty range (from past to)
	static List<TGPracticeUnit> reaching(TGSong song, int from, int to) {
		return of(song).stream().filter(section -> from <= to && section.getLast() >= from && section.getFirst() <= to).collect(Collectors.toList());
	}

	private static TGMeasureHeader header(TGSong song, int number) {
		return song.getMeasureHeader(number - 1);
	}

	// the last measure of the section of the marked measure at the index: the one before the next marked, or the song's last
	private static int lastOf(TGSong song, int[] marked, int index) {
		return (index + 1 < marked.length ? marked[index + 1] - 1 : song.countMeasureHeaders());
	}

	// the marker's title, or "#" and its measure when it has none
	private static String title(TGMeasureHeader header) {
		String title = header.getMarker().getTitle();
		return (title == null || title.trim().isEmpty() ? "#" + header.getNumber() : title);
	}
}
