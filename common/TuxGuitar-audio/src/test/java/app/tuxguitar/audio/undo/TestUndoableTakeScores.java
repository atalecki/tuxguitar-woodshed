package app.tuxguitar.audio.undo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Collections;

import org.junit.jupiter.api.Test;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.editor.action.SongActionFixture;
import app.tuxguitar.editor.undo.TGCannotRedoException;
import app.tuxguitar.editor.undo.TGCannotUndoException;
import app.tuxguitar.song.models.TGAudioInput;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTakeScore;
import app.tuxguitar.song.models.TGTrack;

/**
 * Takes' results kept as one undo step: kept through the edit, put back as they were by undo (the last kept first),
 * kept again by redo, on the track of the same number in the document's song; and the controller that starts the edit
 * for a scoring action, leaving it in the action's context until it ends: no undo step when nothing was kept.
 *
 * The song (of a document, for undo) has a guitar track and an audio track (track 2) recording input channel 1.
 */
public class TestUndoableTakeScores {

	private final SongActionFixture fixture = SongActionFixture.onDocument();
	private final TGTrack audio = fixture.songManager.addAudioTrack(fixture.song, TGAudioInput.mono(1));
	private final TGTake take = new TGTake(1, new float[] {0f}, 44100);
	private final TGTake other = new TGTake(2, new float[] {0f}, 44100);

	private static TGTakeScore score(String preset) {
		return new TGTakeScore(1, preset, 0, 0, Collections.emptyList(), Collections.emptyList(), Collections.emptyMap());
	}

	// the presets of the results take 1 and 2 of the audio track keep, "-" for none
	private String presets() {
		TGTrack track = fixture.songManager.getTrack(fixture.song, 2);
		return preset(track.getTakeScore(take)) + " " + preset(track.getTakeScore(other));
	}

	private static String preset(TGTakeScore score) {
		return (score == null ? "-" : score.getPreset());
	}

	@Test
	public void eachResultKeptReplacesTheOneItsTakeHadUndoPutsThemBackRedoKeepsThemAgain() throws Exception {
		audio.setTakeScore(take, score("Relaxed"));
		TGUndoableTakeScores edit = new TGUndoableTakeScores(fixture.context);
		edit.keep(audio, take, score("Normal"));
		edit.keep(audio, other, score("Strict"));
		edit.keep(audio, take, score("Normal again"));
		assertEquals("Normal again Strict", presets());

		edit.undo(fixture.actionContext);
		assertEquals("Relaxed -", presets());

		edit.redo(fixture.actionContext);
		assertEquals("Normal again Strict", presets());
	}

	@Test
	public void itUndoesOnceThenRedoesOnceInTurn() throws Exception {
		TGUndoableTakeScores edit = new TGUndoableTakeScores(fixture.context);
		edit.keep(audio, take, score("Normal"));
		assertEquals("true false", edit.canUndo() + " " + edit.canRedo());
		assertThrows(TGCannotRedoException.class, () -> edit.redo(fixture.actionContext));
		edit.undo(fixture.actionContext);
		assertEquals("false true", edit.canUndo() + " " + edit.canRedo());
		assertThrows(TGCannotUndoException.class, () -> edit.undo(fixture.actionContext));
		assertEquals("- -", presets());
	}

	// undoing a removal of the track puts a copy of it in its place: the results go to the track now at its number
	@Test
	public void itFindsTheTrackAgainByItsNumber() throws Exception {
		TGUndoableTakeScores edit = new TGUndoableTakeScores(fixture.context);
		edit.keep(audio, take, score("Normal"));
		TGTrack copy = audio.clone(fixture.songManager.getFactory(), fixture.song);
		fixture.song.removeTrack(audio);
		fixture.song.addTrack(copy);
		String before = preset(copy.getTakeScore(take));
		edit.undo(fixture.actionContext);
		assertEquals("Normal -", before + " " + preset(copy.getTakeScore(take)));
	}

	@Test
	public void anEditThatKeptNothingIsEmpty() {
		TGUndoableTakeScores edit = new TGUndoableTakeScores(fixture.context);
		assertEquals(true, edit.isEmpty());
		edit.keep(audio, take, null);
		assertEquals(false, edit.isEmpty());
	}

	@Test
	public void theControllerLeavesItsEditInTheActionContextUntilItEndsNoUndoStepWhenNothingWasKept() {
		TGUndoableScoreController controller = new TGUndoableScoreController();
		TGActionContext context = new TGActionContext() {
		};
		TGUndoableTakeScores kept = (TGUndoableTakeScores) controller.startUndoable(fixture.context, context);
		assertSame(kept, TGUndoableTakeScores.of(fixture.context, context));
		kept.keep(audio, take, score("Normal"));
		assertSame(kept, controller.endUndoable(fixture.context, context, kept));
		assertEquals(false, context.hasAttribute(TGUndoableTakeScores.ATTRIBUTE_EDIT));

		TGUndoableTakeScores nothing = (TGUndoableTakeScores) controller.startUndoable(fixture.context, context);
		assertNull(controller.endUndoable(fixture.context, context, nothing));
	}

	// an action run without undo keeps its results through an edit of its own, kept by no history
	@Test
	public void withoutAControllerAnActionKeepsThroughAnEditOfItsOwn() {
		TGActionContext context = new TGActionContext() {
		};
		TGUndoableTakeScores own = TGUndoableTakeScores.of(fixture.context, context);
		own.keep(audio, take, score("Normal"));
		assertEquals("Normal -", presets());
		assertEquals(false, context.hasAttribute(TGUndoableTakeScores.ATTRIBUTE_EDIT));
	}
}
