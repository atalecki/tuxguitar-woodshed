package app.tuxguitar.audio.scoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import app.tuxguitar.audio.scoring.TGExpectedNote.Rule;
import app.tuxguitar.song.models.TGNoteVerdict;

/**
 * Judging played notes against expected notes, by the README's Scoring glossary: pairing, the tuning offset, the
 * timing and length credits, the effects' rules, and what is left over. Quarter notes at 120 bpm: 0.5 s each.
 */
public class TestJudge {

	private static final int F_SHARP_4 = 66;

	// an expected note on string 1 starting at the seconds given, half a second long
	static TGExpectedNote expected(double start, int key, Rule... rules) {
		return expected(start, 1, key, 0.5, rules);
	}

	static TGExpectedNote expected(double start, int string, int key, double length, Rule... rules) {
		Set<Rule> set = (rules.length == 0 ? EnumSet.noneOf(Rule.class) : EnumSet.copyOf(Arrays.asList(rules)));
		long beat = Math.round(start * 960);
		return new TGExpectedNote(TGExpectedNote.scored(1, beat, string, key - 64, key, set), start, length, set, TGExpectedNote.Bend.NONE, 0);
	}

	static TGExpectedNote bent(double start, int key, int bend) {
		Set<Rule> rules = EnumSet.of(Rule.BEND);
		return new TGExpectedNote(TGExpectedNote.scored(1, 0, 1, key - 64, key, rules), start, 0.5, rules, new TGExpectedNote.Bend(bend, 0.5, 1), 0);
	}

	// bent up to the cents over its first half, held there to its end, with vibrato
	static TGExpectedNote bentWithVibrato(int key, int bend, double from, double to) {
		Set<Rule> rules = EnumSet.of(Rule.BEND, Rule.VIBRATO);
		return new TGExpectedNote(TGExpectedNote.scored(1, 0, 1, key - 64, key, rules), 1.0, 0.5, rules, new TGExpectedNote.Bend(bend, from, to), 0);
	}

	static TGExpectedNote trill(double start, int key, int other) {
		Set<Rule> rules = EnumSet.of(Rule.TRILL);
		return new TGExpectedNote(TGExpectedNote.scored(1, 0, 1, key - 64, key, rules), start, 0.5, rules, TGExpectedNote.Bend.NONE, other);
	}

	// a played note from the seconds given to the other, at a steady pitch in cents
	static TGPlayedNote played(double start, double end, double cents) {
		return new TGPlayedNote(start, end, new double[] {cents});
	}

	// as written: on time, held 490 ms
	static TGPlayedNote asWritten(double start, int key) {
		return played(start, start + 0.49, key * 100);
	}

	private static TGJudgement judge(List<TGExpectedNote> expected, List<TGPlayedNote> played, TGScoringPreset preset) {
		return TGJudge.judge(expected, played, preset);
	}

	private static TGJudgement judge(TGExpectedNote expected, TGPlayedNote... played) {
		return judge(Arrays.asList(expected), Arrays.asList(played), TGScoringPreset.NORMAL);
	}

	private static String verdict(TGJudgement judgement) {
		return judgement.getVerdicts().stream().map(TGScoreReadings::verdict).collect(Collectors.joining(", "));
	}

	private static String verdict(TGExpectedNote expected, TGPlayedNote... played) {
		return verdict(judge(expected, played));
	}

	// the note's verdict, two notes played in tune after it keeping the tuning offset at 0
	private static String verdictInTune(TGExpectedNote expected, TGPlayedNote played) {
		TGJudgement judgement = judge(Arrays.asList(expected, expected(5.0, 64), expected(5.5, 64)), Arrays.asList(played, asWritten(5.0, 64), asWritten(5.5, 64)),
			TGScoringPreset.NORMAL);
		return TGScoreReadings.verdict(judgement.getVerdicts().get(0));
	}

