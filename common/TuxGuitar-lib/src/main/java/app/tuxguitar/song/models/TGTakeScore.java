package app.tuxguitar.song.models;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A take's result, scored against a tab track: the tab track's number, the scoring preset's name, when it was scored
 * (milliseconds since the epoch), the take's tuning offset in cents, each expected note's verdict (in the order they
 * start) and the extra notes. The score and sub-scores follow from those. Its audio track keeps it with the take (see
 * TGTrack.getTakeScore). Immutable.
 */
public final class TGTakeScore {

	private final int tabTrack;
	private final String preset;
	private final long scoredAt;
	private final double tuning;
	private final List<TGNoteVerdict> verdicts;
	private final List<TGExtraNote> extraNotes;

	public TGTakeScore(int tabTrack, String preset, long scoredAt, double tuning, List<TGNoteVerdict> verdicts, List<TGExtraNote> extraNotes) {
		this.tabTrack = tabTrack;
		this.preset = preset;
		this.scoredAt = scoredAt;
		this.tuning = tuning;
		this.verdicts = Collections.unmodifiableList(new ArrayList<TGNoteVerdict>(verdicts));
		this.extraNotes = Collections.unmodifiableList(new ArrayList<TGExtraNote>(extraNotes));
	}

	public int getTabTrack() {
		return this.tabTrack;
	}

	public String getPreset() {
		return this.preset;
	}

	public long getScoredAt() {
		return this.scoredAt;
	}

	public double getTuning() {
		return this.tuning;
	}

	public List<TGNoteVerdict> getVerdicts() {
		return this.verdicts;
	}

	public List<TGExtraNote> getExtraNotes() {
		return this.extraNotes;
	}
}
