package app.tuxguitar.audio;

import java.util.List;
import java.util.stream.Collectors;

import app.tuxguitar.audio.scoring.TGTakeScoring;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTrack;

/**
 * Whether the tab has a note for me to play where the song plays: on the tab track I follow, or, following none, on any
 * tab track. Tabs without a note say nothing: I may play anywhere.
 */
final class TGFirstNote {

	private final TGSongManager songManager;
	// the tabs that say when I play: none when they have no note
	private final List<TGTrack> tabs;

	// followed: the track I follow (null, or one that is no tab: none)
	TGFirstNote(TGSongManager songManager, TGSong song, TGTrack followed) {
		List<TGTrack> all = TGTakeScoring.tabTracks(song);
		this.songManager = songManager;
		this.tabs = (all.contains(followed) ? List.of(followed) : all).stream().filter(TGFirstNote::hasNotes).collect(Collectors.toList());
	}

	private static boolean hasNotes(TGTrack track) {
		for (int measure = 0; measure < track.countMeasures(); measure++) {
			if (!track.getMeasure(measure).getBeats().stream().allMatch(TGBeat::isRestBeat)) {
				return true;
			}
		}
		return false;
	}

	// at the song's tick
	boolean isDue(long tick) {
		return this.tabs.isEmpty() || this.tabs.stream().anyMatch(tab -> this.hasNoteAt(tab, tick));
	}

	private boolean hasNoteAt(TGTrack tab, long tick) {
		TGMeasure measure = this.songManager.getTrackManager().getMeasureAt(tab, tick);
		TGBeat beat = (measure != null ? this.songManager.getMeasureManager().getBeatIn(measure, tick) : null);
		return beat != null && !beat.isRestBeat();
	}
}
