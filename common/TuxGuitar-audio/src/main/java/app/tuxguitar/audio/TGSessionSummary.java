package app.tuxguitar.audio;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import app.tuxguitar.practice.TGPracticePlan;
import app.tuxguitar.practice.TGPracticeSpan;
import app.tuxguitar.practice.TGPracticeWording;

/**
 * The summary of a practice session that recorded (README, The session's summary), which Score Results opens on once
 * its takes are kept: a row per section, in the order first played, each the passes of it scored (of every armed
 * track), their average and the best, rounded, the section named as its turn names it (TGPracticeWording.section):
 * "Lick 3: 6 passes, average 88, best 100" (audio.session.summary.passes; of one pass, audio.session.summary.pass),
 * the tab track they were scored against, and the audio track they were recorded on.
 * Made where the song is edited, read where it is shown.
 */
public final class TGSessionSummary {

	private final Map<TGPracticeSpan, Row> rows = new LinkedHashMap<TGPracticeSpan, Row>();
	// the number of the audio track recorded on; 0 with no take
	private final int audioTrack;
	// the number of the tab track the passes were scored against
	private final int tabTrack;

	TGSessionSummary(int audioTrack, int tabTrack) {
		this.audioTrack = audioTrack;
		this.tabTrack = tabTrack;
	}

	// of the session's takes, those scored against the tab track (its number)
	public static TGSessionSummary of(List<TGSessionTake> takes, int tabTrack) {
		TGSessionSummary summary = new TGSessionSummary(takes.stream().findFirst().map(TGSessionTake::getTrack).orElse(0), tabTrack);
		takes.stream().filter(take -> take.getScored() != null).forEach(take -> summary.add(take.getSection(), take.getPlan(), take.score()));
		return summary;
	}

	// a pass of the section (its turn planned so) scored so, unrounded
	void add(TGPracticeSpan section, TGPracticePlan plan, double score) {
		this.rows.computeIfAbsent(section, unused -> new Row(plan)).scores.add(score);
	}

	// the number of the tab track the passes were scored against (where a row's section is shown)
	public int getTabTrack() {
		return this.tabTrack;
	}

	// the number of the audio track the passes were recorded on, of several the first (where its takes are); 0 with none
	public int getAudioTrack() {
		return this.audioTrack;
	}

	// whether no pass was scored
	public boolean isEmpty() {
		return this.rows.isEmpty();
	}

	public List<Row> getRows() {
		return Collections.unmodifiableList(new ArrayList<Row>(this.rows.values()));
	}

	// each row, as the messages word it
	public List<String> read(TGPracticeWording.Messages messages) {
		return this.rows.values().stream().map(row -> row.read(messages)).collect(Collectors.toList());
	}

	/** A section's row: its turn's plan (what names it) and the scores of its passes (one at least), unrounded. */
	public static final class Row {

		private final TGPracticePlan plan;
		private final List<Double> scores = new ArrayList<Double>();

		private Row(TGPracticePlan plan) {
			this.plan = plan;
		}

		// the plan of the turn that first played it
		public TGPracticePlan getPlan() {
			return this.plan;
		}

		public int getPasses() {
			return this.scores.size();
		}

		// the average of its passes' scores, rounded
		public int getAverage() {
			return (int) Math.round(this.scores.stream().mapToDouble(Double::doubleValue).average().getAsDouble());
		}

		// the best of its passes' scores, rounded
		public int getBest() {
			return (int) Math.round(this.scores.stream().mapToDouble(Double::doubleValue).max().getAsDouble());
		}

		// "Lick 3: 6 passes, average 88, best 100"
		public String read(TGPracticeWording.Messages messages) {
			String key = (this.getPasses() == 1 ? "audio.session.summary.pass" : "audio.session.summary.passes");
			return messages.get(key, new String[] {TGPracticeWording.section(this.plan, messages), String.valueOf(this.getPasses()), String.valueOf(this.getAverage()),
				String.valueOf(this.getBest())});
		}
	}
}
