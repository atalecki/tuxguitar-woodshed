package app.tuxguitar.audio.scoring;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The note detector as TuxGuitar loads it: ONNX Runtime's jar and TuxGuitar's detector code (TuxGuitar-audio-detector-
 * basicpitch, a jar or a folder of classes, never on the app's class path) in a class loader of their own whose parent
 * is this module's, so ONNX Runtime's classes come only from the downloaded jar and the detector's TGNoteDetector is
 * this module's. The detector, TGBasicPitchDetector, is made from the model's bytes. A class loader is made once per
 * runtime jar and code, and kept: ONNX Runtime loads its native libraries once per class loader.
 */
public final class TGDetectorClassLoading implements TGDetectorLoading {

	static final String DETECTOR = "app.tuxguitar.audio.detector.basicpitch.TGBasicPitchDetector";

	private static final Map<List<String>, ClassLoader> LOADERS = new ConcurrentHashMap<List<String>, ClassLoader>();

	private final Path code;

	public TGDetectorClassLoading(Path code) {
		this.code = code;
	}

	public TGNoteDetector load(Path runtime, Path model) throws TGScoringRefusal {
		try {
			ClassLoader loader = LOADERS.computeIfAbsent(Arrays.asList(runtime.toString(), this.code.toString()), TGDetectorClassLoading::loader);
			return (TGNoteDetector) Class.forName(DETECTOR, true, loader).getConstructor(byte[].class).newInstance((Object) Files.readAllBytes(model));
		} catch (IOException | ReflectiveOperationException | LinkageError | RuntimeException failed) {
			throw TGScoringRefusal.of(TGScoringRefusal.NOT_LOADED, String.valueOf(failed));
		}
	}

	// a class loader was made with the runtime jar in this run (whether or not the detector loaded)
	public boolean holds(Path runtime) {
		return LOADERS.keySet().stream().anyMatch(paths -> paths.get(0).equals(runtime.toString()));
	}

	private static ClassLoader loader(List<String> paths) {
		URL[] urls = new URL[paths.size()];
		for (int index = 0; index < urls.length; index++) {
			urls[index] = url(Paths.get(paths.get(index)));
		}
		return new URLClassLoader(urls, TGNoteDetector.class.getClassLoader());
	}

	private static URL url(Path path) {
		try {
			return path.toUri().toURL();
		} catch (java.net.MalformedURLException never) {
			// a file's URI always makes a URL
			throw new IllegalStateException(never);
		}
	}
}
