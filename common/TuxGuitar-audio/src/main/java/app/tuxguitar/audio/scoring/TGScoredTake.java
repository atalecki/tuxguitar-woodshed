package app.tuxguitar.audio.scoring;

import java.util.Iterator;

import app.tuxguitar.audio.TGTakes;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTakeScore;
import app.tuxguitar.song.models.TGTrack;

/**
 * A take's result, scored and not kept yet: the audio track's number, the take and its result. Kept only while the take
 * is still on that track (deleting it, or undoing its recording, meanwhile keeps nothing). Immutable.
 */
public final class TGScoredTake {

	private final int track;
	private final TGTake take;
	private final TGTakeScore score;

	public TGScoredTake(int track, TGTake take, TGTakeScore score) {
		this.track = track;
		this.take = take;
		this.score = score;
	}

	public int getTrack() {
		return this.track;
	}

	public TGTake getTake() {
		return this.take;
	}

	public TGTakeScore getScore() {
		return this.score;
	}

	// keeps the result through the keeping when its take is still on its track in the song; whether it was kept
	public boolean keepIn(TGSong song, TGScoreKeeping keeping) {
		TGTrack holder = this.holder(song);
		if (holder != null) {
			keeping.keep(holder, this.take, this.score);
		}
		return (holder != null);
	}

	// the song's track of its number, when it still holds the take (the same take, not one of the same number)
	private TGTrack holder(TGSong song) {
		Iterator<TGTrack> tracks = song.getTracks();
		while (tracks.hasNext()) {
			TGTrack track = tracks.next();
			if (track.getNumber() == this.track && TGTakes.find(track, this.take.getNumber()) == this.take) {
				return track;
			}
		}
		return null;
	}
}
