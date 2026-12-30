package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.OptionalInt;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import app.tuxguitar.action.TGActionManager;
import app.tuxguitar.audio.device.TGAudioDeviceException;
import app.tuxguitar.audio.device.TGAudioDeviceInfo;
import app.tuxguitar.editor.TuxGuitarMessages;
import app.tuxguitar.editor.action.SongActionFixture;
import app.tuxguitar.midi.synth.TGSynthModel;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.thread.TGThreadHandler;
import app.tuxguitar.thread.TGThreadLoop;
import app.tuxguitar.thread.TGThreadManager;
import app.tuxguitar.thread.TGThreadPriority;
import app.tuxguitar.util.log.TGLogLevel;
import app.tuxguitar.util.log.TGLogRecorder;

/**
 * A calibration as an app runs it, where the features do not go: the audio device failing, ended or asked again while it
 * measures, what it tells, waiting in real time. A cable takes 1000 frames from the output to input channel 1; the
 * device reports 840 of input and 60 of output latency. What it starts on threads runs when the test says.
 */
class TestCalibration {

	private static final TGAudioDevice REPORTING = new SilentDevice() {
		public int getInputLatency() {
			return 840;
		}

		public int getOutputLatency() {
			return 60;
		}
	};

	// 100 frames more than reported
	private static final String FOUND = "a recording offset of 100 samples, 16 clicks heard on input 1, 0 samples between openings";

	private final SongActionFixture fixture = SongActionFixture.onDocument();
	private int late = 1000;
	private final Strummer strummer = new Strummer(new SilentDevice(), () -> this.late);
	private final Cable cable = new Cable(this.strummer, () -> this.late);
	private final LaterRuns threads = new LaterRuns();
	private final List<String> told = new ArrayList<String>();
	private final TGLiveAudio audio;
	private final CalibrationRig rig;
	private final TGCalibration calibration;

	TestCalibration() {
		KeptSettings.install(this.fixture.context);
		TGThreadManager.getInstance(this.fixture.context).setThreadHandler(new TGThreadHandler() {
			public void start(TGThreadPriority priority, Runnable runnable) { TestCalibration.this.threads.add(runnable); }
			public void loop(TGThreadLoop loop) { }
			public void yield() { }
			public void dispose() { }
			public Object getThreadId() { return null; }
		});
		this.audio = TGLiveAudio.getInstance(this.fixture.context);
		this.rig = new CalibrationRig(this.fixture.context, this.cable, REPORTING);
		this.calibration = this.rig.getCalibration();
		this.strummer.hangOn(this.rig);
		this.cable.carry(1);
		this.rig.open(2);
	}

	@AfterEach
	void close() {
		this.audio.close();
	}

	private boolean measure(IntConsumer heard) {
		return this.calibration.measure(TGCalibrationWay.ECHO, heard, finding -> this.told.add(finding.toString()));
	}

	private void runThreads() {
		this.threads.run();
	}

	// begun, measured, and what it told
	private String measured(IntConsumer heard) {
		this.calibration.begin();
		this.measure(heard);
		this.runThreads();
		return String.join(", ", this.told);
	}

	@Test
	void itTellsEachClickHeardThenWhatItFound() {
		List<Integer> heard = new ArrayList<Integer>();
		assertEquals("a recording offset of 100 samples, 16 clicks heard on input 1, 0 samples between openings", this.measured(heard::add));
		assertEquals(IntStream.rangeClosed(1, 16).boxed().collect(Collectors.toList()), heard);
	}

	@Test
	void whatItFoundOrWhyItIsRefusedIsLogged() {
		assertEquals(Arrays.asList("INFO calibration found a recording offset of 100 samples, 16 clicks heard on input 1, 0 samples between openings"),
			TGLogRecorder.during(TGLogLevel.INFO, () -> this.measured(count -> { })).recorded().stream().filter(line -> line.contains("calibration")).collect(Collectors.toList()));
		this.calibration.end(() -> { });
		this.audio.close();
		assertEquals(Arrays.asList("INFO calibration refused: there is no audio device"), TGLogRecorder.during(TGLogLevel.INFO, () -> this.calibration.begin()).recorded());
	}

