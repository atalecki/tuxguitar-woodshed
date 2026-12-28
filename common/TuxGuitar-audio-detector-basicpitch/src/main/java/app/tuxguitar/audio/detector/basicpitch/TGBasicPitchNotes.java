/*
 * Ported to Java from Spotify's Basic Pitch, basic_pitch/note_creation.py (model_output_to_notes,
 * output_to_notes_polyphonic, get_infered_onsets, get_pitch_bends, midi_pitch_to_contour_bin, model_frames_to_time) and
 * the defaults of basic_pitch/inference.py's predict, at tag v0.4.0 (https://github.com/spotify/basic-pitch).
 * Copyright 2022 Spotify AB. Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file
 * except in compliance with the License. You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0. Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND,
 * either express or implied. See the License for the specific language governing permissions and limitations under
 * the License.
 *
 * Changed by TuxGuitar: translated from Python, NumPy and SciPy to Java; only predict's defaults (onset threshold 0.5,
 * frame threshold 0.3, notes of more than 11 frames, onsets inferred, the melodia trick, no frequency limits, pitch
 * bends); a note is given as TuxGuitar's TGPlayedNote (its start and end in seconds, its pitch each frame in cents:
 * the MIDI note's plus its pitch bend in thirds of a semitone, less one third: measured a third sharp; its loudness
 * Basic Pitch's amplitude, a contour note), not as MIDI; no MIDI file or sonification.
 */
package app.tuxguitar.audio.detector.basicpitch;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import app.tuxguitar.audio.scoring.TGPlayedNote;

/**
 * Basic Pitch's note creation from what the model says of each frame: onsets (where a note starts) and frames (where
 * one sounds), per MIDI note from 21 (A0) to 108, and the pitch contour, in thirds of a semitone. A note starts at an
 * onset that peaks at 0.5 or more (onsets inferred from frames rising sharply count too), latest first, and lasts while
 * its frames stay at 0.3 or more (a dip shorter than 11 frames does not end it); then the melodia trick makes notes of
 * the strongest frames left, both ways from each; a note of 11 frames or fewer is dropped, and each note found clears
 * its frames and its neighbours' (a semitone either side). Each frame of a note has the pitch the contour peaks at near
 * it (within 25 thirds of a semitone, weighted by a Gaussian of 5), less one third of a semitone (the contour reads a
 * third sharp, measured on sines and plucked strings); its loudness is its frames' mean activation (Basic Pitch's
 * amplitude). Frame n is at n × 256 ÷ 22050 s, less 10.3 ms for
 * each whole window of 172 frames before it (Basic Pitch's model_frames_to_time).
 */
final class TGBasicPitchNotes {

	static final float ONSET_THRESHOLD = 0.5f;
	static final float FRAME_THRESHOLD = 0.3f;
	// minimum_note_length 127.70 ms, round(127.70 / 1000 × 22050 / 256) frames
	static final int MINIMUM_FRAMES = 11;
	static final int ENERGY_TOLERANCE = 11;
	static final int MIDI_OFFSET = 21;
	static final int NOTES = 88;
	static final int CONTOUR_BINS = 264;
	static final int BEND_REACH = 25;
	// the contour's steps the bends are read sharp by
	static final int CONTOUR_SHARP = 1;
	// the window's offset model_frames_to_time takes away for each window of frames, with Basic Pitch's own 1.8 ms
	static final double WINDOW_OFFSET = (TGBasicPitchWindows.FFT_HOP / (double) TGBasicPitchWindows.SAMPLE_RATE)
		* (TGBasicPitchWindows.WINDOW_FRAMES - TGBasicPitchWindows.WINDOW / (double) TGBasicPitchWindows.FFT_HOP) + 0.0018;
	private static final double[] GAUSSIAN = gaussian();

	/** A note found: its first frame, the frame after its last, its MIDI note. */
	static final class Event {
		final int start;
		final int end;
		final int pitch;

		Event(int start, int end, int pitch) {
			this.start = start;
			this.end = end;
			this.pitch = pitch;
		}
	}

	private final float[][] frames;
	private final float[][] remaining;
	private final int count;

	private TGBasicPitchNotes(float[][] frames) {
		this.frames = frames;
		this.count = frames.length;
		this.remaining = new float[this.count][];
		for (int frame = 0; frame < this.count; frame++) {
			this.remaining[frame] = frames[frame].clone();
		}
	}

