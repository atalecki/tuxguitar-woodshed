package app.tuxguitar.audio.features;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.ToLongFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import app.tuxguitar.audio.TGScoringQueue;
import app.tuxguitar.audio.TGSessionSummary;
import app.tuxguitar.audio.TGTimeline;
import app.tuxguitar.audio.TGTurn;
import app.tuxguitar.audio.action.TGPractiseAction;
import app.tuxguitar.audio.device.TGAudioDeviceException;
import app.tuxguitar.editor.action.transport.TGTransportPractiseAction;
import app.tuxguitar.editor.action.transport.TGTransportStepAction;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.player.base.MidiPlayerException;
import app.tuxguitar.player.base.MidiPracticeTurn;
import app.tuxguitar.practice.TGPassScore;
import app.tuxguitar.practice.TGPracticeUnderWay;
import app.tuxguitar.practice.TGPracticeWording;
import app.tuxguitar.practice.history.TGScoredMeasure;
import app.tuxguitar.util.TGContext;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/**
 * Steps that practise interleaved practice (or click-up) live with a track armed (README, Session takes), as the app
 * starts it: the start action (TGTransportPractiseAction, random seed 1, so the turns are those the session plans
 * offline, planned; TGTransportClickUpAction)
 * through the session's start check, inside the live run, while the player plays along what the session is about to
 * play on the device's clock from its first block (the Test Detector hears it); after the player stops the device runs
 * on until the session's recording has ended. After each block TuxGuitar's turn and rest are read as the app shows them,
 * in English (TGPracticeWording, with the last pass's score). "Scoring finishing after each turn": the scoring left in
 * the background is done after each block, so each pass is scored as soon as it is recorded.
 */
public class LiveSessionTakeSteps {

	private final AudioWorld world;
	private final Practice practice;
	private final ClickUp clickUp;
	private final LivePractisingSteps live;
	private final ScoringSteps scoring;
	private final RecordingSteps recording;
	private final History history;
	private final AdaptiveClickUpLiveSteps adaptive;
	// after each block: TuxGuitar's turn ("" without one) and the rest of a break (none: "")
	private final List<String> reported = new ArrayList<String>();
	private final List<String> rests = new ArrayList<String>();
	// the summary shown once the session's takes were kept (none until then)
	private TGSessionSummary summary;

	public LiveSessionTakeSteps(AudioWorld world, Practice practice, ClickUp clickUp, LivePractisingSteps live, ScoringSteps scoring, RecordingSteps recording, History history,
		AdaptiveClickUpLiveSteps adaptive) {
		this.adaptive = adaptive;
		this.world = world;
		this.practice = practice;
		this.clickUp = clickUp;
		this.live = live;
		this.scoring = scoring;
		this.recording = recording;
		this.history = history;
	}

	@Before
	public void showTheSummary() {
		TGScoringQueue.getInstance(world.fixture().context).setSessionShown(shown -> summary = shown);
	}

	// starts interleaved practice as set (seed 1) as the app does, live, the player playing along what it is about to
	// play (played), the change made where the function finds in what it plays offline, then on for at most so many
	// blocks, after each block also the work given; trying, the start may be refused
	private void practise(String played, ToLongFunction<TGTimeline> when, Runnable changing, int after, Runnable each, boolean trying)
		throws TGAudioDeviceException, MidiPlayerException {
		practice.start();
		TGTimeline planned = TGPractiseAction.timeline(world.fixture().context, world.song(), practice.session(), Practice.SEED);
		this.practise(planned, () -> this.start(trying), played, when, changing, after, each);
	}

	private void practise(String played, ToLongFunction<TGTimeline> when, Runnable changing, int after) throws TGAudioDeviceException, MidiPlayerException {
		this.practise(played, when, changing, after, () -> {
		}, false);
	}

	// practises what is planned, started as the starting does, live (see practise above)
	private void practise(TGTimeline planned, Runnable starting, String played, ToLongFunction<TGTimeline> when, Runnable changing, int after, Runnable each)
		throws TGAudioDeviceException, MidiPlayerException {
		world.rememberUndoHistory();
		scoring.playAlong(Performance.play(world, planned, 0, played));
		world.device().setChainDelay(world.chainDelay());
		live.practiseRecording(planned, starting, when, changing, after, () -> {
			each.run();
			this.read();
		}, world.session()::isPracticeRecording);
	}

