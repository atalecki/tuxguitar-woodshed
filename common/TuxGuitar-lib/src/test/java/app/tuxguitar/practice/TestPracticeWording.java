package app.tuxguitar.practice;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import app.tuxguitar.song.models.TGSong;

/**
 * The words the app shows for practice, as keys of its messages and their arguments. Here the messages read back as the
 * key and its arguments, "key(a, b)", so that each test reads what the app looks up. A turn of interleaved practice is
 * worded by its unit's kind and number ("Turn 3 of 12: Line 5"), a beat by its measure and its beat in it, a block of
 * more than one unit by its first and last unit ("Turn 3 of 12: Lines 4–5"), keys of its own; a click-up
 * step by its sections and its tempo, a beat again by measure and beat. A field of a range of units is labelled as it is,
 * or, when the range is given in another kind (beats in measures), in that kind. While a session records, the turn
 * and the rest of a break say the last pass's score, the turn naming its section as the turn names its own. The song
 * has 16 measures of 4/4.
 */
public class TestPracticeWording {

	private static final TGPracticeWording.Messages MESSAGES = (key, arguments) -> key + "(" + String.join(", ", arguments) + ")";

	private final TGSong song = PracticeSongs.song(16);

	private TGPracticeUnit line(int number) {
		return new TGPracticeUnit(TGPracticeUnitKind.LINE, number, 4 * number - 3, 4 * number);
	}

	private TGPracticeUnit beat(int measure, int beat) {
		return TGPracticeUnit.beat(song.getMeasureHeader(measure - 1), beat);
	}

	private static TGPracticePlan plan(TGPracticeUnit unit) {
		return new TGPracticePlan(unit, unit, TGTempoScale.percent(100), 1, false, 0, false);
	}

	// a block of the units from and to
	private static TGPracticePlan plan(TGPracticeUnit from, TGPracticeUnit to) {
		return new TGPracticePlan(from, to, TGTempoScale.percent(100), 1, false, 0, false);
	}

	private static String turn(TGPracticeTurn turn) {
		return TGPracticeWording.turn(turn, MESSAGES);
	}

	// step 5 of 11 of from to, at that rung of the tempo mode
	private static String step(TGPracticeUnit from, TGPracticeUnit to, int rung, TGTempoMode mode) {
		TGClickUpStep step = new TGClickUpStep(5, from, to, 1, 2, rung, mode, TGTempoScale.percent(100));
		return turn(new TGPracticeTurn(5, 11, new TGPracticePlan(new TGClickUpTry(step), 1, false, false)));
	}

	// the sections of step 5 of 11 of from to at 70%: "line(2)", "beat(9, 2)", "sections.line(2, 3)"
	private static String sections(TGPracticeUnit from, TGPracticeUnit to) {
		String read = step(from, to, 70, TGTempoMode.PERCENT);
		return read.substring("transport.click-up.step(5, 11, transport.click-up.".length(), read.length() - ", transport.click-up.tempo.percent(70))".length());
	}

	@Test
	public void aCountedTurnNamesItsUnitsKindAndNumber() {
		assertEquals("transport.practice.turn(3, 12, transport.practice.turn.line(), 5)", turn(new TGPracticeTurn(3, 12, plan(line(5)))));
	}

	// "Turn 3 of 12: Line 5 (play 2 of 3)"; a turn of one play says no play
	@Test
	public void aCountedTurnOfMoreThanOnePlaySaysWhichPlaySounds() {
		TGPracticePlan threePlays = new TGPracticePlan(line(5), line(5), TGTempoScale.percent(100), 3, false, 0, false);
		assertEquals("transport.practice.play(transport.practice.turn(3, 12, transport.practice.turn.line(), 5), 2, 3) | "
			+ "transport.practice.turn(3, 12, transport.practice.turn.line(), 5)", turn(new TGPracticeTurn(3, 12, threePlays, 2)) + " | "
			+ turn(new TGPracticeTurn(3, 12, plan(line(5)), 1)));
	}

