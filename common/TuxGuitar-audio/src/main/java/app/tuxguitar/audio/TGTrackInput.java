package app.tuxguitar.audio;

import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGAudioInput;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTrack;

/**
 * The input channels an audio track records from: its channel's.
 */
public final class TGTrackInput {

	private TGTrackInput() {
	}

	public static TGAudioInput of(TGSongManager songManager, TGSong song, TGTrack track) {
		return songManager.getChannel(song, track.getChannelId()).getAudioInput();
	}
}
