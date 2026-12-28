package app.tuxguitar.audio.scoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

import javax.tools.ToolProvider;

import org.junit.jupiter.api.Test;

import app.tuxguitar.editor.TuxGuitarMessages;

/**
 * Loading the note detector in a class loader of its own: a stand-in runtime (a class in ai.onnxruntime) and a
 * stand-in detector code (TGBasicPitchDetector, which hears as many notes as the model has bytes, through the runtime),
 * compiled here into folders of their own, neither on the test's class path.
 */
public class TestDetectorClassLoading {

	{
		TuxGuitarMessages.speak(Map.of());
	}

	private final Path folder = Files.createTempDirectory("detector-code-");
	private final Path runtime = folder.resolve("runtime");
	private final Path code = folder.resolve("code");
	private final Path model = folder.resolve("nmp.onnx");

	public TestDetectorClassLoading() throws IOException {
		compile(runtime, "ai/onnxruntime/OrtStandIn.java", "package ai.onnxruntime; public class OrtStandIn { public static int notes(byte[] model) { return model.length; } }", runtime);
		compile(code, "app/tuxguitar/audio/detector/basicpitch/TGBasicPitchDetector.java", "package app.tuxguitar.audio.detector.basicpitch; "
			+ "import app.tuxguitar.audio.scoring.*; import java.util.*; "
			+ "public class TGBasicPitchDetector implements TGNoteDetector { private final int notes; "
			+ "public TGBasicPitchDetector(byte[] model) { this.notes = ai.onnxruntime.OrtStandIn.notes(model); } "
			+ "public List<TGPlayedNote> detect(float[] samples, int rate) { return Collections.nCopies(notes, new TGPlayedNote(0, 1, new double[] {6900})); } }", runtime);
		Files.write(model, new byte[3]);
	}

	// the source compiled into the folder, against this module's classes and the class path given
	private static void compile(Path into, String name, String source, Path classPath) throws IOException {
		Path file = into.resolve(name);
		Files.createDirectories(file.getParent());
		Files.write(file, source.getBytes(StandardCharsets.UTF_8));
		String audio = Paths.get(java.net.URI.create(TGNoteDetector.class.getProtectionDomain().getCodeSource().getLocation().toString())).toString();
		int compiled = ToolProvider.getSystemJavaCompiler().run(null, null, null, "-d", into.toString(), "-cp", audio + File.pathSeparator + classPath, file.toString());
		assertEquals(0, compiled, name);
	}

	@Test
	public void theDetectorIsMadeFromTheModelsBytesInAClassLoaderOfItsOwnThroughTheRuntime() throws TGScoringRefusal {
		TGNoteDetector detector = new TGDetectorClassLoading(code).load(runtime, model);
		assertEquals(3, detector.detect(new float[0], 44100).size());
		assertNotSame(TGNoteDetector.class.getClassLoader(), detector.getClass().getClassLoader());
		assertThrows(ClassNotFoundException.class, () -> Class.forName("ai.onnxruntime.OrtStandIn"));
		assertEquals(TGDetectorClassLoading.DETECTOR, detector.getClass().getName());
	}

	@Test
	public void theClassLoaderIsMadeOncePerRuntimeAndCode() throws TGScoringRefusal {
		TGNoteDetector first = new TGDetectorClassLoading(code).load(runtime, model);
		TGNoteDetector second = new TGDetectorClassLoading(code).load(runtime, model);
		assertNotSame(first, second);
		assertSame(first.getClass(), second.getClass());
	}

	@Test
	public void aRuntimeIsHeldOnceAClassLoaderWasMadeWithItEvenWhenLoadingFailed() {
		Path other = folder.resolve("other-runtime.jar");
		TGDetectorClassLoading loading = new TGDetectorClassLoading(folder.resolve("none"));
		assertFalse(loading.holds(other));
		assertThrows(TGScoringRefusal.class, () -> loading.load(other, model));
		assertTrue(loading.holds(other));
		assertFalse(loading.holds(folder.resolve("never-loaded.jar")));
	}

	@Test
	public void withoutTheDetectorCodeLoadingIsRefusedSayingWhy() {
		TGScoringRefusal refused = assertThrows(TGScoringRefusal.class, () -> new TGDetectorClassLoading(folder.resolve("none")).load(runtime, model));
		assertTrue(refused.getMessage().startsWith("The note detector could not be loaded: java.lang.ClassNotFoundException: " + TGDetectorClassLoading.DETECTOR), refused.getMessage());
	}

	@Test
	public void withoutTheModelLoadingIsRefusedSayingWhy() {
		TGScoringRefusal refused = assertThrows(TGScoringRefusal.class, () -> new TGDetectorClassLoading(code).load(runtime, folder.resolve("none.onnx")));
		assertTrue(refused.getMessage().startsWith("The note detector could not be loaded: java.nio.file.NoSuchFileException"), refused.getMessage());
	}
}
