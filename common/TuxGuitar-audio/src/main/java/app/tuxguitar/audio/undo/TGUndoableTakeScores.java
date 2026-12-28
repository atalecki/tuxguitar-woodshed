package app.tuxguitar.audio.undo;

import java.util.ArrayList;
import java.util.List;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.audio.scoring.TGScoreKeeping;
import app.tuxguitar.editor.undo.TGCannotRedoException;
import app.tuxguitar.editor.undo.TGCannotUndoException;
import app.tuxguitar.editor.undo.impl.TGUndoableEditBase;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTakeScore;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGContext;

/**
 * Takes' results kept as one undo step (scoring a take, or the takes a recording made): the one place a take's result
 * is kept with it. Each result kept replaces the one its take had; undoing puts back the ones they replaced (the last
 * kept first), redoing keeps them again. A track is found again by its number in the document's song (undoing its own
 * changes may have replaced it); a take is the same object wherever it is shared.
 */
public class TGUndoableTakeScores extends TGUndoableEditBase implements TGScoreKeeping {

	// the action context's attribute holding the edit its undoable controller started (TGUndoableScoreController)
	public static final String ATTRIBUTE_EDIT = TGUndoableTakeScores.class.getName();

	/** A result kept: on which track and take, the one it replaced (none: the take had none) and itself. */
	private static final class Kept {
		private final int track;
		private final TGTake take;
		private final TGTakeScore before;
		private final TGTakeScore after;

		Kept(int track, TGTake take, TGTakeScore before, TGTakeScore after) {
			this.track = track;
			this.take = take;
			this.before = before;
			this.after = after;
		}
	}

	private final List<Kept> kept = new ArrayList<Kept>();
	private int doAction = UNDO_ACTION;

	public TGUndoableTakeScores(TGContext context) {
		super(context);
	}

	// the edit the action's undoable controller started for it; else one of its own, kept by no undo history (an action
	// run without undo)
	public static TGUndoableTakeScores of(TGContext context, TGActionContext actionContext) {
		TGUndoableTakeScores started = actionContext.getAttribute(ATTRIBUTE_EDIT);
		return (started != null ? started : new TGUndoableTakeScores(context));
	}

	// keeps the take's result with it on its audio track, in place of the one it had
	public void keep(TGTrack track, TGTake take, TGTakeScore score) {
		this.kept.add(new Kept(track.getNumber(), take, track.getTakeScore(take), score));
		track.setTakeScore(take, score);
	}

	// whether no result was kept through it: then it is no undo step
	public boolean isEmpty() {
		return this.kept.isEmpty();
	}

	public void undo(TGActionContext actionContext) throws TGCannotUndoException {
		if (!this.canUndo()) {
			throw new TGCannotUndoException();
		}
		for (int index = this.kept.size() - 1; index >= 0; index--) {
			Kept kept = this.kept.get(index);
			this.track(kept).setTakeScore(kept.take, kept.before);
		}
		this.doAction = REDO_ACTION;
	}

	public void redo(TGActionContext actionContext) throws TGCannotRedoException {
		if (!this.canRedo()) {
			throw new TGCannotRedoException();
		}
		for (Kept kept : this.kept) {
			this.track(kept).setTakeScore(kept.take, kept.after);
		}
		this.doAction = UNDO_ACTION;
	}

	public boolean canUndo() {
		return (this.doAction == UNDO_ACTION);
	}

	public boolean canRedo() {
		return (this.doAction == REDO_ACTION);
	}

	private TGTrack track(Kept kept) {
		return this.getSongManager().getTrack(this.getSong(), kept.track);
	}
}
