package app.tuxguitar.practice;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Collections;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import app.tuxguitar.song.models.TGSong;

/**
 * A session's schedule plans its turns one by one as they are chosen: how many passes each plays, and whether another
 * follows it, after a break of so many seconds. Without the interval clock a turn plays its unit its plays per turn
 * (once until set), for the number of turns set; with it, a turn loops its unit for the turn's time, as long as its measures take at their tempos and
 * the session's tempo, and the session's time decides the last turn. The song has 64 measures of 4/4 at 120 bpm (2
 * seconds a measure), and a Count In is 4 clicks (2 seconds).
 */
public class TestPracticeSchedule {

	private final TGSong song = PracticeSongs.song(64);
	private final TGPracticeSettings settings = new TGPracticeSettings();

	// turns the interval clock on: turns of 1 minute, breaks of 10 seconds, a session of 1 minute
	private void clockOn() {
		TestPracticeClock.turnOn(settings, 1, 10, 1);
	}

	private TGPracticeSchedule schedule(TGPracticeUnitKind kind, int from, int to, int clicks, int percent) throws TGPracticeRefusal {
		return schedule(kind, from, to, clicks, TGTempoMode.PERCENT, percent);
	}

	private TGPracticeSchedule schedule(TGPracticeUnitKind kind, int from, int to, int clicks, TGTempoMode mode, int tempo) throws TGPracticeRefusal {
		settings.setUnit(kind);
		settings.setPool(from, to);
		settings.setTempoMode(mode);
		settings.setTempo(tempo);
		return TGPracticeSession.start(settings, song).schedule(header -> clicks);
	}

	// "29 passes, break 10" or, for the session's last turn, "29 passes, last" (no break after it)
	private static String plan(TGPracticePlan plan) {
		if (plan.isLast()) {
			return plan.getPasses() + " passes, last" + (plan.getBreakSeconds() == 0 ? "" : " and a break of " + plan.getBreakSeconds());
		}
		return plan.getPasses() + " passes, break " + plan.getBreakSeconds();
	}

	private String plans(TGPracticeSchedule schedule, TGPracticeBlock block, int turns) {
		StringBuilder plans = new StringBuilder();
		for (int turn = 0; turn < turns; turn++) {
			plans.append(plan(schedule.plan(block))).append("; ");
		}
		return plans.toString();
	}

	// the unit of the kind with that number, a block of its own
	private TGPracticeBlock unit(TGPracticeUnitKind kind, int number) throws TGPracticeRefusal {
		return block(TGPracticeGrouping.of(4, 4).unit(kind, number, 64));
	}

	private static TGPracticeBlock block(TGPracticeUnit unit) throws TGPracticeRefusal {
		return TGPracticeBlock.blocks(Collections.singletonList(unit), 1).get(0);
	}

	// so many turns of the first unit of the kind, planned by the schedule of a pool of units 1 to the one given
	private String planned(TGPracticeUnitKind kind, int to, int clicks, int percent, int turns) throws TGPracticeRefusal {
		return plans(schedule(kind, 1, to, clicks, percent), unit(kind, 1), turns);
	}

	@Test
	public void withoutTheClockATurnPlaysItsUnitOnceForTheTurnsSet() throws TGPracticeRefusal {
		settings.setTurns(3);
		assertEquals("1 passes, break 0; 1 passes, break 0; 1 passes, last; ", planned(TGPracticeUnitKind.MEASURE, 4, 4, 100, 3));
	}

