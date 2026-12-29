import java.util.concurrent.Callable;

import app.tuxguitar.app.TGMainSingleton;
import app.tuxguitar.app.TuxGuitar;
import app.tuxguitar.app.util.TGClassLoader;

/**
 * Starts TuxGuitar, runs the checks in it once it has started, and ends with 0 when all pass, else 1. The checks are
 * loaded beside the plugins (from the folders given), as they use the plugins' classes.
 */
public final class LaunchChecks {

	public static void main(String[] folders) {
		Thread checks = new Thread(() -> Runtime.getRuntime().halt(run(folders)));
		checks.setDaemon(true);
		checks.start();
		TGMainSingleton.main(new String[0]);
	}

	private static int run(String[] folders) {
		try {
			awaitStart();
			TGClassLoader loader = TGClassLoader.getInstance(TuxGuitar.getInstance().getContext());
			for (String folder : folders) {
				loader.addPath(folder);
			}
			Object checks = loader.loadClass("app.tuxguitar.audio.AudioDeviceChecks").getDeclaredConstructor().newInstance();
			return (Boolean.TRUE.equals(((Callable<?>) checks).call()) ? 0 : 1);
		} catch (Exception | LinkageError e) {
			e.printStackTrace();
			return 1;
		}
	}

	private static void awaitStart() throws InterruptedException {
		while (!TuxGuitar.getInstance().isInitialized()) {
			Thread.sleep(100);
		}
		// what the start still has queued on the UI thread
		Thread.sleep(1000);
	}
}
