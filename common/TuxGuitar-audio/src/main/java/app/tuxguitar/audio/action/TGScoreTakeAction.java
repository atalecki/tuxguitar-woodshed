package app.tuxguitar.audio.action;

import java.util.Arrays;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.action.TGActionException;
import app.tuxguitar.audio.TGScoringQueue;
import app.tuxguitar.audio.TGTakes;
import app.tuxguitar.audio.scoring.TGScoringAnswer;
import app.tuxguitar.audio.scoring.TGScoringRefusal;
import app.tuxguitar.audio.scoring.TGTakeScoring;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.editor.action.TGActionBase;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGContext;

/**
 * Scores a take of the track (its number, TGChooseTakeAction.ATTRIBUTE_TAKE) against a tab track
 * (ATTRIBUTE_TAB_TRACK; without one, the one chosen as after a recording: the only one, or the one I choose when asked,
 * nothing done when I decline), whether scoring my takes is on or not: it reads what scoring needs from the song now
 * and hands it to TGScoringQueue, which keeps the result, in place of the one the take had, as an undo step of its own
 * once it is scored (TGKeepTakeScoresAction). Refused, saying why in TuxGuitar's language (a TGActionException, whose
 * message an app shows), when there is no tab track or the tab track has no notes where the take is (TGScoringRefusal);
 * a reason found while hearing (no note detector) is told by the queue.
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
		TGTrack tab = context.getAttribute(ATTRIBUTE_TAB_TRACK);
		try {
			if (take != null) {
				this.score(song, tab, chosen -> TGScoringQueue.getInstance(getContext()).submit(Arrays.asList(scoring.prepare(track, take, chosen))));
				context.setAttribute(ATTRIBUTE_SUCCESS, Boolean.TRUE);
			}
		} catch (TGScoringRefusal refused) {
			throw new TGActionException(refused.getMessage(), refused);
		}
	}

	// against the tab track given, else the one chosen
	private void score(TGSong song, TGTrack tab, TGScoringAnswer scoring) throws TGScoringRefusal {
		if (tab != null) {
			scoring.chosen(tab);
		} else {
			TGTakeScoring.getInstance(getContext()).chooseTabTrack(song, scoring);
		}
	}
}
