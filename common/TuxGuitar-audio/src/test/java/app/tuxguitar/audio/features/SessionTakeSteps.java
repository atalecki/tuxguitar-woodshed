package app.tuxguitar.audio.features;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.ToLongFunction;

import app.tuxguitar.audio.TGTimeline;
import app.tuxguitar.editor.action.TGActionBase;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/**
 * Steps that practise interleaved practice or click-up offline while the player plays along (README, Session takes):
 * the player's notes (Performance) along what the session is about to play, into the input of each audio track, as
 * recording takes them; with "Record and score this session" on the session records and scores its passes. "Trying" runs the
 * session's start as the app does, which may refuse, saying why.
 */
public class SessionTakeSteps {

	private final AudioWorld world;
	private final Practice practice;
	private final ClickUp clickUp;
	private final ScoringSteps scoring;

	public SessionTakeSteps(AudioWorld world, Practice practice, ClickUp clickUp, ScoringSteps scoring) {
		this.world = world;
		this.practice = practice;
		this.clickUp = clickUp;
		this.scoring = scoring;
	}

	// trying: the start may be refused, saying why
	@When("^I (try to )?practise (\\d+) turns? while the player plays (.+)$")
	public void practise(String trying, int turns, String played) {
		this.practise(turns, planned -> Long.MAX_VALUE, played, (trying != null ? world::attempt : world::execute));
	}

	@Given("I have practised {int} turn(s) while the player plays {}")
	public void havePractised(int turns, String played) {
		this.practise(null, turns, played);
		assertTrue(world.succeeded());
	}

	// stopped where the beat (from 1) of the pass's first measure sounds; with plays per turn, each play is a pass
	@When("I practise {int} turn(s) and stop at pass {int}'s first measure beat {int} while the player plays {}")
	public void practiseAndStop(int turns, int pass, int beat, String played) {
		this.practise(turns, planned -> PractisingSteps.beatSample(planned, planned.firstOf(pass - 1), beat), played, world::execute);
	}

	@When("I try to practise {int} turn(s)")
	public void tryToPractise(int turns) {
		world.rememberUndoHistory();
		practice.setTurns(turns);
		practice.practise(planned -> Long.MAX_VALUE, planned -> {
		}, world::attempt);
	}

	@When("I practise interleaved click-up while the player plays {}")
	public void practiseClickUp(String played) {
		world.rememberUndoHistory();
		clickUp.practise(planned -> scoring.playAlong(planned, played), world::execute);
	}

	@When("I try to practise interleaved click-up")
	public void tryToPractiseClickUp() {
		clickUp.practise(planned -> {
		}, world::attempt);
	}

	// the steps made since the history was remembered, the ones before it as they were
	@Then("the undo history holds {int} step(s) more than before practising")
	public void holdsMoreSteps(int steps) {
		List<Object> before = world.rememberedUndoHistory();
		List<Object> now = world.undoHistory();
		assertEquals(before.subList(0, before.size() - 1), now.subList(0, before.size() - 1));
		assertEquals((Integer) before.get(before.size() - 1) + steps, now.get(now.size() - 1));
	}

	private void practise(int turns, ToLongFunction<TGTimeline> stop, String played, Consumer<TGActionBase> run) {
		world.rememberUndoHistory();
		practice.setTurns(turns);
		practice.practise(stop, planned -> scoring.playAlong(planned, played), run);
	}
}
