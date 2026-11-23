package app.tuxguitar.audio.features;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;
import java.util.stream.Collectors;

import app.tuxguitar.audio.scoring.TGScoreReadings;
import app.tuxguitar.audio.scoring.TGScoreTotals;
import app.tuxguitar.song.models.TGNoteVerdict;
import app.tuxguitar.song.models.TGTakeScore;
import io.cucumber.java.ParameterType;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;

/**
 * Steps of hearing real notes (@detector): a take of a track played by Woodshed Guitar's dry voice, and the readings
 * that judge how well the real note detector heard it (a failure says the take's whole result).
 */
public class HearingSteps {

	private final AudioWorld world;
	private final ScoringSteps scoring;
	private final PluginSteps plugins;
	private final PlaySteps play;
	private final TakeSteps takes;

	public HearingSteps(AudioWorld world, ScoringSteps scoring, PluginSteps plugins, PlaySteps play, TakeSteps takes) {
		this.world = world;
		this.scoring = scoring;
		this.plugins = plugins;
		this.play = play;
		this.takes = takes;
	}

	@Given("track {int} has a take of track {int} played by Woodshed Guitar's dry voice from {position} {stop}")
	public void hasAWoodshedTake(int number, int track, SongPosition from, RecordingStop stop) {
		hasAWoodshedTake(number, track, from, stop, "");
	}

	// "m1b2's note at fret 1, m2b3's at fret 5 and m4b1's at fret 1"
	@Given("track {int} has a take of track {int} played by Woodshed Guitar's dry voice from {position} {stop}, with {}")
	public void hasAWoodshedTake(int number, int track, SongPosition from, RecordingStop stop, String frets) {
		WoodshedVoice voice = WoodshedVoice.render(world, plugins, play, track, from, stop.tick(world.song()), frets);
		takes.hasATake(number, from, stop.tick(world.song()), (device, timeline) -> voice.at(timeline.getClock() + timeline.start(0)));
	}

	@ParameterType("score|pitch score|timing score")
	public ToDoubleFunction<TGTakeScore> reading(String text) {
		Map<String, ToDoubleFunction<TGTakeScore>> readings = Map.of("score", TGScoreTotals::score, "pitch score", TGScoreTotals::pitch, "timing score", TGScoreTotals::timing);
		return readings.get(text);
	}

	// as read: rounded, halves up
	@Then("take {int} of track {int}'s {reading} is at least {int}")
	public void isAtLeast(int take, int number, ToDoubleFunction<TGTakeScore> reading, int least) {
		TGTakeScore score = scoring.result(take, number);
		assertTrue(Math.floor(reading.applyAsDouble(score) + 0.5) >= least, whole(score));
	}

	@Then("take {int} of track {int} has at most {int} extra note(s)")
	public void atMostExtraNotes(int take, int number, int most) {
		TGTakeScore score = scoring.result(take, number);
		assertTrue(score.getExtraNotes().size() <= most, whole(score));
	}

	// the take's result, its verdicts and extra notes
	private String whole(TGTakeScore score) {
		return TGScoreReadings.score(score) + "; " + TGScoreReadings.verdicts(world.song(), score.getVerdicts()) + "; extra notes " + TGScoreReadings.extraNotes(world.song(), score);
	}

	@Then("take {int} of track {int}'s wrong pitches read {string}")
	public void wrongPitchesRead(int take, int number, String expected) {
		TGTakeScore score = scoring.result(take, number);
		List<String> wrong = score.getVerdicts().stream().filter(verdict -> verdict.getKind() == TGNoteVerdict.Kind.WRONG_PITCH)
			.map(verdict -> TGScoreReadings.name(world.song(), verdict.getNote()) + " (played " + TGScoreReadings.note(((TGNoteVerdict.WrongPitched) verdict).getPlayedCents()) + ")")
			.collect(Collectors.toList());
		assertEquals(expected, (wrong.isEmpty() ? "none" : String.join(", ", wrong)), whole(score));
	}
}
