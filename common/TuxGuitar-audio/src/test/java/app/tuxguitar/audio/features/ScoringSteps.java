package app.tuxguitar.audio.features;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.LongToDoubleFunction;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import app.tuxguitar.audio.TGSongTime;
import app.tuxguitar.audio.TGTakes;
import app.tuxguitar.audio.TGTimeline;
import app.tuxguitar.audio.action.TGChooseTakeAction;
import app.tuxguitar.audio.TGScoringQueue;
import app.tuxguitar.audio.action.TGScoreTakeAction;
import app.tuxguitar.audio.scoring.TGPlayedNote;
import app.tuxguitar.audio.scoring.TGScoreReadings;
import app.tuxguitar.audio.scoring.TGScoringPreset;
import app.tuxguitar.audio.scoring.TGScoringRefusal;
import app.tuxguitar.audio.scoring.TGTabChange;
import app.tuxguitar.audio.scoring.TGTakePlacement;
import app.tuxguitar.audio.scoring.TGTakeScoring;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.player.base.MidiPlayer;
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
	private final PluginSteps plugins;
	private final PlaySteps play;
	// what the player played last
	private final TrackSteps tracks;
	private PlayerTones played = new PlayerTones();
	// each time TuxGuitar asked which track: what it offered, and the one chosen first
	private final List<String> asked = new ArrayList<String>();
	// the answer to the question, given the track chosen first: that one, unless I decline or name another
	private UnaryOperator<TGTrack> answer = UnaryOperator.identity();
	// the work scoring left for when it finishes (takes scored in the background), and each scoring progress reading
	private final List<Runnable> waiting = new ArrayList<Runnable>();
	private final List<String> progress = new ArrayList<String>();
	private static final DateTimeFormatter MINUTES = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

	public ScoringSteps(AudioWorld world, RecordingSteps recording, PluginSteps plugins, PlaySteps play, TrackSteps tracks) {
		this.world = world;
		this.tracks = tracks;
		this.recording = recording;
		this.plugins = plugins;
		this.play = play;
	}

	private TGTakeScoring scoring() {
		return TGTakeScoring.getInstance(world.fixture().context);
	}

	// the question as the scenarios answer it
	@Before
	public void answerTheQuestion() {
		scoring().setQuestion((offered, first, chosen) -> {
			asked.add("offering \"" + offered.stream().map(track -> "track " + track.getNumber() + ": " + track.getName()).collect(Collectors.joining(", "))
				+ "\", track " + first.getNumber() + " chosen first");
			TGTrack answered = answer.apply(first);
			if (answered != null) {
				chosen.chosen(answered);
			}
		});
		TGScoringQueue.getInstance(world.fixture().context).addWatcher(progress::add);
	}

	// in the background: heard and judged when scoring finishes, then kept as the app keeps them, on the scenario's
	// thread; at once: all on the scenario's thread
	@ParameterType("in the background|at once")
	public java.util.concurrent.Executor scoringWorker(String text) {
		return (text.equals("at once") ? Runnable::run : waiting::add);
	}

	@Given("takes are scored {scoringWorker}")
	public void scoredBy(java.util.concurrent.Executor worker) {
		TGScoringQueue.getInstance(world.fixture().context).setWorker(worker);
	}

	@When("scoring finishes")
	@Given("scoring has finished")
	public void scoringFinishes() {
		while (!waiting.isEmpty()) {
			waiting.remove(0).run();
		}
	}

	// whether scoring left work for when it finishes
	boolean isScoringLeft() {
		return !waiting.isEmpty();
	}

	// each reading of the scoring progress as it changed, joined by ", "
	@Then("the scoring progress read {string}")
	public void progressRead(String readings) {
		assertEquals(Arrays.asList(readings.split(", ")), progress);
	}

	@Then("the scoring progress reads {string}")
	public void progressReads(String reading) {
		assertEquals(reading, TGScoringQueue.getInstance(world.fixture().context).getProgress());
	}

	@ParameterType("the Test Detector|the Test Detector hearing by the contour")
	public TestDetector.Hearing hearing(String text) {
		return (text.endsWith("contour") ? TestDetector.Hearing.BY_THE_CONTOUR : TestDetector.Hearing.EXACTLY);
	}

	@Given("the note detector is {hearing}")
	public void theTestDetector(TestDetector.Hearing hearing) {
		scoring().setDetector(new TestDetector(() -> played, hearing));
	}

	// all a scored take needs: the Test Detector, a new audio track (the track of that number) recording input
	// channel 1, armed, and scoring my takes on
	@Given("I am set to record track {int} and score my takes with the Test Detector")
	public void setToRecordAndScore(int number) throws TGScoringRefusal {
		theTestDetector(TestDetector.Hearing.EXACTLY);
		tracks.haveAddedAnAudioTrack(1);
		assertEquals(number, world.song().countTracks());
		recording.arm(number);
		turnScoring(true);
	}

	// each played note starting in the measure, as scoring the take against its tab track hears it
	@Then("take {int} of track {int}'s played notes in measure {int} read {string}")
	public void playedNotesRead(int take, int number, int measure, String expected) throws TGScoringRefusal {
		TGTakePlacement placement = TGTakePlacement.of(world.track(number), take(take, number));
		List<TGPlayedNote> heard = scoring().hear(world.track(number), take(take, number), world.track(result(take, number).getTabTrack()));
		assertEquals(expected, heard.stream().filter(note -> placement.getHeader(placement.placedAt(note.getStart())).getNumber() == measure)
			.sorted(Comparator.comparingDouble(TGPlayedNote::getStart).thenComparingDouble(TGPlayedNote::getPitch))
			.map(note -> TGScoreReadings.note((int) Math.round(note.getPitch())) + (note.isContour() ? " contour" : " fine")).collect(Collectors.joining(", ")));
	}

	// turned on through the install check (a note detector given, or installed), which must turn it on
	@Given("I have turned {yesOrNo} scoring my takes")
	public void turnScoring(Boolean on) throws TGScoringRefusal {
		if (on) {
			scoring().turnOn();
		} else {
			scoring().turnOff();
		}
		scoringIs(on);
	}

	@Then("scoring my takes is {yesOrNo}")
	public void scoringIs(Boolean on) {
		assertEquals(on, scoring().isOn());
	}

	@Given("I have set the scoring preset to {word}")
	public void setThePreset(String preset) {
		scoring().setPreset(TGScoringPreset.valueOf(preset.toUpperCase(Locale.ROOT)));
	}

	@Given("I will decline the question which track to score against")
	public void decline() {
		answer = first -> null;
	}

	// the player plays along with what is about to be played (on the input channel of each audio track), as recording
	// plays it: notes as tones (Performance), or a track on Woodshed Guitar's dry voice (rendered first)
	@When("I record from {position} {stop} while the player plays {}")
	public void recordWhilePlaying(SongPosition from, RecordingStop stop, String text) {
		Matcher woodshed = WoodshedVoice.PLAYS.matcher(text);
		Function<TGTimeline, LongToDoubleFunction> playing = (woodshed.matches() ? this.woodshed(Integer.parseInt(woodshed.group(1)), from, stop) : timeline -> this.tones(timeline, text));
		TGTimeline timeline = new TGTimeline(world.song(), TGSongTime.play(world.song(), MidiPlayer.getInstance(world.fixture().context).getMode(),
			from.tick(world.song()), stop.tick(world.song()), stop.passes()), world.device().getSampleRate());
		this.intoTheInputs(playing.apply(timeline));
		recording.record(from, stop);
	}

	// the player plays the notes the text says along what the timeline is about to play (as recording plays it), on the
	// input channel of each audio track
	void playAlong(TGTimeline timeline, String text) {
		this.intoTheInputs(this.tones(timeline, text));
	}

	// the player plays the tones (live, along what is about to play), on the input channel of each audio track, and
	// on the first (that of a track Start adds)
	void playAlong(PlayerTones tones) {
		played = tones;
		world.device().play(1, tones.signal());
		this.intoTheInputs(tones.signal());
	}

	// what the player played last
	PlayerTones played() {
		return played;
	}

	private void intoTheInputs(LongToDoubleFunction signal) {
		Iterable<TGTrack> tracks = world.song()::getTracks;
		StreamSupport.stream(tracks.spliterator(), false).filter(TGTrack::isAudio)
			.forEach(track -> world.device().play(world.channel(track).getAudioInput().getChannel(0), signal));
	}

	// the notes the text says, as tones the Test Detector knows
	private LongToDoubleFunction tones(TGTimeline timeline, String text) {
		played = Performance.play(world, timeline, text);
		return played.signal();
	}

	// the track rendered now, played from where the timeline's first measure sounds
	private Function<TGTimeline, LongToDoubleFunction> woodshed(int track, SongPosition from, RecordingStop stop) {
		WoodshedVoice voice = WoodshedVoice.render(world, plugins, play, track, from, stop.tick(world.song()), "");
		return timeline -> voice.at(timeline.getClock() + timeline.start(0));
	}

	@Given("I have recorded from {position} {stop} while the player plays {}")
	public void haveRecordedWhilePlaying(SongPosition from, RecordingStop stop, String text) {
		recordWhilePlaying(from, stop, text);
		assertTrue(world.succeeded());
	}

	// a recording asked which track, answered with the one named; the asking is not what the scenario checks
	@Given("I have recorded from {position} {stop}, scored against track {int}")
	public void haveRecordedScoredAgainst(SongPosition from, RecordingStop stop, int number) {
		answer = first -> world.track(number);
		recording.haveRecorded(from, stop);
		assertEquals(1, asked.size(), "asked which track");
		asked.clear();
		answer = UnaryOperator.identity();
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

	// as the app maps scoring a take: its own undo step
	private void score(int take, int number, TGTrack tab) {
		world.rememberUndoHistory();
		world.fixture().actionContext.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_TRACK, world.track(number));
		world.fixture().actionContext.setAttribute(TGChooseTakeAction.ATTRIBUTE_TAKE, take);
		world.fixture().actionContext.setAttribute(TGScoreTakeAction.ATTRIBUTE_TAB_TRACK, tab);
		world.attempt(new TGScoreTakeAction(world.fixture().context));
	}

	@Given("I have scored take {int} of track {int} against track {int}")
	public void haveScoredAgainst(int take, int number, int tab) {
		scoreAgainst(take, number, tab);
		assertTrue(world.succeeded(), world.refusal());
	}

	// the clock, in this computer's time zone, reads "2026-11-23 10:15" while the recording is made and scored
	@Given("the clock read {} when I recorded from {position} {stop} while the player plays {}")
	public void recordedAt(String time, SongPosition from, RecordingStop stop, String text) {
		this.clockReads(time);
		haveRecordedWhilePlaying(from, stop, text);
	}

	@Given("the clock read {} when I recorded from {position} {stop}")
	public void recordedAt(String time, SongPosition from, RecordingStop stop) {
		this.clockReads(time);
		recording.haveRecorded(from, stop);
	}

	// what tells when a take is recorded, and when it is scored
	private void clockReads(String time) {
		ZoneId zone = ZoneId.systemDefault();
		Clock clock = Clock.fixed(LocalDateTime.parse(time, MINUTES).atZone(zone).toInstant(), zone);
		world.session().setClock(clock);
		scoring().setClock(clock);
	}

	@Then("take {int} of track {int} was scored at {}")
	public void scoredAt(int take, int number, String time) {
		assertEquals(time, TGScoreReadings.scoredAt(result(take, number), ZoneId.systemDefault()));
	}

	// the measures of the take's result whose tab has changed since it was scored
	private List<Integer> changed(int take, int number) {
		return TGTabChange.changed(world.song(), world.track(number), take(take, number), result(take, number));
	}

	private TGTake take(int take, int number) {
		TGTake found = TGTakes.find(world.track(number), take);
		assertNotNull(found, "take " + take + " of track " + number);
		return found;
	}

	TGTakeScore result(int take, int number) {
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
		assertEquals(expected, TGScoreReadings.score(result(take, number), changed(take, number)));
	}

	@Then("take {int} of track {int}'s verdicts read {string}")
	public void verdictsRead(int take, int number, String expected) {
		assertEquals(expected, TGScoreReadings.verdicts(world.song(), result(take, number).getVerdicts()));
	}

	@Then("take {int} of track {int}'s verdicts for measure {int} read {string}")
	public void verdictsOfAMeasureRead(int take, int number, int measure, String expected) {
		assertEquals(expected, TGScoreReadings.verdicts(world.song(), result(take, number), measure, changed(take, number)));
	}

	// an expected note's name: "m1b2 1:2", "m1b2 grace 1:4"
	@Then("the verdict of {} in take {int} of track {int} reads {string}")
	public void verdictReads(String name, int take, int number, String expected) {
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