	// the notes the model's output holds, in the order they start
	static List<TGPlayedNote> notes(TGPitchOutput output) {
		List<TGPlayedNote> notes = new ArrayList<TGPlayedNote>();
		for (Event event : events(output.frames, output.onsets)) {
			notes.add(new TGPlayedNote(time(event.start), time(event.end), cents(output.contours, event), amplitude(output.frames, event), true));
		}
		notes.sort(Comparator.comparingDouble(TGPlayedNote::getStart));
		return notes;
	}

	// output_to_notes_polyphonic: from the onsets, latest first, then by the melodia trick
	static List<Event> events(float[][] frames, float[][] onsets) {
		TGBasicPitchNotes notes = new TGBasicPitchNotes(frames);
		List<Event> events = new ArrayList<Event>();
		for (int[] onset : peaks(inferredOnsets(onsets, frames))) {
			notes.fromOnset(onset[0], onset[1], events);
		}
		notes.melodia(events);
		return events;
	}

	// get_infered_onsets: each the larger of the onset and how sharply the frames rose over the last two frames (the
	// smaller rise of the two, none in the first two frames), rises scaled so the largest is the largest onset
	static float[][] inferredOnsets(float[][] onsets, float[][] frames) {
		float[][] rises = new float[frames.length][NOTES];
		float most = 0;
		for (int frame = 2; frame < frames.length; frame++) {
			for (int note = 0; note < NOTES; note++) {
				rises[frame][note] = Math.max(0, Math.min(frames[frame][note] - frames[frame - 1][note], frames[frame][note] - frames[frame - 2][note]));
				most = Math.max(most, rises[frame][note]);
			}
		}
		return larger(onsets, rises, largest(onsets) / most);
	}

	private static float[][] larger(float[][] onsets, float[][] rises, float scale) {
		float[][] larger = new float[onsets.length][NOTES];
		for (int frame = 0; frame < onsets.length; frame++) {
			for (int note = 0; note < NOTES; note++) {
				larger[frame][note] = Math.max(onsets[frame][note], rises[frame][note] * scale);
			}
		}
		return larger;
	}

	static float largest(float[][] values) {
		float largest = Float.NEGATIVE_INFINITY;
		for (float[] row : values) {
			for (float value : row) {
				largest = Math.max(largest, value);
			}
		}
		return largest;
	}

	// the onsets that peak in time (above the frame before and after) at the threshold or more, as {frame, note}: the
	// latest first, of one frame the highest note first
	static List<int[]> peaks(float[][] onsets) {
		List<int[]> peaks = new ArrayList<int[]>();
		for (int frame = onsets.length - 2; frame > 0; frame--) {
			for (int note = NOTES - 1; note >= 0; note--) {
				addPeak(onsets, frame, note, peaks);
			}
		}
		return peaks;
	}

	private static void addPeak(float[][] onsets, int frame, int note, List<int[]> peaks) {
		float onset = onsets[frame][note];
		if (onset > onsets[frame - 1][note] && onset > onsets[frame + 1][note] && onset >= ONSET_THRESHOLD) {
			peaks.add(new int[] {frame, note});
		}
	}

	// a note from the onset at the frame, while its frames stay on; kept when long enough. Basic Pitch goes forward from
	// the frame after the onset; from the onset's own frame ends the same (an onset frame that is off is followed by
	// one that is on, which counts again from 0, or the note is too short either way)
	private void fromOnset(int start, int note, List<Event> events) {
		int end = this.forward(start, note, false);
		this.keep(start, end, note, events);
	}

	// the frame after the last one on, going forward from the frame given (an end: a dip of ENERGY_TOLERANCE frames, or
	// the frame before the last); clearing what it passes when told to
	private int forward(int from, int note, boolean clearing) {
		int frame = from;
		int off = 0;
		for (; frame < this.count - 1 && off < ENERGY_TOLERANCE; frame++) {
			off = (this.remaining[frame][note] < FRAME_THRESHOLD ? off + 1 : 0);
			this.clearIf(clearing, frame, note);
		}
		return frame - off;
	}

	// the first frame on, going back from the frame given (a start: a dip of ENERGY_TOLERANCE frames, or frame 1),
	// clearing what it passes
	private int backward(int from, int note) {
		int frame = from;
		int off = 0;
		for (; frame > 0 && off < ENERGY_TOLERANCE; frame--) {
			off = (this.remaining[frame][note] < FRAME_THRESHOLD ? off + 1 : 0);
			this.clearIf(true, frame, note);
		}
		return frame + 1 + off;
	}

