package app.tuxguitar.audio;

import app.tuxguitar.song.models.TGTrack;

/**
 * Where a recording's takes go (TGRecording), each what one armed track's input delivered over a stretch of the
 * timeline without a jump: into the song, a take on the track (SONG, TGTakes.record); or kept by a practice session
 * while it records, apart from the song until it ends (TGSessionTakes).
 */
public interface TGTakeKeeper {

	// a take on the track in the song, where it was recorded
	TGTakeKeeper SONG = TGTakes::record;

	// the samples (one array per side) of the played measures from first to last of the timeline, recorded at that
	// moment (milliseconds since 1970 UTC)
	void keep(TGTrack track, float[][] samples, TGTimeline timeline, int first, int last, long recordedAt);
}
