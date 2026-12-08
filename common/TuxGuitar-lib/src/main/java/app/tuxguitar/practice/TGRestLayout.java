package app.tuxguitar.practice;

/**
 * The lines of the rest over the app's main window in a break (TGPracticeWording.rest) laid down it: "Rest", the time
 * left, what comes next and, once a pass of a session that records is scored, its score. The time left has its middle
 * at the overlay's middle and "Rest" sits on it; each line after it hangs under the one before, touching. Each line's
 * font is a share of the overlay's unit (the app's: its height, or half its width if less), the time left large, the
 * lines under it small and alike. In the overlay's own units, from its top.
 */
public final class TGRestLayout {

	// the lines' font heights, as shares of the overlay's unit
	private static final float[] SHARES = {0.08f, 0.3f, 0.05f, 0.05f};

	private TGRestLayout() {
	}

	// each line's middle, from the lines' heights, the time left's at the middle given
	public static float[] middles(float middle, float[] heights) {
		float[] middles = new float[heights.length];
		middles[0] = middle - (heights[1] + heights[0]) / 2f;
		middles[1] = middle;
		for (int line = 2; line < heights.length; line++) {
			middles[line] = middles[line - 1] + (heights[line - 1] + heights[line]) / 2f;
		}
		return middles;
	}

	// the share of the overlay's unit the line's font height is (lines from 0, up to 3)
	public static float share(int line) {
		return SHARES[line];
	}

	// how many lines the rest can have
	public static int lines() {
		return SHARES.length;
	}
}
