package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import app.tuxguitar.editor.action.SongActionFixture;
import app.tuxguitar.midi.synth.TGSynthChannel;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.player.base.MidiPlayerMode;
import app.tuxguitar.player.base.MidiTransport;
import app.tuxguitar.song.models.TGAudioInput;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTakeClip;
import app.tuxguitar.song.models.TGTrack;

/**
 * Where an audio track's takes are time-stretched live: on the audio thread (the thread that renders the blocks, here
 * the test's own) or on the stretch-ahead worker (a thread named "worker", which catches up after each block, as it
 * does in the 11.6 ms a block lasts). The song has 4 measures of 4/4 at 120 bpm; the audio track has a take recorded at
 * 120 bpm over measure 1, so it is stretched whenever measure 1 plays at another Percentage of Tempo (at 80%, over
 * 110250 samples; at 50%, 176400; at 75%, 117600). The stretcher records the thread, the length of each stretch and the
 * samples it is given, and plays half the level of the first sample on each side.
 */
public class TestLiveTakes {

	private static final int M = 88200;
	private static final int BAR = 3840;
	private static final int FRAMES = 512;

	private final SongActionFixture fixture = SongActionFixture.onDocument();
	private final MidiPlayerMode mode = MidiPlayer.getInstance(this.fixture.context).getMode();
	private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> new Thread(task, "worker"));
	private final List<String> stretches = Collections.synchronizedList(new ArrayList<String>());
	// the samples each stretch was given, once each
	private final Set<float[][]> given = Collections.synchronizedSet(Collections.newSetFromMap(new IdentityHashMap<float[][], Boolean>()));
	private final TGLiveTakes takes = new TGLiveTakes(this.fixture.context, this.worker, rate -> this::stretch);
	private final MidiTransport transport = new MidiTransport();
	private final TGTrack track;
	// the take's clip over measure 1
	private final TGTakeClip clip;

	public TestLiveTakes() {
		this.fixture.measureCount(4);
		this.track = this.fixture.songManager.addAudioTrack(this.fixture.song, TGAudioInput.mono(1));
		float[] samples = new float[2 * M];
		Arrays.fill(samples, 1f);
		this.clip = new TGTakeClip(new TGTake(1, samples, 44100), 0, BAR, 0, 120);
		this.track.getMeasure(0).addTakeClip(this.clip);
		this.takes.restoreParameters(Map.of(TGSynthChannel.TAKES_CHANNEL, Integer.toString(track.getChannelId())));
		this.takes.setSampleRate(44100);
		this.takes.setTransport(this.transport);
	}

	@AfterEach
	public void close() {
		this.takes.close();
	}

	private float[][] stretch(float[][] input, int from, int to, int length) {
		this.stretches.add(Thread.currentThread().getName() + " " + length);
		this.given.add(input);
		float[][] output = new float[input.length][length];
		for (int side = 0; side < input.length; side++) {
			Arrays.fill(output[side], input[side][from] / 2);
		}
		return output;
	}

	// Play looped over measure 1 at the Percentage of Tempo, Simple mode
	private void loopedAt(int percent) {
		this.mode.setType(MidiPlayerMode.TYPE_SIMPLE);
		this.mode.setSimplePercent(percent);
		this.mode.setLoop(true);
		this.mode.setLoopSHeader(1);
		this.mode.setLoopEHeader(1);
		this.mode.reset();
	}

	// plays from measure 1 for the samples, as the device tells the transport for each block what the mode plays there
	// (the jump back of each pass inside the block it falls in), the worker catching up after each block; then stops
	private void play(long samples) {
		this.play(samples, 44100);
	}

	// the same on a device at the sample rate
	private void play(long samples, int sampleRate) {
		this.takes.setSampleRate(sampleRate);
		long start = this.fixture.song.getMeasureHeader(0).getStart();
		TGTimeline device = new TGTimeline(this.fixture.song, TGSongTime.play(this.fixture.song, this.mode, start, Long.MAX_VALUE, 4), sampleRate);
		for (long from = 0; from < samples; from += FRAMES) {
			device.tell(this.transport, from, FRAMES);
			this.takes.process(new float[2][FRAMES]);
			this.catchUp();
		}
		this.transport.stop();
		this.takes.process(new float[2][FRAMES]);
	}

	private void catchUp() {
		try {
			this.worker.submit(() -> { }).get();
		} catch (InterruptedException | ExecutionException e) {
			throw new IllegalStateException(e);
		}
	}

	private String audioThread() {
		return Thread.currentThread().getName();
	}

	// three passes at 80%: the one stretch is made when playing starts, by the block that first reaches it (the worker
	// has not got to it), and none after: the next passes' pieces, the same stretch, are not stretched again, at the
	// jumps back or anywhere
	@Test
	public void aLoopsPassesAtOneSpeedAreStretchedOnceAndNeverAtAJumpBack() {
		this.loopedAt(80);
		this.play(3 * 110250);

		assertEquals("[" + this.audioThread() + " 110250]", this.stretches.toString());
	}

	// Training Mode from 50% to 75% by 25: the second pass, at 75%, is stretched ahead by the worker while the first
	// plays (the timeline foresees it), and the jumps back find it made: the audio thread stretches nothing at them
	@Test
	public void theNextPassAtAnotherSpeedIsStretchedAheadAndFoundAtTheJumpBack() {
		this.loopedAt(50);
		this.mode.setType(MidiPlayerMode.TYPE_CUSTOM);
		this.mode.setCustomPercentFrom(50);
		this.mode.setCustomPercentTo(75);
		this.mode.setCustomPercentIncrement(25);
		this.mode.reset();
		this.play(176400 + 2 * 117600);

		assertEquals("[" + this.audioThread() + " 176400, worker 117600]", this.stretches.toString());
	}

	// played again from measure 1 at the same speed: what the last play stretched is not stretched again
	@Test
	public void playedAgainAtTheSameSpeedNothingIsStretchedAgain() {
		this.loopedAt(80);
		this.play(10 * FRAMES);
		this.play(10 * FRAMES);

		assertEquals("[" + this.audioThread() + " 110250]", this.stretches.toString());
	}

	// the take's samples are read once for every tap that plays them: the stretches at 80% and at 50%, made for two
	// plays, are given the same samples
	@Test
	public void theTakesSamplesAreReadOnceForEveryPlay() {
		this.loopedAt(80);
		this.play(10 * FRAMES);
		this.loopedAt(50);
		this.play(10 * FRAMES);

		assertEquals("2 stretches of 1 samples", this.stretches.size() + " stretches of " + this.given.size() + " samples");
	}

	// on a device at another sample rate the take is read (resampled) again, and stretched again: at 48000 Hz measure 1
	// at 80% lasts 120000 samples
	@Test
	public void atAnotherSampleRateTheTakeIsReadAndStretchedAgain() {
		this.loopedAt(80);
		this.play(10 * FRAMES);
		this.play(10 * FRAMES, 48000);

		assertEquals("[main 110250, main 120000] of 2 samples", this.stretches + " of " + this.given.size() + " samples");
	}

	// a take over measure 1 whose every sample is its own number, from 1, in place of the take of ones
	private void numberedTake() {
		this.track.getMeasure(0).removeTake(this.clip.getTake());
		float[] samples = new float[2 * M];
		for (int i = 0; i < samples.length; i++) {
			samples[i] = i + 1;
		}
		this.track.getMeasure(0).addTakeClip(new TGTakeClip(new TGTake(2, samples, 44100), 0, BAR, 0, 120));
	}

	// plays from measure 1, the song stopping on the sample (the transport says so from its frame on), the takes late by
	// the compensation; then 4 blocks more: the left side of what the takes sounded
	private float[] playStoppingAt(long stop, int delay) {
		this.takes.compensate(delay);
		long start = this.fixture.song.getMeasureHeader(0).getStart();
		TGTimeline device = new TGTimeline(this.fixture.song, TGSongTime.play(this.fixture.song, this.mode, start, Long.MAX_VALUE, 1), 44100);
		float[] left = new float[(int) (stop / FRAMES + 4) * FRAMES];
		for (int from = 0; from < left.length; from += FRAMES) {
			this.tell(device, from, stop);
			float[][] block = new float[2][FRAMES];
			this.takes.process(block);
			System.arraycopy(block[0], 0, left, from, FRAMES);
		}
		return left;
	}

	// the transport for the block from the sample: the song plays, up to the stop; past it, it does not
	private void tell(TGTimeline device, long from, long stop) {
		device.tell(this.transport, from, FRAMES);
		this.transport.add((int) Math.max(0, Math.min(FRAMES, stop - from)), false, 120, 4, 4, 0, 0);
	}

	// how many samples sound, whether each is the take's own sample that many frames late, and the last that sounds
	private static String heard(float[] left, int delay) {
		int[] sounding = IntStream.range(0, left.length).filter(sample -> left[sample] != 0).toArray();
		boolean own = IntStream.of(sounding).allMatch(sample -> left[sample] == sample - delay + 1);
		return sounding.length + " samples, the take's own " + delay + " late: " + own + ", the last at " + sounding[sounding.length - 1];
	}

	// the song stops on sample 4396 (frame 300 of the 9th block): the takes sound the take up to its sample 4395, late by
	// the compensation as every track is (none; 213 frames, the last one in the 10th block; 600), and nothing after it
	@Test
	public void whereTheSongStopsTheTakeSoundsUpToThatSampleLateByTheCompensation() {
		this.numberedTake();
		String none = heard(this.playStoppingAt(4396, 0), 0);
		String one = heard(this.playStoppingAt(4396, 213), 213);
		String more = heard(this.playStoppingAt(4396, 600), 600);

		assertEquals("4396 samples, the take's own 0 late: true, the last at 4395 | 4396 samples, the take's own 213 late: true, the last at 4608 | "
			+ "4396 samples, the take's own 600 late: true, the last at 4995", none + " | " + one + " | " + more);
	}

	// what the last play did not use is dropped (memory does not grow with each speed played): at 80%, at 50%, at 80%
	// again, the stretch at 80% is made again
	@Test
	public void aStretchTheLastPlayDidNotUseIsMadeAgain() {
		this.loopedAt(80);
		this.play(10 * FRAMES);
		this.loopedAt(50);
		this.play(10 * FRAMES);
		this.loopedAt(80);
		this.play(10 * FRAMES);

		assertEquals("[" + this.audioThread() + " 110250, " + this.audioThread() + " 176400, " + this.audioThread() + " 110250]", this.stretches.toString());
	}

	// a take the last play did not use is dropped too (memory does not grow with each edit): played, taken out of
	// measure 1 and played, put back and played, it is read and stretched again
	@Test
	public void aTakeTheLastPlayDidNotUseIsReadAgain() {
		this.loopedAt(80);
		this.play(10 * FRAMES);
		this.track.getMeasure(0).removeTake(this.clip.getTake());
		this.play(10 * FRAMES);
		this.track.getMeasure(0).addTakeClip(this.clip);
		this.play(10 * FRAMES);

		assertEquals("2 stretches of 2 samples", this.stretches.size() + " stretches of " + this.given.size() + " samples");
	}

	// the first block's output, from measure 1 at 100%, a sample in
	private float firstBlock() {
		this.loopedAt(100);
		this.mode.setLoop(false);
		TGTimeline device = new TGTimeline(this.fixture.song, TGSongTime.play(this.fixture.song, this.mode, this.fixture.song.getMeasureHeader(0).getStart(), Long.MAX_VALUE, 1), 44100);
		float[][] block = new float[2][FRAMES];
		device.tell(this.transport, 0, FRAMES);
		this.takes.process(block);
		this.catchUp();
		this.transport.stop();
		this.takes.process(new float[2][FRAMES]);
		return block[0][100];
	}

	// a practice session that records live: its armed track, monitoring Off, is silent as while recording (its input not
	// heard, its takes not played); without one it plays its takes
	@Test
	public void aSessionThatRecordsMonitorsAnArmedTrackAsARecordingDoes() {
		TGAudioSession session = TGAudioSession.getInstance(this.fixture.context);
		session.arm(this.track);
		session.setMonitoring(this.track, TGMonitoring.OFF);
		float playing = this.firstBlock();
		session.setPracticeRecording(true);
		float recording = this.firstBlock();
		session.setPracticeRecording(false);

		assertEquals("1.0 0.0", playing + " " + recording);
	}
}
