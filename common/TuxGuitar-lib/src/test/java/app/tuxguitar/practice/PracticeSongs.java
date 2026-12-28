package app.tuxguitar.practice;

import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGColor;
import app.tuxguitar.song.models.TGSong;

/** Songs for the practice tests. */
public final class PracticeSongs {

	private PracticeSongs() {
	}

	// a new song of that many measures, the given ones flagged: measure, difficulty, measure, difficulty...
	public static TGSong song(int measures, int... flags) {
		TGSongManager manager = new TGSongManager();
		TGSong song = manager.newSong();
		while (song.countMeasureHeaders() < measures) {
			manager.addNewMeasureBeforeEnd(song);
		}
		for (int i = 0; i < flags.length; i += 2) {
			song.getMeasureHeader(flags[i] - 1).setDifficulty(flags[i + 1]);
		}
		return song;
	}

	// puts a marker of that title on the measure (from 1)
	public static void marker(TGSong song, int measure, String title) {
		new TGSongManager().updateMarker(song, measure, title, TGColor.RED);
	}

	// a new song of that many measures, a marker on each of the measures given, titled "Lick 1", "Lick 2"... in that order
	static TGSong licks(int measures, int... marked) {
		TGSong song = song(measures);
		for (int i = 0; i < marked.length; i++) {
			marker(song, marked[i], "Lick " + (i + 1));
		}
		return song;
	}

	// gives the measure (from 1) that time signature, its numerator over its denominator, the others as they were
	static void signature(TGSong song, int measure, int numerator, int denominator) {
		song.getMeasureHeader(measure - 1).getTimeSignature().setNumerator(numerator);
		song.getMeasureHeader(measure - 1).getTimeSignature().getDenominator().setValue(denominator);
	}
}
