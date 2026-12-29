package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.configuration.TGConfigManager;

/**
 * TuxGuitar audio's settings kept from several threads.
 */
class TestAudioConfig {

	private final TGContext context = new TGContext();

	TestAudioConfig() {
		KeptSettings.install(this.context);
	}

	// one setting is being kept while another thread keeps its own: long enough for that one to be done if it does not wait
	@Test
	void settingsKeptAtOnceOnTwoThreadsAreBothKept() throws InterruptedException {
		Thread other = new Thread(() -> TGAudioConfig.keep(this.context, config -> config.setValue("other", 2)));
		TGAudioConfig.keep(this.context, config -> {
			other.start();
			join(other, 300);
			config.setValue("one", 1);
		});
		other.join();
		TGConfigManager kept = TGAudioConfig.read(this.context);
		assertEquals("1 2", kept.getStringValue("one") + " " + kept.getStringValue("other"));
	}

	private static void join(Thread thread, long milliseconds) {
		try {
			thread.join(milliseconds);
		} catch (InterruptedException e) {
			throw new IllegalStateException(e);
		}
	}
}
