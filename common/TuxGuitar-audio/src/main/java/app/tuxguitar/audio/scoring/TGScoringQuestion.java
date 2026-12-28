package app.tuxguitar.audio.scoring;

import java.util.List;

import app.tuxguitar.song.models.TGTrack;

/**
 * The question which tab track to score a recording's takes against, asked once per recording when the song has
 * several: the app shows the tracks offered (in the song's order), the one given chosen first, and answers with the
 * track chosen, now or later (its question dialog does not wait); declining answers nothing, so nothing is scored.
 */
public interface TGScoringQuestion {

	// headless, with no one to ask: declined
	TGScoringQuestion DECLINE = (offered, first, answer) -> {
	};

	void ask(List<TGTrack> offered, TGTrack first, TGScoringAnswer answer) throws TGScoringRefusal;
}
