package app.tuxguitar.editor.undo.impl.channel;

import app.tuxguitar.util.TGContext;

/**
 * Undoes a change of a plugin's settings in a channel's sound chain (TGUndoablePluginSettings) as a change of the
 * channel.
 */
public class TGUndoablePluginSettingsController extends TGUndoableModifyChannelController {

	protected TGUndoableModifyChannel startUndo(TGContext context, int channelId) {
		return new TGUndoablePluginSettings(context, channelId).start();
	}
}