	@Test
	public void aNotePlayedAsWrittenIsRight() {
		TGJudgement judgement = judge(expected(0.5, F_SHARP_4), asWritten(0.5, F_SHARP_4));
		assertEquals("right", verdict(judgement));
		TGNoteVerdict.Played played = (TGNoteVerdict.Played) judgement.getVerdicts().get(0);
		assertEquals("0.0 1.0 0.98 1.0", played.getOffset() + " " + played.getTimingCredit() + " " + played.getHeld() + " " + played.getLengthCredit());
		assertEquals(0, judgement.getExtras().size());
	}

	@Test
	public void beyondTheOnTimeWindowANoteIsLateOrEarlyItsCreditFallingInAStraightLine() {
		TGJudgement late = judge(expected(1.0, F_SHARP_4), played(1.1, 1.59, 6600));
		assertEquals("late 100 ms", verdict(late));
		assertEquals(0.5, late.getVerdicts().get(0).getTimingCredit(), 1e-9);
		assertEquals("early 100 ms", verdict(expected(1.0, F_SHARP_4), played(0.9, 1.39, 6600)));
		assertEquals(0.8, judge(expected(1.0, F_SHARP_4), played(1.07, 1.56, 6600)).getVerdicts().get(0).getTimingCredit(), 1e-9);
	}

	@Test
	public void theWindowsBoundsBelongToTheInside() {
		assertEquals("right", verdict(expected(1.0, F_SHARP_4), played(1.05, 1.54, 6600)));
		TGJudgement atTheLimit = judge(expected(1.0, F_SHARP_4), played(1.15, 1.64, 6600));
		assertEquals("late 150 ms", verdict(atTheLimit));
		assertEquals(0.0, atTheLimit.getVerdicts().get(0).getTimingCredit());
		TGJudgement beyond = judge(expected(1.0, F_SHARP_4), played(1.1501, 1.64, 6600));
		assertEquals("missed", verdict(beyond));
		assertEquals(1, beyond.getExtras().size());
	}

	@Test
	public void eachPresetHasItsOwnWindows() {
		TGExpectedNote note = expected(1.0, F_SHARP_4);
		TGPlayedNote late = played(1.07, 1.56, 6600);
		assertEquals("right", verdict(judge(Arrays.asList(note), Arrays.asList(late), TGScoringPreset.RELAXED)));
		assertEquals(0.4286, judge(Arrays.asList(note), Arrays.asList(late), TGScoringPreset.STRICT).getVerdicts().get(0).getTimingCredit(), 1e-4);
		assertEquals("missed", verdict(judge(Arrays.asList(note), Arrays.asList(played(1.101, 1.56, 6600)), TGScoringPreset.STRICT)));
		assertEquals("late 245 ms", verdict(judge(Arrays.asList(note), Arrays.asList(played(1.245, 1.7, 6600)), TGScoringPreset.RELAXED)));
	}

	@Test
	public void aNotePairsWithTheNearestPlayedNoteAtItsPitchTheFirstOfTwoAsNear() {
		TGJudgement judgement = judge(expected(1.0, F_SHARP_4), played(0.9, 0.95, 6600), played(1.02, 1.5, 6600), played(1.08, 1.5, 6600));
		assertEquals(1.02 - 1.0, ((TGNoteVerdict.Played) judgement.getVerdicts().get(0)).getOffset() / 1000, 1e-9);
		assertEquals(Arrays.asList(0.9, 1.08), judgement.getExtras().stream().map(TGPlayedNote::getStart).collect(Collectors.toList()));
		TGJudgement tie = judge(expected(1.0, F_SHARP_4), played(0.98, 1.4, 6600), played(1.02, 1.5, 6600));
		assertEquals(-20.0, ((TGNoteVerdict.Played) tie.getVerdicts().get(0)).getOffset());
	}

	@Test
	public void aNoteLeftWithoutOneAtItsPitchIsAWrongPitchWithTheNearestPlayedNoteNotAnExtraNote() {
		TGJudgement judgement = judge(expected(1.0, F_SHARP_4), played(1.0, 1.49, 6500), played(1.12, 1.49, 6900));
		assertEquals("wrong pitch (played F4)", verdict(judgement));
		assertEquals(1, judgement.getExtras().size());
		assertEquals(6900.0, judgement.getExtras().get(0).getPitch());
	}

