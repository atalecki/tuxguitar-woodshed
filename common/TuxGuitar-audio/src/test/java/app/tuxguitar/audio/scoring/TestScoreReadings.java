package app.tuxguitar.audio.scoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import app.tuxguitar.editor.TuxGuitarMessages;

import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGExtraNote;
import app.tuxguitar.song.models.TGNoteVerdict;
import app.tuxguitar.song.models.TGScoredNote;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTakeScore;

/**
 * A take's score and sub-scores from its verdicts, and its readings (the README's Scoring glossary).
 */
public class TestScoreReadings {

	{
		TuxGuitarMessages.speak(Map.of());
	}


	private final TGSongManager songManager = new TGSongManager();
	private final TGSong song = songManager.newSong();

	public TestScoreReadings() {
		songManager.addNewMeasureBeforeEnd(song);
		songManager.addNewMeasureBeforeEnd(song);
	}

	private static TGScoredNote note(int measure) {
		return new TGScoredNote(measure, 960, 1, 2, false, 66, true, false);
	}

	private static TGNoteVerdict right(int measure) {
		return TGNoteVerdict.played(note(measure), 0, 1, 1, 1);
	}

	private static List<TGNoteVerdict> right(int count, int measure) {
		return new ArrayList<TGNoteVerdict>(Collections.nCopies(count, right(measure)));
	}

	private static TGTakeScore score(List<TGNoteVerdict> verdicts, TGExtraNote... extras) {
		return new TGTakeScore(1, "Normal", 0, 0, verdicts, Arrays.asList(extras), Collections.emptyMap());
	}

	private static TGExtraNote extra(int measure) {
		return new TGExtraNote(measure, 1920, 100, 6900);
	}

	@Test
	public void allRightScores100() {
		assertEquals("score 100: pitch 100, timing 100, length 100; against track 1, Normal", TGScoreReadings.score(score(right(16, 1))));
	}

	@Test
	public void aNotesPointsAreSixTenthsAQuarterOfItsTimingCreditAndAFifthOfThreeOfItsLengthCredit() {
		List<TGNoteVerdict> verdicts = right(15, 1);
		verdicts.add(TGNoteVerdict.played(note(1), 100, 0.5, 1, 1));
		assertEquals("score 99: pitch 100, timing 97, length 100; against track 1, Normal", TGScoreReadings.score(score(verdicts)));
		assertEquals(0.875, TGScoreTotals.points(verdicts.get(15)), 1e-9);
		assertEquals(0.6 + 0.25 * 0.5 + 0.15 * 0.25, TGScoreTotals.points(TGNoteVerdict.played(note(1), 0, 0.5, 2, 0.25)), 1e-9);
	}

	@Test
	public void aWrongPitchOrAMissedNoteScoresNothing() {
		List<TGNoteVerdict> verdicts = right(15, 1);
		verdicts.add(TGNoteVerdict.missed(note(1)));
		assertEquals("score 94: pitch 94, timing 94, length 94; against track 1, Normal", TGScoreReadings.score(score(verdicts)));
		assertEquals(0.0, TGScoreTotals.points(TGNoteVerdict.wrongPitch(note(1), TGNoteVerdict.WrongPitch.PLAYED, 6500, 6600)));
	}

	@Test
	public void anExtraNoteCostsHalfANoteDownToNothing() {
		assertEquals("score 97: pitch 100, timing 100, length 100; against track 1, Normal", TGScoreReadings.score(score(right(16, 1), extra(1))));
		assertEquals(0.0, TGScoreTotals.score(score(Arrays.asList(right(1)), extra(1), extra(1), extra(1))));
	}

	@Test
	public void aDeadNotesPointsAreItsTimingCreditAndLengthCountsOnlyTheNotesJudgedOnIt() {
		TGNoteVerdict dead = TGNoteVerdict.played(new TGScoredNote(1, 0, 1, 0, false, 64, false, true), 120, 0.5, 0.1, 1);
		assertEquals(0.5, TGScoreTotals.points(dead));
		List<TGNoteVerdict> verdicts = new ArrayList<TGNoteVerdict>(Arrays.asList(dead, TGNoteVerdict.played(note(1), 0, 1, 0.5, 0.5)));
		assertEquals(50.0, TGScoreTotals.length(score(verdicts)), 1e-9);
		assertEquals(100.0, TGScoreTotals.length(score(Arrays.asList(dead))));
	}

	@Test
	public void aNoteNotScoredDoesNotCount() {
		List<TGNoteVerdict> verdicts = right(3, 1);
		verdicts.add(TGNoteVerdict.notScored(note(1)));
		assertEquals("score 100: pitch 100, timing 100, length 100; against track 1, Normal", TGScoreReadings.score(score(verdicts)));
	}

	@Test
	public void eachMeasureIsScoredOnItsOwnNotesAndExtraNotesAMeasureWithoutNotesReadsNone() {
		List<TGNoteVerdict> verdicts = right(5, 3);
		verdicts.add(TGNoteVerdict.missed(note(3)));
		verdicts.add(right(1));
		assertEquals("m1: 50, m2: none, m3: 83", TGScoreReadings.measures(score(verdicts, extra(1)), Arrays.asList(1, 2, 3)));
	}

