package app.tuxguitar.practice.progress;

import java.time.ZoneId;
import java.util.Optional;

import app.tuxguitar.practice.history.TGPracticeHistory;
import app.tuxguitar.practice.history.TGTabDigest;
import app.tuxguitar.song.models.TGSong;

/**
 * Progress: a song's practice history as it is read. The song map (TGProgressMap: each measure by the average of its
 * last scores that count, as many as the scores averaged, whether or not they weigh in interleaved practice), what
 * can be selected (the song, a marker's section, a measure) and the trend of a selection by day (TGProgressTrend: a
 * score counts in it whether its tab has changed since or not). As the song and its history were when it was made; the
 * days are the days of the zone. What an app shows of it is laid out by TGProgressMapLook and TGProgressChartLook.
 */
public final class TGProgress {

	private final TGProgressMap map;
	private final TGPracticeHistory history;
	private final ZoneId zone;

	private TGProgress(TGProgressMap map, TGPracticeHistory history, ZoneId zone) {
		this.map = map;
		this.history = history;
		this.zone = zone;
	}

	public static TGProgress of(TGSong song, TGPracticeHistory history, int scoresAveraged, ZoneId zone) {
		return new TGProgress(TGProgressMap.of(song, history.averages(TGTabDigest.of(song)), scoresAveraged), history, zone);
	}

	public TGProgressMap getMap() {
		return this.map;
	}

	// the whole song
	public TGProgressSelection song() {
		return TGProgressSelection.song(this.map.countMeasures());
	}

	// the section of the marker of that title (the first of them); none when no marker has it
	public Optional<TGProgressSelection> section(String title) {
		return this.map.getGroups().stream().filter(group -> title.equals(group.getTitle())).findFirst().flatMap(TGProgressMap.Group::getSelection);
	}

	// the selection while the song still has it (that measure, that section from and to those measures); the song
	// otherwise, and for none (null)
	public TGProgressSelection keep(TGProgressSelection selection) {
		return (this.has(selection) ? selection : this.song());
	}

	private boolean has(TGProgressSelection selection) {
		if (selection == null || selection.getKind() == TGProgressSelection.Kind.SONG) {
			return false;
		}
		if (selection.getKind() == TGProgressSelection.Kind.MEASURE) {
			return (selection.getFirst() <= this.map.countMeasures());
		}
		return this.map.getGroups().stream().anyMatch(group -> group.getSelection().filter(selection::equals).isPresent());
	}

	public TGProgressTrend trend(TGProgressSelection selection) {
		return new TGProgressTrend(this.history.days(selection.getFirst(), selection.getLast(), this.zone));
	}
}
