package app.tuxguitar.app.view.toolbar.main;

import java.util.Optional;

import app.tuxguitar.app.system.icons.TGIconManager;
import app.tuxguitar.app.tools.custom.TGCustomTool;
import app.tuxguitar.app.tools.custom.TGCustomToolManager;
import app.tuxguitar.util.TGContext;

/**
 * The Record button beside Play: the audio plugin's Tools > Record (greyed out without that plugin). While it records
 * the button is red and stops the recording.
 */
class TGRecordItemUpdater extends TGMainToolBarItemUpdater {

	// the action of the audio plugin's item (named by its message key, as every Tools item is)
	static final String ACTION = "audio.record";

	private static Optional<TGCustomTool> tool() {
		return TGCustomToolManager.instance().find(ACTION);
	}

	private static boolean isRecording() {
		return tool().filter(TGCustomTool::isActive).isPresent();
	}

	@Override
	public boolean enabled(TGContext context, boolean isRunning) {
		return tool().filter(tool -> tool.isEnabled() || tool.isActive()).isPresent();
	}

	@Override
	public String getIconName(TGContext context, boolean isRunning) {
		return (isRecording() ? TGIconManager.TRANSPORT_ICON_RECORDING : TGIconManager.TRANSPORT_ICON_RECORD);
	}

	@Override
	public String getText(TGContext context, boolean isRunning) {
		return (isRecording() ? "transport.record.stop" : "transport.record");
	}
}