	// as the app starts it (TGTransportPractiseAction, here with seed 1)
	private void start(boolean trying) {
		world.fixture().actionContext.setAttribute(TGTransportPractiseAction.ATTRIBUTE_SETTINGS, practice.settings());
		world.fixture().actionContext.setAttribute(TGTransportPractiseAction.ATTRIBUTE_SEED, Practice.SEED);
		TGTransportPractiseAction action = new TGTransportPractiseAction(world.fixture().context);
		if (trying) {
			world.attempt(action);
		} else {
			world.execute(action);
		}
	}

	// TuxGuitar's turn and rest after the block, as the app words them
	private void read() {
		MidiPlayer player = MidiPlayer.getInstance(world.fixture().context);
		Optional<TGPassScore> last = TGPracticeUnderWay.getInstance(world.fixture().context).getLastScore();
		reported.add(player.getPracticeTurn().map(turn -> TGPracticeWording.turn(turn, last, TGPracticeWording.APP)).orElse(""));
		rests.add(player.getRest().map(rest -> String.join(", ", TGPracticeWording.rest(rest, last, TGPracticeWording.APP))).orElse(""));
	}

	@When("I practise {int} turn(s) live while the player plays {}")
	public void practiseLive(int turns, String played) throws TGAudioDeviceException, MidiPlayerException {
		practice.setTurns(turns);
		this.practise(played, planned -> 0, () -> {
		}, LivePractisingSteps.LONGEST);
	}

	@Given("I have practised {int} turn(s) live while the player plays {}")
	public void havePractisedLive(int turns, String played) throws TGAudioDeviceException, MidiPlayerException {
		this.practiseLive(turns, played);
		assertTrue(world.succeeded(), "interleaved practice started");
	}

	@When("I practise the session live while the player plays {}")
	public void practiseTheSessionLive(String played) throws TGAudioDeviceException, MidiPlayerException {
		this.practise(played, planned -> 0, () -> {
		}, LivePractisingSteps.LONGEST);
	}

	@When("I practise {int} turn(s) live, scoring finishing after each turn, while the player plays {}")
	public void practiseScoringEachTurn(int turns, String played) throws TGAudioDeviceException, MidiPlayerException {
		practice.setTurns(turns);
		this.practise(played, planned -> 0, () -> {
		}, LivePractisingSteps.LONGEST, scoring::scoringFinishes, false);
	}

	@When("I practise {int} turns live, choosing Record during turn {int}, while the player plays {}")
	public void practiseChoosingRecord(int turns, int during, String played) throws TGAudioDeviceException, MidiPlayerException {
		practice.setTurns(turns);
		this.practise(played, middleOfPass(during), recording::chooseRecord, LivePractisingSteps.LONGEST);
	}

	// the pass (from 1) of what the session plays, half way through
	private static ToLongFunction<TGTimeline> middleOfPass(int pass) {
		return planned -> (planned.start(planned.firstOf(pass - 1)) + planned.turnEnd(pass - 1)) / 2;
	}

	@When("I practise {int} turn(s) live and stop during pass {int} while the player plays {}")
	public void practiseStopping(int turns, int pass, String played) throws TGAudioDeviceException, MidiPlayerException {
		practice.setTurns(turns);
		this.practise(played, middleOfPass(pass), () -> live.player().stop(), LivePractisingSteps.AFTER);
	}

	// as the app pauses and plays again (see playingAgain)
	@When("I practise {int} turn(s) live, pausing during pass {int} and playing again, while the player plays {}")
	public void practisePausing(int turns, int pass, String played) throws TGAudioDeviceException, MidiPlayerException {
		practice.setTurns(turns);
		this.practise(played, middleOfPass(pass), this.playingAgain(live::pauseAndPlay, played), LivePractisingSteps.LONGEST);
	}

	// the change made, then from the change the player plays along what the session lays then (the passes laid played
	// again, each its Count In), the tones it played before as they were
	private Runnable playingAgain(Runnable change, String played) {
		return () -> {
			change.run();
			scoring.playAlong(scoring.played().until(live.change(), Performance.play(world, this.laid(), live.change(), played)));
		};
	}

	// as the app's command runs it, half way through the step's first measure (see playingAgain)
	@When("I practise interleaved click-up live, choosing {command} during step {int}'s first measure, while the player plays {}")
	public void practiseClickUpChoosing(Function<TGContext, TGTransportStepAction> command, int step, String played) throws TGAudioDeviceException, MidiPlayerException {
		this.practise(clickUp.planned(), clickUp::startLive, played, planned -> (planned.start(planned.firstOf(step - 1)) + planned.end(planned.firstOf(step - 1))) / 2,
			this.playingAgain(() -> world.execute(command.apply(world.fixture().context)), played), LivePractisingSteps.LONGEST, () -> {
			});
	}

