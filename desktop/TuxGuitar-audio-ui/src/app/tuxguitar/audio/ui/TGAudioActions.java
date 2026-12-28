package app.tuxguitar.audio.ui;

import java.util.Arrays;

import app.tuxguitar.action.TGActionManager;
import app.tuxguitar.app.action.TGActionAdapterManager;
import app.tuxguitar.app.action.TGActionMap;
import app.tuxguitar.app.action.listener.cache.TGUpdateController;
import app.tuxguitar.app.action.listener.cache.controller.TGUpdateAddedTrackController;
import app.tuxguitar.app.action.listener.cache.controller.TGUpdateChannelsController;
import app.tuxguitar.app.action.listener.cache.controller.TGUpdateItemsController;
import app.tuxguitar.app.action.listener.cache.controller.TGUpdateMeasureController;
import app.tuxguitar.app.action.listener.cache.controller.TGUpdateSongController;
import app.tuxguitar.audio.action.TGAddAudioTrackAction;
import app.tuxguitar.audio.action.TGAddRecordTrackAction;
import app.tuxguitar.audio.action.TGAddVst3EffectAction;
import app.tuxguitar.audio.action.TGArmTrackAction;
import app.tuxguitar.audio.action.TGChooseGeneralMidiAction;
import app.tuxguitar.audio.action.TGChooseTakeAction;
import app.tuxguitar.audio.action.TGKeepDefaultInstrumentAction;
import app.tuxguitar.audio.action.TGChooseVst3InstrumentAction;
import app.tuxguitar.audio.action.TGDeleteTakeAction;
import app.tuxguitar.audio.action.TGDisarmTrackAction;
import app.tuxguitar.audio.action.TGKeepSessionTakesAction;
import app.tuxguitar.audio.action.TGKeepTakeScoresAction;
import app.tuxguitar.audio.action.TGListenToTakeAction;
import app.tuxguitar.audio.action.TGMoveEffectUpAction;
import app.tuxguitar.audio.action.TGOpenPluginEditorAction;
import app.tuxguitar.audio.action.TGRecordAction;
import app.tuxguitar.audio.action.TGRemoveEffectAction;
import app.tuxguitar.audio.action.TGResetClipIndicatorAction;
import app.tuxguitar.audio.action.TGScoreRecordingAction;
import app.tuxguitar.audio.action.TGScoreTakeAction;
import app.tuxguitar.audio.action.TGSetEffectEnabledAction;
import app.tuxguitar.audio.action.TGSetInputChannelsAction;
import app.tuxguitar.audio.action.TGSetMonitoringAction;
import app.tuxguitar.audio.action.TGSetMidiSoundAction;
import app.tuxguitar.audio.action.TGSetPluginParameterAction;
import app.tuxguitar.audio.action.TGSetPluginStateAction;
import app.tuxguitar.audio.action.TGSetVst3SoundAction;
import app.tuxguitar.audio.action.TGStopListeningAction;
import app.tuxguitar.audio.undo.TGSoundChainUndo;
import app.tuxguitar.audio.undo.TGUndoableOnSuccess;
import app.tuxguitar.audio.undo.TGUndoableRecordingController;
import app.tuxguitar.audio.undo.TGUndoableScoreController;
import app.tuxguitar.audio.undo.TGUndoableSessionTakesController;
import app.tuxguitar.editor.action.TGActionBase;
import app.tuxguitar.editor.action.note.TGChangeNoteAction;
import app.tuxguitar.editor.action.note.TGSetNoteFretNumberAction;
import app.tuxguitar.editor.undo.TGUndoableActionController;
import app.tuxguitar.editor.undo.impl.channel.TGUndoableModifyChannelController;
import app.tuxguitar.editor.undo.impl.track.TGUndoableAddTrackController;
import app.tuxguitar.editor.undo.impl.track.TGUndoableTrackGenericController;
import app.tuxguitar.util.TGContext;

/**
 * The audio actions as the desktop maps its own (TGActionConfigMap): what view each updates, and which change the song
 * and how they are undone. Arming and monitoring are session state: no undo step, the song not modified. A change of a
 * sound chain is sent to the player (its synthesizer loads the chain again: the live plugins follow). Only opening a
 * plugin's editor runs on the UI thread (a plugin's window), and scoring (its question dialog, its reading of the song,
 * keeping its results); the record action waits until the recording ends.
 */
final class TGAudioActions {

	private TGAudioActions() {
	}

