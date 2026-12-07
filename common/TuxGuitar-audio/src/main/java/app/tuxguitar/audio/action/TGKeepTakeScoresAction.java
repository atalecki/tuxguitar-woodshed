package app.tuxguitar.audio.action;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.audio.scoring.TGScoredTake;
import app.tuxguitar.audio.undo.TGUndoableTakeScores;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.editor.action.TGActionBase;
import app.tuxguitar.practice.history.TGPracticeHistory;
import app.tuxguitar.practice.history.TGPracticeJournal;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.util.TGContext;

/**
 * Keeps the results scored (ATTRIBUTE_SCORED, a List of TGScoredTake) of the takes still on their tracks in the song,
 * each in place of the one its take had, as one undo step ("Score take", TGUndoableScoreController); a take deleted, or
 * whose recording was undone, keeps nothing. It leaves the results it kept in its context (ATTRIBUTE_KEPT) and succeeds
 * when it kept one. Each result it keeps leaves its scored measures in the song's practice history (TuxGuitar's journal:
 * no edit, and not undone with the score: undoing, redoing or deleting the take changes nothing there; only this, the
 * first keeping, adds them). TGScoringQueue runs it where the song is edited, once the takes are scored.
 */
public class TGKeepTakeScoresAction extends TGActionBase {

	public static final String NAME = "action.audio.take.keep-scores";

	public static final String ATTRIBUTE_SCORED = "scored takes";
	public static final String ATTRIBUTE_KEPT = "kept takes";

	public TGKeepTakeScoresAction(TGContext context) {
		super(context, NAME);
	}

	protected void processAction(TGActionContext context) {
		TGSong song = context.getAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG);
		TGUndoableTakeScores keeping = TGUndoableTakeScores.of(getContext(), context);
		List<TGScoredTake> kept = new ArrayList<TGScoredTake>();
		TGPracticeJournal history = TGPracticeJournal.getInstance(getContext());
		for (TGScoredTake scored : context.<List<TGScoredTake>>getAttribute(ATTRIBUTE_SCORED)) {
			if (scored.keepIn(song, keeping)) {
				kept.add(scored);
				history.add(song, TGPracticeHistory.of(scored.getMeasures(), Collections.emptyList()));
			}
		}
		context.setAttribute(ATTRIBUTE_KEPT, kept);
		context.setAttribute(ATTRIBUTE_SUCCESS, (kept.isEmpty() ? null : Boolean.TRUE));
	}
}
