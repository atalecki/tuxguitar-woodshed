package app.tuxguitar.audio.action;

import app.tuxguitar.practice.history.TGPracticeJournal;
import app.tuxguitar.practice.history.TGPracticeHistoryLog;
import org.junit.jupiter.api.io.TempDir;
import java.util.stream.Collectors;
import java.util.Arrays;
import java.nio.file.Path;
import java.io.IOException;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import app.tuxguitar.action.TGActionException;
import app.tuxguitar.audio.TGAudioDevice;
import app.tuxguitar.audio.TGAudioSession;
import app.tuxguitar.audio.TGRender;
import app.tuxguitar.audio.TGTimeline;
import app.tuxguitar.audio.scoring.TGComputer;
import app.tuxguitar.audio.scoring.TGTakeScoring;
import app.tuxguitar.editor.action.transport.TGSessionRecordingChoice;
import app.tuxguitar.editor.action.SongActionFixture;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.player.base.MidiPlayerMode;
import app.tuxguitar.practice.TGPracticeChooser;
import app.tuxguitar.practice.TGPracticeRefusal;
import app.tuxguitar.practice.TGPracticeSession;
import app.tuxguitar.practice.TGPracticeSettings;
import app.tuxguitar.practice.TGPracticeUnitKind;
import app.tuxguitar.song.models.TGAudioInput;

/**
 * Practising offline, the player's Count In off: the session's turns, chosen from the seed, back to back, each after its
 * own Count In (Count In before each turn, on until turned off), at the Percentage of Tempo the session starts at; stopped at a sample, up to there. Either way the session ends, and the
 * Play Mode is as it was. The song has 8 measures of 4/4 at 120 bpm (88200 samples each); the session plays measures 1
 * to 4 for 3 turns, seed 7. Read as "<measure of each turn> | <Count In clicks of each turn> | <where each turn starts>
 * | <length> | <ended>".
 */
public class TestPractiseAction {

	private static final long SEED = 7;

	private final SongActionFixture fixture = new SongActionFixture();
	private final MidiPlayer player = MidiPlayer.getInstance(fixture.context);
	private final TGPracticeSettings settings = new TGPracticeSettings();
	private TGPracticeSession session;

	public TestPractiseAction() throws TGPracticeRefusal {
		fixture.measureCount(8);
		TGAudioSession.getInstance(fixture.context).setDevice(new TGAudioDevice() {
			public int getSampleRate() {
				return 44100;
			}

			public float[] capture(int inputChannel, long from, int count) {
				return new float[count];
			}
		});
		settings.setUnit(TGPracticeUnitKind.MEASURE);
		settings.setPool(1, 4);
		settings.setTurns(3);
		session = TGPracticeSession.start(settings, fixture.song);
	}

	// the measures the seed chooses, one per turn
	private String chosen() {
		return chosen(3);
	}

	private String chosen(int turns) {
		TGPracticeChooser chooser = session.chooser(SEED);
		List<String> measures = new ArrayList<String>();
		for (int turn = 0; turn < turns; turn++) {
			measures.add("m" + chooser.next().getFrom().getFirst());
		}
		return String.join(" ", measures);
	}

	private String practise(Long stopSample) {
		return practise(stopSample, TestPractiseAction::read);
	}

	private String practise(Long stopSample, java.util.function.Function<TGTimeline, String> read) {
		fixture.actionContext.setAttribute(TGPractiseAction.ATTRIBUTE_SESSION, session);
		fixture.actionContext.setAttribute(TGPractiseAction.ATTRIBUTE_SEED, SEED);
		fixture.actionContext.setAttribute(TGPractiseAction.ATTRIBUTE_STOP_SAMPLE, stopSample);
		fixture.execute(new TGPractiseAction(fixture.context));
		TGRender render = fixture.actionContext.getAttribute(TGPractiseAction.ATTRIBUTE_RENDER);
		return read.apply(render.getTimeline()) + " | " + session.isEnded() + " " + fixture.outcome();
	}

