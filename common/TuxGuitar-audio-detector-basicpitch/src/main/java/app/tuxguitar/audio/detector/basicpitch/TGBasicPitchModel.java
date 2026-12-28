package app.tuxguitar.audio.detector.basicpitch;

/**
 * Basic Pitch's model: what it says of one window of audio (TGBasicPitchWindows.WINDOW samples, mono, 22050 Hz), for
 * each of the window's TGBasicPitchWindows.WINDOW_FRAMES frames.
 */
interface TGBasicPitchModel {

	TGPitchOutput predict(float[] window);
}
