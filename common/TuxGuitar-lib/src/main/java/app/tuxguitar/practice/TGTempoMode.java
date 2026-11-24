package app.tuxguitar.practice;

/**
 * How a practice tempo is given (interleaved click-up's ladder, interleaved practice's tempo): in percent of the written
 * tempo, or in bpm, read against a written tempo (click-up: its passage's first measure's; interleaved practice: each
 * turn's first measure's).
 */
public enum TGTempoMode {

	PERCENT("percent", "%"), BPM("bpm", " bpm");

	private final String name;
	private final String unit;

	TGTempoMode(String name, String unit) {
		this.name = name;
		this.unit = unit;
	}

	// "percent", "bpm": the app's messages name the mode by it
	public String getName() {
		return this.name;
	}

	// the tempo scale a value in this mode plays the song at, against the written bpm given
	public TGTempoScale scale(int value, int writtenBpm) {
		return (this == PERCENT ? TGTempoScale.percent(value) : TGTempoScale.bpm(value, writtenBpm));
	}

	// the value a tempo scale is given as in this mode, against the written bpm given: the nearest whole value, at least 1
	// (a percent is the bpm the scale hears a written 100 at)
	public int value(TGTempoScale scale, int writtenBpm) {
		return Math.max(1, scale.bpm(this == PERCENT ? 100 : writtenBpm));
	}

	// "60%", "60 bpm"
	public String reading(int value) {
		return value + this.unit;
	}
}
