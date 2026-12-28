package app.tuxguitar.audio.scoring;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import app.tuxguitar.audio.TGTakeSpan;
import app.tuxguitar.audio.TGTakes;
import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGNote;
import app.tuxguitar.song.models.TGNoteVerdict;
import app.tuxguitar.song.models.TGScoredNote;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTakeScore;
import app.tuxguitar.song.models.TGTrack;

/**
 * What the Results window shows of a take's result, read from the song as it is now (README: a result's summary,
 * counts and rows, verdict colour, the verdict shown, the latest result): the score and sub-scores rounded, the tuning
 * reading, the counts, a row per measure the take covers, whether the tab has changed since scoring, and, for a tab note,
 * its colour and the verdict shown. Read again when the song changes: it is a copy, apart from the song.
 */
public final class TGScoreResult {

	/** A row of the result: a measure the take covers and its reading (its score, "none", or "changed since scoring"). */
	public static final class Row {
		private final int measure;
		private final String reading;

		Row(int measure, String reading) {
			this.measure = measure;
			this.reading = reading;
		}

		public int getMeasure() {
			return this.measure;
		}

		public String getReading() {
			return this.reading;
		}
	}

	private final int track;
	private final int take;
	private final TGTakeScore score;
	private final List<Integer> changed;
	// the verdicts of the notes the result has (but grace notes), by place
	private final Map<String, TGNoteVerdict> verdicts = new HashMap<String, TGNoteVerdict>();

	private TGScoreResult(int track, int take, TGTakeScore score, List<Integer> changed) {
		this.track = track;
		this.take = take;
		this.score = score;
		this.changed = Collections.unmodifiableList(new ArrayList<Integer>(changed));
		score.getVerdicts().stream().filter(verdict -> !verdict.getNote().isGrace()).forEach(verdict -> this.verdicts.put(place(verdict.getNote()), verdict));
	}

	// the result of the take of the audio track (by numbers) in the song now; none when the take or its result is gone
	public static TGScoreResult of(TGSong song, int track, int take) {
		TGTrack holder = track(song, track);
		TGTake found = (holder != null ? TGTakes.find(holder, take) : null);
		TGTakeScore score = (found != null ? holder.getTakeScore(found) : null);
		return (score != null ? new TGScoreResult(track, take, score, TGTabChange.changed(song, holder, found, score)) : null);
	}

	private static TGTrack track(TGSong song, int number) {
		Iterator<TGTrack> tracks = song.getTracks();
		while (tracks.hasNext()) {
			TGTrack track = tracks.next();
			if (track.getNumber() == number) {
				return track;
			}
		}
		return null;
	}

	// the result scored last in the song (by when it was scored; of those scored at the same moment, the last in the
	// order of tracks, then takes); none without one
	public static TGScoreResult latest(TGSong song) {
		TGTrack latestTrack = null;
		TGTake latestTake = null;
		long latestAt = Long.MIN_VALUE;
		Iterator<TGTrack> tracks = song.getTracks();
		while (tracks.hasNext()) {
			TGTrack track = tracks.next();
			for (TGTakeSpan span : TGTakes.list(track)) {
				TGTakeScore score = track.getTakeScore(span.getTake());
				if (score != null && score.getScoredAt() >= latestAt) {
					latestTrack = track;
					latestTake = span.getTake();
					latestAt = score.getScoredAt();
				}
			}
		}
		return (latestTrack != null ? of(song, latestTrack.getNumber(), latestTake.getNumber()) : null);
	}

	public int getTrack() {
		return this.track;
	}

	public int getTake() {
		return this.take;
	}

	public int getTabTrack() {
		return this.score.getTabTrack();
	}

	public TGTakeScore getScore() {
		return this.score;
	}

	public long score() {
		return TGScoreReadings.whole(TGScoreTotals.score(this.score));
	}

	public long pitch() {
		return TGScoreReadings.whole(TGScoreTotals.pitch(this.score));
	}

	public long timing() {
		return TGScoreReadings.whole(TGScoreTotals.timing(this.score));
	}

	public long length() {
		return TGScoreReadings.whole(TGScoreTotals.length(this.score));
	}