	// the output device gone once the first clicks were heard
	@Test
	void aDeviceThatDoesNotOpenAgainHasStopped() {
		String found = this.measured(count -> {
			if (count == 8) {
				this.rig.getBackend().list(0, 5, new TGAudioDeviceInfo(0, "Test Interface", "Test", 2, 2, 44100));
			}
		});
		assertEquals("nothing: the audio device stopped false", found + " " + this.audio.isOpen());
	}

	// plugged in again
	@Test
	void aDeviceThatStoppedIsOpenedAgainToMeasureAgain() {
		TestBackend backend = this.rig.getBackend();
		this.measured(count -> {
			if (count == 8) {
				backend.list(0, 5, new TGAudioDeviceInfo(0, "Test Interface", "Test", 2, 2, 44100));
			}
		});
		backend.list(0, 0, new TGAudioDeviceInfo(0, "Test Interface", "Test", 2, 2, 44100));
		this.measure(count -> { });
		this.runThreads();
		assertEquals(FOUND, this.told.get(1));
	}

	// the interface unplugged, its stream dead though still held open; then plugged in again
	@Test
	void aDeviceThatStalledIsOpenedAgainToMeasureAgain() {
		this.measured(count -> {
			if (count == 3) {
				this.rig.getBackend().getStream().close();
			}
		});
		boolean held = this.audio.isOpen();
		this.measure(count -> { });
		this.runThreads();
		assertEquals("true [nothing: the audio device stopped, " + FOUND + "]", held + " " + this.told);
	}

	// the player hits the strings on each click, on an input nothing else reaches; begun, and measured so
	private void playAlong(IntConsumer heard) {
		this.cable.carry(0);
		this.strummer.strum(1, click -> OptionalInt.of(0));
		this.calibration.begin();
		this.measureHits(heard);
	}

	private void measureHits(IntConsumer heard) {
		this.calibration.measure(TGCalibrationWay.PLAY_ALONG, heard, finding -> this.told.add(finding.toString()));
		this.runThreads();
	}

	private static final String HITS_FOUND = "a recording offset of 100 samples, 16 hits heard on input 1, half within 0 samples";

	@Test
	void playingAlongTellsEachHitHeardThenWhatItFoundOnTheDeviceAsItIsOpen() {
		List<Integer> heard = new ArrayList<Integer>();
		int openings = this.rig.getBackend().countOpenings();
		this.playAlong(heard::add);
		assertEquals("[" + HITS_FOUND + "] 0", this.told + " " + (this.rig.getBackend().countOpenings() - openings));
		assertEquals(IntStream.rangeClosed(1, 16).boxed().collect(Collectors.toList()), heard);
	}

	@Test
	void hitsAreHeardOverNoiseButNoiseIsNoHit() {
		this.cable.setNoise(0.005);
		this.playAlong(count -> { });
		this.strummer.strum(0, click -> OptionalInt.empty());
		this.measureHits(count -> { });
		assertEquals("[" + HITS_FOUND + ", nothing: too few hits were heard]", this.told.toString());
	}

	// so late after each click, none where it is missed; how many hits it told of, and what it found
	private String hitting(IntFunction<OptionalInt> lateness) {
		int[] told = {0};
		this.cable.carry(0);
		this.strummer.strum(1, lateness);
		this.calibration.begin();
		this.measureHits(count -> told[0]++);
		return told[0] + " told, " + this.told.remove(0);
	}

	@Test
	void aMissedHitIsNotToldAsHeard() {
		assertEquals("13 told, a recording offset of 100 samples, 13 hits heard on input 1, half within 0 samples", this.hitting(click -> click % 5 == 1 ? OptionalInt.empty() : OptionalInt.of(0)));
	}

	private static final String A_BEAT_LATE = "nothing: the hits may be a beat late";