	private void clearIf(boolean clearing, int frame, int note) {
		if (clearing) {
			this.clear(frame, frame + 1, note);
		}
	}

	// a note from its first frame to the frame after its last, kept when longer than MINIMUM_FRAMES (its frames and
	// its neighbours' cleared)
	private void keep(int start, int end, int note, List<Event> events) {
		if (end - start > MINIMUM_FRAMES) {
			this.clear(start, end, note);
			events.add(new Event(start, end, note + MIDI_OFFSET));
		}
	}

	// the frames of the note and of the notes a semitone either side, from a frame to before another
	private void clear(int from, int to, int note) {
		for (int frame = from; frame < to; frame++) {
			for (int near = Math.max(0, note - 1); near <= Math.min(NOTES - 1, note + 1); near++) {
				this.remaining[frame][near] = 0;
			}
		}
	}

	// the melodia trick: while a frame left is on, a note through the strongest one (the earliest of equals, the
	// lowest note of a frame), both ways while its frames stay on; kept when long enough
	private void melodia(List<Event> events) {
		for (int[] strongest = this.strongest(); this.remaining[strongest[0]][strongest[1]] > FRAME_THRESHOLD; strongest = this.strongest()) {
			int note = strongest[1];
			this.remaining[strongest[0]][note] = 0;
			int end = this.forward(strongest[0] + 1, note, true) - 1;
			int start = this.backward(strongest[0] - 1, note);
			this.keepFound(start, end, note, events);
		}
	}

	// a note the melodia trick found, already cleared: kept when longer than MINIMUM_FRAMES
	private void keepFound(int start, int end, int note, List<Event> events) {
		if (end - start > MINIMUM_FRAMES) {
			events.add(new Event(start, end, note + MIDI_OFFSET));
		}
	}

	// the frame and note of the strongest frame left: the first of equals, frame by frame
	private int[] strongest() {
		int[] strongest = {0, 0};
		for (int frame = 0; frame < this.count; frame++) {
			for (int note = 0; note < NOTES; note++) {
				strongest = (this.remaining[frame][note] > this.remaining[strongest[0]][strongest[1]] ? new int[] {frame, note} : strongest);
			}
		}
		return strongest;
	}

	// model_frames_to_time
	static double time(int frame) {
		return frame * TGBasicPitchWindows.FFT_HOP / (double) TGBasicPitchWindows.SAMPLE_RATE - WINDOW_OFFSET * (frame / TGBasicPitchWindows.WINDOW_FRAMES);
	}

	// get_pitch_bends: the note's pitch each frame, in cents (A4 = 6900)
	static double[] cents(float[][] contours, Event event) {
		double[] cents = new double[event.end - event.start];
		for (int frame = event.start; frame < event.end; frame++) {
			cents[frame - event.start] = 100.0 * event.pitch + 100.0 / 3 * (bend(contours[frame], event.pitch) - CONTOUR_SHARP);
		}
		return cents;
	}

	// Basic Pitch's amplitude: the mean of the note's frames
	static float amplitude(float[][] frames, Event event) {
		float sum = 0;
		for (int frame = event.start; frame < event.end; frame++) {
			sum += frames[frame][event.pitch - MIDI_OFFSET];
		}
		return sum / (event.end - event.start);
	}

	// in thirds of a semitone from the note: where the contour peaks within reach of it, weighted (the first of equals)
	static int bend(float[] contour, int pitch) {
		int centre = 3 * (pitch - MIDI_OFFSET);
		int best = Math.max(0, centre - BEND_REACH);
		for (int bin = best; bin < Math.min(CONTOUR_BINS, centre + BEND_REACH + 1); bin++) {
			best = (weighted(contour, bin, centre) > weighted(contour, best, centre) ? bin : best);
		}
		return best - centre;
	}

	private static double weighted(float[] contour, int bin, int centre) {
		return contour[bin] * GAUSSIAN[bin - centre + BEND_REACH];
	}

	// scipy.signal.windows.gaussian(51, std=5)
	private static double[] gaussian() {
		double[] gaussian = new double[2 * BEND_REACH + 1];
		for (int index = 0; index < gaussian.length; index++) {
			double n = (index - BEND_REACH) / 5.0;
			gaussian[index] = Math.exp(-0.5 * n * n);
		}
		return gaussian;
	}
}