	@Test
	public void aCountedTurnOfABeatNamesItsMeasureAndBeat() {
		assertEquals("transport.practice.beat-turn(3, 12, 2, 3)", turn(new TGPracticeTurn(3, 12, plan(beat(2, 3)))));
	}

	@Test
	public void aTimedTurnSaysItsMinutesAndSecondsLeft() {
		assertEquals("transport.practice.timed-turn(3, transport.practice.turn.line(), 5, 1:42)", turn(TGPracticeTurn.timed(3, plan(line(5)), 102)));
	}

	@Test
	public void aTimedTurnOfABeatNamesItsMeasureAndBeat() {
		assertEquals("transport.practice.beat-timed-turn(3, 2, 3, 10:05)", turn(TGPracticeTurn.timed(3, plan(beat(2, 3)), 605)));
	}

	@Test
	public void aBreakNamesTheNextTurnsUnit() {
		assertEquals("transport.practice.break(4, transport.practice.turn.line(), 7, 0:12)", turn(TGPracticeTurn.inBreak(4, plan(line(7)), 12)));
	}

	// the rest over the window names what comes next as the break does: a unit by its kind and number, a beat by its
	// measure and beat, a block by its run
	@Test
	public void aRestNamesTheNextTurnsUnitBeatOrBlock() {
		assertEquals("transport.practice.rest-next(4, transport.practice.turn.line(), 7, 0:12) | transport.practice.beat-rest-next(4, 9, 1, 0:12) | "
			+ "transport.practice.block-rest-next(4, transport.practice.block.line(4, 5), 0:12)",
			restNext(plan(line(7))) + " | " + restNext(plan(beat(9, 1))) + " | " + restNext(plan(line(4), line(5))));
	}

	private static String restNext(TGPracticePlan plan) {
		return TGPracticeWording.restNext(TGPracticeTurn.inBreak(4, plan, 12), MESSAGES);
	}

	// the countdown in minutes and seconds, the seconds two digits
	@Test
	public void theClockShowsMinutesAndTwoDigitSeconds() {
		assertEquals("0:00 0:09 0:12 1:00 10:05", TGPracticeWording.clock(0) + " " + TGPracticeWording.clock(9) + " " + TGPracticeWording.clock(12) + " "
			+ TGPracticeWording.clock(60) + " " + TGPracticeWording.clock(605));
	}

	@Test
	public void aBreakBeforeABeatNamesItsMeasureAndBeat() {
		assertEquals("transport.practice.beat-break(4, 9, 1, 0:00)", turn(TGPracticeTurn.inBreak(4, plan(beat(9, 1)), 0)));
	}

	// a turn whose first and last unit are one unit, built twice, is that unit, not a block
	@Test
	public void aTurnFromAUnitToTheSameUnitIsWordedAsTheUnit() {
		assertEquals("transport.practice.turn(3, 12, transport.practice.turn.line(), 4)", turn(new TGPracticeTurn(3, 12, plan(line(4), line(4)))));
	}

	@Test
	public void aCountedTurnOfABlockNamesItsFirstAndLastUnitAsARun() {
		assertEquals("transport.practice.block-turn(3, 12, transport.practice.block.line(4, 5)) | "
			+ "transport.practice.block-turn(3, 12, transport.practice.block.beat(3, 2, 4, 1))", turn(new TGPracticeTurn(3, 12, plan(line(4), line(5)))) + " | "
				+ turn(new TGPracticeTurn(3, 12, plan(beat(3, 2), beat(4, 1)))));
	}

	@Test
	public void aTimedTurnOfABlockNamesItsRunAndTheTimeLeft() {
		assertEquals("transport.practice.block-timed-turn(3, transport.practice.block.line(4, 5), 1:42)", turn(TGPracticeTurn.timed(3, plan(line(4), line(5)), 102)));
	}