	// more than half a beat: each hit arrives nearer to the next click than to its own
	@Test
	void hitsThatArriveNearerToTheNextClickAreNotTakenForEarlyOnes() {
		List<String> found = new ArrayList<String>();
		for (int milliseconds : new int[] {500, 800}) {
			this.late = 900 + milliseconds * 441 / 10;
			found.add(this.hitting(click -> OptionalInt.of(0)));
			this.calibration.end(() -> { });
		}
		assertEquals(Arrays.asList("15 told, " + A_BEAT_LATE, "15 told, " + A_BEAT_LATE), found);
	}

	// what is found when what is played arrives half a second late, which seems a quarter of a second early
	private String hittingHalfASecondLate(IntFunction<OptionalInt> lateness) {
		this.late = 900 + 22050;
		String found = this.hitting(lateness);
		this.calibration.end(() -> { });
		return found;
	}

	// nothing after the last click gives them away then
	@Test
	void hitsThatArriveNearerToTheNextClickAreNotTakenForEarlyOnesWithTheLastOneMissed() {
		assertEquals("15 told, " + A_BEAT_LATE, this.hittingHalfASecondLate(click -> click >= 15 ? OptionalInt.empty() : OptionalInt.of(0)));
	}

	// on the last click that gives the tempo too: each click to hit has a hit around it then
	@Test
	void hitsThatArriveNearerToTheNextClickAreNotTakenForEarlyOnesWithOneHitTooSoon() {
		this.strummer.startEarly(1);
		assertEquals("16 told, nothing: the hits are too early", this.hittingHalfASecondLate(click -> OptionalInt.of(0)));
	}

	// a tenth of a second, 4410 samples: no player is that early on every click. 100 samples are the cable's
	@Test
	void hitsUpToATenthOfASecondEarlyAreFound() {
		String early = this.hitting(click -> OptionalInt.of(-4510));
		this.calibration.end(() -> { });
		assertEquals("16 told, a recording offset of -4410 samples, 16 hits heard on input 1, half within 0 samples | 16 told, nothing: the hits are too early",
			early + " | " + this.hitting(click -> OptionalInt.of(-4511)));
	}

	// without the first one, hits may be a beat late, whether or not one follows the last click
	@Test
	void withTheFirstHitMissedNothingIsFound() {
		String stopped = this.hitting(click -> click == 0 || click == 16 ? OptionalInt.empty() : OptionalInt.of(0));
		this.calibration.end(() -> { });
		String wentOn = this.hitting(click -> click == 0 ? OptionalInt.empty() : OptionalInt.of(0));
		assertEquals("15 told, " + A_BEAT_LATE + " | 15 told, " + A_BEAT_LATE, stopped + " | " + wentOn);
	}

	// the clicks that give the tempo are counted in the message as they sound
	@Test
	void whatToDoAboutHitsThatMayBeLateIsSaid() {
		assertEquals("Your first hit was not heard. Hit the strings on every click after the first 4, and measure again. If you did, the clicks take too long to reach you, as over Bluetooth: listen over a cable instead.",
			TuxGuitarMessages.english(() -> TGCalibrationFinding.nothing(TGCalibrationFinding.Problem.LATE_HITS).say().get(0)));
	}

	@Test
	void theMiddleOfAnEvenNumberOfHitsIsHalfwayBetweenTheTwoInTheMiddle() {
		assertEquals("16 told, a recording offset of 600 samples, 16 hits heard on input 1, half within 500 samples", this.hitting(click -> OptionalInt.of(click < 8 ? 0 : 1000)));
	}

	// for the first second, as the hand goes from the strings to the mouse and back
	@Test
	void stringsThatStillRingAsItStartsDoNotHideTheHits() {
		this.strummer.ringOn(this.rig.getBackend().getStream().countPlayed() + 44100);
		assertEquals("16 told, " + HITS_FOUND, this.hitting(click -> OptionalInt.of(0)));
	}

	// noise is taken only before a hit may come: the strings stop ringing just before the first one
	@Test
	void whatSoundsUntilTheHitsBeginIsNoise() {
		this.strummer.ringOn(this.rig.getBackend().getStream().countPlayed() + 22050 + 118000);
		assertEquals("0 told, nothing: too few hits were heard", this.hitting(click -> OptionalInt.of(0)));
	}

