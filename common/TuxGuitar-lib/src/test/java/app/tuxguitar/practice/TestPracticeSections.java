package app.tuxguitar.practice;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import app.tuxguitar.song.models.TGSong;

/**
 * A marked section is a unit as long as it is written: from a marker's measure to the measure before the next marker,
 * the last to the song's end, named by its marker's title. A section reads back as "<title> (<first>-<last>)", a list
 * of them with their numbers, "1 Lick 1 (3-4)". The song has 20 measures, markers on 3, 5 and 18.
 */
public class TestPracticeSections {

	private static TGSong licks() {
		return PracticeSongs.licks(20, 3, 5, 18);
	}

	private static String read(List<TGPracticeUnit> sections) {
		return sections.stream().map(section -> section.getNumber() + " " + section.getTitle() + " (" + section.getFirst() + "-" + section.getLast() + ")")
			.collect(Collectors.joining(", "));
	}

	private static String reaching(int from, int to) {
		return read(TGPracticeSections.reaching(licks(), from, to));
	}

	@Test
	public void aSectionRunsFromItsMarkerToTheMeasureBeforeTheNextTheLastToTheSongsEnd() {
		assertEquals("1 Lick 1 (3-4), 2 Lick 2 (5-17), 3 Lick 3 (18-20)", read(TGPracticeSections.of(licks())));
	}

	@Test
	public void aSongWithoutAMarkerHasNoSection() {
		assertEquals("", read(TGPracticeSections.of(PracticeSongs.song(20))));
	}

	@Test
	public void aSectionIsAUnitOfItsOwnKind() {
		TGPracticeUnit section = TGPracticeSections.of(licks()).get(1);
		assertEquals("SECTION Section 2", section.getKind() + " " + section);
	}

	// a marker without a title, or with a blank one, names its section by its measure
	@Test
	public void aMarkerWithoutATitleNamesItsSectionByItsMeasure() {
		TGSong song = PracticeSongs.song(8);
		PracticeSongs.marker(song, 2, "");
		PracticeSongs.marker(song, 4, "  ");
		PracticeSongs.marker(song, 6, null);
		assertEquals("1 #2 (2-3), 2 #4 (4-5), 3 #6 (6-8)", read(TGPracticeSections.of(song)));
	}

	// every section the measures reach into, whole: the one a measure lies in, both sides of a marker, all of them
	@Test
	public void aRangeOfMeasuresHoldsEverySectionItReachesInto() {
		assertEquals("2 Lick 2 (5-17) | 1 Lick 1 (3-4), 2 Lick 2 (5-17) | 2 Lick 2 (5-17), 3 Lick 3 (18-20) | 1 Lick 1 (3-4), 2 Lick 2 (5-17), 3 Lick 3 (18-20)",
			reaching(6, 6) + " | " + reaching(4, 5) + " | " + reaching(17, 18) + " | " + reaching(1, 20));
	}

	// a range that ends on a section's first measure or starts on its last still reaches into it
	@Test
	public void aRangeReachesIntoASectionByOneMeasure() {
		assertEquals("1 Lick 1 (3-4) | 1 Lick 1 (3-4) | 3 Lick 3 (18-20)", reaching(1, 3) + " | " + reaching(4, 4) + " | " + reaching(20, 99));
	}

	// the measures before the first marker are in no section; nor does an empty range reach into one
	@Test
	public void aRangeBeforeTheFirstMarkerOrAnEmptyOneHoldsNoSection() {
		assertEquals(" | ", reaching(1, 2) + " | " + reaching(9, 8));
	}

	// the form offers a marked section only for a song that has one
	@Test
	public void aSongCanBePractisedInSectionsOnlyWhenItHasAMarker() {
		assertEquals("[MEASURE, LINE, PAGE, BEAT, SECTION] | [MEASURE, LINE, PAGE, BEAT]", TGPracticeSections.kinds(licks()) + " | "
			+ TGPracticeSections.kinds(PracticeSongs.song(20)));
	}

	// a form of sections over the measures from to, one section a block, 1 turn
	private static TGPracticeSettings form(int from, int to) {
		TGPracticeSettings form = new TGPracticeSettings();
		form.setUnit(TGPracticeUnitKind.SECTION);
		form.setPool(from, to);
		form.setTurns(1);
		return form;
	}

	private static String pool(TGSong song, int from, int to) {
		String[] pool = new String[1];
		String outcome = PracticeRefusals.outcome(() -> pool[0] = TGPracticeSession.start(form(from, to), song).getPool().toString());
		return ("accepted".equals(outcome) ? pool[0] : outcome);
	}

	// the pool of a session of sections is given in measures: the sections they reach into, each a block of its own length
	@Test
	public void aSessionsPoolIsTheSectionsItsMeasuresReachInto() {
		assertEquals("[Section 1, Section 2] | [Section 2, Section 3]", pool(licks(), 4, 5) + " | " + pool(licks(), 6, 20));
	}

	// the range is one of measures, refused as one; within the song, it must reach into a section
	@Test
	public void aPoolThatReachesIntoNoSectionIsRefused() {
		assertEquals("The pool holds no marked section. | The pool holds no marked section. | The pool reaches past the song's 20 measures. | The pool is empty.",
			pool(licks(), 1, 2) + " | " + pool(PracticeSongs.song(20), 1, 20) + " | " + pool(licks(), 1, 21) + " | " + pool(licks(), 9, 8));
	}

	// measure 10, in section 2, flagged 3x
	@Test
	public void aSectionIsAsDifficultAsItsMostDifficultMeasure() throws TGPracticeRefusal {
		TGSong song = licks();
		song.getMeasureHeader(9).setDifficulty(3);
		assertEquals("[1, 3, 1]", Arrays.toString(TGPracticeSession.start(form(1, 20), song).weights()));
	}

	// the form's sections per block go up to the sections its measures reach into, one fewer while a pool of one block
	// would be refused (more than 1 turn), at least 1
	@Test
	public void aFormsBlockHoldsAtMostTheSectionsItsPoolReachesInto() {
		TGPracticeSettings turns = form(1, 20);
		turns.setTurns(2);
		assertEquals("3 2 1 2 1", TGPracticeSession.blockLimit(form(1, 20), licks()) + " " + TGPracticeSession.blockLimit(turns, licks()) + " "
			+ TGPracticeSession.blockLimit(form(1, 2), licks()) + " " + TGPracticeSession.blockLimit(form(4, 5), licks()) + " "
			+ TGPracticeSession.blockLimit(form(0, 99), PracticeSongs.song(20)));
	}
}
