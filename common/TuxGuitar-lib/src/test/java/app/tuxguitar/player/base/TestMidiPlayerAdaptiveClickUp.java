package app.tuxguitar.player.base;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import app.tuxguitar.practice.TGClickUpLadder;
import app.tuxguitar.practice.TGClickUpSettings;
import app.tuxguitar.practice.TGPassScore;
import app.tuxguitar.practice.TGPracticeAdapting;
import app.tuxguitar.practice.TGPracticeCourse;
import app.tuxguitar.practice.TGPracticePlan;
import app.tuxguitar.practice.TGPracticeRefusal;
import app.tuxguitar.practice.TGPracticeTurn;
import app.tuxguitar.practice.TGPracticeUnderWay;

/**
 * Interleaved click-up adapting to my scores, played live (MidiPlayer.practise of its adaptive course) as
 * LivePracticeFixture plays it, one track recorded: after each try the player holds the sequence in silence (THE GAP)
 * until the course has decided the next try, then lays it from its Count In at most MidiPractice.LEAD later; the
 * ladder climbed, it stops once the last try's end has sounded. Pause, Repeat step, Previous step and Stop in the gap,
 * and a try still undecided MidiPractice.OVERDUE seconds after its end sounded (counted as made).
 *
 * The passage is measure 1, from 50% to 100% by 50%: 1@50%, 1@100%, 1 pass a step. At 50% a beat lasts 2 BEATs: step 1
 * is its 4 clicks then measure 1, 8 beats of 44100 frames, ending at frame 352800 (tick 8640); in the gap after it the
 * sequence plays on at 60 bpm, 960 ticks a second.
 */
public class TestMidiPlayerAdaptiveClickUp {

	private static final int BLOCK = LivePracticeFixture.BLOCK;
	private static final int BEAT = LivePracticeFixture.BEAT;
	private static final long STEP_1_END = 352800;
	// a second after step 1's end
	private static final int IN_THE_GAP = (int) ((STEP_1_END + 2 * BEAT) / BLOCK);
	// the middle of step 1's measure
	private static final int IN_STEP_1 = (int) ((STEP_1_END - 4 * BEAT) / BLOCK);
	// LEAD at 60 bpm and at 120 bpm, in frames
	private static final long LEAD_AT_60 = Math.round(MidiPractice.LEAD * 44100 / 1000000.0);

	private final LivePracticeFixture live = new LivePracticeFixture();
	private final MidiPlayer player = live.player;
	private final TGClickUpSettings settings = new TGClickUpSettings();
	private TGPracticeCourse course;

	public TestMidiPlayerAdaptiveClickUp() {
		settings.setPassageFrom(1);
		settings.setPassageTo(1);
		settings.setStart(50);
		settings.setGoal(100);
		settings.setIncrement(50);
		settings.setAdapting(true);
		settings.setMisses(3);
	}

	private void practise() throws MidiPlayerException, TGPracticeRefusal {
		course = TGClickUpLadder.of(settings, live.song.song).course(player.getCountDown()::clicks, 1);
		player.practise(course);
		live.run();
	}

	private TGPracticeAdapting adapting() {
		return course.getAdapting().get();
	}

	// the plan of the try laid last
	private TGPracticePlan laid() {
		List<MidiPracticeTurn> laid = player.getPracticeTurns();
		return laid.get(laid.size() - 1).getPlan().get();
	}

	// the try laid last scores so
	private void scores(int score) {
		adapting().scored(new TGPassScore(laid(), score));
	}

	// the turn shown: "scoring" in the gap, else "step N try T"
	private String shown() {
		return player.getPracticeTurn().map(TestMidiPlayerAdaptiveClickUp::shown).orElse("none");
	}

	private static String shown(TGPracticeTurn turn) {
		return (turn.isScoring() ? "scoring " : "") + "step " + turn.getStep().get().getNumber() + " try " + turn.getTry().get().getAttempt();
	}