	// with the clock a turn loops its unit for the turn's minutes and the session's time decides the last turn: each
	// case's clock (turn minutes, break seconds, session minutes), the pool's kind (units 1 to 4), the Count In's clicks,
	// the percent, and the plans of so many turns of unit 1
	@TestFactory
	public Stream<DynamicTest> withTheClockATurnLoopsItsUnitAndTheSessionsTimeDecidesTheLastTurn() {
		return Stream.of(
			timed("a measure loops for the turn, two turns in two minutes", "29 passes, break 10; 29 passes, last; ", new int[] {1, 10, 2}, TGPracticeUnitKind.MEASURE, 4, 100, 2),
			// turns of 66 seconds and breaks of 10: the third starts at 152 seconds, before the 3 minutes are up
			timed("the session's time counts every turn and break planned so far", "8 passes, break 10; 8 passes, break 10; 8 passes, last; ", new int[] {1, 10, 3},
				TGPracticeUnitKind.LINE, 4, 100, 3),
			timed("at half the tempo a pass and its Count In last twice as long", "4 passes, last; ", new int[] {1, 10, 1}, TGPracticeUnitKind.LINE, 4, 50, 1),
			timed("without a Count In a turn is its passes alone", "8 passes, break 0; 8 passes, last; ", new int[] {1, 0, 2}, TGPracticeUnitKind.LINE, 0, 100, 2));
	}

	private DynamicTest timed(String name, String plans, int[] clock, TGPracticeUnitKind kind, int clicks, int percent, int turns) {
		return DynamicTest.dynamicTest(name, () -> {
			TestPracticeClock.turnOn(settings, clock[0], clock[1], clock[2]);
			assertEquals(plans, planned(kind, 4, clicks, percent, turns));
		});
	}

	// line 1: measures 1 and 2 at 120 bpm, 3 and 4 at 60 bpm: 12 seconds a pass after a Count In of 2
	@Test
	public void aPassLastsAsLongAsItsMeasuresTakeAtTheirOwnTempos() throws TGPracticeRefusal {
		song.getMeasureHeader(2).getTempo().setQuarterValue(60);
		song.getMeasureHeader(3).getTempo().setQuarterValue(60);
		clockOn();
		assertEquals("5 passes, last; ", planned(TGPracticeUnitKind.LINE, 4, 4, 100, 1));
	}

	// the Count In is a beat of its first measure's time signature a click: 3 clicks of an eighth in 6/8 at 120 bpm
	// last 0.75 seconds, a measure of 6/8 1.5: 39 passes take 59.25 seconds, the 40th starts before the minute is up
	@Test
	public void theCountInLastsItsClicksAtItsFirstMeasuresBeat() throws TGPracticeRefusal {
		song.getMeasureHeader(0).getTimeSignature().setNumerator(6);
		song.getMeasureHeader(0).getTimeSignature().getDenominator().setValue(8);
		clockOn();
		assertEquals("40 passes, last; ", planned(TGPracticeUnitKind.MEASURE, 1, 3, 100, 1));
	}

	// line 2 is measures 5 to 8
	@Test
	public void aTurnIsPlannedToPlayItsUnitAtTheSessionsTempoScale() throws TGPracticeRefusal {
		TGPracticePlan plan = schedule(TGPracticeUnitKind.LINE, 1, 4, 4, 50).plan(unit(TGPracticeUnitKind.LINE, 2));
		assertEquals("Line 2 Line 2 5-8 1/2", plan.getFrom() + " " + plan.getTo() + " " + plan.getFirstMeasure() + "-" + plan.getLastMeasure() + " " + plan.getScale());
	}

	// line 3 (measures 9 to 12) written at 90 bpm, line 1 at 120: at 60 bpm each turn's first measure plays at 60, line
	// 1 at 1/2 and line 3 at 2/3; at 50% both at 1/2
	@Test
	public void aTempoInBpmIsReadAgainstEachTurnsFirstMeasure() throws TGPracticeRefusal {
		song.getMeasureHeader(8).getTempo().setQuarterValue(90);
		TGPracticeSchedule bpm = schedule(TGPracticeUnitKind.LINE, 1, 4, 4, TGTempoMode.BPM, 60);
		TGPracticeSchedule percent = schedule(TGPracticeUnitKind.LINE, 1, 4, 4, TGTempoMode.PERCENT, 50);
		assertEquals("1/2 2/3 1/2 1/2", bpm.plan(unit(TGPracticeUnitKind.LINE, 1)).getScale() + " " + bpm.plan(unit(TGPracticeUnitKind.LINE, 3)).getScale() + " "
			+ percent.plan(unit(TGPracticeUnitKind.LINE, 1)).getScale() + " " + percent.plan(unit(TGPracticeUnitKind.LINE, 3)).getScale());
	}

