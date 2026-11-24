package app.tuxguitar.audio.scoring;

import app.tuxguitar.song.models.TGTrack;

/**
 * What follows the choice of the tab track to score against: given the track chosen, it scores against it; refused,
 * saying why, when it cannot.
 */
public interface TGScoringAnswer {

	void chosen(TGTrack tab) throws TGScoringRefusal;
}
