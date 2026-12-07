package app.tuxguitar.audio;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import app.tuxguitar.audio.scoring.TGScoredTake;
import app.tuxguitar.audio.scoring.TGTakePlacement;
import app.tuxguitar.practice.TGPracticeSpan;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTrack;

/**
 * The takes a practice session holds while it records (README, Session takes), apart from the song: one per whole
 * pass on each armed track, in the order recorded, and each one's result once scored; and which it keeps when it ends,
 * the best of each section on each track. A pass cut short (what played of its span less than the whole) makes none.
 * One writer: where the song is edited.
 */
public final class TGSessionTakes implements TGTakeKeeper {

	private final List<TGSessionTake> takes = new ArrayList<TGSessionTake>();

	// a take of the pass the played measures from first to last are, when they are a session's whole pass
	public void keep(TGTrack track, float[][] samples, TGTimeline timeline, int first, int last, long recordedAt) {
		Optional<TGPracticeSpan> section = timeline.spanOf(first).filter(span -> isWhole(timeline, first, last, span));
		if (section.isPresent()) {
			TGTake take = new TGTake(this.takes.size() + 1, samples, timeline.getSampleRate(), recordedAt);
			this.takes.add(new TGSessionTake(track.getNumber(), take, TGTakePlacement.of(take, timeline, first, last), section.get(), null));
		}
	}

	// whether the played measures play all their span plays: as many ticks
	private static boolean isWhole(TGTimeline timeline, int first, int last, TGPracticeSpan span) {
		long played = 0;
		for (int index = first; index <= last; index++) {
			played += timeline.get(index).getTo() - timeline.get(index).getFrom();
		}
		return played == span.getEnd() - span.getStart();
	}

	// in the order recorded
	public List<TGSessionTake> getTakes() {
		return Collections.unmodifiableList(this.takes);
	}

	// the result of one of its takes (the same take)
	public void scored(TGScoredTake scored) {
		for (int index = 0; index < this.takes.size(); index++) {
			if (this.takes.get(index).getTake() == scored.getTake()) {
				this.takes.set(index, this.takes.get(index).scored(scored));
			}
		}
	}

	// what the session keeps: of each section on each track, the take with the highest score (of equal scores the
	// earlier; one not scored never), in the order recorded
	public List<TGSessionTake> best() {
		Map<List<Object>, TGSessionTake> best = new LinkedHashMap<List<Object>, TGSessionTake>();
		for (TGSessionTake take : this.takes) {
			if (take.getScored() != null) {
				best.merge(List.of(take.getTrack(), take.getSection()), take, (before, after) -> (after.score() > before.score() ? after : before));
			}
		}
		List<TGSessionTake> kept = new ArrayList<TGSessionTake>(best.values());
		kept.sort((a, b) -> Integer.compare(a.getTake().getNumber(), b.getTake().getNumber()));
		return kept;
	}
}