	@Test
	void twelveHitsAreEnoughAndElevenAreNot() {
		String twelve = this.hitting(click -> click > 0 && click <= 4 ? OptionalInt.empty() : OptionalInt.of(0));
		this.calibration.end(() -> { });
		String eleven = this.hitting(click -> click > 0 && click <= 5 ? OptionalInt.empty() : OptionalInt.of(0));
		assertEquals("12 told, " + HITS_FOUND.replace("16", "12") + " | 11 told, nothing: too few hits were heard", twelve + " | " + eleven);
	}

	// noise at -60 dBFS, the cable 10 dB: from -40 dBFS in steps of 6, heard once 12 dB above the noise
	@Test
	void theClicksAreAsLoudAsTheNoiseAsksFor() {
		this.cable.setNoise(0.001);
		this.cable.setGain(Math.pow(10, -0.5));
		this.measured(count -> { });
		assertEquals(-34, this.rig.getLoudest(), 0.1);
	}

	// 9 on the click, one so late, 6 a tenth of a second late: 10 must be within 30 ms, 1323 samples, of the middle one
	private String hittingOneSoLate(int late) {
		return this.hitting(click -> OptionalInt.of(click < 9 ? 0 : click == 9 ? late : 4410));
	}

	@Test
	void hitsAgreeUpToThirtyMillisecondsFromTheMiddleOne() {
		String close = this.hittingOneSoLate(1323);
		this.calibration.end(() -> { });
		assertEquals("16 told, " + HITS_FOUND + " | 16 told, nothing: the hits are too uneven", close + " | " + this.hittingOneSoLate(1324));
	}

	// 900 samples less than the offset they had, 20.4 ms
	@Test
	void playingAlongSaysHowTakesWereLandingBefore() {
		List<String> said = new ArrayList<String>();
		this.audio.useRecordingOffset(1000);
		this.cable.carry(0);
		this.strummer.strum(1, click -> OptionalInt.of(0));
		this.calibration.begin();
		this.calibration.measure(TGCalibrationWay.PLAY_ALONG, count -> { }, finding -> said.add(finding.say().get(1)));
		TuxGuitarMessages.english(() -> {
			this.runThreads();
			return "";
		});
		assertEquals("[Your takes were landing 20.4 ms early.]", said.toString());
	}

	// channel 1 hears a little of what is played on channel 2
	@Test
	void theInputThatHearsTheHitsLoudestIsTheOneTheyAreOn() {
		this.strummer.reachOthers(0.1);
		this.cable.carry(0);
		this.strummer.strum(2, click -> OptionalInt.of(0));
		this.calibration.begin();
		this.measureHits(count -> { });
		assertEquals("[" + HITS_FOUND.replace("input 1", "input 2") + "]", this.told.toString());
	}

	// what it says it used, and the recording offset from then on
	private String used() {
		return this.calibration.use() + ", " + TGAudioSession.getInstance(this.fixture.context).getRecordingOffset();
	}

	@Test
	void whatPlayingAlongFoundIsUsedAsAnyOther() {
		this.audio.useRecordingOffset(1000);
		this.playAlong(count -> { });
		assertEquals("OptionalInt[100], 100", this.used());
	}

	@Test
	void playingAlongEndedMeanwhileStopsAndTellsNothing() {
		this.playAlong(count -> {
			if (count == 3) {
				this.calibration.end(() -> this.told.add("free"));
			}
		});
		assertEquals("[free] false", this.told + " " + this.calibration.isUnderWay());
	}

	// the amplifier switched off, then on again
	@Test
	void aDeviceThatStoppedWhilePlayingAlongIsOpenedAgain() {
		this.playAlong(count -> {
			if (count == 3) {
				this.rig.getBackend().getStream().close();
			}
		});
		this.measureHits(count -> { });
		assertEquals("[nothing: the audio device stopped, " + HITS_FOUND + "]", this.told.toString());
	}