	@Test
	public void aWrongPitchWithinASemitoneSaysHowFarFromItsOwnSemitone() {
		TGJudgement strict = judge(Arrays.asList(expected(1.0, F_SHARP_4), expected(1.5, 64), expected(2.0, 64)),
			Arrays.asList(played(1.0, 1.49, 6640), asWritten(1.5, 64), asWritten(2.0, 64)), TGScoringPreset.STRICT);
		assertEquals("wrong pitch (played F#4 +40 cents), right, right", verdict(strict));
		TGJudgement sharp = judge(Arrays.asList(expected(1.0, F_SHARP_4), expected(1.5, 64), expected(2.0, 64)),
			Arrays.asList(played(1.0, 1.49, 6660), asWritten(1.5, 64), asWritten(2.0, 64)), TGScoringPreset.NORMAL);
		assertEquals("wrong pitch (played G4 -40 cents), right, right", verdict(sharp));
		assertEquals("wrong pitch (played E2)", verdict(expected(1.0, 52), played(1.0, 1.49, 4000)));
	}

	@Test
	public void aNoteNotPlayedIsMissedAGhostNoteNotScored() {
		assertEquals("missed", verdict(expected(1.0, F_SHARP_4)));
		assertEquals("not scored", verdict(expected(1.0, F_SHARP_4, Rule.GHOST)));
		assertEquals("right", verdict(expected(1.0, F_SHARP_4, Rule.GHOST), asWritten(1.0, F_SHARP_4)));
		assertEquals("wrong pitch (played A4)", verdict(expected(1.0, F_SHARP_4, Rule.GHOST), asWritten(1.0, 69)));
	}

	@Test
	public void theTuningOffsetIsTheMedianOfEachNotesCentsFromItsSemitoneTakenAwayFromEveryPitch() {
		List<TGExpectedNote> notes = Arrays.asList(expected(0.0, 64), expected(0.5, F_SHARP_4), expected(1.0, 67));
		TGJudgement flat = judge(notes, Arrays.asList(played(0.0, 0.49, 6380), played(0.5, 0.99, 6575), played(1.0, 1.49, 6680)), TGScoringPreset.STRICT);
		assertEquals(-20.0, flat.getTuning());
		assertEquals("right, right, right", verdict(flat));
		assertEquals(0.0, TGJudge.tuning(new ArrayList<TGPlayedNote>()));
		assertEquals(-12.5, TGJudge.tuning(Arrays.asList(played(0, 1, 6390), played(0, 1, 6385))));
	}

	@Test
	public void anExtraNotesPitchHasTheTuningTakenAway() {
		TGJudgement judgement = judge(Arrays.asList(expected(0.0, 64)), Arrays.asList(played(0.0, 0.49, 6380), played(1.0, 1.2, 6880), played(1.5, 1.7, 6880)), TGScoringPreset.NORMAL);
		assertEquals(6900, judgement.cents(judgement.getExtras().get(0)));
	}

	@Test
	public void aNoteHeldShorterThanThePresetsShortestIsShortNeverLong() {
		TGJudgement shorter = judge(expected(1.0, F_SHARP_4), played(1.0, 1.25, 6600));
		assertEquals("short 50%", verdict(shorter));
		assertEquals(0.6667, shorter.getVerdicts().get(0).getLengthCredit(), 1e-4);
		TGJudgement longer = judge(expected(1.0, F_SHARP_4), played(1.0, 1.9, 6600));
		assertEquals("right", verdict(longer));
		assertEquals(1, longer.getVerdicts().get(0).getLengthCredit());
		assertEquals("right", verdict(expected(1.0, F_SHARP_4), played(1.0, 1.375, 6600)));
		assertEquals("right", verdict(expected(1.0, F_SHARP_4), played(1.0, 1.625, 6600)));
		assertEquals("late 100 ms, short 60%", verdict(expected(1.0, F_SHARP_4), played(1.1, 1.4, 6600)));
	}

