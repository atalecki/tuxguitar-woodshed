package app.tuxguitar.practice.progress;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.ToDoubleFunction;

import app.tuxguitar.practice.TGPracticeWording.Messages;
import app.tuxguitar.practice.progress.TGProgressMark.Align;
import app.tuxguitar.practice.progress.TGProgressMark.Role;

/**
 * The legend of the song map at a given width, as marks an app only paints: for each band, 1 to 5, a swatch filled as
 * its cells are with its number on it, and what averages it stands for; then the grey swatch of a measure never
 * scored. The entries follow each other in a row and go on in the next row where the width ends (getHeight).
 */
public final class TGProgressLegend {

	static final float PAD = 4f;
	static final float SWATCH = 16f;
	static final float ROW = 22f;
	// between a swatch and its text, and between two entries
	static final float TEXT_GAP = 4f;
	static final float ENTRY_GAP = 14f;

	private final List<TGProgressMark> marks = new ArrayList<TGProgressMark>();
	private final float height;

	private TGProgressLegend(Messages messages, ToDoubleFunction<String> textWidth, float width) {
		float x = PAD;
		float y = 0;
		for (int band : new int[] {1, 2, 3, 4, 5, TGProgressMap.NEVER}) {
			String text = TGProgressWording.band(band, messages);
			float wide = SWATCH + TEXT_GAP + (float) textWidth.applyAsDouble(text);
			if (x > PAD && x + wide > width - PAD) {
				x = PAD;
				y += ROW;
			}
			this.entry(band, text, x, y);
			x += wide + ENTRY_GAP;
		}
		this.height = y + ROW;
	}

	// the legend in the app's words, as wide as given; texts are as wide as the function says
	public static TGProgressLegend of(Messages messages, ToDoubleFunction<String> textWidth, float width) {
		return new TGProgressLegend(messages, textWidth, width);
	}

	private void entry(int band, String text, float x, float y) {
		this.marks.add(TGProgressMark.fill(TGProgressPalette.band(band), x, y + (ROW - SWATCH) / 2, SWATCH, SWATCH));
		if (band != TGProgressMap.NEVER) {
			this.marks.add(TGProgressMark.text(TGProgressPalette.onBand(band), String.valueOf(band), x + SWATCH / 2, y + ROW / 2, Align.MIDDLE));
		}
		this.marks.add(TGProgressMark.text(Role.MUTED, text, x + SWATCH + TEXT_GAP, y + ROW / 2, Align.START));
	}

	public List<TGProgressMark> getMarks() {
		return Collections.unmodifiableList(this.marks);
	}

	public float getHeight() {
		return this.height;
	}
}
