package app.tuxguitar.audio.action;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.action.TGActionException;
import app.tuxguitar.audio.TGTakes;
import app.tuxguitar.audio.scoring.TGScoringRefusal;
import app.tuxguitar.audio.scoring.TGTakeScoring;
import app.tuxguitar.audio.undo.TGUndoableTakeScores;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.editor.action.TGActionBase;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGContext;

/**
 * Scores a take of the track (its number, TGChooseTakeAction.ATTRIBUTE_TAKE) against a tab track
 * (ATTRIBUTE_TAB_TRACK; without one, the one chosen as after a recording: the only one, or the one I choose when asked,
 * nothing done when I decline), whether scoring my takes is on or not; the result replaces the one the take had, kept
 * as an undo step of its own (TGUndoableScoreController).
 * Refused, saying why in TuxGuitar's language (a TGActionException, whose message an app shows), when there is no tab
 * track, the tab track has no notes where the take is, or there is no note detector (TGScoringRefusal).
 */
public class TGScoreTakeAction extends TGActionBase {

	public static final String NAME = "action.audio.take.score";

	// the tab track to score against (a TGTrack)
	public static final String ATTRIBUTE_TAB_TRACK = "tabTrack";

	public TGScoreTakeAction(TGContext context) {
		super(context, NAME);
	}

	protected void processAction(TGActionContext context) {
		TGSong song = context.getAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG);
		TGTrack track = context.getAttribute(TGDocumentContextAttributes.ATTRIBUTE_TRACK);
		TGTake take = TGTakes.find(track, context.<Integer>getAttribute(TGChooseTakeAction.ATTRIBUTE_TAKE));
		TGTakeScoring scoring = TGTakeScoring.getInstance(getContext());
		try {
			TGTrack tab = context.getAttribute(ATTRIBUTE_TAB_TRACK);
			tab = (tab != null ? tab : scoring.chooseTabTrack(song));
			if (take != null && tab != null) {
				scoring.score(track, take, tab, TGUndoableTakeScores.of(getContext(), context));
				context.setAttribute(ATTRIBUTE_SUCCESS, Boolean.TRUE);
			}
		} catch (TGScoringRefusal refused) {
			throw new TGActionException(refused.getMessage(), refused);
		}
	}
}