	// an F#4 at 1 s with the rule, played as given, is right
	private static void isRight(Rule rule, TGPlayedNote... played) {
		for (TGPlayedNote note : played) {
			assertEquals("right", verdict(expected(1.0, F_SHARP_4, rule), note), rule + " held " + note.getHeld());
		}
	}

	@Test
	public void palmMuteAndASlideAreNeverShort() {
		isRight(Rule.NEVER_SHORT, played(1.0, 1.1, 6600), played(1.0, 1.9, 6600));
	}

	// two notes on strings 1 and 2 starting together, and one on string 1 later (read the lower string first)
	@Test
	public void aChordsNotesAreJudgedByTheLongestHeldOfThoseAtTheirPitch() {
		List<TGExpectedNote> chord = Arrays.asList(expected(1.0, 1, 64, 0.5), expected(1.0, 2, 59, 0.5), expected(2.0, 1, 64, 0.5));
		TGJudgement fading = judge(chord, Arrays.asList(played(1.0, 1.1, 6400), played(1.0, 1.45, 5900), played(2.0, 2.1, 6400)), TGScoringPreset.NORMAL);
		assertEquals("right, right, short 20%", verdict(fading));
		TGJudgement cut = judge(chord, Arrays.asList(played(1.0, 1.1, 6400), played(1.0, 1.2, 5900), played(2.0, 2.49, 6400)), TGScoringPreset.NORMAL);
		assertEquals("short 40%, short 40%, right", verdict(cut));
		TGJudgement wrong = judge(chord, Arrays.asList(played(1.0, 1.1, 6400), played(1.0, 1.45, 6100), played(2.0, 2.49, 6400)), TGScoringPreset.NORMAL);
		assertEquals("wrong pitch (played C#4), short 20%, right", verdict(wrong));
	}

	@Test
	public void graceNotesDeadNotesTrillsAndTremoloPickingAreNotJudgedOnLength() {
		for (Rule rule : Arrays.asList(Rule.GRACE, Rule.DEAD, Rule.TREMOLO_PICKING)) {
			TGJudgement judgement = judge(expected(1.0, F_SHARP_4, rule), played(1.0, 1.05, 6600));
			assertEquals("right", verdict(judgement), rule.name());
			assertEquals(1.0, judgement.getVerdicts().get(0).getLengthCredit(), rule.name());
		}
	}

	@Test
	public void aGraceNoteHasTwiceTheTimingWindows() {
		assertEquals("right", verdict(expected(1.0, F_SHARP_4, Rule.GRACE), played(1.1, 1.12, 6600)));
		TGJudgement late = judge(expected(1.0, F_SHARP_4, Rule.GRACE), played(1.15, 1.17, 6600));
		assertEquals("late 150 ms", verdict(late));
		assertEquals(0.75, late.getVerdicts().get(0).getTimingCredit(), 1e-9);
		assertEquals("late 300 ms", verdict(expected(1.0, F_SHARP_4, Rule.GRACE), played(1.3, 1.32, 6600)));
	}

	@Test
	public void aDeadNotePairsAtAnyPitch() {
		isRight(Rule.DEAD, played(1.0, 1.03, 6216));
	}

	@Test
	public void aVibratosPitchIsItsMedianWith25CentsMoreTolerance() {
		TGPlayedNote wide = new TGPlayedNote(1.0, 1.49, new double[] {6600, 6670, 6670, 6670, 6600});
		assertEquals("right", verdictInTune(expected(1.0, F_SHARP_4, Rule.VIBRATO), wide));
		assertEquals("wrong pitch (played G4 -30 cents)", verdictInTune(expected(1.0, F_SHARP_4), wide));
		assertEquals("wrong pitch (played G4 -24 cents)", verdictInTune(expected(1.0, F_SHARP_4, Rule.VIBRATO), played(1.0, 1.49, 6676)));
		assertEquals("right", verdictInTune(expected(1.0, F_SHARP_4, Rule.VIBRATO), played(1.0, 1.49, 6675)));
	}