	private static String read(TGTimeline timeline) {
		List<String> measures = new ArrayList<String>();
		List<String> clicks = new ArrayList<String>();
		List<String> starts = new ArrayList<String>();
		long[] positions = timeline.getCountIn().positions();
		for (int turn = 0; turn < timeline.turns(); turn++) {
			measures.add(firstMeasure(timeline, turn));
			clicks.add(Long.toString(clicks(positions, timeline.turnStart(turn), timeline.turnEnd(turn))));
			starts.add(Long.toString(timeline.turnStart(turn)));
		}
		return String.join(" ", measures) + " | " + String.join(" ", clicks) + " | " + String.join(" ", starts) + " | " + timeline.length();
	}

	@Test
	public void eachTurnPlaysItsChosenUnitAfterItsCountInAndTheSessionEnds() {
		assertEquals(chosen() + " | 4 4 4 | 0 176400 352800 | 529200 | true success", practise(null));
	}

	// with Count In before each turn off, the player's Count In on
	@Test
	public void withCountInBeforeEachTurnOffTheTurnsFollowWithoutAGap() throws TGPracticeRefusal {
		settings.setCountInEachTurn(false);
		session = TGPracticeSession.start(settings, fixture.song);
		player.getCountDown().setEnabled(true);

		assertEquals(chosen() + " | 0 0 0 | 0 88200 176400 | 264600 | true success", practise(null));
	}

	// stopped in the second turn's Count In: two turns started, the second up to there
	@Test
	public void stoppedTheSessionEndsWhereItStopped() {
		assertEquals(chosen().substring(0, 2) + " - | 4 2 | 0 176400 | 200000 | true success", practise(200000L));
	}

	// the song's practised measures, as TuxGuitar's journal keeps them in the folder
	private String practised(Path folder, Long stopSample) throws IOException {
		TGPracticeJournal journal = TGPracticeJournal.getInstance(fixture.context);
		journal.setStore(TGPracticeHistoryLog.inConfigDir(folder.toString()));
		practise(stopSample);
		return journal.read(fixture.song).getPractised().stream().map(entry -> "m" + entry.getMeasure() + " " + entry.getMillis()).collect(Collectors.joining(" "));
	}

	// the three turns choose three measures (no two in a row the same; here all apart): 2 seconds each
	@Test
	public void theSessionLeavesTheMeasuresItsTurnsPlayedInThePracticeHistory(@TempDir Path folder) throws IOException {
		assertEquals(Arrays.stream(chosen().split(" ")).sorted().map(measure -> measure + " 2000").collect(Collectors.joining(" ")), practised(folder, null));
	}

	// stopped in the second turn's Count In: the first turn's measure has played, nothing else
	@Test
	public void stoppedTheSessionLeavesTheMeasuresPlayedToTheirEnd(@TempDir Path folder) throws IOException {
		assertEquals(chosen().substring(0, 2) + " 2000", practised(folder, 200000L));
	}

	// Training Mode from 50% over measures 1 to 4, already raised to 70%: the session plays at its own tempo, 100% until
	// changed, without the loop, and the Play Mode is as it was; each turn (Count In of 4 clicks and a measure) 4 seconds
	@Test
	public void playLoopedAndTrainingModeTakeNoPart() {
		MidiPlayerMode mode = player.getMode();
		mode.setType(MidiPlayerMode.TYPE_CUSTOM);
		mode.setCustomPercentFrom(50);
		mode.setCustomPercentTo(100);
		mode.setCustomPercentIncrement(10);
		mode.setLoop(true);
		mode.setLoopSHeader(1);
		mode.setLoopEHeader(4);
		mode.setCurrentPercent(70);

		assertEquals(chosen() + " | 4 4 4 | 0 176400 352800 | 529200 | true success | 70 true", practise(null) + " | " + mode.getCurrentPercent() + " " + mode.isLoop());
	}

	// with the interval clock (turns of 1 minute, breaks of 10 seconds, sessions of 2 minutes), each turn, read as
	// "<measure> x<passes> <Count In clicks> @<start> after <break>"
	private String practiseTimed(boolean countInEveryPass) throws TGPracticeRefusal {
		settings.setIntervalClock(true);
		settings.setTurnMinutes(1);
		settings.setBreakSeconds(10);
		settings.setSessionMinutes(2);
		settings.setCountInEveryPass(countInEveryPass);
		session = TGPracticeSession.start(settings, fixture.song);
		return practise(null, TestPractiseAction::readTurns);
	}

