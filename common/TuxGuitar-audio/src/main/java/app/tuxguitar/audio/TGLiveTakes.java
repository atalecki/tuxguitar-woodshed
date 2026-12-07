package app.tuxguitar.audio;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.IntFunction;

import app.tuxguitar.document.TGDocumentManager;
import app.tuxguitar.midi.synth.TGAudioBuffer;
import app.tuxguitar.midi.synth.TGMidiProcessor;
import app.tuxguitar.midi.synth.TGMidiProcessorFactory;
import app.tuxguitar.midi.synth.TGSynthChannel;
import app.tuxguitar.midi.synth.TGSynthManager;
import app.tuxguitar.player.base.MidiTransport;
import app.tuxguitar.song.models.TGAudioInput;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGContext;

/**
 * An audio track's takes, live: the source of its channel on the TuxGuitar Synthesizer (TGSynthChannel.TAKES), so its
 * sound chain's effects follow it and its channel joins the output like any other. While the transport says the song
 * plays, it renders the track's tap (TGTakeTap: time-stretched, crossfaded, as offline) a block at a time on the
 * timeline of what plays (TGLiveTimeline: two passes of the Loop Range when looped, after the pass that ended). It
 * delays the tap itself by plugin delay compensation (it renders the timeline's samples that many frames back, so after
 * a jump back the end of the pass that ended), so what else it sounds can go undelayed. A worker of its own makes the
 * stretches ahead of the blocks (TGStretchAhead), and each new tap (at a jump back, when playing starts) finds the
 * stretches the last one had (TGStretches): a loop's passes at one speed are stretched once, the next pass at another
 * speed while the one before plays (its timeline foresees it), and nothing is stretched again at a jump back or when
 * the same passage plays again at the same speed. The first stretch of a passage played at a new speed is still made
 * by the audio thread: it learns that playing started, where and how fast, only from the first block's transport.
 * Where the transport says the song stops (on any frame of a block), the tap sounds up to the timeline's sample it
 * stopped on, that many frames late as every track is, and nothing after it; then a monitored input sounds as while
 * stopped.
 */
public final class TGLiveTakes implements TGMidiProcessor {

	private final TGContext context;
	private final TGLiveTimeline followed;
	private final ExecutorService worker;
	private final TGStretchAhead ahead;
	// the time stretcher at a sample rate
	private final IntFunction<TGTimeStretcher> stretchers;
	// the stretches of the last tap, which the next one finds (the audio thread builds the taps)
	private final TGStretches kept = new TGStretches();
	// the monitored input of the block being rendered
	private final TGTapInput input = new TGTapInput(0, null);
	private float sampleRate = TGAudioBuffer.SAMPLE_RATE;
	private MidiTransport transport;
	private int channel;
	private int delay;
	// the tap of the timeline followed; none once it has sounded up to where the song stopped
	private TGTakeTap tap;
	// whether the song played over the last frame the transport told; the timeline's sample of the next frame, and the
	// one the song stopped on
	private boolean playing;
	private long next;
	private long stopped;

	TGLiveTakes(TGContext context) {
		this(context, Executors.newSingleThreadExecutor(TGLiveTakes::daemon), TGWsolaStretcher::new);
	}

	// the worker that makes the stretches ahead, and the stretcher at a sample rate
	TGLiveTakes(TGContext context, ExecutorService worker, IntFunction<TGTimeStretcher> stretchers) {
		this.context = context;
		this.followed = new TGLiveTimeline(context, 2, true);
		this.worker = worker;
		this.ahead = new TGStretchAhead(worker);
		this.stretchers = stretchers;
	}

	// the worker's thread does not keep the app running
	private static Thread daemon(Runnable task) {
		Thread thread = new Thread(task, "TuxGuitar audio stretch ahead");
		thread.setDaemon(true);
		return thread;
	}

	// audio tracks sound their takes on the TuxGuitar Synthesizer of the context
	public static void install(TGContext context) {
		TGSynthManager manager = TGSynthManager.getInstance(context);
		if (manager.findMidiProcessorFactory(TGSynthChannel.TAKES) == null) {
			manager.addExtension(TGMidiProcessorFactory.class, new TGMidiProcessorFactory() {
				public String getType() {
					return TGSynthChannel.TAKES;
				}

				public TGMidiProcessor createProcessor() {
					return new TGLiveTakes(context);
				}
			});
		}
	}

	public void setSampleRate(float sampleRate) {
		this.sampleRate = sampleRate;
		this.followed.setSampleRate(Math.round(sampleRate));
	}

	public void setTransport(MidiTransport transport) {
		this.transport = transport;
	}

	public void restoreParameters(Map<String, String> parameters) {
		this.channel = Integer.parseInt(parameters.get(TGSynthChannel.TAKES_CHANNEL));
	}

	public boolean compensate(int frames) {
		this.delay = frames;
		return true;
	}

