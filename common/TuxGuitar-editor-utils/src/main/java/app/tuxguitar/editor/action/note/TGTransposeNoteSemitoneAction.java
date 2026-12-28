package app.tuxguitar.editor.action.note;

import java.util.List;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.editor.action.TGActionBase;
import app.tuxguitar.song.managers.TGMeasureManager;
import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGNote;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.TGNoteRange;

public abstract class TGTransposeNoteSemitoneAction extends TGActionBase {

	public TGTransposeNoteSemitoneAction(TGContext context, String name) {
		super(context, name);
	}

	protected abstract boolean transposeSemiTone(TGMeasureManager measureManager, TGMeasure measure, TGBeat beat, TGNote note);
	protected abstract boolean canTransposeSemiTone(TGMeasureManager measureManager, TGMeasure measure, TGBeat beat, TGNote note);

	protected void processAction(TGActionContext context){
		TGNoteRange noteRange = context.getAttribute(TGDocumentContextAttributes.ATTRIBUTE_NOTE_RANGE);
		TGMeasureManager measureManager = getSongManager(context).getMeasureManager();
		// before doing the job, check it's possible for all notes
		if (noteRange!=null && !noteRange.isEmpty() && canTransposeAll(measureManager, noteRange.getNotes())) {
			for (TGNote note : noteRange.getNotes()) {
				TGBeat beat = note.getVoice().getBeat();
				transposeSemiTone(measureManager, beat.getMeasure(), beat, note);
			}
			// if 1 single beat then play sound
			if (TGSingleBeat.holds(noteRange.getNotes())) {
				context.setAttribute(ATTRIBUTE_SUCCESS, Boolean.TRUE);
			}
		}
	}

	private boolean canTransposeAll(TGMeasureManager measureManager, List<TGNote> notes) {
		for (TGNote note : notes) {
			TGBeat beat = note.getVoice().getBeat();
			if (!canTransposeSemiTone(measureManager, beat.getMeasure(), beat, note)) {
				return false;
			}
		}
		return true;
	}
}