	private void openHostApi(String hostApi) {
		this.audio.open(new TGAudioSettings(hostApi, "", "", 2));
	}

	private void useAndEnd() {
		this.calibration.use();
		this.calibration.end(() -> { });
	}

	// each combination of devices keeps its own; never calibrated, the clicks' echo
	@Test
	void theWayDevicesWereCalibratedLastIsKeptForThem() {
		this.rig.getBackend().list(0, 0, new TGAudioDeviceInfo(0, "Interface", "Test", 2, 2, 44100), new TGAudioDeviceInfo(1, "Amplifier", "Other", 2, 2, 44100));
		this.openHostApi("Other");
		TGCalibrationWay before = this.calibration.getWay();
		this.playAlong(count -> { });
		this.useAndEnd();
		TGCalibrationWay after = this.calibration.getWay();
		this.openHostApi("Test");
		TGCalibrationWay other = this.calibration.getWay();
		this.openHostApi("Other");
		TGCalibrationWay again = this.calibration.getWay();
		this.audio.close();
		assertEquals("ECHO PLAY_ALONG ECHO PLAY_ALONG ECHO", before + " " + after + " " + other + " " + again + " " + this.calibration.getWay());
	}

	@Test
	void onlyAWayWhoseOffsetIsUsedIsKept() {
		List<TGCalibrationWay> ways = new ArrayList<TGCalibrationWay>();
		this.playAlong(count -> { });
		ways.add(this.calibration.getWay());
		this.useAndEnd();
		ways.add(this.calibration.getWay());
		this.measured(count -> { });
		this.useAndEnd();
		ways.add(this.calibration.getWay());
		this.cable.carry(1);
		this.measured(count -> { });
		this.useAndEnd();
		ways.add(this.calibration.getWay());
		assertEquals("[ECHO, PLAY_ALONG, PLAY_ALONG, ECHO], [" + HITS_FOUND + ", nothing: no click was heard, " + FOUND + "]", ways + ", " + this.told);
	}

	// each measure opens it once, for its second half
	@Test
	void aDeviceThatDidNotStallIsNotOpenedAnewToMeasureAgain() {
		this.measured(count -> { });
		int openings = this.rig.getBackend().countOpenings();
		this.measure(count -> { });
		this.runThreads();
		assertEquals(1, this.rig.getBackend().countOpenings() - openings);
	}

	// how takes were landing and whether the delay changed, with the cable so late at first and once opened again
	private String said(int first, int again) {
		List<String> said = new ArrayList<String>();
		this.late = first;
		this.calibration.begin();
		this.calibration.measure(TGCalibrationWay.ECHO, count -> this.late = (count == 8 ? again : this.late), finding -> said.addAll(finding.say().subList(1, 3)));
		this.runThreads();
		this.calibration.use();
		this.calibration.end(() -> { });
		return String.join(" ", said).replaceAll(", so takes.*", "");
	}

	// 900 samples are reported, 22 are 0.5 ms; takes land as the offset used last has them. 1 ms (44 samples) apart is steady
	@Test
	void howTakesWereLandingAndWhetherTheDelayChangedIsSaid() {
		String steady = " The delay stayed the same when the audio device was opened again.";
		assertEquals("Your takes were landing 0.5 ms late." + steady + "\nYour takes already land in time." + steady + "\nYour takes were landing 2.3 ms early." + steady + "\nYour takes already land in time." + steady
			+ "\nYour takes already land in time. The delay changed by 1.0 ms when the audio device was opened again", TuxGuitarMessages.english(() -> String.join("\n", this.said(922, 922), this.said(922, 922), this.said(822, 822), this.said(800, 844), this.said(800, 846))));
	}

	// it is told that nothing was found, may measure again, and once ended gives the device back
	@Test
	void aMeasureThatFailsUnexpectedlyEndsAllTheSame() {
		assertThrows(IllegalStateException.class, () -> this.measured(count -> {
			throw new IllegalStateException("unexpected");
		}));
		boolean again = this.measure(count -> { });
		this.runThreads();
		this.calibration.end(() -> { });
		assertEquals("true [nothing: the audio device stopped, " + FOUND + "] false", again + " " + this.told + " " + this.calibration.isUnderWay());
	}