	// line 3 written at 90 bpm, at 60 bpm: its Count In 4 seconds, a pass 16; the 4th pass starts at 52 seconds. Read
	// against line 1's 120 instead it would last 5.33 and 21.33 seconds, 3 passes
	@Test
	public void aTimedTurnLastsAtItsOwnTurnsTempo() throws TGPracticeRefusal {
		for (int measure = 9; measure <= 12; measure++) {
			song.getMeasureHeader(measure - 1).getTempo().setQuarterValue(90);
		}
		clockOn();
		assertEquals("4 passes, last", plan(schedule(TGPracticeUnitKind.LINE, 1, 4, 4, TGTempoMode.BPM, 60).plan(unit(TGPracticeUnitKind.LINE, 3))));
	}

	@Test
	public void aTimedTurnIsPlannedToPlayItsUnit() throws TGPracticeRefusal {
		clockOn();
		TGPracticePlan plan = schedule(TGPracticeUnitKind.LINE, 1, 4, 4, 100).plan(unit(TGPracticeUnitKind.LINE, 3));
		assertEquals("Line 3 Line 3 9-12", plan.getFrom() + " " + plan.getTo() + " " + plan.getFirstMeasure() + "-" + plan.getLastMeasure());
	}

	// line 2 is measures 5 to 8 (ticks 16320 to 31680); beat 2 of measure 1 is ticks 1920 to 2880, its joint beat 3
	@Test
	public void aPlanSpansItsUnitsAndABeatsJoint() throws TGPracticeRefusal {
		TGPracticePlan line = schedule(TGPracticeUnitKind.LINE, 1, 4, 4, 100).plan(unit(TGPracticeUnitKind.LINE, 2));
		TGPracticePlan beat = schedule(TGPracticeUnitKind.BEAT, 1, 4, 4, 100).plan(block(TGPracticeUnit.beat(song.getMeasureHeader(0), 2)));
		assertEquals("16320 31680 31680 | 1920 2880 3840", spans(line) + " | " + spans(beat));
	}

	// measures 2-3 in blocks of 2 of measures 1 to 3; the block m1b4-m2b1 of beats over measures 1 to 2 plays from
	// m1b4 (tick 3840) through the barline to its joint m2b2 (5760 to 6720)
	@Test
	public void aTurnPlansItsBlockFromItsFirstUnitToItsLastAndABeatBlocksJoint() throws TGPracticeRefusal {
		settings.setUnitsPerBlock(2);
		TGPracticeSchedule measures = schedule(TGPracticeUnitKind.MEASURE, 1, 3, 4, 100);
		TGPracticePlan measure = measures.plan(TGPracticeSession.start(settings, song).getPool().get(1));
		TGPracticeSchedule beats = schedule(TGPracticeUnitKind.BEAT, 1, 2, 4, 100);
		TGPracticePlan beat = beats.plan(TGPracticeSession.start(settings, song).getPool().get(3));
		assertEquals("Measure 2 Measure 3 2-3 | Measure 1 beat 4 Measure 2 beat 1 3840 5760 6720", measure.getFrom() + " " + measure.getTo() + " "
			+ measure.getFirstMeasure() + "-" + measure.getLastMeasure() + " | " + beat.getFrom() + " " + beat.getTo() + " " + spans(beat));
	}

	// a block of 2 measures, 4 seconds, after a Count In of 2: pass 15 starts at 58 seconds
	@Test
	public void aTimedTurnLoopsItsBlock() throws TGPracticeRefusal {
		settings.setUnitsPerBlock(2);
		clockOn();
		TGPracticeSchedule timed = schedule(TGPracticeUnitKind.MEASURE, 1, 3, 4, 100);
		assertEquals("15 passes, last", plan(timed.plan(TGPracticeSession.start(settings, song).getPool().get(0))));
	}

	private String spans(TGPracticePlan plan) {
		TGPracticeSpan span = plan.span(song);
		return span.getStart() + " " + span.getJoint() + " " + span.getEnd();
	}

