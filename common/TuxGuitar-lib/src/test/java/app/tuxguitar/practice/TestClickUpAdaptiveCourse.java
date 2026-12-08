package app.tuxguitar.practice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;

import org.junit.jupiter.api.Test;

import app.tuxguitar.song.models.TGSong;

/**
 * Interleaved click-up adapting to my scores (TGClickUpLadder.course of a play recording armed tracks): a turn per try
 * of a step, each decided on the results of the passes of the try before, told one at a time. A try made goes on up the
 * ladder; one that misses plays its step again; after so many misses in a row the next try is a rung slower, never
 * below the first rung, and a slower try made goes straight back up to the step's own rung. A try is made when every
 * pass on every track recorded makes the score to go on (rounded, inclusive) or has nothing to score; one miss decides
 * it at once. Repeat step and Previous step plan the first try of the step chosen in place of the turn. The song has 64
 * measures of 4/4 at 120 bpm; the passage is measures 1 to 2, 50% to 100% by 25%: the steps 1@50%, 1@75%, 1@100%,
 * 1-2@50%, 2@75%, 1-2@100%; the score to go on 90, 2 misses before a slower try.
 */
public class TestClickUpAdaptiveCourse {

	private final TGSong song = PracticeSongs.song(64);
	private final TGClickUpSettings settings = new TGClickUpSettings();

	public TestClickUpAdaptiveCourse() {
		settings.setPassageFrom(1);
		settings.setPassageTo(2);
		settings.setStart(50);
		settings.setGoal(100);
		settings.setIncrement(25);
		settings.setAdapting(true);
		settings.setBar(90);
		settings.setMisses(2);
	}

	private TGPracticeCourse course(int recording) throws TGPracticeRefusal {
		return TGClickUpLadder.of(settings, song).course(header -> 4, recording);
	}

	private static TGPracticeAdapting adapting(TGPracticeCourse course) {
		return course.getAdapting().get();
	}

	// a pass's results on the tracks recorded, one each: a score, or "-" for nothing to score
	private static void pass(TGPracticeAdapting adapting, TGPracticePlan plan, String results) {
		for (String result : results.split(" and ")) {
			if ("-".equals(result)) {
				adapting.unscored(plan);
			} else {
				adapting.scored(new TGPassScore(plan, Integer.parseInt(result)));
			}
		}
	}

	// the tries the course plans while it is told the passes' results, a pass's on each track ("95 and 80"), each try
	// as many passes as the ladder's; the try after the last told is planned too, and " | climbed" once none follows
	private String climb(int recording, String passes) throws TGPracticeRefusal {
		TGPracticeCourse course = course(recording);
		Iterator<String> results = Arrays.asList(passes.split(", ")).iterator();
		List<String> tries = new ArrayList<String>();
		while (!adapting(course).isClimbed()) {
			TGPracticePlan plan = course.next();
			tries.add(String.valueOf(plan.getTry().get()));
			if (!results.hasNext()) {
				return String.join(", ", tries);
			}
			for (int pass = 0; pass < plan.getPasses(); pass++) {
				pass(adapting(course), plan, results.next());
			}
		}
		return String.join(", ", tries) + " | climbed";
	}

	private String climb(String passes) throws TGPracticeRefusal {
		return climb(1, passes);
	}

	@Test
	public void eachStepMadeGoesOnUpTheLadderAsWrittenUntilItIsClimbed() throws TGPracticeRefusal {
		assertEquals("1@50%, 1@75%, 1@100%, 1-2@50%, 2@75%, 1-2@100% | climbed", climb("95, 90, 100, 92, 99, 90"));
	}

	// 90 makes it, 89 misses
	@Test
	public void aPassBelowTheScoreToGoOnPlaysItsStepAgainUntilItIsMade() throws TGPracticeRefusal {
		assertEquals("1@50%, 1@75%, 1@75% try 2 | 1@50%, 1@75%, 1@75% try 2, 1@100%", climb("95, 89") + " | " + climb("95, 89, 90"));
	}

	@Test
	public void twoMissesInARowPlayTheStepOneRungSlowerAndMakingItThereGoesStraightBackUp() throws TGPracticeRefusal {
		assertEquals("1@50%, 1@75%, 1@75% try 2, 1@75% slower at 50%, 1@75% try 4, 1@100%", climb("95, 80, 80, 90, 95"));
	}

