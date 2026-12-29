import java.util.concurrent.Callable;

import app.tuxguitar.app.TGMainSingleton;
import app.tuxguitar.app.TuxGuitar;
import app.tuxguitar.app.util.TGClassLoader;

/**
 * Starts TuxGuitar, runs the checks in it once it has started, and ends with 0 when all pass, else 1. The checks are
 * loaded beside the plugins (from the folders given), as they use the plugins' classes. TuxGuitar ending before them, its
 * window closed say, is 1 too.
 */
public final class LaunchChecks {

	public static void main(String[] folders) {
		// not run when the checks end: they halt
		Runtime.getRuntime().addShutdownHook(new Thread(LaunchChecks::endUnchecked));
		Thread checks = new Thread(() -> Runtime.getRuntime().halt(run(folders)));
		checks.setDaemon(true);
		checks.start();
		TGMainSingleton.main(new String[0]);
	}

	private static void endUnchecked() {
		System.err.println("TuxGuitar ended before the checks did.");
		Runtime.getRuntime().halt(1);
	}

	private static int run(String[] folders) {
		try {
			awaitStart();
			return check(load(folders));
		} catch (Exception | LinkageError e) {
			e.printStackTrace();
			return 1;
		}
	}

	private static int check(Callable<?> checks) throws Exception {
		return (Boolean.TRUE.equals(checks.call()) ? 0 : 1);
	}

	private static Callable<?> load(String[] folders) throws Exception {
		TGClassLoader loader = TGClassLoader.getInstance(TuxGuitar.getInstance().getContext());
		for (String folder : folders) {
			loader.addPath(folder);
		}
		return (Callable<?>) loader.loadClass("app.tuxguitar.audio.AudioDeviceChecks").getDeclaredConstructor().newInstance();
	}

	private static void awaitStart() throws InterruptedException {
		while (!TuxGuitar.getInstance().isInitialized()) {
			Thread.sleep(100);
		}
		// what the start still has queued on the UI thread
		Thread.sleep(1000);
	}
}
