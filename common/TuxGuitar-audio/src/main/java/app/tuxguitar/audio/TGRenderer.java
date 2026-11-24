package app.tuxguitar.audio;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import app.tuxguitar.midi.synth.TGSynthChannelProcessor;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.player.base.MidiPlayerException;
import app.tuxguitar.player.base.MidiPlayerMode;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGChannel;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGContext;

/**
 * Renders a timeline of the song offline, on the audio device's sample clock: each channel's tap (an audio track's
 * takes through the effects of its sound chain, see TGEffects, or the sound chain a track with notes plays, see
 * TGMidiTaps) and the drum tap (the Count In and the Metronome, the built-in click, see
 * TGDrumTap), then the output mix, where each channel heard is scaled by its Volume and Balance (today's
 * constant-power law), and the drum tap by those of the song's percussion channel (a new channel's without one).
 * Muted tracks, and tracks other than the soloed ones, are not heard; while I listen to a take (TGAudition, not in an
 * export) its track plays it, heard even muted, and alone no other track is heard. With a MIDI Port other than the TuxGuitar Synthesizer nothing is heard here: audio tracks and the drums need
 * it, and the other tracks and today's Count In play on that port. Plugin delay compensation delays each tap, the
 * drum tap included, to the slowest chain where it joins the mix (the drums, adding no latency, set none): offline each
 * tap is read its own latency later, and the render keeps the latency the output sounds with.
 */
public final class TGRenderer {

	private final TGContext context;
	private final TGSongManager songManager;
	private final TGSong song;
	private final TGAudioSession session;

	public TGRenderer(TGContext context, TGSongManager songManager, TGSong song, TGAudioSession session) {
		this.context = context;
		this.songManager = songManager;
		this.song = song;
		this.session = session;
	}

	// recording: the armed tracks record where the punch range lets them; synthesizer: the MIDI Port is the TuxGuitar
	// Synthesizer
	public TGRender render(TGTimeline timeline, MidiPlayerMode mode, boolean recording, boolean synthesizer) throws MidiPlayerException {
		return this.render(timeline, mode, recording, synthesizer, true);
	}

	// what an export sounds: through the TuxGuitar Synthesizer, as the song is written, without what only plays live (no
	// track is armed: there is no input and no monitoring)
	public TGRender export(TGTimeline timeline) throws MidiPlayerException {
		return this.render(timeline, new MidiPlayerMode(), false, true, false);
	}

	// what TuxGuitar sounds while stopped as the audio device delivers count more samples (their input meters follow
	// it, see TGAudioSession.listen): each armed audio track monitored Auto or Always sounds its input through the
	// effects of its sound chain; nothing else sounds
	public TGRender listen(int count) {
		long clock = this.session.listen(this.songManager, this.song, count);
		TGTimeline stopped = TGTimeline.stopped(this.session.getDevice().getSampleRate(), clock, count);
		Map<Integer, float[][]> taps = new HashMap<Integer, float[][]>();
		Map<Integer, Integer> tails = new HashMap<Integer, Integer>();
		for (TGTrack track : this.audioTracks()) {
			if (TGTrackSource.stopped(this.session.isArmed(track), this.session.getMonitoring(track)) == TGTrackSource.INPUT) {
				TGEffects effects = TGEffects.open(this.context, TGSoundChain.get(this.channel(track)), stopped.getSampleRate());
				TGTap tap = effects.process(sides(this.input(track, stopped, 0)), stopped);
				effects.close();
				taps.put(track.getChannelId(), tap.getSamples());
				tails.put(track.getChannelId(), tap.getTail());
			}
		}
		float[][] drums = new float[2][count];
		float[][] output = new float[2][count];
		Set<Integer> heard = new HashSet<Integer>();
		int tail = this.mix(taps, tails, drums, output, TGAudition.NONE, heard);
		return new TGRender(stopped, taps, drums, output, 0, tail, TGClicks.NONE, heard);
	}

	// a tap's left and right sides: a mono input sounds on both
	private static float[][] sides(float[][] input) {
		return (input.length == 1 ? new float[][] {input[0], input[0]} : input);
	}

	private TGRender render(TGTimeline timeline, MidiPlayerMode mode, boolean recording, boolean synthesizer, boolean live) throws MidiPlayerException {
		Map<Integer, float[][]> taps = new HashMap<Integer, float[][]>();
		Map<Integer, Integer> tails = new HashMap<Integer, Integer>();
		float[][] drums = new float[2][(int) timeline.length()];
		TGClicks metronome = TGClicks.NONE;
		float[][] output = new float[2][(int) timeline.length()];
		int latency = 0;
		int tail = 0;
		Set<Integer> heard = new HashSet<Integer>();
		TGAudition audition = (live ? this.session.getAudition() : TGAudition.NONE);
		if (synthesizer) {
			List<TGTrack> audioTracks = this.audioTracks();
			Set<Integer> audioChannels = new HashSet<Integer>();
			audioTracks.forEach(track -> audioChannels.add(track.getChannelId()));
			Map<Integer, TGTap> midi = TGMidiTaps.render(this.context, this.songManager, this.song, mode, timeline, audioChannels, this.plugins(live));
			midi.forEach((channel, tap) -> {
				taps.put(channel, tap.getSamples());
				tails.put(channel, tap.getTail());
			});
			metronome = this.metronome(timeline, live);
			MidiPlayer player = MidiPlayer.getInstance(this.context);
			drums = TGDrumTap.render(timeline, player.getClick(), player.getClickSoundsFolder(), metronome);
			Map<TGTrack, TGEffects> effects = new HashMap<TGTrack, TGEffects>();
			audioTracks.forEach(track -> effects.put(track, TGEffects.open(this.context, TGSoundChain.get(this.channel(track)), timeline.getSampleRate())));
			latency = latency(midi.values(), effects.values());
			for (TGTrack track : audioTracks) {
				TGTap tap = this.tap(track, timeline, new Playing(recording, live, audition), latency, effects.get(track));
				taps.put(track.getChannelId(), tap.getSamples());
				tails.put(track.getChannelId(), tap.getTail());
			}
			tail = this.mix(taps, tails, drums, output, audition, heard);
		}
		return new TGRender(timeline, taps, drums, output, latency, tail, metronome, heard);
	}

