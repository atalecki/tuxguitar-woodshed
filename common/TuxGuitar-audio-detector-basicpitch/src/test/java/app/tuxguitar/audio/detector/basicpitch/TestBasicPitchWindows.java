package app.tuxguitar.audio.detector.basicpitch;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Basic Pitch's windows and their unwrapping, on hand-made audio (each sample its own index plus one) and outputs (each
 * frame's value its window × 1000 plus its frame).
 */
public class TestBasicPitchWindows {

	private static float[] counting(int length) {
		float[] audio = new float[length];
		for (int index = 0; index < length; index++) {
			audio[index] = index + 1;
		}
		return audio;
	}

	private static List<float[][]> tagged(int windows, int frames) {
		List<float[][]> outputs = new ArrayList<float[][]>();
		for (int window = 0; window < windows; window++) {
			float[][] output = new float[frames][1];
			for (int frame = 0; frame < frames; frame++) {
				output[frame][0] = window * 1000 + frame;
			}
			outputs.add(output);
		}
		return outputs;
	}

	@Test
	public void theWindowsAreBasicPitchs() {
		assertEquals(43844, TGBasicPitchWindows.WINDOW);
		assertEquals(36164, TGBasicPitchWindows.HOP);
		assertEquals(7680, TGBasicPitchWindows.OVERLAP);
		assertEquals(172, TGBasicPitchWindows.WINDOW_FRAMES);
		assertEquals(86, TGBasicPitchWindows.FRAMES_PER_SECOND);
	}

	@Test
	public void shortAudioIsOneWindowAfterHalfTheOverlapOfSilencePaddedWithSilence() {
		List<float[]> windows = TGBasicPitchWindows.windows(counting(1000));
		assertEquals(1, windows.size());
		float[] window = windows.get(0);
		assertEquals(43844, window.length);
		assertEquals("0.0 1.0 1000.0 0.0", window[3839] + " " + window[3840] + " " + window[4839] + " " + window[4840]);
	}

	@Test
	public void longerAudioIsAWindowEveryHopTheLastPadded() {
		List<float[]> windows = TGBasicPitchWindows.windows(counting(80000));
		assertEquals(3, windows.size());
		assertEquals(32325.0f, windows.get(1)[0]);
		assertEquals(32325.0f + 43843, windows.get(1)[43843]);
		assertEquals(68489.0f, windows.get(2)[0]);
		assertEquals("80000.0 0.0", windows.get(2)[80000 - 68489] + " " + windows.get(2)[80000 - 68488]);
	}

	@Test
	public void audioThatFillsThePaddedWindowsExactlyNeedsNoMore() {
		assertEquals(1, TGBasicPitchWindows.windows(counting(36164 - 3840)).size());
		assertEquals(2, TGBasicPitchWindows.windows(counting(36164 - 3840 + 1)).size());
		assertEquals(1, TGBasicPitchWindows.windows(new float[0]).size());
	}

	@Test
	public void theOutputsAreJoinedWithoutTheirOverlapAndCutToTheAudiosLength() {
		float[][] unwrapped = TGBasicPitchWindows.unwrap(tagged(3, 172), 80000);
		assertEquals(312, unwrapped.length);
		assertArrayEquals(new float[] {15}, unwrapped[0]);
		assertArrayEquals(new float[] {156}, unwrapped[141]);
		assertArrayEquals(new float[] {1015}, unwrapped[142]);
		assertArrayEquals(new float[] {2042}, unwrapped[311]);
		assertEquals(Arrays.asList(), Arrays.asList(TGBasicPitchWindows.unwrap(tagged(1, 172), 0)));
	}
}
