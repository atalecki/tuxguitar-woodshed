package app.tuxguitar.audio.features;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.LongStream;

import app.tuxguitar.audio.LivePlay;
import app.tuxguitar.audio.TGRender;
import app.tuxguitar.audio.TGLiveTurns;
import app.tuxguitar.audio.TGTimeline;
import app.tuxguitar.audio.action.TGPlayAction;
import app.tuxguitar.audio.device.TGAudioDeviceException;
import app.tuxguitar.editor.action.transport.TGTransportStepAction;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.player.base.MidiPlayerException;
import app.tuxguitar.player.base.MidiPracticeTurn;
import app.tuxguitar.player.impl.sequencer.MidiSequencerImpl;
import app.tuxguitar.practice.TGClickUpSettings;
import app.tuxguitar.practice.TGPracticeCourse;
import app.tuxguitar.practice.TGPracticeUnderWay;
import app.tuxguitar.practice.TGPracticeWording;
import app.tuxguitar.practice.TGTempoScale;
import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.util.TGContext;
import io.cucumber.java.ParameterType;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

/**
 * Steps that practise interleaved click-up adapting to my scores live (README, Adapt to my scores, The gap), as the app
 * starts it (TGTransportClickUpAction, a track armed: the session start records it), on the device's clock from its
 * first block (LivePlay), while the player (the musician) plays along each pass as the player lays it: its tones are
 * worked out once the pass is laid, where the session's live timeline (TGLiveTurns, the gaps the player held included)
 * puts it, from the sample its sequence started on (the first block's, or the block's after a change: Play, Repeat
 * step, Previous step); a pass laid to end before its sequence starts (paused in the gap) is not played again. Pass by
 * pass, the passes are counted as they are laid. Scoring left in the background finishes after each block, or once it
 * has waited so long ("1 second after each step"). After each block TuxGuitar's turn is read as the app words it (with
 * the last score), whether the player runs, and whether the course has decided what follows (a step's score in).
 * Changes are made where the session gets to as it plays: Pause in the gap and Play once the score is in, Stop in the
 * gap, Repeat step or Previous step half way through a step's first measure. A step played is a try (a pass: 1 pass a
 * step); one started is heard from its Count In, up to its end or the change that cut it.
 */
public class AdaptiveClickUpLiveSteps {

	private static final int BLOCK = LivePractisingSteps.BLOCK;
	private static final int RATE = TestInterface.SAMPLE_RATE;
	// where the player starts each sequence of a session (MidiPlayer: the song's first tick)
	private static final long SEQUENCE_START = TGDuration.QUARTER_TIME;
	// what rings on after a step's last note, as heard, and a sample of the output that is silent (-60 dBFS)
	private static final long RINGS_ON = RATE / 4;
	private static final double SILENT = 0.001;
	// a beat sounds above SOUNDS, read clear of its edges
	private static final double SOUNDS = 0.01;
	private static final int EDGE = 2048;

	private final AudioWorld world;
	private final ClickUp clickUp;
	private final LivePractisingSteps live;
	private final ScoringSteps scoring;

	// the musician: what it plays pass by pass, its tones, the passes played (those laid to start in their sequence),
	// the passes seen laid, the published list looked at last, and where the sequence under way started
	private List<String> texts;
	private final PlayerTones tones = new PlayerTones();
	private final List<Pass> passes = new ArrayList<Pass>();
	private final Set<MidiPracticeTurn> seen = Collections.newSetFromMap(new IdentityHashMap<MidiPracticeTurn, Boolean>());
	private List<MidiPracticeTurn> looked = Collections.emptyList();
	private long origin;
	// after each block: TuxGuitar's turn, whether the player ran; the blocks after which a step's score was in
	private final List<String> reported = new ArrayList<String>();
	private final List<Boolean> running = new ArrayList<Boolean>();
	private final List<Integer> scoresIn = new ArrayList<Integer>();
	// the course played, whether it had decided after the block before, the scoring left since which block (-1: none)
	private TGPracticeCourse course;
	private boolean decided = true;
	private int waiting = -1;
	// whether the play loop takes its turns, and whether the player was paused by a change
	private boolean looping;
	private boolean paused;