	@Test
	public void aBreakBeforeABlockNamesItsRun() {
		assertEquals("transport.practice.block-break(4, transport.practice.block.beat(3, 2, 4, 1), 0:12)", turn(TGPracticeTurn.inBreak(4, plan(beat(3, 2), beat(4, 1)), 12)));
	}

	private static TGPracticeUnit lick(int number) {
		return TGPracticeUnit.section(number, "Lick " + number, 4 * number - 3, 4 * number);
	}

	// a marked section is named by its marker's title alone, in the keys a block's run is named in
	@Test
	public void aTurnOfASectionNamesItByItsMarkersTitle() {
		assertEquals("transport.practice.block-turn(3, 12, Lick 2) | transport.practice.block-timed-turn(3, Lick 2, 1:42) | "
			+ "transport.practice.block-break(4, Lick 2, 0:12) | transport.practice.block-rest-next(4, Lick 2, 0:12)",
			turn(new TGPracticeTurn(3, 12, plan(lick(2)))) + " | " + turn(TGPracticeTurn.timed(3, plan(lick(2)), 102)) + " | "
				+ turn(TGPracticeTurn.inBreak(4, plan(lick(2)), 12)) + " | " + restNext(plan(lick(2))));
	}

	@Test
	public void aTurnOfABlockOfSectionsNamesItsFirstAndLastByTheirTitles() {
		assertEquals("transport.practice.block-turn(3, 12, transport.practice.block.section(Lick 1, Lick 2))", turn(new TGPracticeTurn(3, 12, plan(lick(1), lick(2)))));
	}

	@Test
	public void aStepNamesItsNumberItsSectionsAndItsTempoInItsMode() {
		assertEquals("transport.click-up.step(5, 11, transport.click-up.section.line(2), transport.click-up.tempo.bpm(84)) "
			+ "transport.click-up.step(5, 11, transport.click-up.section.line(2), transport.click-up.tempo.percent(70))",
			step(line(2), line(2), 84, TGTempoMode.BPM) + " " + step(line(2), line(2), 70, TGTempoMode.PERCENT));
	}

	// a run from a beat to the same beat of the next measure is a run, not one section
	@Test
	public void aStepNamesOneSectionOrARunsFirstAndLastABeatByMeasureAndBeat() {
		assertEquals("section.line(2) sections.line(2, 3) section.beat(9, 2) sections.beat(9, 1, 9, 3) sections.beat(9, 4, 10, 4)",
			sections(line(2), line(2)) + " " + sections(line(2), line(3)) + " " + sections(beat(9, 2), beat(9, 2)) + " " + sections(beat(9, 1), beat(9, 3)) + " "
				+ sections(beat(9, 4), beat(10, 4)));
	}

	@Test
	public void theUnitsPerBlockAreLabelledByTheUnitsKind() {
		assertEquals("transport.practice.units-per-block.measure() transport.practice.units-per-block.beat() transport.practice.units-per-block.section()",
			TGPracticeWording.blockField(TGPracticeUnitKind.MEASURE, MESSAGES) + " " + TGPracticeWording.blockField(TGPracticeUnitKind.BEAT, MESSAGES) + " "
				+ TGPracticeWording.blockField(TGPracticeUnitKind.SECTION, MESSAGES));
	}

	// a section named alone, as a turn names it: a unit by its kind's word and number, a beat by its measure and beat, a
	// block by its run, a marked section by its title
	@Test
	public void aSectionIsNamedAsItsTurnNamesIt() {
		assertEquals("transport.practice.section(transport.practice.turn.line(), 5) | transport.practice.beat-section(2, 3) | "
			+ "transport.practice.block-section(transport.practice.block.line(4, 5)) | transport.practice.block-section(Lick 2)",
			TGPracticeWording.section(plan(line(5)), MESSAGES) + " | " + TGPracticeWording.section(plan(beat(2, 3)), MESSAGES) + " | "
				+ TGPracticeWording.section(plan(line(4), line(5)), MESSAGES) + " | " + TGPracticeWording.section(plan(lick(2)), MESSAGES));
	}