	// so many clicks heard, then the cable pulled out: it does not blame the clicks that came
	@Test
	void aCablePulledOutLeavesTooFewClicks() {
		this.measured(this.pullingOutAfter(5));
		this.cable.carry(1);
		this.measure(this.pullingOutAfter(13));
		this.runThreads();
		assertEquals(Arrays.asList("nothing: too few clicks were heard", "nothing: too few clicks were heard"), this.told);
	}

	// 6 clicks heard, one of them late: enough to tell that they do not agree
	@Test
	void clicksHeardThatDoNotAgreeAreNotTooFew() {
		this.cable.spoil(2, 882);
		assertEquals("nothing: the clicks do not agree", this.measured(this.pullingOutAfter(6)));
	}

	// a click is listened for in parts of 4096 frames, for a second: across the end of a part too
	@Test
	void aClickIsHeardWholeWhereverItComesBack() {
		int[] lates = {3834, 3840, 3900, 3960, 4020, 4080, 4100};
		this.calibration.begin();
		for (int took : lates) {
			this.late = took;
			this.measure(count -> { });
			this.runThreads();
		}
		assertEquals(Arrays.stream(lates).mapToObj(took -> FOUND.replace("100 samples", (took - 900) + " samples")).collect(Collectors.toList()), this.told);
	}

	@Test
	void aClickIsHeardUpToASecondLate() {
		this.late = 44090;
		assertEquals(FOUND.replace("100 samples", "43190 samples"), this.measured(count -> { }));
	}

	private IntConsumer pullingOutAfter(int heard) {
		return count -> {
			if (count == heard) {
				this.cable.carry(0);
			}
		};
	}

	// some drivers work only on the thread that opens an app's audio devices
	@Test
	void theDeviceIsOpenedAgainWhereTheAppOpensDevices() throws InterruptedException {
		BlockingQueue<Runnable> app = new LinkedBlockingQueue<Runnable>();
		this.calibration.setOpener(app::add);
		int openings = this.rig.getBackend().countOpenings();
		Thread measuring = this.measuring();
		Runnable opening = app.take();
		int waiting = this.rig.getBackend().countOpenings();
		opening.run();
		measuring.join();
		assertEquals("0 1 " + FOUND, (waiting - openings) + " " + (this.rig.getBackend().countOpenings() - openings) + " " + this.told.get(0));
	}

	// it measures on a thread of its own
	private Thread measuring() {
		this.calibration.begin();
		this.measure(count -> { });
		Thread measuring = new Thread(this::runThreads);
		measuring.start();
		return measuring;
	}

	// the window closed just before: the device stays as it is, and what was asked later opens nothing
	@Test
	void endedWhileItWaitsForTheDeviceToOpenAgainItDoesNotOpenIt() throws InterruptedException {
		BlockingQueue<Runnable> app = new LinkedBlockingQueue<Runnable>();
		this.calibration.setOpener(app::add);
		int openings = this.rig.getBackend().countOpenings();
		Thread measuring = this.measuring();
		Runnable opening = app.take();
		this.calibration.end(() -> this.told.add("free"));
		measuring.join();
		opening.run();
		assertEquals("[free] 0 true", this.told + " " + (this.rig.getBackend().countOpenings() - openings) + " " + this.audio.isOpen());
	}

	// ended, it is under way until its measure has stopped: nothing plays, and no other begins
	@Test
	void itIsUnderWayUntilTheDeviceIsFree() {
		List<String> states = new ArrayList<String>();
		this.measured(count -> {
			if (count == 3) {
				this.calibration.end(() -> { });
				states.add(this.calibration.isUnderWay() + " " + this.calibration.begin());
			}
		});
		assertEquals("[true Optional[a calibration is under way]] false", states + " " + this.calibration.isUnderWay());
	}