	// "in tune", "about 20 cents flat"
	public String tuning() {
		return TGScoreReadings.tuning(this.score.getTuning());
	}

	// the notes whose verdict reads "right"
	public int right() {
		return this.count(verdict -> verdict.getKind() == TGNoteVerdict.Kind.PLAYED && TGVerdictColour.isRight(verdict));
	}

	public int wrongPitch() {
		return this.count(verdict -> verdict.getKind() == TGNoteVerdict.Kind.WRONG_PITCH);
	}

	public int missed() {
		return this.count(verdict -> verdict.getKind() == TGNoteVerdict.Kind.MISSED);
	}

	// played at its pitch, beyond the on-time window, before its start
	public int early() {
		return this.count(verdict -> off(verdict) < 0);
	}

	public int late() {
		return this.count(verdict -> off(verdict) > 0);
	}

	public int shortNotes() {
		return this.count(verdict -> verdict.getKind() == TGNoteVerdict.Kind.PLAYED && verdict.getLengthCredit() < 1);
	}

	public int extra() {
		return this.score.getExtraNotes().size();
	}

	// how far off a note played at its pitch started, beyond the on-time window (else 0)
	private static double off(TGNoteVerdict verdict) {
		return (verdict.getKind() == TGNoteVerdict.Kind.PLAYED && verdict.getTimingCredit() < 1 ? ((TGNoteVerdict.Played) verdict).getOffset() : 0);
	}

	private int count(Predicate<TGNoteVerdict> counted) {
		return (int) this.score.getVerdicts().stream().filter(counted).count();
	}

	// a row per measure the take covers, in its order
	public List<Row> rows() {
		List<Row> rows = new ArrayList<Row>();
		for (int measure : this.score.getTabDigests().keySet()) {
			String reading = (this.changed.contains(measure) ? TGScoreReadings.CHANGED.say() : TGScoreReadings.measure(TGScoreTotals.measure(this.score, measure)));
			rows.add(new Row(measure, reading));
		}
		return rows;
	}

	// whether the tab has changed since scoring in a measure the take covers
	public boolean hasChanged() {
		return !this.changed.isEmpty();
	}

	// the colour of the tab note for its verdict: none for a note the result does not have, or in a measure changed since
	public TGVerdictColour colourOf(TGNote note) {
		TGNoteVerdict verdict = this.verdictOf(note);
		return (verdict != null ? TGVerdictColour.of(verdict) : TGVerdictColour.NONE);
	}

	// "m1b2 1:2: late 100 ms", the note named as it is in the tab now; in a measure changed since, "m2b2 2:3: changed
	// since scoring"; "" for a note the result does not have, or none (no note under the caret)
	public String shown(TGNote note) {
		return (note != null ? this.shownOf(note) : "");
	}

	private String shownOf(TGNote note) {
		TGMeasure measure = note.getVoice().getBeat().getMeasure();
		String name = TGScoreReadings.position(measure.getHeader(), tick(note.getVoice().getBeat())) + " " + note.getString() + ":" + note.getValue() + ": ";
		TGNoteVerdict verdict = this.verdictOf(note);
		boolean changed = (this.isOfTheTab(note) && this.changed.contains(measure.getNumber()));
		return (changed ? name + TGScoreReadings.CHANGED.say() : (verdict != null ? name + TGScoreReadings.verdict(verdict) : ""));
	}

	// the verdict of the tab note at its place, unless its measure has changed since scoring
	private TGNoteVerdict verdictOf(TGNote note) {
		TGMeasure measure = note.getVoice().getBeat().getMeasure();
		boolean current = (this.isOfTheTab(note) && !this.changed.contains(measure.getNumber()));
		return (current ? this.verdicts.get(measure.getNumber() + " " + tick(note.getVoice().getBeat()) + " " + note.getString()) : null);
	}

	private boolean isOfTheTab(TGNote note) {
		return (note.getVoice().getBeat().getMeasure().getTrack().getNumber() == this.score.getTabTrack());
	}

	// the beat's start in ticks from its measure's
	private static long tick(TGBeat beat) {
		return beat.getStart() - beat.getMeasure().getStart();
	}

	private static String place(TGScoredNote note) {
		return note.getMeasure() + " " + note.getBeat() + " " + note.getString();
	}
}
