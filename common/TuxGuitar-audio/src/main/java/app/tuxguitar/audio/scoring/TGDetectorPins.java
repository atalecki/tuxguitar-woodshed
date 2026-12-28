package app.tuxguitar.audio.scoring;

import java.net.MalformedURLException;
import java.net.URL;
import java.util.Arrays;
import java.util.List;

/**
 * The files the note detector is made of, pinned (the README's "pinned files"): ONNX Runtime's jar and Basic Pitch's
 * model. TuxGuitar's are PRODUCTION: ONNX Runtime 1.31.1 from Maven Central (its jar holds Windows x64, Linux x64 and
 * arm64, macOS arm64: see TGComputer), and nmp.onnx (ICASSP 2022) from Spotify's basic-pitch at tag v0.4.0.
 * Immutable.
 */
public final class TGDetectorPins {

	public static final TGDetectorPins PRODUCTION = new TGDetectorPins(
		new TGPinnedFile("onnxruntime-1.31.1.jar", url("https://repo1.maven.org/maven2/com/microsoft/onnxruntime/onnxruntime/1.31.1/onnxruntime-1.31.1.jar"),
			50942631L, "854b4fae9b5202371eb8cd978d2e872eafb75664ef2db2f3c91f2b095b518b62"),
		new TGPinnedFile("nmp.onnx", url("https://raw.githubusercontent.com/spotify/basic-pitch/v0.4.0/basic_pitch/saved_models/icassp_2022/nmp.onnx"),
			230444L, "2c3c1d144bfa61ad236e92e169c13535c880469a12a047d4e73451f2c059a0ec"));

	static final double MEGABYTE = 1024 * 1024;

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
		return TGDownloadWatch.megabytes(this.bytes());
	}

	// the size of the download: every pinned file's
	public long bytes() {
		return this.runtime.getSize() + this.model.getSize();
	}

	static URL url(String address) {
		try {
			return new URL(address);
		} catch (MalformedURLException e) {
			throw new IllegalArgumentException(address, e);
		}
	}
}
