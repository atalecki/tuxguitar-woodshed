package app.tuxguitar.editor.action.note;

import java.util.List;

import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGNote;

/**
 * Whether edited notes can be played back as one sound: they are when a single beat holds them all.
 */
final class TGSingleBeat {

	private TGSingleBeat() {
	}

	// notes: at least one
	static boolean holds(List<TGNote> notes) {
		TGBeat first = notes.get(0).getVoice().getBeat();
		for (TGNote note : notes) {
			if (note.getVoice().getBeat() != first) {
				return false;
			}
		}
		return true;
	}
}
