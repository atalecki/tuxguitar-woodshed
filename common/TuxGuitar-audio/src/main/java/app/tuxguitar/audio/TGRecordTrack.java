package app.tuxguitar.audio;

import java.util.Comparator;

import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTrack;

/**
 * Which audio track Record arms when none is armed: the one recorded to last, by its takes, else the song's first.
 */
final class TGRecordTrack {

	private TGRecordTrack() {
	}

	// null when the song has no audio track
	static TGTrack of(TGSong song) {
		// min keeps the first of equals: the first track when none was recorded to
		return TGTakesTrack.audioTracks(song).stream().min(Comparator.comparingLong(TGRecordTrack::recordedAt).reversed()).orElse(null);
	}

	// when its newest take was recorded; before any other when it has none that tells
	private static long recordedAt(TGTrack track) {
		return TGTakes.list(track).stream().mapToLong(span -> span.getTake().getRecordedAt().orElse(Long.MIN_VALUE)).max().orElse(Long.MIN_VALUE);
	}
}