	// "Turn 3 of 12: Line 5 · last: Line 2 82"; a step names its last section as a step names its own ("line 2"); none
	// scored: the turn alone
	@Test
	public void aTurnSaysTheLastPasssSectionAndScore() {
		Optional<TGPassScore> last = Optional.of(new TGPassScore(plan(line(2)), 82));
		assertEquals("transport.practice.last(transport.practice.turn(3, 12, transport.practice.turn.line(), 5), transport.practice.section(transport.practice.turn.line(), 2), 82) | "
			+ "transport.practice.last(transport.click-up.step(5, 11, transport.click-up.section.line(2), transport.click-up.tempo.percent(70)), "
			+ "transport.click-up.section.line(2), 82) | transport.practice.turn(3, 12, transport.practice.turn.line(), 5)",
			TGPracticeWording.turn(new TGPracticeTurn(3, 12, plan(line(5))), last, MESSAGES) + " | "
				+ TGPracticeWording.turn(new TGPracticeTurn(5, 11, stepPlan(line(2), 70)), last, MESSAGES) + " | "
				+ TGPracticeWording.turn(new TGPracticeTurn(3, 12, plan(line(5))), Optional.empty(), MESSAGES));
	}

	// a step names a last section of more than one unit as a step names a run of its own: "lines 2–3"
	@Test
	public void aStepSaysTheLastPasssRunAsAStepNamesARun() {
		Optional<TGPassScore> last = Optional.of(new TGPassScore(plan(line(2), line(3)), 82));
		assertEquals("transport.practice.last(transport.click-up.step(5, 11, transport.click-up.section.line(4), transport.click-up.tempo.percent(70)), "
			+ "transport.click-up.sections.line(2, 3), 82)", TGPracticeWording.turn(new TGPracticeTurn(5, 11, stepPlan(line(4), 70)), last, MESSAGES));
	}

	// the rest over the window: "Rest", its time left, what comes next, and, once a pass is scored, its score
	@Test
	public void theRestSaysTheLastPasssScore() {
		TGPracticeTurn rest = TGPracticeTurn.inBreak(4, plan(line(7)), 12);
		assertEquals("transport.practice.rest(), 0:12, transport.practice.rest-next(4, transport.practice.turn.line(), 7, 0:12), transport.practice.rest-last(75) | "
			+ "transport.practice.rest(), 0:12, transport.practice.rest-next(4, transport.practice.turn.line(), 7, 0:12)",
			String.join(", ", TGPracticeWording.rest(rest, Optional.of(new TGPassScore(plan(line(2)), 75)), MESSAGES)) + " | "
				+ String.join(", ", TGPracticeWording.rest(rest, Optional.empty(), MESSAGES)));
	}

	// a try of step 5 of line 2 at 84%: the try at the step (from 1), so many rungs down at the rung given
	private TGPracticePlan tryPlan(int attempt, int down, int rung) {
		TGClickUpStep step = new TGClickUpStep(5, line(2), line(2), 1, 2, 84, TGTempoMode.PERCENT, TGTempoScale.percent(84));
		return new TGPracticePlan(new TGClickUpTry(step, attempt, down, 0, rung, TGTempoScale.percent(rung)), 1, false, false);
	}

	private static final String STEP_5 = "transport.click-up.step(5, 23, transport.click-up.section.line(2), transport.click-up.tempo.percent(84))";

	// "Step 5 of 23: line 2 at 84%" for its first try, "· try 2" after it at its tempo, "· slower try at 80%" for a slower
	// try, which names the rung it plays at
	@Test
	public void aTryAfterTheFirstSaysWhichTryItIsAndASlowerTryTheTempoItPlaysAt() {
		assertEquals(STEP_5 + " | transport.click-up.try(" + STEP_5 + ", 2) | transport.click-up.slower-try(" + STEP_5 + ", transport.click-up.tempo.percent(80))",
			turn(new TGPracticeTurn(5, 23, tryPlan(1, 0, 84))) + " | " + turn(new TGPracticeTurn(5, 23, tryPlan(2, 0, 84))) + " | "
				+ turn(new TGPracticeTurn(5, 23, tryPlan(3, 1, 80))));
	}