	public AdaptiveClickUpLiveSteps(AudioWorld world, ClickUp clickUp, LivePractisingSteps live, ScoringSteps scoring) {
		this.world = world;
		this.clickUp = clickUp;
		this.live = live;
		this.scoring = scoring;
	}

	/** A pass the musician played: its timeline (the sequence's as laid then), its turn in it, from where on the clock. */
	private static final class Pass {
		final MidiPracticeTurn laid;
		final TGTimeline timeline;
		final int turn;
		final long offset;
		// where a change cut it (none: Long.MAX_VALUE)
		long cut = Long.MAX_VALUE;

		Pass(MidiPracticeTurn laid, TGTimeline timeline, int turn, long offset) {
			this.laid = laid;
			this.timeline = timeline;
			this.turn = turn;
			this.offset = offset;
		}

		// where its Count In starts, its first measure starts, and it ends, on the device's clock, as the player sends it
		long countIn() {
			return this.offset + this.timeline.turnStart(this.turn);
		}

		long first() {
			return this.offset + this.timeline.start(this.timeline.firstOf(this.turn));
		}

		long end() {
			return Math.min(this.cut, this.offset + this.timeline.turnEnd(this.turn));
		}

		boolean started() {
			return this.countIn() < this.cut;
		}

		int step() {
			return this.laid.getPlan().get().getTry().get().getStep().getNumber();
		}
	}

	/** A change made where the session gets to as it plays: whether it was made after the block. */
	interface Change {
		boolean after(int block);
	}

	static final Change NONE = block -> false;

	@Given("I have turned interleaved click-up's \"Adapt to my scores\" on, with a score to go on of {int} and {int} miss(es) before a slower try")
	public void adaptWith(int bar, int misses) {
		TGClickUpSettings settings = clickUp.settings();
		settings.setAdapting(true);
		settings.setBar(bar);
		settings.setMisses(misses);
	}

	// practises it live as set while the player plays along, scoring finishing so many blocks after it is left (0: after
	// the block), the change made where it says
	void practise(String played, int scoringBlocks, Change change) throws TGAudioDeviceException, MidiPlayerException {
		world.rememberUndoHistory();
		texts = Performance.passes(played);
		scoring.playAlong(tones);
		world.device().setChainDelay(world.chainDelay());
		MidiPlayer player = live.player();
		player.loadSequencer(new MidiSequencerImpl(world.fixture().context));
		world.setLive(LivePlay.run(world.fixture().context, world.synthesizer(), world.backend(), this::start, block -> this.block(player, block, scoringBlocks, change)));
		player.stop();
		player.closeChannels();
	}

	private void start() {
		clickUp.tryLive();
		course = TGPracticeUnderWay.getInstance(world.fixture().context).getCourse();
		looping = live.player().isRunning();
		if (looping) {
			world.threads().runStartHere();
		}
	}

	// after the device played the block: the play loop's turn, the musician follows what is laid, scoring may finish, the
	// change may be made; whether the device plays on (while the session plays or is paused, or its recording listens)
	private boolean block(MidiPlayer player, int block, int scoringBlocks, Change change) {
		looping = looping && player.runPlayLoopProcess();
		follow(player.getPracticeTurns());
		finishScoring(block, scoringBlocks);
		read(player, block);
		paused = (change.after(block) ? player.isPractising() && !player.isRunning() : paused);
		return block < LivePractisingSteps.LONGEST && (looping || paused || world.session().isPracticeRecording());
	}

	// each pass laid since the last look, as the sequence's live timeline places it
	private void follow(List<MidiPracticeTurn> laid) {
		if (laid != looked && !laid.isEmpty()) {
			TGTimeline timeline = TGLiveTurns.timeline(world.song(), laid, RATE);
			long offset = origin - (laid.get(0).getStart() < SEQUENCE_START ? timeline.turnEnd(0) : 0);
			for (int turn = 0; turn < laid.size(); turn++) {
				playNew(laid.get(turn), timeline, turn, offset);
			}
		}
		looked = laid;
	}