	static void map(TGContext context) {
		TGUndoableActionController channel = new TGUndoableOnSuccess(new TGUndoableModifyChannelController());
		map(context, new TGRecordAction(context), new TGUpdateSongController(), new TGUndoableRecordingController());
		map(context, new TGAddAudioTrackAction(context), new TGUpdateAddedTrackController(), new TGUndoableAddTrackController());
		// the caret stays on the tab being played
		map(context, new TGAddRecordTrackAction(context), new TGUpdateSongController(), new TGUndoableAddTrackController());
		map(context, new TGSetInputChannelsAction(context), new TGUpdateItemsController(), channel);
		map(context, new TGSetPluginStateAction(context), new TGUpdateItemsController(), TGSoundChainUndo.controller(TGSetPluginStateAction.NAME));
		map(context, new TGArmTrackAction(context), new TGUpdateItemsController(), null);
		map(context, new TGDisarmTrackAction(context), new TGUpdateItemsController(), null);
		map(context, new TGSetMonitoringAction(context), new TGUpdateItemsController(), null);
		map(context, new TGResetClipIndicatorAction(context), new TGUpdateItemsController(), null);
		mapSoundChain(context);
		mapScoring(context);
		mapTakes(context);
		soundNotesOnce(context);
	}

	// scoring a take or a recording's takes asks (a dialog) and reads the song on the UI thread, changing nothing; the
	// results are kept later, on the UI thread too, as an undo step of their own ("Score take"); a practice session that
	// recorded keeps its best takes so too, once its last pass is scored, as one undo step; deleting a take is one undo
	// step of its track, only when it deleted one
	private static void mapScoring(TGContext context) {
		map(context, new TGScoreTakeAction(context), new TGUpdateItemsController(), null);
		map(context, new TGScoreRecordingAction(context), new TGUpdateItemsController(), null);
		map(context, new TGKeepTakeScoresAction(context), new TGUpdateSongController(), new TGUndoableScoreController());
		map(context, new TGKeepSessionTakesAction(context), new TGUpdateSongController(), new TGUndoableSessionTakesController());
		map(context, new TGDeleteTakeAction(context), new TGUpdateSongController(), new TGUndoableOnSuccess(new TGUndoableTrackGenericController()));
		Arrays.asList(TGScoreTakeAction.NAME, TGScoreRecordingAction.NAME, TGKeepTakeScoresAction.NAME, TGKeepSessionTakesAction.NAME)
			.forEach(TGActionAdapterManager.getInstance(context).getSyncThreadInterceptor()::addActionId);
	}

	// the Takes window's: using a take is one undo step of its track, only when it chose one; listening and stopping it
	// are no edit (no undo step, the song not modified) and run on the UI thread, where listening ends too
	private static void mapTakes(TGContext context) {
		map(context, new TGChooseTakeAction(context), new TGUpdateSongController(), new TGUndoableOnSuccess(new TGUndoableTrackGenericController()));
		map(context, new TGListenToTakeAction(context), new TGUpdateItemsController(), null);
		map(context, new TGStopListeningAction(context), new TGUpdateItemsController(), null);
		Arrays.asList(TGListenToTakeAction.NAME, TGStopListeningAction.NAME).forEach(TGActionAdapterManager.getInstance(context).getSyncThreadInterceptor()::addActionId);
	}

	// each change of the sound chain undone as TGSoundChainUndo says (a plugin's settings as plugin settings, which an
	// interleaved practice session goes on through)
	private static void mapSoundChain(TGContext context) {
		Arrays.asList(new TGAddVst3EffectAction(context), new TGChooseVst3InstrumentAction(context), new TGChooseGeneralMidiAction(context), new TGKeepDefaultInstrumentAction(context), new TGMoveEffectUpAction(context), new TGRemoveEffectAction(context), new TGSetEffectEnabledAction(context), new TGSetPluginParameterAction(context), new TGSetMidiSoundAction(context), new TGSetVst3SoundAction(context)).forEach(action -> map(context, action, new TGUpdateChannelsController(), TGSoundChainUndo.controller(action.getName())));
		map(context, new TGOpenPluginEditorAction(context), new TGUpdateItemsController(), null);
		TGActionAdapterManager.getInstance(context).getSyncThreadInterceptor().addActionId(TGOpenPluginEditorAction.NAME);
	}

	// TGNoteEntry sounds a note entered through its track's sound chain: the desktop's note controller, which sounds it
	// too, is replaced by the measure controller it extends, so each note sounds once
	private static void soundNotesOnce(TGContext context) {
		TGActionMap<TGUpdateController> controllers = TGActionAdapterManager.getInstance(context).getUpdatableActionListener().getControllers();
		controllers.set(TGChangeNoteAction.NAME, new TGUpdateMeasureController());
		for (int number = 0; number < 10; number++) {
			controllers.set(TGSetNoteFretNumberAction.getActionName(number), new TGUpdateMeasureController());
		}
	}

	private static void map(TGContext context, TGActionBase action, TGUpdateController update, TGUndoableActionController undoable) {
		TGActionAdapterManager adapter = TGActionAdapterManager.getInstance(context);
		TGActionManager.getInstance(context).mapAction(action.getName(), action);
		adapter.getUpdatableActionListener().getControllers().set(action.getName(), update);
		adapter.getUndoableActionListener().getControllers().set(action.getName(), undoable);
		if (undoable != null) {
			adapter.getDocumentModifierListener().addActionId(action.getName());
		}
	}
}
