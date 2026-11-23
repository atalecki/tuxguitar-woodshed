package app.tuxguitar.audio.scoring;

import java.net.MalformedURLException;
import java.net.URL;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The files the note detector is made of, pinned (the README's "pinned files"): ONNX Runtime's jar and Basic Pitch's
 * model. TuxGuitar's are PRODUCTION: ONNX Runtime 1.23.2 from Maven Central (the last whose jar holds macOS on Intel
 * beside Windows, Linux and macOS on arm), and nmp.onnx (ICASSP 2022) from Spotify's basic-pitch at tag v0.4.0.
 * Immutable.
 */
public final class TGDetectorPins {

	public static final TGDetectorPins PRODUCTION = new TGDetectorPins(
		new TGPinnedFile("onnxruntime-1.23.2.jar", url("https://repo1.maven.org/maven2/com/microsoft/onnxruntime/onnxruntime/1.23.2/onnxruntime-1.23.2.jar"),
			75255976L, "e0ab4a1af57d2da09097202f2dfd691e390c82e81183314788ccde4cf7c3cc38"),
		new TGPinnedFile("nmp.onnx", url("https://raw.githubusercontent.com/spotify/basic-pitch/v0.4.0/basic_pitch/saved_models/icassp_2022/nmp.onnx"),
			230444L, "2c3c1d144bfa61ad236e92e169c13535c880469a12a047d4e73451f2c059a0ec"));

	private static final double MEGABYTE = 1024 * 1024;

	private final TGPinnedFile runtime;
	private final TGPinnedFile model;

	public TGDetectorPins(TGPinnedFile runtime, TGPinnedFile model) {
		this.runtime = runtime;
		this.model = model;
	}

	// ONNX Runtime's jar
	public TGPinnedFile getRuntime() {
		return this.runtime;
	}

	// Basic Pitch's model
	public TGPinnedFile getModel() {
		return this.model;
	}

	// both, in the order they are downloaded
	public List<TGPinnedFile> files() {
		return Arrays.asList(this.runtime, this.model);
	}

	// their size in all, in MB of 1048576 bytes to one decimal, as the offer reads it
	public String megabytes() {
		return String.format(Locale.ROOT, "%.1f", (this.runtime.getSize() + this.model.getSize()) / MEGABYTE);
	}

	static URL url(String address) {
		try {
			return new URL(address);
		} catch (MalformedURLException e) {
			throw new IllegalArgumentException(address, e);
		}
	}
}