	@Test
	public void aVerdictReadsWhatIsOff() {
		assertEquals("right", TGScoreReadings.verdict(right(1)));
		assertEquals("early 160 ms", TGScoreReadings.verdict(TGNoteVerdict.played(note(1), -162.4, 0.5, 1, 1)));
		assertEquals("late 165 ms", TGScoreReadings.verdict(TGNoteVerdict.played(note(1), 162.5, 0.5, 1, 1)));
		assertEquals("short 50%", TGScoreReadings.verdict(TGNoteVerdict.played(note(1), 0, 1, 0.5, 0.6)));
		assertEquals("missed", TGScoreReadings.verdict(TGNoteVerdict.missed(note(1))));
		assertEquals("not scored", TGScoreReadings.verdict(TGNoteVerdict.notScored(note(1))));
		assertEquals("wrong pitch (trill without G4)", TGScoreReadings.verdict(TGNoteVerdict.wrongPitch(note(1), TGNoteVerdict.WrongPitch.TRILL_WITHOUT, 6700, 6600)));
		assertEquals("wrong pitch (played F4)", TGScoreReadings.verdict(TGNoteVerdict.wrongPitch(note(1), TGNoteVerdict.WrongPitch.PLAYED, 6500, 6600)));
		assertEquals("wrong pitch (played F4 +1 cents)", TGScoreReadings.verdict(TGNoteVerdict.wrongPitch(note(1), TGNoteVerdict.WrongPitch.PLAYED, 6501, 6600)));
		assertEquals("wrong pitch (played E4 +49 cents)", TGScoreReadings.verdict(TGNoteVerdict.wrongPitch(note(1), TGNoteVerdict.WrongPitch.PLAYED, 6449, 6500)));
	}

	@Test
	public void theVerdictsReadingNamesEachNote() {
		TGNoteVerdict grace = TGNoteVerdict.missed(new TGScoredNote(2, 1440, 1, 4, true, 68, false, false));
		assertEquals("m1b2 1:2 right, m2b2.5 grace 1:4 missed", TGScoreReadings.verdicts(song, Arrays.asList(right(1), grace)));
		assertEquals("m1b1.167", TGScoreReadings.position(song.getMeasureHeader(0), 160));
	}

	@Test
	public void aResultWhoseTabChangedSaysInWhichMeasuresAndTheirVerdictsSaySo() {
		TGTakeScore score = score(Arrays.asList(right(1), right(2)));
		assertEquals("score 100: pitch 100, timing 100, length 100; against track 1, Normal; the tab has changed in measure 2 since",
			TGScoreReadings.score(score, Arrays.asList(2)));
		assertEquals("score 100: pitch 100, timing 100, length 100; against track 1, Normal; the tab has changed in measures 1, 2 since",
			TGScoreReadings.score(score, Arrays.asList(1, 2)));
		assertEquals("changed since scoring | m1b2 1:2 right", TGScoreReadings.verdicts(song, score, 2, Arrays.asList(2)) + " | "
			+ TGScoreReadings.verdicts(song, score, 1, Arrays.asList(2)));
	}

	@Test
	public void whenAResultWasScoredReadsInTheZoneGiven() {
		TGTakeScore score = new TGTakeScore(1, "Normal", java.time.Instant.parse("2026-11-23T15:15:00Z").toEpochMilli(), 0, right(1, 1), Collections.emptyList(),
			Collections.emptyMap());
		assertEquals("2026-11-23 10:15", TGScoreReadings.scoredAt(score, java.time.ZoneId.of("America/New_York")));
	}

	@Test
	public void theExtraNotesReadingSaysWhereEachStarts() {
		assertEquals("none", TGScoreReadings.extraNotes(song, score(right(1, 1))));
		assertEquals("A4 at m1b3 +100 ms, C#4 at m2b1 +160 ms", TGScoreReadings.extraNotes(song, score(right(1, 1), extra(1), new TGExtraNote(2, 0, 162.4, 6149))));
	}

	@Test
	public void theTuningReadingIsInTuneUnder10CentsElseAbout5s() {
		assertEquals("in tune", TGScoreReadings.tuning(0));
		assertEquals("in tune", TGScoreReadings.tuning(-9.99));
		assertEquals("about 10 cents flat", TGScoreReadings.tuning(-10));
		assertEquals("about 25 cents sharp", TGScoreReadings.tuning(22.6));
		assertEquals("about 20 cents sharp", TGScoreReadings.tuning(22.4));
	}

	@Test
	public void notesAreNamedWithSharpsOctaveFromC() {
		assertEquals("E4 C4 C#4 B0 B-2", TGScoreReadings.note(6400) + " " + TGScoreReadings.note(6000) + " " + TGScoreReadings.note(6149) + " " + TGScoreReadings.note(2300)
			+ " " + TGScoreReadings.note(-100));
	}

	@Test
	public void scoresAreReadRoundedHalvesUp() {
		assertEquals("99 98 0 165", TGScoreReadings.whole(98.5) + " " + TGScoreReadings.whole(98.49) + " " + TGScoreReadings.whole(0.49) + " " + TGScoreReadings.fives(162.5));
		assertTrue(Double.isNaN(TGScoreTotals.score(new ArrayList<TGNoteVerdict>(), 0)));
	}
}