	// the Metronome clicks while playing or recording with it on; an export leaves it out
	private TGClicks metronome(TGTimeline timeline, boolean live) {
		return (live && MidiPlayer.getInstance(this.context).isMetronomeEnabled() ? TGMetronome.of(timeline) : TGClicks.NONE);
	}

	private List<TGTrack> audioTracks() {
		List<TGTrack> audioTracks = new ArrayList<TGTrack>();
		Iterator<TGTrack> tracks = this.song.getTracks();
		while (tracks.hasNext()) {
			TGTrack track = tracks.next();
			if (track.isAudio()) {
				audioTracks.add(track);
			}
		}
		return audioTracks;
	}

	// plugin delay compensation: the slowest chain's latency, the audio tracks' effects' included (the drums add none)
	private static int latency(Collection<TGTap> taps, Collection<TGEffects> effects) {
		int latency = 0;
		for (TGTap tap : taps) {
			latency = Math.max(latency, tap.getLatency());
		}
		for (TGEffects chain : effects) {
			latency = Math.max(latency, chain.getLatency());
		}
		return latency;
	}

	// whether it records, whether it plays live (not an export), and what is listened to (NONE in an export)
	private static final class Playing {
		private final boolean recording;
		private final boolean live;
		private final TGAudition audition;

		Playing(boolean recording, boolean live, TGAudition audition) {
			this.recording = recording;
			this.live = live;
			this.audition = audition;
		}
	}

	// the track's takes or input, through its effects
	private TGTap tap(TGTrack track, TGTimeline timeline, Playing playing, int latency, TGEffects effects) {
		TGTrackSource[] usually = TGTrackSource.of(this.session, this.song, track, timeline, playing.recording, playing.live && this.session.isArmed(track));
		TGTrackSource[] sources = playing.audition.sources(track, usually);
		float[][] input = (Arrays.asList(sources).contains(TGTrackSource.INPUT) ? this.input(track, timeline, latency - effects.getLatency()) : null);
		TGTimeStretcher stretcher = new TGWsolaStretcher(timeline.getSampleRate());
		TGLivePlugins plugins = this.plugins(playing.live);
		effects.bind(plugins, track.getChannelId());
		TGTap tap = effects.process(TGTakeTap.render(track, timeline, stretcher, playing.audition.preferred(track), sources, input), timeline);
		effects.close();
		plugins.unbind(track.getChannelId());
		return tap;
	}

	// where a render binds the plugins it runs: live, they are the song's plugins as they run (see TGLivePlugins)
	private TGLivePlugins plugins(boolean live) {
		return (live ? TGLivePlugins.getInstance(this.context) : TGLivePlugins.NONE);
	}

	// what the track's input channel(s) deliver over the timeline as the output sounds it: the output sounds the render
	// its latency after the clock, and a monitored input is not delayed by plugin delay compensation, only by its own
	// effects, so it is read the render's latency later, less its effects' (which are taken out of the tap)
	private float[][] input(TGTrack track, TGTimeline timeline, int delay) {
		return this.session.getDevice().capture(this.channel(track).getAudioInput(), timeline.getClock() + delay, (int) timeline.length());
	}

	// the output, each channel heard (as listening hears it) added to heard; the longest tail of the taps heard
	private int mix(Map<Integer, float[][]> taps, Map<Integer, Integer> tails, float[][] drums, float[][] output, TGAudition audition, Set<Integer> heard) {
		boolean solo = this.anySolo();
		int tail = 0;
		Iterator<TGTrack> tracks = this.song.getTracks();
		while (tracks.hasNext()) {
			TGTrack track = tracks.next();
			float[][] tap = taps.get(track.getChannelId());
			if (tap != null && audition.hears(track, !track.isMute() && (!solo || track.isSolo()))) {
				add(tap, gains(this.channel(track)), output);
				tail = Math.max(tail, tails.get(track.getChannelId()));
				heard.add(track.getChannelId());
			}
		}
		add(drums, gains(this.drumChannel()), output);
		return tail;
	}

	// the channel the drums click on today, the song's percussion channel; without one, they sound as a new channel
	private TGChannel drumChannel() {
		TGChannel percussion = this.songManager.getPercussionChannel(this.song);
		return (percussion != null ? percussion : this.songManager.getFactory().newChannel());
	}

	private static void add(float[][] tap, float[] gains, float[][] output) {
		for (int side = 0; side < output.length; side++) {
			for (int i = 0; i < output[side].length; i++) {
				output[side][i] += tap[side][i] * gains[side];
			}
		}
	}

	private boolean anySolo() {
		Iterator<TGTrack> tracks = this.song.getTracks();
		while (tracks.hasNext()) {
			if (tracks.next().isSolo()) {
				return true;
			}
		}
		return false;
	}

	// Volume and Balance as the TuxGuitar Synthesizer applies them today: constant power, 0 full left, 127 full right
	static float[] gains(TGChannel channel) {
		return TGSynthChannelProcessor.gains(channel.getVolume(), channel.getBalance());
	}

	private TGChannel channel(TGTrack track) {
		return this.songManager.getChannel(this.song, track.getChannelId());
	}
}
