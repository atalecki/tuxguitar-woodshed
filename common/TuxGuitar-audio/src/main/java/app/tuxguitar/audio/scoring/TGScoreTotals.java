package app.tuxguitar.audio.scoring;

import java.util.List;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import java.util.stream.Collectors;

import app.tuxguitar.song.models.TGNoteVerdict;
import app.tuxguitar.song.models.TGTakeScore;

/**
 * A take's score and sub-scores, from its verdicts and extra notes (the README's Scoring glossary): a note's points are
 * 0 for a wrong pitch or a missed note, its timing credit for a dead note, else 0.6 + 0.25 x timing credit + 0.15 x
 * length credit; the score is the points less 0.5 per extra note over the expected notes (a note not scored is none),
 * x 100, at least 0; pitch, timing and length likewise (length over the notes judged on length). A measure's score is
 * the score of its expected notes and the extra notes that start in it. Unrounded, from 0 to 100; NaN with no expected
 * note.
 */
public final class TGScoreTotals {

	private static final double PER_EXTRA_NOTE = 0.5;

	private TGScoreTotals() {
	}

	public static double score(TGTakeScore score) {
		return score(score.getVerdicts(), score.getExtraNotes().size());
	}

	public static double score(List<TGNoteVerdict> verdicts, int extras) {
		List<TGNoteVerdict> counted = counted(verdicts, verdict -> true);
		double points = counted.stream().mapToDouble(TGScoreTotals::points).sum();
		return Math.max(0, (points - PER_EXTRA_NOTE * extras) / counted.size() * 100);
	}

	public static double pitch(TGTakeScore score) {
		return share(counted(score.getVerdicts(), verdict -> true), verdict -> (verdict.isRightPitch() ? 1 : 0));
	}

	public static double timing(TGTakeScore score) {
		return share(counted(score.getVerdicts(), verdict -> true), TGNoteVerdict::getTimingCredit);
	}

	// 100 when no note is judged on length
	public static double length(TGTakeScore score) {
		List<TGNoteVerdict> judged = counted(score.getVerdicts(), verdict -> verdict.getNote().isJudgedOnLength());
		return (judged.isEmpty() ? 100 : share(judged, TGNoteVerdict::getLengthCredit));
	}

	// the score of the measure's expected notes and the extra notes that start in it
	public static double measure(TGTakeScore score, int measure) {
		List<TGNoteVerdict> verdicts = score.getVerdicts().stream().filter(verdict -> verdict.getNote().getMeasure() == measure).collect(Collectors.toList());
		return score(verdicts, (int) score.getExtraNotes().stream().filter(extra -> extra.getMeasure() == measure).count());
	}

	static double points(TGNoteVerdict verdict) {
		if (!verdict.isRightPitch()) {
			return 0;
		}
		double timing = verdict.getTimingCredit();
		return (verdict.getNote().isTimingOnly() ? timing : 0.6 + 0.25 * timing + 0.15 * verdict.getLengthCredit());
	}

	// the verdicts that count (a note not scored does not), of those chosen
	private static List<TGNoteVerdict> counted(List<TGNoteVerdict> verdicts, Predicate<TGNoteVerdict> chosen) {
		return verdicts.stream().filter(verdict -> verdict.getKind() != TGNoteVerdict.Kind.NOT_SCORED && chosen.test(verdict)).collect(Collectors.toList());
	}

	private static double share(List<TGNoteVerdict> verdicts, ToDoubleFunction<TGNoteVerdict> credit) {
		return verdicts.stream().mapToDouble(credit).sum() / verdicts.size() * 100;
	}
}