	public void process(float[][] block) {
		TGSong song = TGDocumentManager.getInstance(this.context).getSong();
		TGTrack track = this.track(song);
		TGAudioSession session = TGAudioSession.getInstance(this.context);
		boolean monitored = (TGTrackSource.stopped(session.isArmed(track), session.getMonitoring(track)) == TGTrackSource.INPUT);
		for (int span = 0; span < this.transport.count(); span++) {
			MidiTransport.Span told = this.transport.get(span);
			int offset = told.getFrame();
			int frames = TGLiveTimeline.end(this.transport, span, block[0].length) - offset;
			if (told.isPlaying()) {
				this.play(block, offset, frames, told, session, song, track, monitored);
			} else {
				this.stop(block, offset, frames, session, song, track, monitored);
			}
		}
	}

	// the frames of the block from the offset, which the transport says play from the span on: on the timeline followed,
	// a new one starting there (a jump: a loop's next pass from the very frame it starts on)
	private void play(float[][] block, int offset, int frames, MidiTransport.Span span, TGAudioSession session, TGSong song, TGTrack track, boolean monitored) {
		if (this.followed.follow(span, frames)) {
			this.start(session, song, track);
		}
		long from = this.followed.getPosition() - this.delay;
		this.deliver(session, song, track, from - offset, block[0].length, monitored);
		this.tap.render(block, offset, frames, from);
		this.ahead.after(this.tap, from + frames, Math.round(this.sampleRate));
		this.next = this.followed.getPosition() + frames;
		this.playing = true;
	}

	// the frames of the block from the offset, over which the song does not play: the tap's samples up to the one the
	// song stopped on, late by plugin delay compensation (none once it has sounded them); then a monitored input
	private void stop(float[][] block, int offset, int frames, TGAudioSession session, TGSong song, TGTrack track, boolean monitored) {
		if (this.playing) {
			this.stopped = this.next;
			this.playing = false;
		}
		long from = this.next - this.delay;
		int tail = (this.tap == null ? 0 : (int) Math.max(0, Math.min(frames, this.stopped - from)));
		if (tail > 0) {
			this.deliver(session, song, track, from - offset, block[0].length, monitored);
			this.tap.render(block, offset, tail, from);
		}
		this.next += frames;
		if (tail < frames) {
			this.followed.stop();
			this.tap = null;
			this.monitor(block, offset + tail, offset + frames, session, song, track, monitored);
		}
	}

	// while stopped, a monitored input sounds as it is delivered, over the frames of the block from and to
	private void monitor(float[][] block, int from, int to, TGAudioSession session, TGSong song, TGTrack track, boolean monitored) {
		this.deliver(session, song, track, 0, block[0].length, monitored);
		for (int side = 0; monitored && side < block.length; side++) {
			for (int i = from; i < to; i++) {
				block[side][i] += this.input.at(side, i);
			}
		}
	}

	// the input the device delivered for the block (the input the session's device is playing), from the tap's sample
	// on: undelayed, the input sounds as soon as its own chain lets it
	private void deliver(TGAudioSession session, TGSong song, TGTrack track, long from, int frames, boolean monitored) {
		if (monitored) {
			TGAudioDevice device = session.getDevice();
			TGAudioInput input = TGDocumentManager.getInstance(this.context).getSongManager().getChannel(song, track.getChannelId()).getAudioInput();
			this.input.set(from, device.capture(input, device.getClock(), frames));
		}
	}

	// the track's tap on the timeline just started: what it sounds in each measure, as offline (the take listened to,
	// if any, playing over the others; alone, the other tracks silent)
	private void start(TGAudioSession session, TGSong song, TGTrack track) {
		TGTimeline timeline = this.followed.getTimeline();
		TGAudition audition = session.getAudition();
		TGTrackSource[] sources = audition.sources(track, TGTrackSource.of(session, song, track, timeline, session.isRecording() || session.isPracticeRecording(), session.isArmed(track)));
		this.tap = TGTakeTap.of(track, timeline, this.stretchers.apply(Math.round(this.sampleRate)), audition.preferred(track), sources, this.input, this.kept);
	}

	// the audio track of the channel (an audio channel is its track's own)
	private TGTrack track(TGSong song) {
		Iterator<TGTrack> tracks = song.getTracks();
		TGTrack track = null;
		while (track == null) {
			TGTrack next = tracks.next();
			track = (next.getChannelId() == this.channel ? next : null);
		}
		return track;
	}

	public void sendNoteOn(int key, int velocity, int voice, boolean bendMode) {
	}

	public void sendNoteOff(int key, int velocity, int voice, boolean bendMode) {
	}

	public void sendPitchBend(int value, int voice, boolean bendMode) {
	}

	public void sendControlChange(int controller, int value) {
	}

	public void close() {
		this.followed.stop();
		this.worker.shutdownNow();
	}

	public void finalize() {
	}

	public boolean isOpen() {
		return true;
	}

	public boolean isBusy() {
		return false;
	}

	public void fillBuffer(TGAudioBuffer buffer) {
	}

	public void storeParameters(Map<String, String> parameters) {
	}
}
