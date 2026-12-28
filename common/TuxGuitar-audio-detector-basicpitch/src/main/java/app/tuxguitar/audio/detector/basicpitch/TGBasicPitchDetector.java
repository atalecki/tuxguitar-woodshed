package app.tuxguitar.audio.detector.basicpitch;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleConsumer;

import ai.onnxruntime.OrtException;
import app.tuxguitar.audio.scoring.TGNoteDetector;
import app.tuxguitar.audio.scoring.TGPlayedNote;

/**
 * The note detector of TuxGuitar: Spotify's Basic Pitch. The take (mono) is resampled to 22050 Hz, cut into Basic
 * Pitch's windows, each heard by the model, the outputs unwrapped into one, and its notes made as Basic Pitch makes them.
 * Made by tuxguitar-audio's TGDetectorClassLoading from the model's bytes, in a class loader of its own with ONNX
 * Runtime.
 */
public final class TGBasicPitchDetector implements TGNoteDetector {

	private final TGBasicPitchModel model;

	public TGBasicPitchDetector(byte[] model) throws OrtException {
		this(new TGOnnxModel(model));
	}

	TGBasicPitchDetector(TGBasicPitchModel model) {
		this.model = model;
	}

	public List<TGPlayedNote> detect(float[] samples, int sampleRate) {
		return this.detect(samples, sampleRate, heard -> {
		});
	}

	// as detect, telling after each window how far it has heard: the windows heard of all of them
	public List<TGPlayedNote> detect(float[] samples, int sampleRate, DoubleConsumer heard) {
		float[] audio = TGResampler.resample(samples, sampleRate, TGBasicPitchWindows.SAMPLE_RATE);
		List<float[][]> frames = new ArrayList<float[][]>();
		List<float[][]> onsets = new ArrayList<float[][]>();
		List<float[][]> contours = new ArrayList<float[][]>();
		List<float[]> windows = TGBasicPitchWindows.windows(audio);
		for (float[] window : windows) {
			TGPitchOutput output = this.model.predict(window);
			frames.add(output.frames);
			onsets.add(output.onsets);
			contours.add(output.contours);
			heard.accept(frames.size() / (double) windows.size());
		}
		return TGBasicPitchNotes.notes(new TGPitchOutput(TGBasicPitchWindows.unwrap(frames, audio.length), TGBasicPitchWindows.unwrap(onsets, audio.length),
			TGBasicPitchWindows.unwrap(contours, audio.length)));
	}
}