	// a pass not seen before, laid to start in its sequence, is played, as the text says for so many passes played
	private void playNew(MidiPracticeTurn laid, TGTimeline timeline, int turn, long offset) {
		Pass pass = new Pass(laid, timeline, turn, offset);
		if (seen.add(laid) && pass.countIn() >= origin) {
			tones.addAll(Performance.playTurn(world, timeline, offset, turn, texts.get(Math.min(passes.size(), texts.size() - 1))));
			passes.add(pass);
		}
	}

	// the scoring left finishes once it has waited the blocks
	private void finishScoring(int block, int blocks) {
		waiting = (scoring.isScoringLeft() ? (waiting < 0 ? block : waiting) : -1);
		if (waiting >= 0 && block - waiting >= blocks) {
			scoring.scoringFinishes();
			waiting = -1;
		}
	}

	private void read(MidiPlayer player, int block) {
		reported.add(player.getPracticeTurn().map(turn -> TGPracticeWording.turn(turn, TGPracticeUnderWay.getInstance(world.fixture().context).getLastScore(), TGPracticeWording.APP))
			.orElse(""));
		running.add(player.isRunning());
		boolean now = course.getAdapting().get().isDecided();
		if (now && !decided) {
			scoresIn.add(block);
		}
		decided = now;
	}

	// a new sequence from the block after this one: the passes of the one before cut there
	private void newSequence(int block) {
		origin = (block + 1L) * BLOCK;
		passes.forEach(pass -> pass.cut = Math.min(pass.cut, Math.max(origin, pass.countIn())));
	}

	// whether the player shows the gap after a step
	private boolean inTheGap(int block) {
		return reported.get(block).equals(TGPracticeWording.APP.get("transport.click-up.scoring", new String[0]));
	}

	@When("I practise interleaved click-up live, scoring finishing {int} second(s) after each step, while the player plays {}")
	public void practiseScoringLater(int seconds, String played) throws TGAudioDeviceException, MidiPlayerException {
		practise(played, seconds * RATE / BLOCK + 1, NONE);
	}

	@Given("I have practised interleaved click-up live, scoring finishing after each step, while the player plays {}")
	public void havePractised(String played) throws TGAudioDeviceException, MidiPlayerException {
		practise(played, 0, NONE);
		assertTrue(world.succeeded(), "interleaved click-up started");
	}

	// paused in the first block of the gap; once the scoring left is done there (the score in), Play
	@When("I practise interleaved click-up live, pausing while it waits for step 1's score and playing again once it is in, while the player plays {}")
	public void practisePausing(String played) throws TGAudioDeviceException, MidiPlayerException {
		practise(played, Integer.MAX_VALUE, block -> pauseInTheGap(block) || playOnceScored(block));
	}

	private boolean pauseInTheGap(int block) {
		if (paused || passes.size() != 1 || !inTheGap(block)) {
			return false;
		}
		live.player().pause();
		newSequence(block);
		return true;
	}

	private boolean playOnceScored(int block) {
		if (!paused || !scoring.isScoringLeft()) {
			return false;
		}
		scoring.scoringFinishes();
		try {
			live.player().play();
		} catch (MidiPlayerException e) {
			throw new IllegalStateException(e);
		}
		world.threads().runStartHere();
		looping = true;
		newSequence(block);
		return true;
	}

	@When("I practise interleaved click-up live, stopping while it waits for step 1's score, while the player plays {}")
	public void practiseStopping(String played) throws TGAudioDeviceException, MidiPlayerException {
		practise(played, Integer.MAX_VALUE, block -> {
			if (looping && inTheGap(block)) {
				live.player().stop();
			}
			return false;
		});
	}

	@ParameterType("first|second|third|fourth|fifth")
	public Integer ordinal(String text) {
		return List.of("first", "second", "third", "fourth", "fifth").indexOf(text) + 1;
	}

