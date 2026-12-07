package app.tuxguitar.audio.features;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import app.tuxguitar.practice.history.TGPracticeDay;
import app.tuxguitar.practice.history.TGPracticeHistory;
import app.tuxguitar.practice.history.TGScoredMeasure;
import app.tuxguitar.practice.progress.TGProgress;
import io.cucumber.java.After;
import io.cucumber.java.Before;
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
	// more than any tempo percent: a measure and a tempo as one number
	private static final long TEMPOS = 100000L;

	private final AudioWorld world;
	private final History history;
	private final SavingSteps saving;
	private final Practice practice;
	// the progress of the song and the trend read last
	private TGProgress progress;
	private List<TGPracticeDay> trend;

	public HistorySteps(AudioWorld world, History history, SavingSteps saving, Practice practice) {
		this.world = world;
		this.history = history;
		this.saving = saving;
		this.practice = practice;
	}

	// before any step: what a take, a session or a recording leaves is kept in the scenario's own folder
	@Before
	public void openTheHistory() {
		history.open();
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

	// against track 1, unless one is named
	@Given("^my scored takes have scored measure (\\d+) at \"([^\"]*)\"(?: against track (\\d+))?$")
	@When("^my scored takes score measure (\\d+) at \"([^\"]*)\"(?: against track (\\d+))?$")
	public void scoredSoFar(int measure, String scores, Integer track) {
		history.score(measure, (track == null ? 1 : track), scores(scores));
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

	// "58 at 80%, against track 1, Normal": the score, the tempo its take was played at, its tab track and its preset
	@Then("the practice history's last score of measure {int} reads {string}")
	public void theLastScoreReads(int measure, String reading) {
		TGScoredMeasure last = history.read().scores(measure).get(0);
		assertEquals(reading, last.getScore() + " at " + last.getTempoPercent() + "%, against track " + last.getTabTrack() + ", " + last.getPreset());
	}

	// "m1: 4.0 s at 50%, m1: 2.0 s at 100%": the time practised of each measure at each tempo, by measure, then tempo
	@Then("the practice history's practice reads {string}")
	public void thePracticeReads(String practice) {
		TreeMap<Long, Long> millis = new TreeMap<Long, Long>();
		history.read().getPractised().forEach(practised -> millis.merge(practised.getMeasure() * TEMPOS + practised.getTempoPercent(), practised.getMillis(), Long::sum));
		assertEquals(practice, millis.entrySet().stream().map(entry -> "m" + entry.getKey() / TEMPOS + ": " + String.format(Locale.ROOT, "%.1f", entry.getValue() / 1000.0)
			+ " s at " + entry.getKey() % TEMPOS + "%").collect(Collectors.joining(", ")));
	}

	// the song's file without the id TuxGuitar wrote into it
	private static Map<String, String> withoutId(byte[] file) throws IOException {
		Map<String, String> entries = SavingSteps.entries(file);
		entries.replaceAll((name, text) -> text.replaceAll(PROGRESS_ID + "[^<]*</progressId>", ""));
		return entries;
	}

	// the song, saved now, would be the file saved last, but for the id its first practice gave it
	@Then("the song is not modified, its practice id aside")
	public void theSongIsNotModifiedItsIdAside() throws IOException {
		assertNotNull(world.song().getProgressId());
		assertEquals(withoutId(world.saved()), withoutId(saving.write()));
	}

	// the song, saved now, would differ from the file saved last in more than the id its first practice gave it
	@Then("the song is modified, its practice id aside")
	public void theSongIsModifiedItsIdAside() throws IOException {
		assertNotEquals(withoutId(world.saved()), withoutId(saving.write()));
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

	// Progress as the app reads it: the song's history now, its map by the scores averaged as interleaved practice is
	// set; the trend is the whole song's
	@When("I read the progress of the song")
	public void readTheProgressOfTheSong() {
		this.progress = TGProgress.of(world.song(), history.read(), practice.settings().getScoresAveraged(), History.ZONE);
		this.trend = this.progress.trend(this.progress.song()).getDays();
	}

	@Then("the song map reads {string}")
	public void theSongMapReads(String map) {
		assertEquals(map, this.progress.getMap().toString());
	}

	// a whole number, halves up; "-" for none
	private static String rounded(OptionalDouble value) {
		return (value.isPresent() ? String.valueOf(Math.round(value.getAsDouble())) : "-");
	}

	// "2026-03-01: score 60, tempo 80%, 2.0 min"
	private static String reading(TGPracticeDay day) {
		return day.getDate() + ": score " + rounded(day.getScore()) + ", tempo " + (day.getTempoPercent().isPresent() ? day.getTempoPercent().getAsInt() + "%" : "-") + ", "
			+ String.format(Locale.ROOT, "%.1f", day.getMillis() / 60000.0) + " min";
	}

	private static String reading(List<TGPracticeDay> trend) {
		return trend.stream().map(HistorySteps::reading).collect(Collectors.joining(" | "));
	}

	@Then("the trend reads {string}")
	public void theTrendReads(String trend) {
		assertEquals(trend, reading(this.trend));
	}

	@Then("the trend of the section {string} reads {string}")
	public void theTrendOfTheSectionReads(String title, String trend) {
		assertEquals(trend, reading(this.progress.trend(this.progress.section(title).get()).getDays()));
	}
}
