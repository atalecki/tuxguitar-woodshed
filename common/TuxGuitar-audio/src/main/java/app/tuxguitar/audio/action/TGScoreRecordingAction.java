package app.tuxguitar.audio.action;

import java.util.Map;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.audio.TGScoringQueue;
import app.tuxguitar.audio.scoring.TGTakeScoring;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.editor.action.TGActionBase;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGContext;

/**
 * Scores the takes a recording made (TGRecordAction.ATTRIBUTE_FIRST_TAKES, which the record action leaves in its
 * action context), when scoring my takes is on: run after the record action, once its undo step is kept, where the
 * song is edited. It asks which tab track (when there are several), reads what scoring needs from the song and hands
 * it to TGScoringQueue, which keeps the results as an undo step of their own after the recording's once they are
 * scored (TGKeepTakeScoresAction). Without a recording to score, or with scoring off, it does nothing.
 */
public class TGScoreRecordingAction extends TGActionBase {

	public static final String NAME = "action.audio.recording.score";

	public TGScoreRecordingAction(TGContext context) {
		super(context, NAME);
	}

	protected void processAction(TGActionContext context) {
		TGSong song = context.getAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG);
		Map<TGTrack, Integer> firstTakes = context.getAttribute(TGRecordAction.ATTRIBUTE_FIRST_TAKES);
		if (firstTakes != null) {
			TGTakeScoring.getInstance(getContext()).scoreRecording(song, firstTakes, TGScoringQueue.getInstance(getContext())::submit);
			context.setAttribute(ATTRIBUTE_SUCCESS, Boolean.TRUE);
		}
	}
}
