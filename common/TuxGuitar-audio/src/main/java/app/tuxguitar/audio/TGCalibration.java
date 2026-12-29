package app.tuxguitar.audio;

import java.util.EnumSet;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

import app.tuxguitar.audio.TGCalibrationFinding.Problem;
import app.tuxguitar.audio.TGCalibrationRun.TGCalibrationStopped;
import app.tuxguitar.audio.action.TGCalibrationVeto;
import app.tuxguitar.thread.TGThreadManager;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.log.TGLog;
import app.tuxguitar.util.singleton.TGSingletonUtil;

/**
 * Calibration: the recording offset of the audio devices open, measured by clicks heard back on an input. From begin to
 * end it has the audio device to itself: the TuxGuitar Synthesizer sounds nothing, a monitored input included, so a
 * cable from the output to the input cannot howl, and nothing starts to play or record (TGCalibrationVeto). Each measure
 * plays its clicks, opens the device again and plays them again; nothing is kept until it is used. One per context.
 */
public final class TGCalibration {

	private static final TGLog LOG = TGLog.get(TGCalibration.class);
	// how many clicks a measure that hears them all hears
	public static final int CLICKS = 2 * TGCalibrationRun.CLICKS;
	private static final long STALL_MILLISECONDS = 1000;

	private static final long LOOK_NANOSECONDS = 5_000_000;

	private final TGContext context;
	private final TGCalibrationVeto veto;
	private volatile TGCalibrationWait wait = TGCalibrationWait.looking(STALL_MILLISECONDS);
	private volatile Executor opener = Runnable::run;
	// written holding the lock; read by the measuring thread and the veto too
	private volatile boolean begun;
	private volatile boolean measuring;
	private volatile boolean stopped;
	// told once the audio device is free again
	private Runnable freed;
	// what was found last; none before, or when it was nothing
	private TGCalibrationFinding found;

	private TGCalibration(TGContext context) {
		this.context = context;
		this.veto = TGCalibrationVeto.register(context, this::isUnderWay);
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
			this.begun = true;
			this.found = null;
			this.audio().takeOver(new TGCalibrationPlayer());
		}
		return refusal;
	}

	// until the audio device is free again: a measure may still be stopping once it was ended
	public boolean isUnderWay() {
		return this.begun || this.measuring;
	}

	// measures on a thread of its own, unless it does already (false): heard is told how many clicks were heard so far,
	// told what was found; stopped before, told nothing. Both are told on that thread
	public synchronized boolean measure(IntConsumer heard, Consumer<TGCalibrationFinding> told) {
		boolean starts = (this.begun && !this.measuring);
		if (starts) {
			this.measuring = true;
			this.stopped = false;
			this.found = null;
			TGThreadManager.getInstance(this.context).start(() -> this.finish(this.find(heard)).ifPresent(told));
		}
		return starts;
	}

	// what was found, unless it was stopped
	private synchronized Optional<TGCalibrationFinding> finish(TGCalibrationFinding finding) {
		if (this.begun) {
			this.measuring = false;
		} else {
			this.free();
		}
		if (this.stopped) {
			return Optional.empty();
		}
		LOG.info("calibration found " + finding);
		this.found = (finding.isFound() ? finding : null);
		return Optional.of(finding);
	}

	private TGCalibrationFinding find(IntConsumer heard) {
		int[] count = {0};
		try {
			return this.findCounting(() -> heard.accept(++count[0]));
		} catch (TGCalibrationStopped e) {
			return TGCalibrationFinding.nothing(Problem.DEVICE_STOPPED);
		}
	}

	private TGCalibrationFinding findCounting(Runnable heard) throws TGCalibrationStopped {
		TGCalibrationPlayer firstPlayer = new TGCalibrationPlayer();
		TGCalibrationRun first = this.run(this.audio().isOpen() ? this.audio().getDevice() : this.reopen(firstPlayer), firstPlayer);
		OptionalInt channel = first.findChannel();
		if (!channel.isPresent()) {
			return TGCalibrationFinding.nothing(Problem.NOT_HEARD);
		}
		first.count(channel.getAsInt(), heard);
		if (!first.getOffset().isPresent()) {
			return TGCalibrationFinding.nothing(first.getProblem());
		}
		TGCalibrationPlayer player = new TGCalibrationPlayer();
		TGCalibrationRun again = this.run(this.reopen(player), player);
		again.setLevel(first.getLevel());
		again.count(channel.getAsInt(), heard);
		int before = TGAudioSession.getInstance(this.context).getRecordingOffset();
		return again.getOffset().map(offset -> TGCalibrationFinding.of(channel.getAsInt(), first, again, before)).orElseGet(() -> TGCalibrationFinding.nothing(again.getProblem()));
	}

	// opened again where the app opens audio devices, as some drivers work on that thread only; none once it was stopped
	private Optional<TGLiveDevice> reopen(TGCalibrationPlayer player) {
		CompletableFuture<Optional<TGLiveDevice>> opened = CompletableFuture.supplyAsync(() -> this.stopped ? Optional.<TGLiveDevice>empty() : this.audio().reopen(player), this.opener);
		while (!opened.isDone() && !this.stopped) {
			LockSupport.parkNanos(LOOK_NANOSECONDS);
		}
		return opened.getNow(Optional.empty());
	}

	// on the device, once it is silent; stopped without one
	private TGCalibrationRun run(Optional<TGLiveDevice> device, TGCalibrationPlayer player) throws TGCalibrationStopped {
		TGCalibrationRun run = new TGCalibrationRun(device.orElseThrow(TGCalibrationStopped::new), player, this.wait, () -> this.stopped);
		this.audio().takeOver(player);
		run.settle();
		return run;
	}

	// the measure under way, if any, ends and tells nothing
	public void stop() {
		this.stopped = true;
	}

	// the offset found last is that of the audio devices open from now on: takes recorded before stay where they are
	public synchronized void use() {
		if (this.found != null) {
			this.audio().keepRecordingOffset(this.found.getRecordingOffset());
		}
	}

	// the TuxGuitar Synthesizer has the audio device again, once a measure under way has stopped: then freed is told, on
	// this thread or the measuring one
	public synchronized void end(Runnable freed) {
		this.stop();
		this.begun = false;
		this.freed = freed;
		if (!this.measuring) {
			this.free();
		}
	}

	private void free() {
		this.audio().takeOver(null);
		this.measuring = false;
		this.freed.run();
	}

	// while it is under way these actions, which start to play, are refused too
	public void refuse(String... actionIds) {
		this.veto.refuse(actionIds);
	}
}
