package app.tuxguitar.audio.undo;

import java.util.Set;

import app.tuxguitar.audio.action.TGKeepDefaultInstrumentAction;
import app.tuxguitar.audio.action.TGSetEffectEnabledAction;
import app.tuxguitar.audio.action.TGSetPluginParameterAction;
import app.tuxguitar.audio.action.TGSetPluginStateAction;
import app.tuxguitar.editor.undo.TGUndoableActionController;
import app.tuxguitar.editor.undo.impl.channel.TGUndoableModifyChannelController;
import app.tuxguitar.editor.undo.impl.channel.TGUndoablePluginSettingsController;

/**
 * How a change of a channel's sound chain is undone, by its action: one undo step of the channel, only when the change
 * was made (a refused change is no step). A change of the settings of a plugin already in the chain (its state kept
 * from its window: a profile loaded, a knob turned, a preset; the default instrument kept in the song by such a change;
 * a parameter set; an effect bypassed) is a step of plugin settings, which changes no note: an interleaved practice
 * session goes on through it (TGPracticeEdits). The app and the spec's world map the actions by it.
 */
public final class TGSoundChainUndo {

	// the actions that change a plugin's settings
	private static final Set<String> PLUGIN_SETTINGS = Set.of(TGSetPluginStateAction.NAME, TGKeepDefaultInstrumentAction.NAME, TGSetPluginParameterAction.NAME,
		TGSetEffectEnabledAction.NAME);

	private TGSoundChainUndo() {
	}

	// the controller of the action's undo step
	public static TGUndoableActionController controller(String action) {
		return new TGUndoableOnSuccess(PLUGIN_SETTINGS.contains(action) ? new TGUndoablePluginSettingsController() : new TGUndoableModifyChannelController());
	}
}
