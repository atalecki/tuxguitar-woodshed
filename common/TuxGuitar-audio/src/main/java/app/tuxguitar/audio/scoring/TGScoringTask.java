package app.tuxguitar.audio.scoring;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleConsumer;

import app.tuxguitar.practice.history.TGScoredMeasure;
import app.tuxguitar.song.models.TGExtraNote;
import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTakeScore;

/**
 * Scoring one take, as read from the song where it is edited (TGTakeScoring.prepare): the audio track's number and
 * the take, the tab track's number, the preset, the tab track's expected notes where the take is, where the take's
 * measures sit in it (a copy: the song's own measures may change meanwhile) and what the tab held in each (as the take
 * hears it, and on its own). Immutable and
 * apart from the song, so it is heard and judged on any thread while the song changes (README, Scoring in the
 * background).
 */
public final class TGScoringTask {

	private final int track;
	private final TGTake take;
	private final int tab;
	private final TGScoringPreset preset;
	private final List<TGExpectedNote> expected;
	private final TGTakePlacement placement;
	private final Map<Integer, String> digests;
	private final Map<Integer, String> tabs;

	// tabs: the digest of each of the take's measures' tab on its own (TGTabDigest), by measure number
	TGScoringTask(int track, TGTake take, int tab, TGScoringPreset preset, List<TGExpectedNote> expected, TGTakePlacement placement, Map<Integer, String> digests,
		Map<Integer, String> tabs) {
		this.track = track;
		this.take = take;
		this.tab = tab;
		this.preset = preset;
		this.expected = Collections.unmodifiableList(new ArrayList<TGExpectedNote>(expected));
		this.placement = placement;
		this.digests = Collections.unmodifiableMap(new LinkedHashMap<Integer, String>(digests));
		this.tabs = Collections.unmodifiableMap(new LinkedHashMap<Integer, String>(tabs));
	}

	public TGTake getTake() {
		return this.take;
	}

	// the notes played in the take as scoring hears them: by the note detector (told how far it has heard, from 0 to 1),
	// a contour note read finely from the take where it can be (TGFinePitch)
	List<TGPlayedNote> hear(TGNoteDetector detector, DoubleConsumer heard) {
		float[] mono = mono(this.take);
		return TGFinePitch.refine(mono, this.take.getSampleRate(), this.expected, detector.detect(mono, this.take.getSampleRate(), heard));
	}

	// the take heard and judged against the expected notes with the preset: its result, scored at the moment given
	TGScoredTake score(TGNoteDetector detector, long scoredAt, DoubleConsumer heard) {
		TGJudgement judgement = TGJudge.judge(this.expected, this.hear(detector, heard), this.preset);
		TGTakeScore score = new TGTakeScore(this.tab, this.preset.getName(), scoredAt, judgement.getTuning(), judgement.getVerdicts(), extraNotes(this.placement, judgement), this.digests);
		return new TGScoredTake(this.track, this.take, score, this.scoredMeasures(score));
	}

	// what the result leaves in the practice history: a scored measure for each of the take's measures that has
	// expected notes (its score is a number), its score rounded, at the tempo its clip was recorded at in percent of
	// the measure's written tempo, against the tab the measure held when the task was read
	private List<TGScoredMeasure> scoredMeasures(TGTakeScore score) {
		List<TGScoredMeasure> scored = new ArrayList<TGScoredMeasure>();
		for (int placed = 0; placed < this.placement.count(); placed++) {
			TGMeasureHeader header = this.placement.getHeader(placed);
			double points = TGScoreTotals.measure(score, header.getNumber());
			if (!Double.isNaN(points)) {
				scored.add(TGScoredMeasure.of(header.getNumber(), score.getScoredAt(), (int) Math.round(points), this.tempoPercent(placed), this.tab,
					this.tabs.get(header.getNumber()), this.preset.getName()));
			}
		}
		return scored;
	}

	// the tempo the placed measure's clip was recorded at, in percent of the measure's written tempo, at least 1
	private int tempoPercent(int placed) {
		return (int) Math.max(1, Math.round(this.placement.getClip(placed).getTempo() * 100 / this.placement.getHeader(placed).getTempo().getQuarterValue()));
	}

	// the played notes left over that start inside the take's measures, each where it starts: its measure, the beat
	// before it and how long after that beat
	static List<TGExtraNote> extraNotes(TGTakePlacement placement, TGJudgement judgement) {
		List<TGExtraNote> extras = new ArrayList<TGExtraNote>();
		for (TGPlayedNote played : judgement.getExtras()) {
			double start = played.getStart();
			if (start >= placement.start() && start < placement.end()) {
				int placed = placement.placedAt(start);
				long beat = placement.beatBefore(placed, start);
				extras.add(new TGExtraNote(placement.getHeader(placed).getNumber(), beat, TGJudge.ms(start - placement.seconds(placed, beat)), judgement.cents(played)));
			}
		}
		return extras;
	}

	// the take mixed to mono: the mean of its sides
	static float[] mono(TGTake take) {
		float[] mono = new float[take.countSamples()];
		for (int sample = 0; sample < mono.length; sample++) {
			float sum = 0;
			for (int side = 0; side < take.countChannels(); side++) {
				sum += take.getSample(side, sample);
			}
			mono[sample] = sum / take.countChannels();
		}
		return mono;
	}
}