	@Test
	public void aBendPairsByItsStartPitchAndIsRightOnlyWhenItReachesItsFurthestPoint() {
		TGPlayedNote reaching = new TGPlayedNote(1.0, 1.49, new double[] {6600, 6700, 6800, 6800});
		assertEquals("right", verdictInTune(bent(1.0, F_SHARP_4, 200), reaching));
		TGPlayedNote halfWay = new TGPlayedNote(1.0, 1.49, new double[] {6600, 6650, 6700, 6700});
		assertEquals("wrong pitch (bent to G4, expected G#4)", verdictInTune(bent(1.0, F_SHARP_4, 200), halfWay));
		TGPlayedNote dive = new TGPlayedNote(1.0, 1.49, new double[] {6600, 6500, 6400});
		assertEquals("right", verdictInTune(bent(1.0, F_SHARP_4, -200), dive));
		assertEquals("wrong pitch (bent to F#4, expected E4)", verdictInTune(bent(1.0, F_SHARP_4, -200), reaching));
		assertEquals("wrong pitch (played G#4)", verdictInTune(bent(1.0, F_SHARP_4, 200), new TGPlayedNote(1.0, 1.49, new double[] {6800, 6800})));
	}

	@Test
	public void aBendWithVibratoIsRightWhenItsMeanPitchWhileWrittenAtItsFurthestPointIsWithinTheVibratosTolerance() {
		TGPlayedNote swinging = new TGPlayedNote(1.0, 1.49, new double[] {6600, 6700, 6800, 6860, 6800, 6740, 6800, 6860, 6740});
		assertEquals("right", verdictInTune(bentWithVibrato(F_SHARP_4, 200, 0.5, 1), swinging));
		TGPlayedNote halfWay = new TGPlayedNote(1.0, 1.49, new double[] {6600, 6650, 6700, 6760, 6700, 6640, 6700, 6760, 6640});
		assertEquals("wrong pitch (bent to G4, expected G#4)", verdictInTune(bentWithVibrato(F_SHARP_4, 200, 0.5, 1), halfWay));
		TGPlayedNote wide = new TGPlayedNote(1.0, 1.49, new double[] {6600, 6700, 6800, 6874, 6800, 6726, 6800, 6874, 6726});
		assertEquals("right", verdictInTune(bentWithVibrato(F_SHARP_4, 200, 0.5, 1), new TGPlayedNote(1.0, 1.49, new double[] {6600, 6650, 6725, 6725, 6725})));
		assertEquals("wrong pitch (bent to G4, expected G#4)", verdictInTune(bentWithVibrato(F_SHARP_4, 200, 0.5, 1), new TGPlayedNote(1.0, 1.49, new double[] {6600, 6650, 6724, 6724, 6724})));
		assertEquals("right", verdictInTune(bentWithVibrato(F_SHARP_4, 200, 0.5, 1), wide));
	}

	@Test
	public void aBendWithVibratoHeldAtOnePointIsReadAtTheMomentNearestIt() {
		TGPlayedNote rising = new TGPlayedNote(1.0, 1.49, new double[] {6600, 6650, 6700, 6750, 6800});
		assertEquals("right", verdictInTune(bentWithVibrato(F_SHARP_4, 200, 1, 1), rising));
		assertEquals("wrong pitch (bent to G4, expected G#4)", verdictInTune(bentWithVibrato(F_SHARP_4, 200, 0.5, 0.5), rising));
		assertEquals("right", verdictInTune(bentWithVibrato(F_SHARP_4, 200, 0.6, 0.6), new TGPlayedNote(1.0, 1.49, new double[] {6600, 6650, 6800, 6700, 6600})));
		assertEquals("right", verdictInTune(bentWithVibrato(F_SHARP_4, 0, 0, 0), new TGPlayedNote(1.0, 1.49, new double[] {6600})));
	}

