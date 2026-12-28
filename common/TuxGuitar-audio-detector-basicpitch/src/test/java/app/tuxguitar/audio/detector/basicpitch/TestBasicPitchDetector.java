package app.tuxguitar.audio.detector.basicpitch;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import app.tuxguitar.audio.scoring.TGPlayedNote;

/**
 * The detector with a stand-in model that hears, in each window, A4 (MIDI 69) wherever the window's samples are not
 * silent, with an onset where they start: what it is given, how often, and the notes it reports.
 */
public class TestBasicPitchDetector {

	private final List<String> heard = new ArrayList<String>();

	// a frame (256 samples, centred on frame × 256) is on when the sample at its centre is above 0.1, its onset where
	// the frame before is off; the contour peaks at A4 throughout
	private TGPitchOutput hear(float[] window) {
		heard.add(window.length + " samples");
		float[][] frames = new float[TGBasicPitchWindows.WINDOW_FRAMES][TGBasicPitchNotes.NOTES];
		float[][] onsets = new float[TGBasicPitchWindows.WINDOW_FRAMES][TGBasicPitchNotes.NOTES];
		float[][] contours = new float[TGBasicPitchWindows.WINDOW_FRAMES][TGBasicPitchNotes.CONTOUR_BINS];
		for (int frame = 1; frame < TGBasicPitchWindows.WINDOW_FRAMES; frame++) {
			frames[frame][48] = level(window[Math.min(frame * 256, window.length - 1)]);
			onsets[frame][48] = Math.max(0, frames[frame][48] - frames[frame - 1][48]);
			contours[frame][3 * 48 + 1] = 1;
		}
		return new TGPitchOutput(frames, onsets, contours);
	}

	private static float level(float sample) {
		return (sample > 0.1f ? 0.9f : 0);
	}

	@Test
	public void theTakeIsResampledCutIntoWindowsHeardAndItsNotesMade() {
		float[] take = new float[44100 * 3];
		for (int sample = 44100; sample < 44100 * 2; sample++) {
			take[sample] = 0.5f;
		}
		List<TGPlayedNote> notes = new TGBasicPitchDetector(this::hear).detect(take, 44100);
		assertEquals("43844 samples, 43844 samples", String.join(", ", heard));
		assertEquals("1 note: 1.0 to 2.0 s, 6900", notes.size() + " note: " + notes.stream()
			.map(note -> String.format(java.util.Locale.ROOT, "%.1f to %.1f s, %.0f", note.getStart(), note.getEnd(), note.getPitch())).collect(Collectors.joining()));
	}

	@Test
	public void itTellsHowFarItHasHeardAfterEachWindow() {
		List<Double> told = new ArrayList<Double>();
		new TGBasicPitchDetector(this::hear).detect(new float[44100 * 3], 44100, told::add);
		assertEquals(java.util.Arrays.asList(0.5, 1.0), told);
	}
}
