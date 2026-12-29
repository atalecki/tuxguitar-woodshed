package app.tuxguitar.audio;

import java.util.function.Consumer;

import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.configuration.TGConfigManager;

/**
 * TuxGuitar audio's settings, one file many settings share: whoever keeps some reads the file again and saves it in one
 * go, one at a time, so none kept meanwhile (on scoring's thread, say) is lost.
 */
public final class TGAudioConfig {

	private TGAudioConfig() {
	}

	// as they are now
	public static synchronized TGConfigManager read(TGContext context) {
		return new TGConfigManager(context, TGLiveAudio.MODULE);
	}

	// what is written is kept at once, the others as they are
	public static synchronized void keep(TGContext context, Consumer<TGConfigManager> written) {
		TGConfigManager config = read(context);
		written.accept(config);
		config.save();
	}
}