	// the step (1 or 2) from the frame: its 4 clicks then measure 1's note, as TestMidiPlayerClickUp writes them
	private static String step(long frame, int step) {
		long beat = (step == 1 ? 2 * BEAT : BEAT);
		return (frame) + " -2 76, " + (frame + beat) + " -2 77, " + (frame + 2 * beat) + " -2 77, " + (frame + 3 * beat) + " -2 77, " + (frame + 4 * beat) + " 1 65";
	}

	// the frame the first note or click after the decision started on, which lies within LEAD of the block after it
	private long laidWithinTheLead(long decided) {
		long first = live.firstStarted();
		assertTrue(first >= decided + BLOCK && first <= decided + BLOCK + LEAD_AT_60 + 1, "laid at " + first + ", decided at " + decided);
		return first;
	}

	// running, the app's Transport line keeps being redrawn through the gap; no rest overlay covers the window in it
	@Test
	public void afterAStepThePlayerHoldsInSilenceShowingScoringUntilTheCourseDecides() throws Exception {
		practise();
		live.blocks(IN_STEP_1);
		String during = shown();
		live.received.clear();
		live.blocks(IN_THE_GAP - IN_STEP_1);
		assertEquals("step 1 try 1 |  | true true scoring step 1 try 1 | rest false", during + " | " + live.started() + " | " + player.isRunning() + " " + player.isPractising() + " "
			+ shown() + " | rest " + player.getRest().isPresent());
	}

	@Test
	public void throughTheGapTheSongTickIsTheStepsFirstMeasureAndTheScaleHeardItsOwn() throws Exception {
		practise();
		live.blocks(IN_THE_GAP);
		assertEquals("960 1/2", player.getTickPosition() + " " + player.getHeardScale());
	}

	// the try just played scoring so in the gap (now): the try decided is laid within the lead, what it plays (step 1's
	// or 2's clicks and note from where it starts) and the turn shown so many blocks on
	private String decidedInTheGap(int score, int blocks) {
		long decided = live.blocksPlayed() * BLOCK;
		scores(score);
		live.received.clear();
		live.blocks(blocks);
		long first = laidWithinTheLead(decided);
		return live.started().replace(step(first, 1), "step 1").replace(step(first, 2), "step 2") + ", " + shown();
	}

	// step 1 missed in the gap is laid again (try 2), which made in the gap after it lays step 2
	@Test
	public void theTryDecidedInTheGapIsLaidFromItsCountInAsSoonAsDecided() throws Exception {
		practise();
		live.blocks(IN_THE_GAP);
		String missed = decidedInTheGap(80, 600);
		live.blocks(180);
		assertEquals("step 1, step 1 try 2 | scoring step 1 try 2 | step 2, step 2 try 1", missed + " | " + shown() + " | " + decidedInTheGap(95, 300));
	}

	// a step decided before its end (a miss decides at once) is followed by the next try right after it, with no gap
	@Test
	public void aTryDecidedBeforeItsEndIsFollowedWithoutAGap() throws Exception {
		practise();
		live.blocks(IN_STEP_1);
		scores(80);
		live.received.clear();
		live.blocks(IN_THE_GAP - IN_STEP_1 + 400);
		assertEquals(step(STEP_1_END, 1), live.started());
	}

	@Test
	public void theLastStepMadeEndsTheSessionOnceItsEndHasSounded() throws Exception {
		practise();
		live.blocks(IN_THE_GAP);
		scores(95);
		live.blocks(800);
		String gap = shown();
		scores(95);
		live.turn();
		boolean afterOne = player.isRunning();
		live.turn();
		assertEquals("scoring step 2 try 1 | false | false true false", gap + " | " + afterOne + " | " + player.isRunning() + " " + course.isEnded() + " " + player.isPractising());
	}

