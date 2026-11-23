package app.tuxguitar.audio.scoring;

import java.util.List;

import app.tuxguitar.song.models.TGTrack;

/**
 * The question which tab track to score a recording's takes against, asked once per recording when the song has
 * several: the app shows the tracks offered (in the song's order), the one given chosen first; the answer is the track
 * chosen, or none when I decline.
 */
public interface TGScoringQuestion {

	// headless, with no one to ask: declined
	TGScoringQuestion DECLINE = (offered, first) -> null;

	TGTrack ask(List<TGTrack> offered, TGTrack first);
}
