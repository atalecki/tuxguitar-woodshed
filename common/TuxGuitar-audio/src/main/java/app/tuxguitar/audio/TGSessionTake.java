package app.tuxguitar.audio;

import java.util.Iterator;

import app.tuxguitar.audio.scoring.TGScoreTotals;
import app.tuxguitar.audio.scoring.TGScoredTake;
import app.tuxguitar.audio.scoring.TGTakePlacement;
import app.tuxguitar.practice.TGPracticePlan;
import app.tuxguitar.practice.TGPracticeSpan;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTakeClip;
import app.tuxguitar.song.models.TGTrack;

/**
 * One pass of a practice session recorded on an armed track, held by the session, not in the song (README, Session
 * takes): the audio track's number, the take (numbered in the session's order, from 1: its number in the song is given
 * when it is kept), where its measures sit in it, the section the pass played (its turn's span), its turn's plan (what
 * names the section) and, once scored, its result. Immutable.
 */
public final class TGSessionTake {

	private final int track;
	private final TGTake take;
	private final TGTakePlacement placement;
	private final TGPracticeSpan section;
	private final TGPracticePlan plan;
	// null until scored
	private final TGScoredTake scored;

	TGSessionTake(int track, TGTake take, TGTakePlacement placement, TGPracticeSpan section, TGPracticePlan plan, TGScoredTake scored) {
		this.plan = plan;
		this.track = track;
		this.take = take;
		this.placement = placement;
		this.section = section;
		this.scored = scored;
	}

	// the same take with its result
	TGSessionTake scored(TGScoredTake scored) {
		return new TGSessionTake(this.track, this.take, this.placement, this.section, this.plan, scored);
	}

	public int getTrack() {
		return this.track;
	}

	public TGTake getTake() {
		return this.take;
	}

	public TGTakePlacement getPlacement() {
		return this.placement;
	}

	public TGPracticeSpan getSection() {
		return this.section;
	}

	// the plan of the turn it was a pass of
	public TGPracticePlan getPlan() {
		return this.plan;
	}

	// its result; null until scored
	public TGScoredTake getScored() {
		return this.scored;
	}

	// its score, as the result's total (not rounded); NaN until scored
	double score() {
		return (this.scored != null ? TGScoreTotals.score(this.scored.getScore()) : Double.NaN);
	}

	// kept in the song, on the audio track of its number, on its measures wherever they are now, aside (it plays only
	// where chosen), numbered from the track's next take number, with its result; nothing when the song has no such
	// audio track, or no longer one of its measures (an edit that removed it ended the session). Whether it was kept
	public boolean keepIn(TGSong song) {
		TGTrack holder = holder(song, this.track);
		if (holder == null || !this.isPlacedIn(song)) {
			return false;
		}
		TGTake kept = this.take.renumbered(holder.getNextTakeNumber()).aside();
		holder.setNextTakeNumber(kept.getNumber() + 1);
		for (int placed = 0; placed < this.placement.count(); placed++) {
			TGTakeClip clip = this.placement.getClip(placed);
			holder.getMeasure(this.placement.indexOf(placed)).addTakeClip(new TGTakeClip(kept, clip.getStart(), clip.getEnd(), clip.getFirstSample(), clip.getTempo()));
		}
		holder.setTakeScore(kept, this.scored.getScore());
		return true;
	}

	// whether each of its measures is still in the song, where its header's number says
	private boolean isPlacedIn(TGSong song) {
		for (int placed = 0; placed < this.placement.count(); placed++) {
			int index = this.placement.indexOf(placed);
			if (index >= song.countMeasureHeaders() || song.getMeasureHeader(index) != this.placement.getHeader(placed)) {
				return false;
			}
		}
		return true;
	}

	// the song's audio track of that number
	public static TGTrack holder(TGSong song, int number) {
		Iterator<TGTrack> tracks = song.getTracks();
		while (tracks.hasNext()) {
			TGTrack track = tracks.next();
			if (track.getNumber() == number && track.isAudio()) {
				return track;
			}
		}
		return null;
	}
}