	// adapting to my scores, the player plays along each pass as it is laid (AdaptiveClickUpLiveSteps)
	@When("I practise interleaved click-up live, scoring finishing after each step, while the player plays {}")
	public void practiseClickUpScoringEachStep(String played) throws TGAudioDeviceException, MidiPlayerException {
		if (clickUp.settings().isAdapting()) {
			adaptive.practise(played, 0, AdaptiveClickUpLiveSteps.NONE);
			return;
		}
		this.practise(clickUp.planned(), clickUp::startLive, played, planned -> 0, () -> {
		}, LivePractisingSteps.LONGEST, scoring::scoringFinishes);
	}

		// the passes the session's player has laid, one after the other, each its Count In
	private TGTimeline laid() {
		List<MidiPracticeTurn> laid = live.player().getPracticeTurns();
		int rate = world.device().getSampleRate();
		List<TGTurn> turns = IntStream.range(0, laid.size()).mapToObj(index -> TGTurn.unit(world.song(), laid.get(index).getSpan(), index, laid.get(index).getScale(),
			header -> laid.get(index).getClicks(), rate)).collect(Collectors.toList());
		return TGTimeline.of(world.song(), turns, rate);
	}

	// trying: the start may be refused (the world's refusal) or declined, then nothing plays
	@When("I try to practise {int} turn(s) live")
	public void tryToPractiseLive(int turns) throws TGAudioDeviceException, MidiPlayerException {
		practice.setTurns(turns);
		this.practise("the notes of track 1", planned -> 0, () -> {
		}, LivePractisingSteps.LONGEST, () -> {
		}, true);
	}

	// as the app starts it, with no audio device open (the native library did not load, or the devices did not open)
	@When("I try to practise {int} turn(s) with no audio device open")
	public void tryToPractiseWithNoDevice(int turns) {
		practice.setTurns(turns);
		world.session().setDevice(null);
		this.start(true);
	}

		@Then("interleaved practice has not started")
	public void hasNotStarted() {
		assertEquals("false []", world.succeeded() + " " + reported.stream().filter(turn -> !turn.isEmpty()).collect(Collectors.toList()));
	}

	// "during turn N": half way through its last pass's last measure
	@Then("TuxGuitar reported during turn {int} {string}")
	public void reportedDuring(int turn, String report) {
		TGTimeline planned = live.planned();
		int last = IntStream.range(0, planned.turns()).filter(pass -> planned.opens(pass)).skip(turn).findFirst().orElse(planned.turns()) - 1;
		int measure = planned.firstOf(last + 1) - 1;
		assertEquals(report, reported.get((int) ((planned.start(measure) + planned.end(measure)) / 2 / LivePractisingSteps.BLOCK)));
	}

	// a click-up's step, as its turn
	@Then("TuxGuitar reported during step {int} {string}")
	public void reportedDuringStep(int step, String report) {
		this.reportedDuring(step, report);
	}

		// half a second into the break
	@Then("during the break before turn {int} the rest reads {string}")
	public void restReads(int turn, String reading) {
		TGTimeline planned = live.planned();
		int opening = IntStream.range(0, planned.turns()).filter(pass -> planned.opens(pass)).skip(turn - 1).findFirst().getAsInt();
		long at = planned.breakStart(opening) + TestInterface.SAMPLE_RATE / 2;
		assertEquals(reading, rests.get((int) (at / LivePractisingSteps.BLOCK)));
	}

	// each row as the app words it, joined by " | "
	@Then("the session's summary reads {string}")
	public void summaryReads(String reading) {
		assertTrue(summary != null, "a summary was shown");
		assertEquals(reading, String.join(" | ", summary.read(TGPracticeWording.APP)));
	}

	@Then("the practice history holds {int} scores, each {int}")
	public void historyHolds(int count, int score) {
		List<Integer> scores = history.read().getScored().stream().map(TGScoredMeasure::getScore).collect(Collectors.toList());
		assertEquals(count + " each " + score, scores.size() + " each " + scores.stream().distinct().map(String::valueOf).collect(Collectors.joining(", ")));
	}
}