	@Test
	public void aTrillIsRightWhenBothItsPitchesArePlayedDuringItAndTakesThemIn() {
		List<TGPlayedNote> inTurn = Arrays.asList(played(1.0, 1.115, 6600), played(1.125, 1.24, 6700), played(1.25, 1.365, 6600), played(1.375, 1.49, 6700));
		TGJudgement judgement = judge(Arrays.asList(trill(1.0, F_SHARP_4, 67)), inTurn, TGScoringPreset.NORMAL);
		assertEquals("right", verdict(judgement));
		assertEquals(0, judgement.getExtras().size());
		assertEquals("wrong pitch (trill without G4)", verdict(trill(1.0, F_SHARP_4, 67), played(1.0, 1.49, 6600)));
		TGJudgement after = judge(Arrays.asList(trill(1.0, F_SHARP_4, 67)), Arrays.asList(played(1.0, 1.1, 6600), played(1.5, 1.6, 6700)), TGScoringPreset.NORMAL);
		assertEquals("wrong pitch (trill without G4)", verdict(after));
		assertEquals(1, after.getExtras().size());
	}

	@Test
	public void tremoloPickingTakesInTheRepeatedNotesOfItsPitchOnly() {
		TGJudgement judgement = judge(Arrays.asList(expected(1.0, F_SHARP_4, Rule.TREMOLO_PICKING)),
			Arrays.asList(played(1.0, 1.115, 6600), played(1.125, 1.24, 6600), played(1.25, 1.365, 6900)), TGScoringPreset.NORMAL);
		assertEquals("right", verdict(judgement));
		assertEquals(Arrays.asList(6900.0), judgement.getExtras().stream().map(TGPlayedNote::getPitch).collect(Collectors.toList()));
	}

	@Test
	public void aSlideTakesInTheNotesThatStartWhileItGlides() {
		TGJudgement judgement = judge(Arrays.asList(expected(1.0, F_SHARP_4, Rule.SLIDE, Rule.NEVER_SHORT)), Arrays.asList(played(1.0, 1.25, 6600), played(1.3, 1.4, 6700), played(1.5, 1.6, 6700)),
			TGScoringPreset.NORMAL);
		assertEquals("right", verdict(judgement));
		assertEquals(Arrays.asList(1.5), judgement.getExtras().stream().map(TGPlayedNote::getStart).collect(Collectors.toList()));
		TGJudgement missed = judge(Arrays.asList(expected(1.0, F_SHARP_4, Rule.SLIDE)), Arrays.asList(played(1.3, 1.4, 6900)), TGScoringPreset.NORMAL);
		assertEquals(1, missed.getExtras().size());
	}

	@Test
	public void theVerdictsAreInTheOrderTheNotesStartALowerStringFirst() {
		List<TGExpectedNote> notes = Arrays.asList(expected(0.5, 1, 64, 0.5), expected(0.0, 1, 64, 0.5), expected(0.0, 6, 40, 0.5));
		TGJudgement judgement = judge(notes, Arrays.asList(asWritten(0.0, 40)), TGScoringPreset.NORMAL);
		assertEquals("6 right, 1 missed, 1 missed", judgement.getVerdicts().stream().map(verdict -> verdict.getNote().getString() + " " + TGScoreReadings.verdict(verdict))
			.collect(Collectors.joining(", ")));
	}

	@Test
	public void aPlayedNoteHasAPitch() {
		assertThrows(IllegalArgumentException.class, () -> new TGPlayedNote(0, 1, new double[0]));
		TGPlayedNote note = new TGPlayedNote(1.0, 1.5, new double[] {6600, 6400, 6800, 6700});
		assertEquals("0.5 6650.0 6600.0 6800.0 6400.0", note.getHeld() + " " + note.getPitch() + " " + note.getStartPitch() + " " + note.getFurthest(true) + " " + note.getFurthest(false));
		assertEquals(6700.0, new TGPlayedNote(0, 1, new double[] {6800, 6700, 6600}).getPitch());
	}

	@Test
	public void millisecondsAreJudgedToATenth() {
		assertEquals(625.0, TGJudge.ms(27563 / 44100.0));
		assertEquals(-50.0, TGJudge.ms(-0.05));
	}
	// a played note of the loudness given
	static TGPlayedNote played(double start, double end, double cents, double loudness) {
		return new TGPlayedNote(start, end, new double[] {cents}, loudness, false);
	}