	// step 3 at 100% goes to 75%, then 50%, then straight back to 100%
	@Test
	public void eachTwoMissesMoreGoOneRungSlowerAgain() throws TGPracticeRefusal {
		assertEquals("1@50%, 1@75%, 1@100%, 1@100% try 2, 1@100% slower at 75%, 1@100% slower at 75%, 1@100% slower at 50%, 1@100% try 6",
			climb("95, 95, 80, 80, 80, 80, 95"));
	}

	// step 2's slower tries stay at 50%, the first rung; step 1 at the first rung plays again at its own
	@Test
	public void noTryIsSlowerThanTheFirstRung() throws TGPracticeRefusal {
		assertEquals("1@50%, 1@75%, 1@75% try 2, 1@75% slower at 50%, 1@75% slower at 50%, 1@75% slower at 50% | 1@50%, 1@50% try 2, 1@50% try 3, 1@50% try 4, 1@75%",
			climb("95, 80, 80, 80, 80") + " | " + climb("80, 80, 80, 95"));
	}

	// with 1 miss before a slower try, the first miss brings it
	@Test
	public void theMissesBeforeASlowerTryAreTheSettings() throws TGPracticeRefusal {
		settings.setMisses(1);
		assertEquals("1@50%, 1@75%, 1@75% slower at 50%, 1@75% try 3", climb("95, 80, 95"));
	}

	@Test
	public void aPassWithNothingToScoreCountsAsMade() throws TGPracticeRefusal {
		assertEquals("1@50%, 1@75%, 1@100%, 1-2@50%, 2@75%, 1-2@100% | climbed", climb("-, -, -, -, -, -"));
	}

	@Test
	public void theLastStepMissedIsPlayedAgainRatherThanEndingTheClimb() throws TGPracticeRefusal {
		assertEquals("1@50%, 1@75%, 1@100%, 1-2@50%, 2@75%, 1-2@100%, 1-2@100% try 2", climb("95, 95, 95, 95, 95, 80"));
	}

	// two passes a step: both make it, or the try misses
	@Test
	public void aTryOfSeveralPassesIsMadeOnlyWhenEveryPassMakesIt() throws TGPracticeRefusal {
		settings.setPasses(2);
		assertEquals("1@50%, 1@75% | 1@50%, 1@50% try 2 | 1@50%, 1@50% try 2", climb("95, 95") + " | " + climb("95, 80") + " | " + climb("80, 95"));
	}

	@Test
	public void aPassIsMadeOnlyWhenItMakesItOnEveryTrackRecorded() throws TGPracticeRefusal {
		assertEquals("1@50%, 1@75%, 1@100% | 1@50%, 1@75%, 1@75% try 2 | 1@50%, 1@75%, 1@75% try 2",
			climb(2, "95 and 95, 95 and 95") + " | " + climb(2, "95 and 95, 95 and 80") + " | " + climb(2, "95 and 95, 80 and 95"));
	}

	// the first try is decided at once; a try waits on its results, all of them made, or one missed
	@Test
	public void aTryIsDecidedOnceEveryResultIsMadeOrOneMisses() throws TGPracticeRefusal {
		settings.setPasses(2);
		TGPracticeCourse course = course(1);
		TGPracticeAdapting adapting = adapting(course);
		boolean first = adapting.isDecided();
		TGPracticePlan plan = course.next();
		boolean planned = adapting.isDecided();
		pass(adapting, plan, "95");
		boolean onePass = adapting.isDecided();
		pass(adapting, plan, "95");
		boolean twoPasses = adapting.isDecided();
		TGPracticePlan second = course.next();
		pass(adapting, second, "80");
		assertEquals("true false false true true", first + " " + planned + " " + onePass + " " + twoPasses + " " + adapting.isDecided());
	}

	// a result of a turn other than the one planned last, or once its try is decided, decides nothing
	@Test
	public void aResultOfAnotherTurnOrOfATryDecidedIsNotLookedAt() throws TGPracticeRefusal {
		TGPracticeCourse course = course(1);
		TGPracticeAdapting adapting = adapting(course);
		TGPracticePlan first = course.next();
		pass(adapting, first, "80");
		pass(adapting, first, "95");
		TGPracticePlan again = course.next();
		pass(adapting, first, "95");
		boolean late = adapting.isDecided();
		pass(adapting, again, "95");
		assertEquals("1@50% try 2 false 1@75%", again.getTry().get() + " " + late + " " + course.next().getTry().get());
	}