	// 100, the offset the devices have already, is used all the same: a window shows it instead of a number typed in
	@Test
	void whatIsUsedIsToldThoughTheDevicesHadThatOffset() {
		this.audio.useRecordingOffset(100);
		this.measured(count -> { });
		assertEquals("OptionalInt[100], 100", this.used());
	}

	// it finds nothing to use, not what it found before either
	@Test
	void afterFindingNothingThereIsNothingToUse() {
		this.measured(count -> { });
		this.cable.carry(0);
		this.measure(count -> { });
		this.runThreads();
		OptionalInt used = this.calibration.use();
		assertEquals("nothing: no click was heard, OptionalInt.empty, 0", this.told.get(1) + ", " + used + ", " + this.audio.getRecordingOffset(new TGAudioSettings("", "", "", 2)));
	}

	@Test
	void whatWasFoundInACalibrationEndedIsNotUsedInTheNext() {
		this.measured(count -> { });
		this.calibration.end(() -> { });
		this.calibration.begin();
		this.calibration.use();
		assertEquals(0, TGAudioSession.getInstance(this.fixture.context).getRecordingOffset());
	}

	@Test
	void itMeasuresOnlyWhileUnderWayAndOnceAtATime() {
		boolean before = this.measure(count -> { });
		this.calibration.begin();
		boolean first = this.measure(count -> { });
		boolean second = this.measure(count -> { });
		this.runThreads();
		assertEquals("false true false true, 1 told", before + " " + first + " " + second + " " + this.measure(count -> { }) + ", " + this.told.size() + " told");
	}

	// how many blocks the synthesizer renders of 10 the device plays
	private int rendered(TGSynthModel synthesizer) {
		int[] frames = new int[1];
		synthesizer.setListener((clock, count) -> frames[0] += count);
		this.rig.run(10);
		return frames[0] / TGBlocks.FRAMES;
	}

	@Test
	void theSynthesizerPlaysNothingFromBeginToEndThoughTheDeviceOpenedAgain() {
		TGSynthModel synthesizer = LiveOutput.synthesizer(this.fixture.context, 44100);
		this.audio.play(synthesizer);
		int before = this.rendered(synthesizer);
		this.calibration.begin();
		int begun = this.rendered(synthesizer);
		this.measure(count -> { });
		this.runThreads();
		int measured = this.rendered(synthesizer);
		this.calibration.end(() -> { });
		assertEquals("10 0 0 10", before + " " + begun + " " + measured + " " + this.rendered(synthesizer));
	}

	// the window closed while it measures: it stops, tells nothing, and then gives the device back
	@Test
	void endedWhileItMeasuresItGivesTheDeviceBackOnceStopped() {
		TGSynthModel synthesizer = LiveOutput.synthesizer(this.fixture.context, 44100);
		this.audio.play(synthesizer);
		int[] rendered = {-1};
		String found = this.measured(count -> {
			if (count == 3) {
				this.calibration.end(() -> { });
				rendered[0] = this.rendered(synthesizer);
			}
		});
		assertEquals("[] 0 10", "[" + found + "] " + rendered[0] + " " + this.rendered(synthesizer));
	}

	private String intercepted(String... actions) {
		return Arrays.stream(actions).map(action -> String.valueOf(TGActionManager.getInstance(this.fixture.context).intercept(action, this.fixture.actionContext))).collect(Collectors.joining(" "));
	}

	// so an app opens what else uses the device only then
	@Test
	void endedItSaysWhenTheDeviceIsFreeAtOnceOrOnceItStoppedMeasuring() {
		this.calibration.begin();
		this.calibration.end(() -> this.told.add("free at once"));
		this.calibration.begin();
		this.measure(heard -> {
			if (heard == 3) {
				this.calibration.end(() -> this.told.add("free after measuring"));
				this.told.add("ended");
			}
		});
		this.runThreads();
		assertEquals(Arrays.asList("free at once", "ended", "free after measuring"), this.told);
	}

