package app.tuxguitar.audio;

import java.util.ArrayList;
import java.util.List;

import app.tuxguitar.practice.TGPracticeSink;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTrack;

/**
 * A recording of measures as the song played them, on the session's audio device: for each armed track, what its input
 * channel delivered inside the session's punch range (everywhere, without one), one take per stretch of song time
 * without a jump. What was played in time with the output reaches the input one round trip after the clock that played
 * it (the output sounds it the plugin delay compensation of what is heard and the output latency later): each take is
 * read that much later, so it is placed earlier by its round trip and lands on the beat (and the
 * recording goes on taking input for one round trip past where it stops). What the inputs delivered over the timeline
 * (its Count In and its measures, kept or not) feeds the armed tracks' input meters. Each take is recorded at the
 * moment the session's clock reads once the recording has ended. A stretch that made a take is practice: its measures
 * recorded to their end are told once, however many tracks recorded them (TGPractised.take). The takes go into the
 * song (TGTakeKeeper.SONG); a practice session's recording (session) gives them to the session instead, everywhere
 * (the punch range takes no part), and tells no practice (the session tells what it played).
 */
public final class TGRecording {

	private final TGSongManager songManager;
	private final TGSong song;
	private final TGAudioSession session;
	private final TGAudioDevice device;
	private final TGPunchRange punchRange;
	private final int compensation;
	private final int roundTrip;
	private final TGPracticeSink practised;
	private final TGTakeKeeper keeper;

	// compensation: the plugin delay compensation of what is heard while recording (the render's latency); practised:
	// what is told the measures the takes recorded (the song's practice history)
	public TGRecording(TGSongManager songManager, TGSong song, TGAudioSession session, int compensation, TGPracticeSink practised) {
		this(songManager, song, session, session.getDevice(), compensation, practised);
	}

	// the input read from the device given (its clock the timeline's), the latencies from the session's
	TGRecording(TGSongManager songManager, TGSong song, TGAudioSession session, TGAudioDevice device, int compensation, TGPracticeSink practised) {
		this(songManager, song, session, device, compensation, session.getPunchRange(song), practised, TGTakeKeeper.SONG);
	}

	private TGRecording(TGSongManager songManager, TGSong song, TGAudioSession session, TGAudioDevice device, int compensation, TGPunchRange punchRange,
		TGPracticeSink practised, TGTakeKeeper keeper) {
		this.practised = practised;
		this.keeper = keeper;
		this.songManager = songManager;
		this.song = song;
		this.session = session;
		this.device = device;
		this.punchRange = punchRange;
		this.compensation = compensation;
		this.roundTrip = session.getRoundTrip(compensation);
	}

	// a practice session's recording, its takes given to the session's (the keeper), not the song's: every stretch, as no
	// punch range takes part, and no practice told (the session tells what it played)
	public static TGRecording session(TGSongManager songManager, TGSong song, TGAudioSession session, int compensation, TGTakeKeeper takes) {
		return new TGRecording(songManager, song, session, session.getDevice(), compensation, null, TGPracticeSink.NONE, takes);
	}

	// records the measures of the timeline on the tracks, offline: what the inputs delivered meanwhile feeds the input
	// meters; returns how many takes it made
	public int record(List<TGTrack> tracks, TGTimeline timeline) {
		int takes = this.takes(tracks, timeline);
		this.session.meterPlayed(this.songManager, this.song, timeline, this.compensation);
		return takes;
	}

	// the takes alone (live, and offline when what played fed them already, the input meters follow the device); how many
	public int takes(List<TGTrack> tracks, TGTimeline timeline) {
		return this.takes(tracks, timeline, 0);
	}

	// the same, of the stretches from the played measure given (by index) on: what was played since that one was
	public int takes(List<TGTrack> tracks, TGTimeline timeline, int from) {
		int takes = 0;
		for (int[] stretch : stretches(timeline)) {
			takes += (stretch[0] >= from ? take(tracks, timeline, stretch[0], stretch[1]) : 0);
		}
		return takes;
	}

	// the measures kept, grouped in stretches (first and last index): a measure kept after one that was not, or after
	// a jump, starts one
	private List<int[]> stretches(TGTimeline timeline) {
		List<int[]> stretches = new ArrayList<int[]>();
		int[] stretch = null;
		for (int i = 0; i < timeline.count(); i++) {
			TGPlayedMeasure measure = timeline.get(i);
			if (!isKept(measure)) {
				stretch = null;
			} else if (stretch == null || measure.isJump()) {
				stretch = new int[] {i, i};
				stretches.add(stretch);
			}
			if (stretch != null) {
				stretch[1] = i;
			}
		}
		return stretches;
	}

	private boolean isKept(TGPlayedMeasure measure) {
		return (this.punchRange == null || this.punchRange.contains(measure.getHeader().getNumber()));
	}

	private int take(List<TGTrack> tracks, TGTimeline timeline, int first, int last) {
		long clock = timeline.getClock() + timeline.start(first) + this.roundTrip;
		int count = (int) (timeline.end(last) - timeline.start(first));
		for (TGTrack track : tracks) {
			this.keeper.keep(track, this.capture(track, clock, count), timeline, first, last, this.session.getClock().millis());
		}
		if (!tracks.isEmpty()) {
			TGPractised.take(timeline, first, last, this.practised);
		}
		return tracks.size();
	}

	private float[][] capture(TGTrack track, long clock, int count) {
		return this.device.capture(this.songManager.getChannel(this.song, track.getChannelId()).getAudioInput(), clock, count);
	}
}