	// as the app's command runs it, half way through the first measure of the step played (from 1)
	@When("I practise interleaved click-up live, scoring finishing after each step, choosing {command} during the {ordinal} step played, while the player plays {}")
	public void practiseChoosing(Function<TGContext, TGTransportStepAction> command, int step, String played) throws TGAudioDeviceException, MidiPlayerException {
		boolean[] chosen = {false};
		practise(played, 0, block -> {
			if (!chosen[0] && passes.size() >= step && (block + 1L) * BLOCK > middleOfFirstMeasure(passes.get(step - 1))) {
				chosen[0] = true;
				world.execute(command.apply(world.fixture().context));
				newSequence(block);
			}
			return false;
		});
	}

	private static long middleOfFirstMeasure(Pass pass) {
		int first = pass.timeline.firstOf(pass.turn);
		return pass.offset + (pass.timeline.start(first) + pass.timeline.end(first)) / 2;
	}

	@When("I try to practise interleaved click-up live")
	public void tryToPractiseLive() {
		clickUp.tryLive();
	}

	@When("I try to practise interleaved click-up offline")
	public void tryToPractiseOffline() {
		clickUp.practise(planned -> {
		}, world::attempt);
	}

	@Then("interleaved click-up has not started")
	public void hasNotStarted() {
		assertEquals("false false", world.succeeded() + " " + live.player().isPractising());
	}

	// the steps started, in order (as passes), each its measures and tempo scale
	private List<Pass> started() {
		return passes.stream().filter(Pass::started).collect(Collectors.toList());
	}

	// the tries the output holds, each its measures at its tempo scale: live, the passes started, each heard sounding on
	// each beat up to its end; offline, the practice turns of what played, each sounding on each beat
	void assertTries(int count, String measures, List<TGTempoScale> tempos) {
		List<String> tries = (world.live() == null ? this.offlineTries() : started().stream().map(pass -> {
			assertSounds(world.live()[0], pass.timeline, pass.turn, pass.offset + world.chainDelay(), pass.end() + world.chainDelay());
			return tried(pass.timeline, pass.turn);
		}).collect(Collectors.toList()));
		assertEquals(count + " " + measures + " " + tempos, tries.size() + " " + tries.stream().map(tried -> tried.replaceAll("@.*", "")).collect(Collectors.joining(", ")) + " "
			+ tries.stream().map(tried -> tried.replaceAll(".*@", "")).collect(Collectors.toList()));
	}

	// offline, the turns of the timeline the play rendered, each sounding
	private List<String> offlineTries() {
		TGRender render = world.fixture().actionContext.getAttribute(TGPlayAction.ATTRIBUTE_RENDER);
		TGTimeline timeline = render.getTimeline();
		return IntStream.range(0, timeline.turns()).mapToObj(turn -> {
			assertSounds(render.getLeft(), timeline, turn, 0, Long.MAX_VALUE);
			return tried(timeline, turn);
		}).collect(Collectors.toList());
	}

	// the turn of the timeline: "1 to 2@1/2", its measures and tempo scale
	private static String tried(TGTimeline timeline, int turn) {
		int first = timeline.get(timeline.firstOf(turn)).getHeader().getNumber();
		int last = timeline.get(timeline.firstOf(turn + 1) - 1).getHeader().getNumber();
		return (first == last ? String.valueOf(first) : first + " to " + last) + "@" + timeline.get(timeline.firstOf(turn)).getScale();
	}

	// the output sounds on each beat of the turn's measures (from the sample given on, before the other), clear of the
	// beat's edges: the timeline's sample 0 on the output's sample given
	private static void assertSounds(float[] output, TGTimeline timeline, int turn, long offset, long until) {
		for (int index = timeline.firstOf(turn); index < timeline.firstOf(turn + 1); index++) {
			int beats = timeline.get(index).getHeader().getTimeSignature().getNumerator();
			long length = (timeline.end(index) - timeline.start(index)) / beats;
			for (long at = offset + timeline.start(index); at + length <= Math.min(until, offset + timeline.end(index)); at += length) {
				long from = at + EDGE;
				double loudest = LongStream.range(from, at + length - EDGE).mapToDouble(sample -> Math.abs(output[(int) sample])).max().getAsDouble();
				assertTrue(loudest > SOUNDS, "turn " + (turn + 1) + "'s beat at " + at + " reaches " + loudest);
			}
		}
	}

