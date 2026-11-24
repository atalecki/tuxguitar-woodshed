package app.tuxguitar.editor.undo.impl.channel;

import app.tuxguitar.util.TGContext;

/**
 * A change of the settings of a plugin already in a channel's sound chain (a profile loaded, a knob turned or a preset
 * chosen in its window, an effect bypassed, the default instrument kept in the song by such a change): it changes how
 * the channel sounds, no note. Undone and redone as any change of the channel.
 */
public class TGUndoablePluginSettings extends TGUndoableModifyChannel {

	TGUndoablePluginSettings(TGContext context, int channelId) {
		super(context, channelId);
	}
}
