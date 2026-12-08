package app.tuxguitar.practice;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.function.ToIntFunction;

import org.junit.jupiter.api.Test;

import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.song.models.TGSong;

/**
 * Adapt to my scores, as set and checked when interleaved click-up starts: off until turned on, with a score to go on of
 * 90 (from 50 to 100) and 3 misses before a slower try (from 1 to 10), which are refused outside their bounds only
 * while it is on. On, it needs a track armed to record from: the course of a play recording on no track is refused;
 * with one or more it is the adaptive course, which the scores decide. Off, the course is the steps as written,
 * whatever records. The song has 64 measures of 4/4 at 120 bpm; the passage is measures 1 to 2, 50% to 100% by 25%.
 */
public class TestClickUpAdapting {

	private static final ToIntFunction<TGMeasureHeader> CLICKS = header -> 4;

	private final TGSong song = PracticeSongs.song(64);
	private final TGClickUpSettings settings = new TGClickUpSettings();

	public TestClickUpAdapting() {
		settings.setPassageFrom(1);
		settings.setPassageTo(2);
		settings.setStart(50);
		settings.setGoal(100);
		settings.setIncrement(25);
	}

	private String start(int bar, int misses) {
		settings.setBar(bar);
		settings.setMisses(misses);
		return PracticeRefusals.outcome(() -> TGClickUpLadder.of(settings, song));
	}

	// the course of a play recording on so many armed tracks: "accepted", or why it is refused
	private String course(int recording) {
		return PracticeRefusals.outcome(() -> TGClickUpLadder.of(settings, song).course(CLICKS, recording));
	}

	@Test
	public void adaptingIsOffWithAScoreToGoOnOf90And3MissesBeforeASlowerTryUntilChanged() {
		assertEquals("false 90 3", settings.isAdapting() + " " + settings.getBar() + " " + settings.getMisses());
	}

	@Test
	public void theSettingsKeepWhatIsSet() {
		settings.setAdapting(true);
		settings.setBar(75);
		settings.setMisses(5);
		assertEquals("true 75 5", settings.isAdapting() + " " + settings.getBar() + " " + settings.getMisses());
	}

	@Test
	public void anAdaptiveClickUpIsRefusedWhenItsScoreToGoOnOrMissesLieOutsideTheirBounds() {
		settings.setAdapting(true);
		assertEquals(String.join("\n", "The score to go on is between 50 and 100.", "accepted", "accepted", "The score to go on is between 50 and 100.",
			"Between 1 and 10 misses come before a slower try.", "accepted", "accepted", "Between 1 and 10 misses come before a slower try."),
			String.join("\n", start(49, 3), start(50, 3), start(100, 3), start(101, 3), start(90, 0), start(90, 1), start(90, 10), start(90, 11)));
	}

	@Test
	public void theScoreToGoOnAndTheMissesTakeNoPartWhileAdaptingIsOff() {
		assertEquals("accepted accepted", start(0, 0) + " " + start(101, 11));
	}

	@Test
	public void theLadderCarriesWhetherItAdaptsItsScoreToGoOnAndItsMisses() throws TGPracticeRefusal {
		settings.setAdapting(true);
		settings.setBar(85);
		settings.setMisses(2);
		TGClickUpLadder ladder = TGClickUpLadder.of(settings, song);
		assertEquals("true 85 2", ladder.isAdapting() + " " + ladder.getBar() + " " + ladder.getMisses());
	}

	@Test
	public void adaptingNeedsATrackArmedToRecordFrom() {
		settings.setAdapting(true);
		assertEquals("Adapt to my scores needs a track armed to record from. | accepted | accepted", course(0) + " | " + course(1) + " | " + course(2));
	}

	// what the Click-Up panel asks before it offers "Adapt to my scores": the course's own rule
	@Test
	public void onlyAPlayRecordingATrackCanAdapt() {
		assertEquals("false true true", TGClickUpLadder.canAdapt(0) + " " + TGClickUpLadder.canAdapt(1) + " " + TGClickUpLadder.canAdapt(2));
	}

	@Test
	public void theRefusalIsSaidAsTheLanguageSaysIt() {
		settings.setAdapting(true);
		assertEquals("Anpassen braucht eine Spur.", PracticeRefusals.outcome(java.util.Map.of("transport.click-up.refusal.adapt-unarmed", "Anpassen braucht eine Spur."),
			() -> TGClickUpLadder.of(settings, song).course(CLICKS, 0)));
	}

	// adapting, the course is decided by the scores; off, whatever records, it is the steps as written
	@Test
	public void onlyAnAdaptiveClickUpHasACourseTheScoresDecide() throws TGPracticeRefusal {
		TGClickUpLadder off = TGClickUpLadder.of(settings, song);
		settings.setAdapting(true);
		TGClickUpLadder on = TGClickUpLadder.of(settings, song);
		assertEquals("false false true", off.course(CLICKS).getAdapting().isPresent() + " " + off.course(CLICKS, 1).getAdapting().isPresent() + " "
			+ on.course(CLICKS, 1).getAdapting().isPresent());
	}

	// a course recording, not adapting, plans the steps as written, each its first try at its own tempo
	@Test
	public void aCourseNotAdaptingPlansTheStepsAsWrittenWhateverRecords() throws TGPracticeRefusal {
		TGPracticeCourse course = TGClickUpLadder.of(settings, song).course(CLICKS, 2);
		StringBuilder plans = new StringBuilder();
		for (int step = 0; step < 6; step++) {
			TGPracticePlan plan = course.next();
			plans.append(plan.getTry().get()).append(" ").append(plan.getScale()).append(plan.isLast() ? " last" : "").append(", ");
		}
		assertEquals("1@50% 1/2, 1@75% 3/4, 1@100% 1/1, 1-2@50% 1/2, 2@75% 3/4, 1-2@100% 1/1 last, ", plans.toString());
	}
}
