package app.tuxguitar.audio;

import java.util.List;
import java.util.stream.Collectors;

import app.tuxguitar.player.base.MidiTransport;
import app.tuxguitar.practice.TGPracticeCourse;
import app.tuxguitar.song.models.TGAudioInput;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGContext;

/**
 * A practice session recorded live (README, Session takes), on the live audio device: it listens from before the
 * session plays until the session has ended (its course: after its last turn, or as Stop, a move or an edit ends it)
 * and the device has delivered the input of its last whole pass. Each block it keeps the input (TGKeptInput) and follows
 * what the transport plays (TGLiveTimeline: the session's passes laid so far); each whole pass (TGSessionPasses) whose
 * input is delivered is cut from the input channels of each armed track (read at Start) and handed over, as data no one
 * changes after, to the session's recording where the song is edited (TGSessionRecording.recorded, the one writer of
 * the session's takes), which scores it. Once the session has ended and no pass is due, the session's recording is told
 * (TGSessionRecording.end: the keep, after the last scoring) and this stops listening. While it listens, the session
 * records (TGAudioSession.isPracticeRecording: the armed tracks are monitored as a recording's).
 */
public final class TGLiveSessionRecording implements TGLiveDevice.Listener {

	private final TGContext context;
	private final TGLiveDevice device;
	private final TGSessionRecording recording;
	private final List<TGTrack> armed;
	private final List<TGAudioInput> inputs;
	private final TGLiveTimeline followed;
	private final TGSessionPasses passes = new TGSessionPasses();
	private final TGKeptInput kept;
	// the course of the session it records, once it has started (told on the thread that started it)
	private volatile TGPracticeCourse course;
	// on the device's thread: whether the session has ended
	private boolean ended;

	private TGLiveSessionRecording(TGContext context, TGLiveDevice device, TGSessionRecording recording, List<TGTrack> armed, List<TGAudioInput> inputs) {
		this.context = context;
		this.device = device;
		this.recording = recording;
		this.armed = armed;
		this.inputs = inputs;
		this.kept = new TGKeptInput(device.getSampleRate());
		this.followed = new TGLiveTimeline(context, 1, false);
		this.followed.setSampleRate(device.getSampleRate());
	}

	// from the device's next block on, for the session about to start: the armed tracks recorded from their inputs (in
	// the same order), into the session's recording
	public static TGLiveSessionRecording start(TGContext context, TGLiveDevice device, TGSessionRecording recording, List<TGTrack> armed, List<TGAudioInput> inputs) {
		TGLiveSessionRecording live = new TGLiveSessionRecording(context, device, recording, armed, inputs);
		TGAudioSession.getInstance(context).setPracticeRecording(true);
		device.addListener(live);
		return live;
	}

	// the session it records has started, played by the course (the session's recording follows it too)
	public void follows(TGPracticeCourse course) {
		this.course = course;
		this.recording.follows(course);
	}

	// the session did not start: it stops listening, and nothing is recorded
	public void cancel() {
		this.device.removeListener(this);
		TGAudioSession.getInstance(this.context).setPracticeRecording(false);
	}

	// on the device's thread
	public void played(long clock, int frames) {
		this.keep(clock, frames);
		if (!this.ended) {
			this.follow(clock, frames);
			this.ended = this.hasEnded();
		}
		this.delivered(this.passes.delivered(clock + frames));
		this.kept.dropBefore(this.passes.neededFrom());
		if (this.ended && this.passes.isIdle()) {
			this.finish();
		}
	}

	private void keep(long clock, int frames) {
		float[][] block = new float[this.device.getInputChannels()][];
		for (int channel = 0; channel < block.length; channel++) {
			block[channel] = this.device.capture(channel + 1, clock, frames);
		}
		this.kept.keep(clock, block);
	}

	// each stretch the transport says plays over the block, on the timeline followed; one that does not play stops it
	private void follow(long clock, int frames) {
		MidiTransport transport = this.device.getTransport();
		int roundTrip = TGAudioSession.getInstance(this.context).getRoundTrip(this.device.getSynthesizer().getLatency());
		for (int span = 0; span < transport.count(); span++) {
			MidiTransport.Span told = transport.get(span);
			int offset = told.getFrame();
			int length = TGLiveTimeline.end(transport, span, frames) - offset;
			if (told.isPlaying()) {
				this.followed.follow(told, length);
				this.passes.played(this.followed.getTimeline(), this.followed.goesOn(), clock + offset, this.followed.getPosition(), length, roundTrip);
			} else {
				this.followed.stop();
				this.passes.stopped();
			}
		}
	}

	// whether the session it records has ended: then what plays is no pass of it
	private boolean hasEnded() {
		TGPracticeCourse playing = this.course;
		boolean over = (playing != null && playing.isEnded());
		if (over) {
			this.passes.stopped();
		}
		return over;
	}

	// each pass delivered, cut for each armed track, handed over where the song is edited
	private void delivered(List<TGSessionPass> delivered) {
		long recordedAt = TGAudioSession.getInstance(this.context).getClock().millis();
		for (TGSessionPass pass : delivered) {
			List<float[][]> samples = this.inputs.stream().map(input -> this.kept.capture(input, pass.getFrom(), pass.getCount())).collect(Collectors.toList());
			TGScoringQueue.getInstance(this.context).onSongThread(() -> this.recording.recorded(this.armed, pass, samples, recordedAt));
		}
	}

	// the session's recording ends where the song is edited, after the passes handed over
	private void finish() {
		this.cancel();
		TGScoringQueue.getInstance(this.context).onSongThread(this.recording::end);
	}
}
