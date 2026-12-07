package app.tuxguitar.audio.undo;

import java.util.ArrayList;
import java.util.List;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.audio.TGSessionTake;
import app.tuxguitar.audio.action.TGKeepSessionTakesAction;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGContext;

/**
 * Undoes the keeping of a practice session's takes (TGKeepSessionTakesAction) as one step, by restoring each track it
 * keeps a take on as it was: the takes and their results go, and the tracks' next take numbers are as before. Keeping
 * none is no undo step.
 */
public class TGUndoableSessionTakesController extends TGUndoableTracksController {

	List<TGTrack> tracks(TGContext context, TGActionContext actionContext) {
		TGSong song = actionContext.getAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG);
		List<TGTrack> tracks = new ArrayList<TGTrack>();
		for (TGSessionTake take : actionContext.<List<TGSessionTake>>getAttribute(TGKeepSessionTakesAction.ATTRIBUTE_TAKES)) {
			TGTrack track = TGSessionTake.holder(song, take.getTrack());
			if (track != null && !tracks.contains(track)) {
				tracks.add(track);
			}
		}
		return tracks;
	}

	// a session's keep that succeeded kept a take
	boolean madeNothing(TGActionContext actionContext) {
		return false;
	}
}
