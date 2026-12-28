package app.tuxguitar.song.models;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A take's result, scored against a tab track: the tab track's number, the scoring preset's name, when it was scored
 * (milliseconds since the epoch), the take's tuning offset in cents, each expected note's verdict (in the order they
 * start), the extra notes, and, for each measure the take covers (by number, in the take's order), a digest of what the
 * tab held there when it was scored, to tell when it has changed since. The score and sub-scores follow from the
 * verdicts and extra notes. Its audio track keeps it with the take (see TGTrack.getTakeScore). Immutable.
 */
public final class TGTakeScore {

	private final int tabTrack;
	private final String preset;
	private final long scoredAt;
	private final double tuning;
	private final List<TGNoteVerdict> verdicts;
	private final List<TGExtraNote> extraNotes;
	private final Map<Integer, String> tabDigests;

	public TGTakeScore(int tabTrack, String preset, long scoredAt, double tuning, List<TGNoteVerdict> verdicts, List<TGExtraNote> extraNotes,
		Map<Integer, String> tabDigests) {
		this.tabTrack = tabTrack;
		this.preset = preset;
		this.scoredAt = scoredAt;
		this.tuning = tuning;
		this.verdicts = Collections.unmodifiableList(new ArrayList<TGNoteVerdict>(verdicts));
		this.extraNotes = Collections.unmodifiableList(new ArrayList<TGExtraNote>(extraNotes));
		this.tabDigests = Collections.unmodifiableMap(new LinkedHashMap<Integer, String>(tabDigests));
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

	// what the tab held in each measure the take covers when it was scored, by measure number, in the take's order
	public Map<Integer, String> getTabDigests() {
		return this.tabDigests;
	}
}