	@Test
	public void aQuieterNoteAnOctaveAnOctaveAndAFifthOrTwoOctavesAboveOrAnOctaveBelowALouderNoteItOverlapsIsAnOvertone() {
		for (double above : new double[] {1200, 1900, 2400, 1240, 1160, -1200, -1250, -1150}) {
			TGJudgement judgement = judge(Arrays.asList(expected(1.0, 64)), Arrays.asList(played(1.0, 1.49, 6400, 0.5), played(1.2, 1.3, 6400 + above, 0.4)), TGScoringPreset.NORMAL);
			assertEquals(0, judgement.getExtras().size(), "above by " + above);
		}
		TGJudgement early = judge(Arrays.asList(expected(1.0, 64)), Arrays.asList(played(1.0, 1.49, 6400, 0.5), played(0.985, 1.3, 7600, 0.4)), TGScoringPreset.NORMAL);
		assertEquals(0, early.getExtras().size());
	}

	@Test
	public void aNoteAtAnotherIntervalNoQuieterOrNotWhileTheOtherSoundsIsAnExtraNote() {
		List<List<TGPlayedNote>> extras = Arrays.asList(
			Arrays.asList(played(1.0, 1.49, 6400, 0.5), played(1.2, 1.3, 6400 + 1300, 0.4)),
			Arrays.asList(played(1.0, 1.49, 6400, 0.5), played(1.2, 1.3, 6400 + 1260, 0.4)),
			Arrays.asList(played(1.0, 1.49, 6400, 0.5), played(1.2, 1.3, 6400 + 1200, 0.5)),
			Arrays.asList(played(1.0, 1.49, 6400, 0.5), played(1.49, 1.6, 6400 + 1200, 0.4)),
			Arrays.asList(played(1.0, 1.49, 6400, 0.5), played(0.9, 1.0, 6400 + 1200, 0.4)),
			Arrays.asList(played(1.0, 1.49, 6400, 0.5), played(1.2, 1.3, 6400 - 1251, 0.4)),
			Arrays.asList(played(1.0, 1.49, 6400, 0.5), played(1.2, 1.3, 6400 - 1900, 0.4)),
			Arrays.asList(played(1.0, 1.49, 6400, 0.5), played(1.2, 1.3, 6400 - 2400, 0.4)));
		for (List<TGPlayedNote> played : extras) {
			assertEquals(1, judge(Arrays.asList(expected(1.0, 64)), played, TGScoringPreset.NORMAL).getExtras().size(), String.valueOf(played.get(1).getPitch()));
		}
	}

	@Test
	public void anOvertoneNeverPairsAsAWrongPitchSoANoteHeardOnlyAsOneIsMissed() {
		List<TGExpectedNote> chord = Arrays.asList(expected(1.0, 6, 40, 0.5), expected(1.0, 1, 64, 0.5));
		TGJudgement ghost = judge(chord, Arrays.asList(played(1.0, 1.49, 4000, 0.5), played(1.0, 1.3, 2800, 0.1)), TGScoringPreset.NORMAL);
		assertEquals("right, missed", verdict(ghost));
		assertEquals(0, ghost.getExtras().size());
		TGJudgement wrong = judge(chord, Arrays.asList(played(1.0, 1.49, 4000, 0.5), played(1.0, 1.3, 2800, 0.1), played(1.05, 1.49, 6500, 0.4)), TGScoringPreset.NORMAL);
		assertEquals("right, wrong pitch (played F4)", verdict(wrong));
	}

	@Test
	public void aPlayedNoteTheTabExpectsIsNeverAnOvertone() {
		TGJudgement judgement = judge(Arrays.asList(expected(1.0, 1, 76, 0.5), expected(1.0, 2, 64, 0.5)), Arrays.asList(played(1.0, 1.49, 6400, 0.5), played(1.0, 1.49, 7600, 0.1)), TGScoringPreset.NORMAL);
		assertEquals("right, right", verdict(judgement));
		assertEquals(0, judgement.getExtras().size());
	}
}