	// the turn's first measure; "-" when it has none
	private static String firstMeasure(TGTimeline timeline, int turn) {
		int first = timeline.firstOf(turn);
		return (first < timeline.firstOf(turn + 1) ? "m" + timeline.get(first).getHeader().getNumber() : "-");
	}

	// the timeline's turns from each that opens a practice turn to the next (or the end)
	private static String readTurns(TGTimeline timeline) {
		int[] opening = IntStream.concat(IntStream.range(0, timeline.turns()).filter(timeline::opens), IntStream.of(timeline.turns())).toArray();
		List<String> turns = new ArrayList<String>();
		for (int turn = 0; turn + 1 < opening.length; turn++) {
			turns.add(readTurn(timeline, opening[turn], opening[turn + 1]));
		}
		return String.join(", ", turns) + " | " + timeline.length();
	}

	// a practice turn: the timeline's turns from the first to before the end, its passes
	private static String readTurn(TGTimeline timeline, int first, int end) {
		long from = timeline.turnStart(first);
		long clicks = clicks(timeline.getCountIn().positions(), from, timeline.turnEnd(end - 1));
		return "m" + timeline.get(timeline.firstOf(first)).getHeader().getNumber() + " x" + (end - first) + " " + clicks + " @" + from + " after " + (from - timeline.breakStart(first))
			+ " " + jumps(timeline, first, end) + " jumps";
	}

	// the timeline's turns from the first to before the end whose first measure is a jump in song time, in the pass the
	// turn's number says
	private static long jumps(TGTimeline timeline, int first, int end) {
		return IntStream.range(first, end).filter(turn -> timeline.get(timeline.firstOf(turn)).isJump() && timeline.get(timeline.firstOf(turn)).getPass() == turn).count();
	}

	// the clicks from one sample to before another
	private static long clicks(long[] positions, long from, long to) {
		return java.util.Arrays.stream(positions).filter(position -> position >= from && position < to).count();
	}

	// two turns of the measures the seed chooses, each its passes and Count In clicks as read, every
	// pass but the session's first a jump in song time; turn 2
	// starts after a break of 10 seconds (441000 samples) and is the last: 3087000 + 2646000 is past the session's 2
	// minutes
	private String twoTimedTurns(String eachTurn, int passes) {
		String[] chosen = chosen(2).split(" ");
		return chosen[0] + eachTurn + " @0 after 0 " + (passes - 1) + " jumps, " + chosen[1] + eachTurn + " @3087000 after 441000 " + passes + " jumps | 5733000 | true success";
	}

	// each turn loops its measure for 29 passes after one Count In (2 + 29 x 2 seconds); with a Count In before every
	// pass, for 15 passes of 4 seconds, each after its 4 clicks (another fixture: a session plays once)
	@Test
	public void withTheIntervalClockEachTurnLoopsItsUnitAndABreakComesBetweenTurns() throws TGPracticeRefusal {
		TestPractiseAction everyPass = new TestPractiseAction();

		assertEquals(List.of(twoTimedTurns(" x29 4", 29), twoTimedTurns(" x15 60", 15)), List.of(practiseTimed(false), everyPass.practiseTimed(true)));
	}

	// a session plays as recording does (an armed track's takes silent, its input monitored) only while sessions are to be
	// recorded; without a note detector it is refused, still as a recording
	@Test
	public void aSessionPlaysAsRecordingOnlyWhenItIsToBeRecorded() {
		TGPractiseAction action = new TGPractiseAction(fixture.context);
		fixture.actionContext.setAttribute(TGPractiseAction.ATTRIBUTE_SESSION, session);
		fixture.actionContext.setAttribute(TGPractiseAction.ATTRIBUTE_SEED, SEED);
		TGAudioSession.getInstance(fixture.context).arm(fixture.songManager.addAudioTrack(fixture.song, TGAudioInput.mono(1)));
		fixture.execute(action);
		String off = String.valueOf(action.recording(fixture.actionContext));
		TGSessionRecordingChoice.getInstance(fixture.context).choose(true);
		TGTakeScoring.getInstance(fixture.context).setComputer(new TGComputer("Mac OS X", "x86_64"));
		try {
			fixture.execute(action);
		} catch (TGActionException refused) {
			// no note detector
		}
		assertEquals("false true", off + " " + action.recording(fixture.actionContext));
	}
}