	// a timed turn of a beat (Count In 2 seconds) loops the beat and its joint: beat 2 of measure 1 and beat 3, 1 second;
	// beat 4 and measure 2's first, at 60 bpm, 1.5 seconds; the song's last beat alone, half a second
	@Test
	public void aTimedBeatsPassIsTheBeatAndItsJointEachAtItsMeasuresTempo() throws TGPracticeRefusal {
		song.getMeasureHeader(1).getTempo().setQuarterValue(60);
		assertEquals("58 passes, last | 39 passes, last | 116 passes, last", timedBeat(1, 2) + " | " + timedBeat(1, 4) + " | " + timedBeat(64, 4));
	}

	private String timedBeat(int measure, int beat) throws TGPracticeRefusal {
		clockOn();
		TGPracticeSchedule timed = schedule(TGPracticeUnitKind.BEAT, 1, 64, 4, 100);
		return plan(timed.plan(block(TGPracticeUnit.beat(song.getMeasureHeader(measure - 1), beat))));
	}

	// without a Count In before each turn a timed turn is its passes alone, the function's 4 clicks and "Count In before
	// every pass" taking no part: 8 passes of a line, not 6
	@Test
	public void withoutACountInBeforeEachTurnATimedTurnIsItsPassesAlone() throws TGPracticeRefusal {
		settings.setCountInEachTurn(false);
		settings.setCountInEveryPass(true);
		clockOn();
		TGPracticePlan plan = schedule(TGPracticeUnitKind.LINE, 1, 4, 4, 100).plan(unit(TGPracticeUnitKind.LINE, 1));
		assertEquals("8 passes, last false", plan(plan) + " " + plan.isCountInEveryPass());
	}

	// timed or counted, a plan says whether a Count In comes before every pass
	@Test
	public void aPlanSaysWhetherACountInComesBeforeEveryPass() throws TGPracticeRefusal {
		settings.setCountInEveryPass(true);
		clockOn();
		TGPracticeSchedule timed = schedule(TGPracticeUnitKind.LINE, 1, 4, 4, 100);
		TGPracticePlan plan = timed.plan(unit(TGPracticeUnitKind.LINE, 1));
		settings.setIntervalClock(false);
		boolean counted = schedule(TGPracticeUnitKind.LINE, 1, 4, 4, 100).plan(unit(TGPracticeUnitKind.LINE, 1)).isCountInEveryPass();
		// without a Count In before each turn there is none to put before every pass
		settings.setCountInEachTurn(false);
		boolean none = schedule(TGPracticeUnitKind.LINE, 1, 4, 4, 100).plan(unit(TGPracticeUnitKind.LINE, 1)).isCountInEveryPass();
		settings.setCountInEachTurn(true);
		settings.setCountInEveryPass(false);
		boolean off = schedule(TGPracticeUnitKind.LINE, 1, 4, 4, 100).plan(unit(TGPracticeUnitKind.LINE, 1)).isCountInEveryPass();
		assertEquals("6 passes, last true true false false", plan(plan) + " " + plan.isCountInEveryPass() + " " + counted + " " + none + " " + off);
	}

	// counted, a turn plays its unit its plays per turn; timed, the turn's minutes decide its passes
	@Test
	public void withPlaysPerTurnACountedTurnPlaysItsUnitSoManyTimesAndATimedOneAsItsTimeSays() throws TGPracticeRefusal {
		settings.setTurns(2);
		settings.setPlaysPerTurn(3);
		String counted = planned(TGPracticeUnitKind.MEASURE, 4, 4, 100, 2);
		clockOn();
		assertEquals("3 passes, break 0; 3 passes, last; | 29 passes, last; ", counted + "| " + planned(TGPracticeUnitKind.MEASURE, 4, 4, 100, 1));
	}

	@Test
	public void fewerThanOnePlayPerTurnIsRefused() {
		settings.setPlaysPerTurn(0);
		assertEquals("A turn plays its block at least once.", PracticeRefusals.outcome(() -> schedule(TGPracticeUnitKind.MEASURE, 1, 4, 4, 100)));
	}
}
