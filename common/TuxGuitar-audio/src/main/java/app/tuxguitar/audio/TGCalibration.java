package app.tuxguitar.audio;

import java.util.EnumSet;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

import app.tuxguitar.audio.TGCalibrationDevice.TGCalibrationStopped;
import app.tuxguitar.audio.TGCalibrationFinding.Problem;
import app.tuxguitar.audio.action.TGCalibrationVeto;
import app.tuxguitar.thread.TGThreadManager;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.log.TGLog;
import app.tuxguitar.util.singleton.TGSingletonUtil;

/**
 * Calibration: the recording offset of the audio devices open, measured by clicks heard back on an input, or by the
 * player hitting the strings along with them (TGCalibrationWay). From begin to end it has the audio device to itself:
 * the TuxGuitar Synthesizer sounds nothing, a monitored input included, so a cable from the output to the input cannot
 * howl, and nothing starts to play or record (TGCalibrationVeto). Each measure of the clicks' echo plays them, opens the
 * device again and plays them again; nothing is kept until it is used. One per context.
 */
public final class TGCalibration {

	/** What a calibration does. */
	private enum State {
		IDLE,
		// begun, with the audio device to itself
		READY,
		MEASURING,
		// ended while it measured: until that has stopped
		ENDING
	}

	private static final TGLog LOG = TGLog.get(TGCalibration.class);
	private static final long STALL_MILLISECONDS = 1000;

	private static final long LOOK_NANOSECONDS = 5_000_000;

	private final TGContext context;
	private final TGCalibrationVeto veto;
	private final TGKeptCalibrationWays ways;
	private volatile TGCalibrationWait wait = TGCalibrationWait.looking(STALL_MILLISECONDS);
	private volatile Executor opener = Runnable::run;
	// written holding the lock; read by the measuring thread and the veto too
	private volatile State state = State.IDLE;
	// whether the device stopped during the last measure: it may still be held open, but delivers nothing
	private volatile boolean stalled;
	// told once the audio device is free again
	private Runnable freed;
	// the way measured last
	private TGCalibrationWay way = TGCalibrationWay.ECHO;
	// the offset it found; none before, or when nothing was found
	private OptionalInt found = OptionalInt.empty();

	private TGCalibration(TGContext context) {
		this.context = context;
		this.veto = TGCalibrationVeto.register(context, this::isUnderWay);
		this.ways = new TGKeptCalibrationWays(context);
	}

	public static TGCalibration getInstance(TGContext context) {
		return TGSingletonUtil.getInstance(context, TGCalibration.class.getName(), TGCalibration::new);
	}

	// the thread the app opens audio devices on; the measuring thread without one
	public void setOpener(Executor opener) {
		this.opener = opener;
	}

	void setWait(TGCalibrationWait wait) {
		this.wait = wait;
	}

	private TGLiveAudio audio() {
		return TGLiveAudio.getInstance(this.context);
	}

	// what the audio device is busy with, whatever else keeps a calibration from starting: ask before opening other devices
	public Optional<TGCalibrationRefusal> getBusy() {
		return TGCalibrationRefusal.first(TGCalibrationRefusal.BUSY, this.context);
	}

	// it has the audio device from now on, until ended; or why it cannot
	public synchronized Optional<TGCalibrationRefusal> begin() {
		Optional<TGCalibrationRefusal> refusal = TGCalibrationRefusal.first(EnumSet.allOf(TGCalibrationRefusal.class), this.context);
		if (refusal.isPresent()) {
			LOG.info("calibration refused: " + refusal.get());
		} else {
			this.state = State.READY;
			this.found = OptionalInt.empty();
			this.audio().takeOver(new TGCalibrationPlayer());
		}
		return refusal;
	}

	// until the audio device is free again: a measure may still be stopping once it was ended
	public boolean isUnderWay() {
		return this.state != State.IDLE;
	}

	// the way the recording offset used last on the devices open was found, the clicks' echo before and without devices:
	// what a window offers first
	public TGCalibrationWay getWay() {
		return this.audio().getOpenDevices().map(this.ways::get).orElse(TGCalibrationWay.ECHO);
	}

	// measures that way on a thread of its own, unless it does already (false): heard is told how many clicks, or hits,
	// were heard so far, told what was found; stopped before, told nothing. Both are told on that thread
	public synchronized boolean measure(TGCalibrationWay way, IntConsumer heard, Consumer<TGCalibrationFinding> told) {
		boolean starts = (this.state == State.READY);
		if (starts) {
			this.state = State.MEASURING;
			this.found = OptionalInt.empty();
			this.way = way;
			TGThreadManager.getInstance(this.context).start(() -> this.measureNow(way, heard, told));
		}
		return starts;
	}

	// one that fails unexpectedly is finished too, as if the device had stopped: nothing plays until it is
	private void measureNow(TGCalibrationWay way, IntConsumer heard, Consumer<TGCalibrationFinding> told) {
		TGCalibrationFinding finding = TGCalibrationFinding.nothing(Problem.DEVICE_STOPPED);
		try {
			finding = this.find(way, heard);
		} finally {
			this.finish(finding).ifPresent(told);
		}
	}

