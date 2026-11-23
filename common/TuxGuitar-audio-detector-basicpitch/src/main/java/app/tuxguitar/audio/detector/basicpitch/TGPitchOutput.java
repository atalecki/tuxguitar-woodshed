package app.tuxguitar.audio.detector.basicpitch;

/**
 * What Basic Pitch's model says of audio, frame by frame (frames × bins): its note frames and onsets, one bin per MIDI
 * note from 21 (88), and its pitch contour, three bins per semitone from 27.5 Hz (264). Its arrays are its own.
 */
final class TGPitchOutput {

	final float[][] frames;
	final float[][] onsets;
	final float[][] contours;

	TGPitchOutput(float[][] frames, float[][] onsets, float[][] contours) {
		this.frames = frames;
		this.onsets = onsets;
		this.contours = contours;
	}
}
