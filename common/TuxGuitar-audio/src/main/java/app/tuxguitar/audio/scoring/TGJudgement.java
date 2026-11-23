package app.tuxguitar.audio.scoring;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import app.tuxguitar.song.models.TGNoteVerdict;

/**
 * What judging a take gave: each expected note's verdict, in the order they start, the played notes left over, and the
 * take's tuning offset in cents (taken away from the extra notes' pitches too). Immutable.
 */
public final class TGJudgement {

	private final List<TGNoteVerdict> verdicts;
	private final List<TGPlayedNote> extras;
	private final double tuning;

	public TGJudgement(List<TGNoteVerdict> verdicts, List<TGPlayedNote> extras, double tuning) {
		this.verdicts = Collections.unmodifiableList(new ArrayList<TGNoteVerdict>(verdicts));
		this.extras = Collections.unmodifiableList(new ArrayList<TGPlayedNote>(extras));
		this.tuning = tuning;
	}

	public List<TGNoteVerdict> getVerdicts() {
		return this.verdicts;
	}

	public List<TGPlayedNote> getExtras() {
		return this.extras;
	}

	public double getTuning() {
		return this.tuning;
	}

	// an extra note's pitch with the tuning taken away, to the cent
	public int cents(TGPlayedNote extra) {
		return (int) Math.round(extra.getPitch() - this.tuning);
	}
}
