package app.tuxguitar.audio;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTrack;

/**
 * Which audio track the Takes window shows: the first of the tracks asked for (by number, in order) that is an audio
 * track of the song now, else the song's first audio track, else none. Opened from Tools > Takes..., it asks for the
 * track at the caret, then the one it showed last; opened from a result's Listen, that take's track; refreshed, the one
 * it shows (gone, or no longer an audio track after an undo: the first).
 */
public final class TGTakesTrack {

	private TGTakesTrack() {
	}

	// the song's audio tracks, in order
	public static List<TGTrack> audioTracks(TGSong song) {
		List<TGTrack> tracks = new ArrayList<TGTrack>();
		song.getTracks().forEachRemaining(track -> {
			if (track.isAudio()) {
				tracks.add(track);
			}
		});
		return tracks;
	}

	// the first track asked for that is an audio track, else the first audio track, else null
	public static TGTrack shown(TGSong song, int... asked) {
		List<TGTrack> tracks = audioTracks(song);
		return IntStream.of(asked).mapToObj(number -> tracks.stream().filter(track -> track.getNumber() == number).findFirst()).flatMap(Optional::stream)
			.findFirst().orElse(tracks.stream().findFirst().orElse(null));
	}
}
