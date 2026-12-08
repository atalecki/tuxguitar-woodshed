package app.tuxguitar.audio.features;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;

import app.tuxguitar.audio.features.ClickUpSteps.Rung;
import app.tuxguitar.practice.TGClickUpSettings;
import app.tuxguitar.practice.TGPassScore;
import app.tuxguitar.practice.TGPracticeAdapting;
import app.tuxguitar.practice.TGPracticeCourse;
import app.tuxguitar.practice.TGPracticePlan;
import app.tuxguitar.practice.TGPracticeUnitKind;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/**
 * Steps of interleaved click-up adapting to my scores (README, Adapt to my scores) that need no sound: its settings, and
 * the tries its course plans as it is told what each pass scored (README, My passes scoring), the course of a play
 * recording the tracks armed, as starting makes it (ClickUp.start). A pass's results are told one per track armed, in
 * the order of the tracks; a try's passes are the ladder's. The tries are read until the passes told run out, the try
 * after the last told included, or until the ladder is climbed; a click-up that does not adapt is told nothing.
 */
public class AdaptiveClickUpSteps {

	private final ClickUp clickUp;
	private final ClickUpSteps steps;
	// the tries the course planned, in order, as read (TGClickUpTry.toString)
	private final List<String> tries = new ArrayList<String>();

	public AdaptiveClickUpSteps(ClickUp clickUp, ClickUpSteps steps) {
		this.clickUp = clickUp;
		this.steps = steps;
	}

	@Given("I have set interleaved click-up's score to go on to {int}, with {int} miss(es) before a slower try")
	public void setBarAndMisses(int bar, int misses) {
		clickUp.settings().setBar(bar);
		clickUp.settings().setMisses(misses);
	}

	@Then("interleaved click-up's score to go on is {int}, with {int} miss(es) before a slower try")
	public void barAndMissesAre(int bar, int misses) {
		TGClickUpSettings settings = clickUp.settings();
		assertEquals(bar + " " + misses, settings.getBar() + " " + settings.getMisses());
	}

	@When("I start interleaved click-up of {unit}s over {pool}, from {rung} to {rung} by {rung}, adapting to my scores with a score to go on of {int} and {int} miss(es) before a slower try")
	public void startAdapting(TGPracticeUnitKind unit, int[] passage, Rung start, Rung goal, Rung increment, int bar, int misses) {
		steps.setToFrom(unit, passage, start, goal, increment);
		clickUp.settings().setAdapting(true);
		setBarAndMisses(bar, misses);
		clickUp.start();
	}

	@When("I start interleaved click-up of {unit}s over {pool}, from {rung} to {rung} by {rung}, adapting to my scores with a score to go on of {int} and {int} miss(es) before a slower try, my passes scoring {string}")
	public void startAdaptingAndScore(TGPracticeUnitKind unit, int[] passage, Rung start, Rung goal, Rung increment, int bar, int misses, String passes) {
		startAdapting(unit, passage, start, goal, increment, bar, misses);
		climb(passes);
	}

	@When("I start interleaved click-up as set, my passes scoring {string}")
	public void startAndScore(String passes) {
		clickUp.start();
		climb(passes);
	}

	// the course's tries while it is told the passes' results, a try's passes each, until they run out or the ladder is
	// climbed
	private void climb(String passes) {
		TGPracticeCourse course = clickUp.course();
		Optional<TGPracticeAdapting> adapting = course.getAdapting();
		Iterator<String> results = Arrays.asList(passes.split(", ")).iterator();
		while (!adapting.map(TGPracticeAdapting::isClimbed).orElse(false)) {
			TGPracticePlan plan = course.next();
			tries.add(String.valueOf(plan.getTry().get()));
			if (!results.hasNext()) {
				return;
			}
			for (int pass = 0; pass < plan.getPasses(); pass++) {
				String result = results.next();
				adapting.ifPresent(told -> tell(told, plan, result));
			}
		}
	}

	// a pass's results on the tracks armed, in their order ("95 and 80"): a score, or "-" for nothing to score
	private static void tell(TGPracticeAdapting adapting, TGPracticePlan plan, String results) {
		for (String result : results.split(" and ")) {
			if ("-".equals(result)) {
				adapting.unscored(plan);
			} else {
				adapting.scored(new TGPassScore(plan, Integer.parseInt(result)));
			}
		}
	}

	// "1@50%, 1@75%, 1@75% try 2, 1@75% slower at 50%"
	@Then("interleaved click-up's tries are {string}")
	public void triesAre(String reading) {
		assertEquals(reading, String.join(", ", tries));
	}

	// whether it is decided that no try follows: the last step made
	@Then("^interleaved click-up has (climbed|not climbed) its ladder$")
	public void climbed(String climbed) {
		assertEquals(climbed, clickUp.course().getAdapting().get().isClimbed() ? "climbed" : "not climbed");
	}
}