	// the turn a try plays as counts the tries; "Step 5" is the step's place in the ladder, "of 23" the ladder's steps
	@Test
	public void aStepIsNumberedByItsPlaceInTheLadderWhateverTheTurn() {
		assertEquals(STEP_5, turn(new TGPracticeTurn(9, 23, tryPlan(1, 0, 84))));
	}

	// the last score follows the try
	@Test
	public void theLastScoreFollowsTheTry() {
		Optional<TGPassScore> last = Optional.of(new TGPassScore(plan(line(2)), 75));
		assertEquals("transport.practice.last(transport.click-up.try(" + STEP_5 + ", 2), transport.click-up.section.line(2), 75)",
			TGPracticeWording.turn(new TGPracticeTurn(5, 23, tryPlan(2, 0, 84)), last, MESSAGES));
	}

	// a pass not scored (scoring failed, or took too long) says so in place of its score, in the turn and the rest; its
	// score reads 0
	@Test
	public void aPassNotScoredSaysSoInPlaceOfItsScore() {
		Optional<TGPassScore> last = Optional.of(TGPassScore.notScored(plan(line(2))));
		TGPracticeTurn rest = TGPracticeTurn.inBreak(4, plan(line(7)), 12);
		assertEquals("transport.practice.last(transport.click-up.try(" + STEP_5 + ", 2), transport.click-up.section.line(2), transport.practice.not-scored()) | "
			+ "transport.practice.rest-last(transport.practice.not-scored()) | false 0",
			TGPracticeWording.turn(new TGPracticeTurn(5, 23, tryPlan(2, 0, 84)), last, MESSAGES) + " | " + TGPracticeWording.rest(rest, last, MESSAGES)[3] + " | "
				+ last.get().isScored() + " " + last.get().getScore());
	}

	// in the gap after a step, while the course waits for its scores: "Scoring…", the last score or not
	@Test
	public void whileTheCourseWaitsForAStepsScoresTheTurnSaysScoring() {
		TGPracticeTurn gap = TGPracticeTurn.scoring(5, 23, tryPlan(1, 0, 84));
		assertEquals("transport.click-up.scoring() transport.click-up.scoring() true", turn(gap) + " "
			+ TGPracticeWording.turn(gap, Optional.of(new TGPassScore(plan(line(2)), 75)), MESSAGES) + " " + gap.isScoring());
	}

	// a timed turn, a break and the gap name no play but the first; the gap has no time left
	@Test
	public void aTimedTurnABreakAndTheGapSayNoPlayButTheFirst() {
		TGPracticeTurn gap = TGPracticeTurn.scoring(5, 23, tryPlan(1, 0, 84));
		assertEquals("1 1 1 0", TGPracticeTurn.timed(3, plan(line(5)), 60).getPlay() + " " + TGPracticeTurn.inBreak(4, plan(line(7)), 12).getPlay() + " "
			+ gap.getPlay() + " " + gap.getSecondsLeft());
	}

	// a turn, a break and a step are no gap
	@Test
	public void onlyTheGapIsScoring() {
		assertEquals("false false false", new TGPracticeTurn(3, 12, plan(line(5))).isScoring() + " " + TGPracticeTurn.inBreak(4, plan(line(7)), 12).isScoring() + " "
			+ new TGPracticeTurn(5, 23, tryPlan(2, 0, 84)).isScoring());
	}

	// a click-up step's plan: the units from and to at the percent
	private static TGPracticePlan stepPlan(TGPracticeUnit unit, int percent) {
		return new TGPracticePlan(new TGClickUpTry(new TGClickUpStep(5, unit, unit, 1, 2, percent, TGTempoMode.PERCENT, TGTempoScale.percent(percent))), 1, false, false);
	}
}
