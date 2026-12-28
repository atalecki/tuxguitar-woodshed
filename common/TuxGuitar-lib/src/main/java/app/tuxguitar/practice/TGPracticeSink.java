package app.tuxguitar.practice;

import app.tuxguitar.song.models.TGMeasureHeader;

/**
 * Where what was practised is told, measure by measure, as it has sounded: a practice session told so by what plays it
 * (the player live, the audio offline), a recording by what records it. A measure is told once it has sounded to the
 * end of what was to play of it; one cut short is not told, nor is a Count In or a break. It may be told on the
 * thread that plays: an implementation hands the entry over and returns at once.
 */
public interface TGPracticeSink {

	// nothing is told
	TGPracticeSink NONE = (measure, tempoPercent, millis) -> {
	};

	// the measure (from 1) sounded for so many milliseconds (above 0) at that percent of its written tempo
	void practised(int measure, int tempoPercent, long millis);

	// so many ticks of the header's measure sounded to their end at the tempo scale: told as long as they last at it,
	// to the nearest millisecond, at the scale's percent; nothing is told of what lasts no millisecond. The one place
	// that reads a practised measure off what played
	default void sounded(TGMeasureHeader header, long ticks, TGTempoScale scale) {
		long millis = Math.round(scale.micros(ticks, header.getTempo()) / 1000.0);
		if (millis > 0) {
			this.practised(header.getNumber(), scale.inPercent(), millis);
		}
	}
}