	// the hold never ends the sequence: half a minute undecided, the player still runs... once OVERDUE seconds after the
	// try's end sounded its passes count as made, the label's last reads not scored
	@Test
	public void aTryUndecidedLongAfterItsEndCountsAsMadeAndIsNotScored() throws Exception {
		practise();
		long overdue = STEP_1_END + MidiPractice.OVERDUE * 44100L;
		live.blocks((int) (overdue / BLOCK) - 2);
		String before = shown() + " " + player.isRunning();
		live.received.clear();
		live.blocks(300);
		Optional<TGPassScore> last = TGPracticeUnderWay.getInstance(live.song.context).getLastScore();
		assertEquals("scoring step 1 try 1 true | step 2 try 1 | not scored", before + " | " + shown() + " | " + last.map(score -> score.isScored() ? "scored" : "not scored").orElse("none"));
	}

	@Test
	public void pausedInTheGapPlayWaitsOnUntilDecidedThenTheDecidedStepCountsIn() throws Exception {
		practise();
		live.blocks(IN_THE_GAP);
		player.pause();
		live.received.clear();
		live.playAgain();
		live.blocks(200);
		String waiting = live.started() + "| " + shown() + " " + player.isRunning();
		long decided = live.blocksPlayed() * BLOCK;
		scores(80);
		live.blocks(600);
		long first = laidWithinTheLead(decided);
		assertEquals("| scoring step 1 try 1 true | " + step(first, 1), waiting + " | " + live.started());
	}

	// the gap a Play after a pause starts plays on at the tempo the step ended at: OVERDUE seconds from Play, not half
	@Test
	public void pausedInTheGapTheGapAfterPlayLastsItsSecondsAtTheStepsTempo() throws Exception {
		practise();
		live.blocks(IN_THE_GAP);
		player.pause();
		live.playAgain();
		live.blocks((int) (MidiPractice.OVERDUE * 44100L / BLOCK) - 2);
		String before = shown();
		live.blocks(300);
		assertEquals("scoring step 1 try 1 | step 2 try 1", before + " | " + shown());
	}

	@Test
	public void pausedInTheGapOnceDecidedPlayPlaysTheDecidedStepFromItsCountInAtOnce() throws Exception {
		practise();
		live.blocks(IN_THE_GAP);
		player.pause();
		scores(95);
		live.received.clear();
		long played = live.blocksPlayed() * BLOCK;
		live.playAgain();
		live.blocks(400);
		assertEquals(step(played, 2), live.started());
	}

	@Test
	public void stopInTheGapEndsTheSession() throws Exception {
		practise();
		live.blocks(IN_THE_GAP);
		player.stop();
		assertEquals("false true false", player.isRunning() + " " + course.isEnded() + " " + player.isPractising());
	}

	@Test
	public void repeatStepInTheGapPlaysTheStepJustPlayedAgainAsItsFirstTry() throws Exception {
		practise();
		live.blocks(IN_THE_GAP);
		player.repeatStep();
		live.received.clear();
		live.blocks(600);
		assertEquals(step(IN_THE_GAP * (long) BLOCK, 1) + " | step 1 try 1", live.started() + " | " + shown());
	}

	// turn 3 is step 2, after step 1 played twice: Previous step goes back to step 1, not to the turn before
	@Test
	public void previousStepGoesBackOverTheLadderNotOverTheTries() throws Exception {
		practise();
		live.blocks(IN_THE_GAP);
		scores(80);
		live.blocks(1100);
		scores(95);
		live.blocks(200);
		String third = shown() + " " + player.getPracticeTurn().get().getTurn();
		live.received.clear();
		long chosen = live.blocksPlayed() * BLOCK;
		player.previousStep();
		live.blocks(10);
		assertEquals("step 2 try 1 3 | step 1 try 1 3", third + " | " + shown() + " " + player.getPracticeTurn().get().getTurn());
		assertTrue(live.started().startsWith(chosen + " -2 76"), live.started());
	}
}
