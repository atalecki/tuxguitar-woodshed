package app.tuxguitar.audio.action;

import java.util.List;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.audio.TGSessionTake;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.editor.action.TGActionBase;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.util.TGContext;

/**
 * Keeps the takes a practice session chose when it ended (ATTRIBUTE_TAKES, a List of TGSessionTake: the best of each
 * section on each track) in the song, each on its audio track, aside (it plays only where chosen, so the song plays
 * what it played before), numbered from the track's next take number in the order given, with its result: one undo
 * step (TGUndoableSessionTakesController). It succeeds when it kept one. The practice history is not told: each
 * pass's scores went there as it was scored (README, The session's keep). TGSessionRecording runs it where the song is
 * edited, once the session's last pass is scored.
 */
public class TGKeepSessionTakesAction extends TGActionBase {

	public static final String NAME = "action.audio.session.keep-takes";

	public static final String ATTRIBUTE_TAKES = "session takes";

	public TGKeepSessionTakesAction(TGContext context) {
		super(context, NAME);
	}

	protected void processAction(TGActionContext context) {
		TGSong song = context.getAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG);
		boolean kept = false;
		for (TGSessionTake take : context.<List<TGSessionTake>>getAttribute(ATTRIBUTE_TAKES)) {
			kept |= take.keepIn(song);
		}
		context.setAttribute(ATTRIBUTE_SUCCESS, (kept ? Boolean.TRUE : null));
	}
}
