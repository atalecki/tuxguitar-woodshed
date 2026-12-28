package app.tuxguitar.audio.undo;

import java.util.List;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.audio.TGAudioSession;
import app.tuxguitar.audio.action.TGRecordAction;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGContext;

/**
 * Undoes a recording as one step, however many tracks and takes it made, by restoring each armed track as it was. A
 * recording that made no take is no undo step.
 */
public class TGUndoableRecordingController extends TGUndoableTracksController {

	List<TGTrack> tracks(TGContext context, TGActionContext actionContext) {
		TGSong song = actionContext.getAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG);
		return TGAudioSession.getInstance(context).getArmedTracks(song);
	}

	boolean madeNothing(TGActionContext actionContext) {
		Integer takes = actionContext.getAttribute(TGRecordAction.ATTRIBUTE_TAKES);
		return (takes == null || takes == 0);
	}
}
