package app.tuxguitar.audio;

import java.util.List;

import app.tuxguitar.song.models.TGTrack;

/**
 * What an app shows while it records, read at one moment (TGRecordingLight): how long the song has played ("1:05"), the
 * tracks recorded on, in track order, and the warning that an input delivers no sound, in TuxGuitar's language; ""
 * without one. Immutable.
 */
public final class TGRecordingNow {

	private final String time;
	private final List<TGTrack> tracks;
	private final String warning;

	TGRecordingNow(String time, List<TGTrack> tracks, String warning) {
		this.time = time;
		this.tracks = tracks;
		this.warning = warning;
	}

	public String getTime() {
		return this.time;
	}

	public List<TGTrack> getTracks() {
		return this.tracks;
	}

	public String getWarning() {
		return this.warning;
	}
}
