package app.tuxguitar.audio.scoring;

import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTakeScore;
import app.tuxguitar.song.models.TGTrack;

/** Where scoring keeps a take's result with it, on its audio track, in place of the one it had: an undo step. */
public interface TGScoreKeeping {

	void keep(TGTrack track, TGTake take, TGTakeScore score);
}
