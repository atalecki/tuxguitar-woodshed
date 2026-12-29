package app.tuxguitar.audio.ui;

import app.tuxguitar.audio.TGAudioConfig;
import app.tuxguitar.audio.TGEditorFrames;
import app.tuxguitar.util.TGContext;

/**
 * Where each plugin's editor window of its own was last left, kept in TuxGuitar audio's config at once, by the plugin's
 * class id. Glue only.
 */
final class TGConfigEditorFrames implements TGEditorFrames {

	private static final String KEY = "editor-frame.";

	private final TGContext context;

	TGConfigEditorFrames(TGContext context) {
		this.context = context;
	}

	public String get(String classId) {
		return TGAudioConfig.read(this.context).getStringValue(KEY + classId, null);
	}

	public void put(String classId, String frame) {
		TGAudioConfig.keep(this.context, config -> config.setValue(KEY + classId, frame));
	}
}