	// an app asks before it opens other devices for a calibration
	@Test
	void itIsBusyWhileTheSongPlaysWhateverDeviceIsOpen() {
		MidiPlayer player = MidiPlayer.getInstance(this.fixture.context);
		this.audio.close();
		String stopped = this.busy();
		player.setRunning(true);
		String playing = this.busy();
		player.setRunning(false);
		assertEquals("no / the song is playing", stopped + " / " + playing);
	}

	private String busy() {
		return this.calibration.getBusy().map(Object::toString).orElse("no");
	}

	// Record, both practice modes and the app's own Play, not another action; and none once it has ended
	@Test
	void nothingThatPlaysStartsWhileItIsUnderWay() {
		String[] actions = {"action.audio.play", "action.audio.record", "action.transport.practise", "action.transport.click-up", "app.play", "action.transport.stop"};
		this.calibration.refuse("app.play");
		this.calibration.begin();
		String during = this.intercepted(actions);
		this.calibration.end(() -> { });
		assertEquals("true true true true true false | false false false false false false", during + " | " + this.intercepted(actions));
	}

	// waited for in real time, the blocks run on another thread
	@Test
	void waitingEndsWhenTheClockGetsThereWhenStoppedAndWhenTheDeviceStalls() throws TGAudioDeviceException, InterruptedException {
		TestBackend backend = new TestBackend(new SilentDevice(), 0, 0);
		try (TGLiveDevice device = TGLiveDevice.open(backend, 0, 2, 0)) {
			Thread blocks = new Thread(() -> IntStream.range(0, 20).forEach(block -> {
				try {
					Thread.sleep(20);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
				backend.getStream().run(1);
			}));
			blocks.start();
			boolean there = TGCalibrationWait.looking(5000).until(device, 5 * TGBlocks.FRAMES, () -> false);
			boolean reached = device.getClock() >= 5 * TGBlocks.FRAMES;
			boolean stopped = TGCalibrationWait.looking(5000).until(device, Long.MAX_VALUE, () -> true);
			blocks.join();
			long since = System.nanoTime();
			boolean stalled = TGCalibrationWait.looking(200).until(device, Long.MAX_VALUE, () -> false);
			long waited = (System.nanoTime() - since) / 1000000;
			assertEquals("true true false false", there + " " + reached + " " + stopped + " " + stalled);
			assertTrue(waited >= 200 && waited < 4000, "stalled after " + waited + " ms");
		}
	}

	// a device that delivers a block now and then has not stalled, however long the wait
	@Test
	void aSlowDeviceHasNotStalled() throws TGAudioDeviceException {
		long[] clock = {0};
		TestBackend backend = new TestBackend(new SilentDevice(), 0, 0);
		try (TGLiveDevice device = TGLiveDevice.open(backend, 0, 2, 0)) {
			assertTrue(TGCalibrationWait.looking(300).until(device, 6 * TGBlocks.FRAMES, () -> {
				if (++clock[0] % 10 == 0) {
					backend.getStream().run(1);
				}
				return false;
			}));
		}
	}

	private static String said(TGCalibrationFinding.Problem problem) {
		return TGCalibrationFinding.nothing(problem).say().toString().replaceAll("\\..*", "");
	}

	@Test
	void whyNothingWasFoundAndWhyItCannotStartAreSaidInTuxGuitarsLanguage() {
		assertEquals("[No click was heard [Too few clicks were heard [The clicks did not all take the same time [Too few of your hits were heard [Your hits were too uneven to measure [Your first hit was not heard [Your hits came long before the clicks [The audio device stopped", TuxGuitarMessages.english(() -> Arrays.stream(TGCalibrationFinding.Problem.values()).map(TestCalibration::said).collect(Collectors.joining(" "))));
		assertEquals("Wait until the last calibration has stopped, End the practice session to calibrate, Stop recording to calibrate, Stop the song to calibrate, Choose an audio device to calibrate, Choose an input device to calibrate",
			TuxGuitarMessages.english(() -> Arrays.stream(TGCalibrationRefusal.values()).map(TGCalibrationRefusal::say).collect(Collectors.joining(", "))));
	}
}
