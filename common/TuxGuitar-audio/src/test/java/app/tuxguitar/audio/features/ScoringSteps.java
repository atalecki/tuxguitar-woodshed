package app.tuxguitar.audio.features;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import app.tuxguitar.audio.TGSongTime;
import app.tuxguitar.audio.TGTakes;
import app.tuxguitar.audio.TGTimeline;
import app.tuxguitar.audio.action.TGChooseTakeAction;
import app.tuxguitar.audio.action.TGScoreTakeAction;
import app.tuxguitar.audio.scoring.TGScoreReadings;
import app.tuxguitar.audio.scoring.TGScoringPreset;
import app.tuxguitar.audio.scoring.TGTakePlacement;
import app.tuxguitar.audio.scoring.TGTakeScoring;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.song.models.TGNoteVerdict;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTakeScore;
import app.tuxguitar.song.models.TGTrack;
import io.cucumber.java.Before;
import io.cucumber.java.ParameterType;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/**
 * Steps of scoring takes against the tab: the setting and its preset, the Test Detector, recording while the player
 * plays notes, the question which tab track (answered as the scenario says: the track chosen first, unless I decline
 * or name another), scoring a take, and reading its result.
 */
public class ScoringSteps {

	private final AudioWorld world;
	private final RecordingSteps recording;
	// what the player played last
	private PlayerTones played = new PlayerTones();
	// each time TuxGuitar asked which track: what it offered, and the one chosen first
	private final List<String> asked = new ArrayList<String>();
	// the answer: the track named, or (none) the one chosen first; declined
	private Integer answer;
	private boolean decline;

	public ScoringSteps(AudioWorld world, RecordingSteps recording) {
		this.world = world;
		this.recording = recording;
	}

	private TGTakeScoring scoring() {
		return TGTakeScoring.getInstance(world.fixture().context);
	}

	// the question as the scenarios answer it
	@Before
	public void answerTheQuestion() {
		scoring().setQuestion((offered, first) -> {
			asked.add("offering \"" + offered.stream().map(track -> "track " + track.getNumber() + ": " + track.getName()).collect(Collectors.joining(", "))
				+ "\", track " + first.getNumber() + " chosen first");
			return (decline ? null : (answer != null ? world.track(answer) : first));
		});
	}

	@Given("the note detector is the Test Detector")
	public void theTestDetector() {
		scoring().setDetector(new TestDetector(() -> played));
	}

	@Given("I have turned on scoring my takes")
	public void turnScoringOn() {
		scoring().setOn(true);
	}

	@Given("I have turned off scoring my takes")
	public void turnScoringOff() {
		scoring().setOn(false);
	}

	@Given("I have set the scoring preset to {word}")
	public void setThePreset(String preset) {
		scoring().setPreset(TGScoringPreset.valueOf(preset.toUpperCase(Locale.ROOT)));
	}

	@Given("I will decline the question which track to score against")
	public void decline() {
		decline = true;
	}

	@ParameterType("the notes of track .+|an? [A-G]#?\\d on the third Count In click .+")
	public String played(String text) {
		return text;
	}

	// the player plays along with what is about to be played (on the input channel of each audio track), as recording
	// plays it
	@When("I record from {position} {stop} while the player plays {played}")
	public void recordWhilePlaying(SongPosition from, RecordingStop stop, String text) {
		TGTimeline timeline = new TGTimeline(world.song(), TGSongTime.play(world.song(), MidiPlayer.getInstance(world.fixture().context).getMode(),
			from.tick(world.song()), stop.tick(world.song()), stop.passes()), world.device().getSampleRate());
		played = Performance.play(world, timeline, text);
		Iterator<TGTrack> tracks = world.song().getTracks();
		while (tracks.hasNext()) {
			TGTrack track = tracks.next();
			if (track.isAudio()) {
				world.device().play(world.channel(track).getAudioInput().getChannel(0), played.signal());
			}
		}
		recording.record(from, stop);
	}

	@Given("I have recorded from {position} {stop} while the player plays {played}")
	public void haveRecordedWhilePlaying(SongPosition from, RecordingStop stop, String text) {
		recordWhilePlaying(from, stop, text);
		assertTrue(world.succeeded());
	}

	// a recording asked which track, answered with the one named; the asking is not what the scenario checks
	@Given("I have recorded from {position} {stop}, scored against track {int}")
	public void haveRecordedScoredAgainst(SongPosition from, RecordingStop stop, int number) {
		answer = number;
		recording.haveRecorded(from, stop);
		assertEquals(1, asked.size(), "asked which track");
		asked.clear();
		answer = null;
	}