	// what was found, unless it was ended
	private synchronized Optional<TGCalibrationFinding> finish(TGCalibrationFinding finding) {
		if (this.state == State.ENDING) {
			this.free();
			return Optional.empty();
		}
		LOG.info("calibration found " + finding);
		this.state = State.READY;
		this.stalled = finding.isProblem(Problem.DEVICE_STOPPED);
		this.found = finding.getRecordingOffset();
		return Optional.of(finding);
	}

	private TGCalibrationFinding find(TGCalibrationWay way, IntConsumer heard) {
		int[] count = {0};
		try {
			Runnable counting = () -> heard.accept(++count[0]);
			return (way == TGCalibrationWay.PLAY_ALONG ? this.findPlayingAlong(counting) : this.findEcho(counting));
		} catch (TGCalibrationStopped e) {
			return TGCalibrationFinding.nothing(Problem.DEVICE_STOPPED);
		}
	}

	private TGCalibrationFinding findEcho(Runnable heard) throws TGCalibrationStopped {
		TGEchoRun first = this.run(this.takeOpen());
		OptionalInt channel = first.findChannel();
		if (!channel.isPresent()) {
			return TGCalibrationFinding.nothing(Problem.NOT_HEARD);
		}
		first.count(channel.getAsInt(), heard);
		if (!first.getOffset().isPresent()) {
			return TGCalibrationFinding.nothing(first.getProblem());
		}
		TGEchoRun again = this.run(this.takeAgain());
		again.setLevel(first.getLevel());
		again.count(channel.getAsInt(), heard);
		return again.getOffset().map(offset -> TGCalibrationFinding.of(channel.getAsInt(), first, again, this.getOffsetBefore())).orElseGet(() -> TGCalibrationFinding.nothing(again.getProblem()));
	}

	// once through: how much a driver's delay changes when it is opened again would be lost in how the player varies
	private TGCalibrationFinding findPlayingAlong(Runnable heard) throws TGCalibrationStopped {
		TGPlayAlongRun run = new TGPlayAlongRun(this.takeOpen());
		run.play(heard);
		return run.find(this.getOffsetBefore());
	}

	private int getOffsetBefore() {
		return TGAudioSession.getInstance(this.context).getRecordingOffset();
	}

	// the device as it is open; opened again when it stopped
	private TGCalibrationDevice takeOpen() throws TGCalibrationStopped {
		return (this.audio().isOpen() && !this.stalled ? this.take(this.audio().getDevice(), new TGCalibrationPlayer()) : this.takeAgain());
	}

	private TGCalibrationDevice takeAgain() throws TGCalibrationStopped {
		TGCalibrationPlayer player = new TGCalibrationPlayer();
		return this.take(this.reopen(player), player);
	}

	// opened again where the app opens audio devices, as some drivers work on that thread only; none once it was ended
	private Optional<TGLiveDevice> reopen(TGCalibrationPlayer player) {
		CompletableFuture<Optional<TGLiveDevice>> opened = CompletableFuture.supplyAsync(() -> this.isEnded() ? Optional.<TGLiveDevice>empty() : this.audio().reopen(player), this.opener);
		while (!opened.isDone() && !this.isEnded()) {
			LockSupport.parkNanos(LOOK_NANOSECONDS);
		}
		return opened.getNow(Optional.empty());
	}

	// on the device, once it is silent
	private TGEchoRun run(TGCalibrationDevice device) throws TGCalibrationStopped {
		TGEchoRun run = new TGEchoRun(device);
		run.settle();
		return run;
	}

	// the device, sounding what the player is asked for from now on; stopped without one
	private TGCalibrationDevice take(Optional<TGLiveDevice> device, TGCalibrationPlayer player) throws TGCalibrationStopped {
		TGCalibrationDevice taken = new TGCalibrationDevice(device.orElseThrow(TGCalibrationStopped::new), player, this.wait, this::isEnded);
		this.audio().takeOver(player);
		return taken;
	}

	// the measure under way was: it stops, and tells nothing
	private boolean isEnded() {
		return this.state != State.MEASURING;
	}

	// the offset found last is that of the audio devices open from now on: takes recorded before stay where they are.
	// It is returned; none when nothing was found. The way it was found is kept with it
	public synchronized OptionalInt use() {
		this.found.ifPresent(offset -> {
			this.audio().useRecordingOffset(offset);
			this.audio().getOpenDevices().ifPresent(devices -> this.ways.set(devices, this.way));
		});
		return this.found;
	}

	// the TuxGuitar Synthesizer has the audio device again, once a measure under way has stopped: then freed is told, on
	// this thread or the measuring one
	public synchronized void end(Runnable freed) {
		this.freed = freed;
		if (this.state == State.MEASURING) {
			this.state = State.ENDING;
		} else {
			this.free();
		}
	}

	private void free() {
		this.audio().takeOver(null);
		this.state = State.IDLE;
		this.freed.run();
	}

	// while it is under way these actions, which start to play, are refused too
	public void refuse(String... actionIds) {
		this.veto.refuse(actionIds);
	}
}