	// the steps of the passes started, in order, each heard sounding
	void assertStarted(List<Integer> steps) {
		started().forEach(this::assertHeard);
		assertEquals(steps, started().stream().map(Pass::step).collect(Collectors.toList()));
	}

	// the pass sounds on each beat up to its end, as heard
	private void assertHeard(Pass pass) {
		assertSounds(world.live()[0], pass.timeline, pass.turn, pass.offset + world.chainDelay(), pass.end() + world.chainDelay());
	}

	// the middle of the last measure of the step played (from 1)
	@Then("TuxGuitar reported during the {ordinal} step {string}")
	@Then("TuxGuitar reported during the {ordinal} step played {string}")
	public void reportedDuring(int step, String report) {
		Pass pass = started().get(step - 1);
		int last = pass.timeline.firstOf(pass.turn + 1) - 1;
		assertEquals(report, reported.get((int) ((pass.offset + (pass.timeline.start(last) + pass.timeline.end(last)) / 2) / BLOCK)));
	}

	// half way from the end of step 1 to the Count In of step 2
	@Then("TuxGuitar reported between step 1 and step 2 {string}")
	public void reportedBetween(String report) {
		assertEquals(report, reported.get((int) ((started().get(0).end() + started().get(1).countIn()) / 2 / BLOCK)));
	}

	@Then("nothing sounds between the end of step 1 and the Count In of step 2 but what rings on")
	public void silentInTheGap() {
		float[] left = world.live()[0];
		long from = started().get(0).end() + world.chainDelay() + RINGS_ON;
		long to = started().get(1).countIn() + world.chainDelay();
		assertTrue(to - from > RATE / 2, "a gap of " + (to - from) + " samples");
		double loudest = LongStream.range(from, to).mapToDouble(sample -> Math.abs(left[(int) sample])).max().getAsDouble();
		assertTrue(loudest < SILENT, "the output between " + from + " and " + to + " reaches " + loudest);
	}

	@Then("step 2 starts with its Count In within {double} seconds of step 1's score being in")
	public void startsOnceScored(double seconds) {
		long scored = (scoresIn.get(0) + 1L) * BLOCK;
		long countIn = started().get(1).countIn();
		assertTrue(countIn >= scored && countIn <= scored + seconds * RATE, "step 2's Count In at " + countIn + ", step 1's score in at " + scored);
	}

	@Then("the player stopped by itself once step 2's score was in")
	public void stoppedOnceScored() {
		long scored = (scoresIn.get(1) + 1L) * BLOCK;
		long stopped = (running.indexOf(Boolean.FALSE) + 1L) * BLOCK;
		assertTrue(stopped > scored && stopped <= scored + 2 * BLOCK, "the player stopped at " + stopped + ", step 2's score in at " + scored);
	}

	// the step played after Play: its step and tempo, its Count In heard as so many clicks so many samples apart, then its
	// measures heard
	@Then("after Play, step {int} sounds again at {int}% after a Count In of {int} beats {int} samples apart")
	public void afterPlay(int step, int percent, int beats, int apart) {
		Pass played = passes.stream().filter(pass -> pass.countIn() >= origin).findFirst().get();
		long[] clicks = live.countInHeard(played.countIn() + 1, played.first());
		String gaps = LongStream.range(1, clicks.length).mapToObj(click -> String.valueOf(Math.abs(clicks[(int) click] - clicks[(int) click - 1] - apart) <= 1)).collect(Collectors.joining(" "));
		assertEquals(step + " " + TGTempoScale.percent(percent) + " " + beats + " " + String.join(" ", Collections.nCopies(beats - 1, "true")),
			played.step() + " " + played.laid.getScale() + " " + clicks.length + " " + gaps);
		assertHeard(played);
	}
}
