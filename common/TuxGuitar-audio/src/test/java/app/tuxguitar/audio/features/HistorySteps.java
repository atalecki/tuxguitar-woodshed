package app.tuxguitar.audio.features;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import app.tuxguitar.practice.history.TGPracticeDay;
import app.tuxguitar.practice.history.TGPracticeHistory;
import app.tuxguitar.practice.history.TGScoredMeasure;
import io.cucumber.java.After;
import io.cucumber.java.ParameterType;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/**
 * Steps on the practice history (README, Practice history, Scored measure, Practised measure, Progress): what it holds
 * already, whose it is (the song's id, the place of its file), and its readings.
 */
public class HistorySteps {

	private static final String PROGRESS_ID = "<progressId>";

	private final AudioWorld world;
	private final History history;
	private final SavingSteps saving;
	// the trend read last
	private List<TGPracticeDay> trend;

	public HistorySteps(AudioWorld world, History history, SavingSteps saving) {
		this.world = world;
		this.history = history;
		this.saving = saving;
	}

	@After
	public void removeTheHistory() throws IOException {
		history.remove();
	}

	// "2026-03-01"
	@ParameterType("\\d{4}-\\d{2}-\\d{2}")
	public LocalDate day(String day) {
		return LocalDate.parse(day);
	}

	// "50, 55, 58": scores, the oldest first
	private static int[] scores(String scores) {
		return Stream.of(scores.split(", ")).mapToInt(Integer::parseInt).toArray();
	}

	@Given("my scored takes have scored measure {int} at {string}")
	@When("my scored takes score measure {int} at {string}")
	public void scoredSoFar(int measure, String scores) {
		history.score(measure, 1, scores(scores));
	}

	@Given("on {day} my scored takes scored measure {int} at {string}")
	public void scoredOn(LocalDate day, int measure, String scores) {
		history.score(day, measure, scores(scores));
	}

	@Given("on {day} I practised measure {int} for {int} seconds at {int}%")
	public void practisedOn(LocalDate day, int measure, int seconds, int tempoPercent) {
		history.practise(day, measure, seconds, tempoPercent);
	}

	// "m1: 100 | m2: 58, 55": the measures that have scores, each its scores, the newest first
	@Then("the practice history's scores read {string}")
	public void theScoresRead(String scores) {
		TGPracticeHistory read = history.read();
		TreeSet<Integer> measures = read.getScored().stream().map(TGScoredMeasure::getMeasure).collect(Collectors.toCollection(TreeSet::new));
		assertEquals(scores, measures.stream().map(measure -> "m" + measure + ": " + read.scores(measure).stream().map(scored -> String.valueOf(scored.getScore()))
			.collect(Collectors.joining(", "))).collect(Collectors.joining(" | ")));
	}

	@Given("I have saved the song as the TuxGuitar file {string}")
	public void saveAs(String name) {
		saving.save();
		history.save(name, world.saved());
	}

	// a file of another format, or a TuxGuitar file saved before there was a practice history: the song as it is, which
	// carries no id yet
	@Given("the song is the file {string}, which holds no id")
	public void theSongIsAFileWithoutAnId(String name) {
		assertNull(world.song().getProgressId());
		saveAs(name);
		assertFalse(content().contains(PROGRESS_ID));
	}

	// the saved file's song, as text
	private String content() {
		try {
			return SavingSteps.entries(world.saved()).get("content.xml");
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	@Given("I have moved the file {string} to {string}")
	public void move(String from, String to) {
		history.move(from, to);
	}

	@When("I open the file {string}")
	public void open(String name) {
		history.open(name);
	}

	@When("I start a new song")
	public void startANewSong() {
		history.newSong();
	}

	@Then("the saved file holds the song's practice id")
	public void theSavedFileHoldsTheId() {
		assertNotNull(world.song().getProgressId());
		assertTrue(content().contains(PROGRESS_ID + world.song().getProgressId() + "</progressId>"));
	}

	@Then("the saved file holds no practice id")
	public void theSavedFileHoldsNoId() {
		assertFalse(content().contains(PROGRESS_ID));
	}

	@When("I read the progress of measures {int} to {int}")
	public void readTheProgress(int from, int to) {
		this.trend = history.read().days(from, to, History.ZONE);
	}

	// a whole number, halves up; "-" for none
	private static String rounded(OptionalDouble value, String unit) {
		return (value.isPresent() ? Math.round(value.getAsDouble()) + unit : "-");
	}

	// "2026-03-01: score 60, tempo 80%, 2.0 min"
	private static String reading(TGPracticeDay day) {
		return day.getDate() + ": score " + rounded(day.getScore(), "") + ", tempo " + rounded(day.getTempoPercent(), "%") + ", "
			+ String.format(Locale.ROOT, "%.1f", day.getMillis() / 60000.0) + " min";
	}

	@Then("the trend reads {string}")
	public void theTrendReads(String trend) {
		assertEquals(trend, this.trend.stream().map(HistorySteps::reading).collect(Collectors.joining(" | ")));
	}
}