	// a try is planned only once decided, and none once the ladder is climbed
	@Test
	public void noTurnIsPlannedBeforeItIsDecidedNorOnceTheLadderIsClimbed() throws TGPracticeRefusal {
		settings.setGoal(50);
		settings.setPassageTo(1);
		TGPracticeCourse course = course(1);
		TGPracticePlan plan = course.next();
		assertThrows(IllegalStateException.class, course::ahead);
		pass(adapting(course), plan, "95");
		assertEquals("true", String.valueOf(adapting(course).isClimbed()));
		assertThrows(IllegalStateException.class, course::next);
	}

	// a slower try plays its rung's scale; no turn is the last as planned; the course counts the ladder's steps, is not
	// timed, and has steps to go back over
	@Test
	public void aSlowerTryPlaysAtItsRungAndNoTurnIsPlannedAsTheLast() throws TGPracticeRefusal {
		settings.setMisses(1);
		TGPracticeCourse course = course(1);
		TGPracticePlan first = course.next();
		pass(adapting(course), first, "95");
		pass(adapting(course), course.next(), "80");
		TGPracticePlan slower = course.next();
		assertEquals("1@75% slower at 50% 1/2 1-1 x1 false | 6 false true", slower.getTry().get() + " " + slower.getScale() + " " + slower.getFirstMeasure() + "-"
			+ slower.getLastMeasure() + " x" + slower.getPasses() + " " + slower.isLast() + " | " + course.getTurns() + " " + course.isTimed() + " " + course.getSteps().isPresent());
	}

	// in bpm, against measure 1's 120 bpm: a slower try at 60 bpm plays at half the written tempo
	@Test
	public void aSlowerTryInBpmIsNamedAndPlayedInBpm() throws TGPracticeRefusal {
		settings.setTempoMode(TGTempoMode.BPM);
		settings.setStart(60);
		settings.setGoal(120);
		settings.setIncrement(30);
		settings.setMisses(1);
		TGPracticeCourse course = course(1);
		pass(adapting(course), course.next(), "95");
		pass(adapting(course), course.next(), "80");
		TGPracticePlan slower = course.next();
		assertEquals("1@90 bpm slower at 60 bpm 1/2", slower.getTry().get() + " " + slower.getScale());
	}

	// the turns planned: 1@50% made, 1@75% missed (turn 2), its try 2 (turn 3) under way, then the step chosen: "the turn
	// it plays as | the try planned, then the try after it once made"
	private String chosen(boolean repeat) throws TGPracticeRefusal {
		TGPracticeCourse course = course(1);
		TGPracticeAdapting adapting = adapting(course);
		pass(adapting, course.next(), "95");
		pass(adapting, course.next(), "80");
		TGPracticePlan underWay = course.next();
		TGPracticeSteps steps = course.getSteps().get();
		int turn = (repeat ? steps.repeat(3) : steps.previous(3));
		boolean decided = adapting.isDecided();
		pass(adapting, underWay, "80");
		TGPracticePlan chosen = course.next();
		pass(adapting, chosen, "80");
		String missed = String.valueOf(course.next().getTry().get());
		return turn + " " + decided + " | " + chosen.getTry().get() + ", " + missed;
	}

	// the step chosen is planned at once as its first try, at its own tempo, its misses from 0: one miss plays it again
	// (try 2), not slower; a result of the turn it replaced is not looked at
	@Test
	public void repeatStepAndPreviousStepPlanTheFirstTryOfTheStepChosenInPlaceOfTheTurn() throws TGPracticeRefusal {
		assertEquals("3 true | 1@75%, 1@75% try 2 || 3 true | 1@50%, 1@50% try 2", chosen(true) + " || " + chosen(false));
	}

	// during step 1, Previous step plans step 1 again
	@Test
	public void previousStepDuringTheFirstStepPlansItAgain() throws TGPracticeRefusal {
		TGPracticeCourse course = course(1);
		course.next();
		int turn = course.getSteps().get().previous(1);
		assertEquals("1 1@50%", turn + " " + course.next().getTry().get());
	}
}
