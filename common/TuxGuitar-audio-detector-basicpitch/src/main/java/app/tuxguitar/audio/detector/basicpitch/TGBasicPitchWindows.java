/*
 * Ported to Java from Spotify's Basic Pitch, basic_pitch/inference.py (window_audio_file, get_audio_input,
 * unwrap_output, run_inference) and basic_pitch/constants.py, at tag v0.4.0 (https://github.com/spotify/basic-pitch).
 * Copyright 2022 Spotify AB. Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file
 * except in compliance with the License. You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0. Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND,
 * either express or implied. See the License for the specific language governing permissions and limitations under
 * the License.
 *
 * Changed by TuxGuitar: translated from Python and NumPy to Java; the audio is given already mono at 22050 Hz (not read
 * from a file); the windows are made and the model's outputs unwrapped one array at a time; no debug file.
 */
package app.tuxguitar.audio.detector.basicpitch;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Basic Pitch's windows: the audio (mono, 22050 Hz) with half the overlap of silence before it, cut into windows of
 * 43844 samples (2 s less one hop) every 36164 samples (each window overlaps the next by 30 frames of 256 samples), the
 * last padded with silence; the model hears each window; of its 172 frames, the first and last 15 (the overlap) are
 * dropped, the rest of each window joined in order and cut to the audio's own length in frames.
 */
final class TGBasicPitchWindows {

	static final int SAMPLE_RATE = 22050;
	static final int FFT_HOP = 256;
	// ANNOTATIONS_FPS: frames a second, as Basic Pitch counts them (22050 // 256)
	static final int FRAMES_PER_SECOND = SAMPLE_RATE / FFT_HOP;
	// ANNOT_N_FRAMES: the frames of a window
	static final int WINDOW_FRAMES = FRAMES_PER_SECOND * 2;
	// AUDIO_N_SAMPLES
	static final int WINDOW = SAMPLE_RATE * 2 - FFT_HOP;
	static final int OVERLAPPING_FRAMES = 30;
	static final int OVERLAP = OVERLAPPING_FRAMES * FFT_HOP;
	static final int HOP = WINDOW - OVERLAP;

	private TGBasicPitchWindows() {
	}

	// the windows the model hears
	static List<float[]> windows(float[] audio) {
		int padded = audio.length + OVERLAP / 2;
		List<float[]> windows = new ArrayList<float[]>();
		for (int start = 0; start < padded; start += HOP) {
			windows.add(window(audio, start - OVERLAP / 2));
		}
		return windows;
	}

	// the window from the audio's sample given (before it, and past its end: silence)
	private static float[] window(float[] audio, int from) {
		float[] window = new float[WINDOW];
		int first = Math.max(0, -from);
		int count = Math.min(WINDOW, audio.length - from) - first;
		System.arraycopy(audio, from + first, window, first, count);
		return window;
	}

	// what the model said of each window (frames × bins), unwrapped: each window without the 15 frames at either end,
	// in order, cut to the frames of the audio's length (floor(samples × 86 ÷ 22050))
	static float[][] unwrap(List<float[][]> windows, int samples) {
		int dropped = OVERLAPPING_FRAMES / 2;
		List<float[]> frames = new ArrayList<float[]>();
		for (float[][] window : windows) {
			frames.addAll(Arrays.asList(window).subList(dropped, window.length - dropped));
		}
		int length = (int) Math.floor(samples * ((double) FRAMES_PER_SECOND / SAMPLE_RATE));
		return frames.subList(0, length).toArray(new float[0][]);
	}
}