	@Then("TuxGuitar did not ask which track to score against")
	public void didNotAsk() {
		assertEquals(new ArrayList<String>(), asked);
	}

	@Then("TuxGuitar asked once which track to score against, {}")
	public void askedOnce(String question) {
		assertEquals(List.of(question), asked);
	}

	@When("I score take {int} of track {int}")
	public void score(int take, int number) {
		score(take, number, null);
	}

	@When("I score take {int} of track {int} against track {int}")
	public void scoreAgainst(int take, int number, int tab) {
		score(take, number, world.track(tab));
	}

	private void score(int take, int number, TGTrack tab) {
		world.fixture().actionContext.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_TRACK, world.track(number));
		world.fixture().actionContext.setAttribute(TGChooseTakeAction.ATTRIBUTE_TAKE, take);
		world.fixture().actionContext.setAttribute(TGScoreTakeAction.ATTRIBUTE_TAB_TRACK, tab);
		world.attempt(new TGScoreTakeAction(world.fixture().context));
	}

	private TGTake take(int take, int number) {
		TGTake found = TGTakes.find(world.track(number), take);
		assertNotNull(found, "take " + take + " of track " + number);
		return found;
	}

	private TGTakeScore result(int take, int number) {
		TGTakeScore score = world.track(number).getTakeScore(take(take, number));
		assertNotNull(score, "take " + take + " of track " + number + " is scored");
		return score;
	}

	@Then("take {int} of track {int} has no score")
	public void hasNoScore(int take, int number) {
		assertNull(world.track(number).getTakeScore(take(take, number)));
	}

	@Then("take {int} of track {int} reads {string}")
	public void reads(int take, int number, String expected) {
		assertEquals(expected, TGScoreReadings.score(result(take, number)));
	}

	@Then("take {int} of track {int}'s verdicts read {string}")
	public void verdictsRead(int take, int number, String expected) {
		assertEquals(expected, TGScoreReadings.verdicts(world.song(), result(take, number).getVerdicts()));
	}

	@Then("take {int} of track {int}'s verdicts for measure {int} read {string}")
	public void verdictsOfAMeasureRead(int take, int number, int measure, String expected) {
		List<TGNoteVerdict> verdicts = result(take, number).getVerdicts().stream().filter(verdict -> verdict.getNote().getMeasure() == measure).collect(Collectors.toList());
		assertEquals(expected, TGScoreReadings.verdicts(world.song(), verdicts));
	}

	// "m1b2 1:2", "m1b2 grace 1:4"
	@Then("the verdict of {word} {word} in take {int} of track {int} reads {string}")
	public void verdictReads(String position, String note, int take, int number, String expected) {
		verdictOfReads(position + " " + note, take, number, expected);
	}

	@Then("the verdict of {word} grace {word} in take {int} of track {int} reads {string}")
	public void graceVerdictReads(String position, String note, int take, int number, String expected) {
		verdictOfReads(position + " grace " + note, take, number, expected);
	}

	private void verdictOfReads(String name, int take, int number, String expected) {
		List<String> verdicts = result(take, number).getVerdicts().stream().filter(verdict -> TGScoreReadings.name(world.song(), verdict.getNote()).equals(name))
			.map(TGScoreReadings::verdict).collect(Collectors.toList());
		assertEquals(List.of(expected), verdicts, name);
	}

	@Then("take {int} of track {int}'s measures read {string}")
	public void measuresRead(int take, int number, String expected) {
		TGTakePlacement placement = TGTakePlacement.of(world.track(number), take(take, number));
		List<Integer> measures = new ArrayList<Integer>();
		for (int placed = 0; placed < placement.count(); placed++) {
			measures.add(placement.getHeader(placed).getNumber());
		}
		assertEquals(expected, TGScoreReadings.measures(result(take, number), measures));
	}

	@Then("take {int} of track {int} has no extra notes")
	public void hasNoExtraNotes(int take, int number) {
		extraNotesRead(take, number, "none");
	}

	@Then("take {int} of track {int}'s extra notes read {string}")
	public void extraNotesRead(int take, int number, String expected) {
		assertEquals(expected, TGScoreReadings.extraNotes(world.song(), result(take, number)));
	}

	@Then("take {int} of track {int}'s tuning reads {string}")
	public void tuningReads(int take, int number, String expected) {
		assertEquals(expected, TGScoreReadings.tuning(result(take, number).getTuning()));
	}
}
