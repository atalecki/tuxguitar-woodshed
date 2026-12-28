package app.tuxguitar.audio.features;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Locale;
import java.util.stream.Collectors;

import app.tuxguitar.audio.scoring.TGScoreResult;
import app.tuxguitar.audio.scoring.TGVerdictColour;
import app.tuxguitar.song.models.TGNote;
import io.cucumber.java.en.Then;

/**
 * Steps of showing a take's result as the Results window shows it (TGScoreResult): the summary, the counts, the rows, a
 * tab note's colour and the verdict shown for it, and which result is the latest.
 */
public class ResultSteps {

	private final AudioWorld world;
	private final TabSteps tab;

	public ResultSteps(AudioWorld world, TabSteps tab) {
		this.world = world;
		this.tab = tab;
	}

	private TGScoreResult result(int take, int track) {
		TGScoreResult result = TGScoreResult.of(world.song(), track, take);
		assertNotNull(result, "take " + take + " of track " + track + " has a result");
		return result;
	}

	// "score 96: pitch 100, timing 97, length 100; in tune; right 15, ..."
	@Then("the result of take {int} of track {int} shows {string}")
	public void shows(int take, int track, String summary) {
		TGScoreResult result = result(take, track);
		assertEquals(summary, "score " + result.score() + ": pitch " + result.pitch() + ", timing " + result.timing() + ", length " + result.length() + "; " + result.tuning() + "; "
			+ counts(result));
	}

	@Then("the counts of take {int} of track {int} read {string}")
	public void countsRead(int take, int track, String counts) {
		assertEquals(counts, counts(result(take, track)));
	}

	private static String counts(TGScoreResult result) {
		return "right " + result.right() + ", wrong pitch " + result.wrongPitch() + ", missed " + result.missed() + ", early " + result.early() + ", late " + result.late() + ", short "
			+ result.shortNotes() + ", extra " + result.extra();
	}

	@Then("the rows of take {int} of track {int} read {string}")
	public void rowsRead(int take, int track, String rows) {
		assertEquals(rows, result(take, track).rows().stream().map(row -> "m" + row.getMeasure() + ": " + row.getReading()).collect(Collectors.joining(", ")));
	}

	@Then("the result of take {int} of track {int} says the tab has changed since scoring")
	public void saysChanged(int take, int track) {
		assertTrue(result(take, track).hasChanged());
	}

	@Then("the result of take {int} of track {int} does not say the tab has changed since scoring")
	public void doesNotSayChanged(int take, int track) {
		assertFalse(result(take, track).hasChanged());
	}

	// the row is the measure's, and the result's tab track is the track
	@Then("the row of measure {int} of take {int} of track {int} goes to measure {int} of track {int}")
	public void rowGoesTo(int measure, int take, int track, int to, int tabTrack) {
		TGScoreResult result = result(take, track);
		assertEquals(to + " of " + tabTrack, result.rows().stream().filter(row -> row.getMeasure() == measure).findFirst().get().getMeasure() + " of " + result.getTabTrack());
	}

	@Then("the colour of track {int}'s note on {word} string {int} in take {int} of track {int}'s result is {word}")
	public void colourIs(int number, String beat, int string, int take, int track, String colour) {
		TGNote note = tab.noteOn(number, beat, string);
		assertNotNull(note, "a note on " + beat + " string " + string);
		assertEquals(TGVerdictColour.valueOf(colour.toUpperCase(Locale.ROOT)), result(take, track).colourOf(note));
	}

	// the note under the caret: none on the string there shows nothing
	@Then("the verdict shown for track {int}'s note on {word} string {int} in take {int} of track {int}'s result reads {string}")
	public void shownReads(int number, String beat, int string, int take, int track, String shown) {
		TGNote note = tab.noteOn(number, beat, string);
		assertEquals(shown, (note != null ? result(take, track).shown(note) : ""));
	}

	@Then("the latest result is take {int} of track {int}")
	public void latestIs(int take, int track) {
		TGScoreResult latest = TGScoreResult.latest(world.song());
		assertNotNull(latest);
		assertEquals("take " + take + " of track " + track, "take " + latest.getTake() + " of track " + latest.getTrack());
	}

	@Then("the song has no latest result")
	public void noLatest() {
		assertNull(TGScoreResult.latest(world.song()));
	}

	@Then("the result of take {int} of track {int} is gone")
	public void gone(int take, int track) {
		assertNull(TGScoreResult.of(world.song(), track, take));
	}
}
