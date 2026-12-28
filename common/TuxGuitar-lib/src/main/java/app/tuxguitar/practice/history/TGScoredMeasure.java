package app.tuxguitar.practice.history;

import java.util.Objects;

/**
 * One measure's score from one scored take, an entry of a song's practice history: the measure (from 1), when the take
 * was scored (epoch milliseconds), the score (0 to 100), the tempo the take was played at in percent of the measure's
 * written tempo, the tab track it was scored against (from 1), what that measure's tab was then (a digest, to know
 * whether the tab has changed since) and the scoring preset's name. Known again by when, its measure and its tab track
 * (isSame): the same score kept twice is one. Immutable.
 */
public final class TGScoredMeasure {

	public static final int MAX_SCORE = 100;

	private final int measure;
	private final long when;
	private final int score;
	private final int tempoPercent;
	private final int tabTrack;
	private final String tabDigest;
	private final String preset;

	private TGScoredMeasure(int measure, long when, int score, int tempoPercent, int tabTrack, String tabDigest, String preset) {
		this.measure = measure;
		this.when = when;
		this.score = score;
		this.tempoPercent = tempoPercent;
		this.tabTrack = tabTrack;
		this.tabDigest = tabDigest;
		this.preset = preset;
	}

	// the scored measure of those parts; refuses a part no score has (IllegalArgumentException)
	public static TGScoredMeasure of(int measure, long when, int score, int tempoPercent, int tabTrack, String tabDigest, String preset) {
		TGHistoryChecks.atLeastOne("measure", measure);
		TGHistoryChecks.atLeastOne("tempo percent", tempoPercent);
		TGHistoryChecks.atLeastOne("tab track", tabTrack);
		if (score < 0 || score > MAX_SCORE) {
			throw new IllegalArgumentException("A score is from 0 to " + MAX_SCORE + ": " + score);
		}
		return new TGScoredMeasure(measure, when, score, tempoPercent, tabTrack, TGHistoryChecks.oneLine("tab digest", tabDigest), TGHistoryChecks.oneLine("preset", preset));
	}

	public int getMeasure() {
		return this.measure;
	}

	// when the take was scored, in epoch milliseconds
	public long getWhen() {
		return this.when;
	}

	public int getScore() {
		return this.score;
	}

	// the tempo the take was played at, in percent of the measure's written tempo
	public int getTempoPercent() {
		return this.tempoPercent;
	}

	public int getTabTrack() {
		return this.tabTrack;
	}

	// what the measure's tab was on the tab track when it was scored
	public String getTabDigest() {
		return this.tabDigest;
	}

	public String getPreset() {
		return this.preset;
	}

	// whether the other is this scored measure kept again: scored at the same time, of the same measure, against the
	// same tab track
	public boolean isSame(TGScoredMeasure other) {
		return (this.when == other.when && this.measure == other.measure && this.tabTrack == other.tabTrack);
	}

	public boolean equals(Object other) {
		if (!(other instanceof TGScoredMeasure)) {
			return false;
		}
		TGScoredMeasure scored = (TGScoredMeasure) other;
		return (this.isSame(scored) && this.score == scored.score && this.tempoPercent == scored.tempoPercent && this.tabDigest.equals(scored.tabDigest)
			&& this.preset.equals(scored.preset));
	}

	public int hashCode() {
		return Objects.hash(this.measure, this.when, this.score, this.tempoPercent, this.tabTrack, this.tabDigest, this.preset);
	}

	// "m2 58 at 80%, track 3, Normal, tab 0a1b, when 1000": a reading for tests and logs
	public String toString() {
		return "m" + this.measure + " " + this.score + " at " + this.tempoPercent + "%, track " + this.tabTrack + ", " + this.preset + ", tab " + this.tabDigest
			+ ", when " + this.when;
	}
}
