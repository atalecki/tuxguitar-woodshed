package app.tuxguitar.audio.action;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.audio.TGAudioSession;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGContext;

/**
 * Adds an audio track to record on, as Add Audio Track does, and arms it: what Record does on a song without one (see
 * TGRecordStart). An action of its own, so an app can leave the caret on the tab being played.
 */
public class TGAddRecordTrackAction extends TGAddAudioTrackAction {

	public static final String NAME = "action.audio.track.add-to-record";

	public TGAddRecordTrackAction(TGContext context) {
		super(context, NAME);
	}

	protected void processAction(TGActionContext context) {
		super.processAction(context);
		TGTrack track = context.getAttribute(TGDocumentContextAttributes.ATTRIBUTE_TRACK);
		TGAudioSession.getInstance(getContext()).arm(track);
	}
}
