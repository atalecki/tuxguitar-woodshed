package app.tuxguitar.practice.history;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A song's practice history: its scored measures, in the order kept, one kept twice counted once
 * (TGScoredMeasure.isSame, the first kept), and its practised measures, added up per measure, day and tempo, by day,
 * then measure, then tempo. What is read of it: a measure's scores, the newest first; the average of its last scores
 * that count; the trend by day of a range of measures. A few entries to add to a store are a history too. Immutable.
 */
public final class TGPracticeHistory {

	public static final TGPracticeHistory EMPTY = new TGPracticeHistory(Collections.emptyList(), Collections.emptyList());

	private static final Comparator<TGPractisedMeasure> BY_DAY_MEASURE_TEMPO = Comparator.comparing(TGPractisedMeasure::getDate)
		.thenComparingInt(TGPractisedMeasure::getMeasure).thenComparingInt(TGPractisedMeasure::getTempoPercent);

	private final List<TGScoredMeasure> scored;
	private final List<TGPractisedMeasure> practised;
	// each measure's scores, the newest first
	private final Map<Integer, List<TGScoredMeasure>> scores;

	private TGPracticeHistory(List<TGScoredMeasure> scored, List<TGPractisedMeasure> practised) {
		this.scored = Collections.unmodifiableList(scored);
		this.practised = Collections.unmodifiableList(practised);
		this.scores = newestFirst(scored);
	}

	// the history of those entries
	public static TGPracticeHistory of(List<TGScoredMeasure> scored, List<TGPractisedMeasure> practised) {
		return new TGPracticeHistory(once(scored), addedUp(practised));
	}

	// the scored measures, each kept once: the first of those that are the same
	private static List<TGScoredMeasure> once(List<TGScoredMeasure> scored) {
		Map<List<Long>, TGScoredMeasure> kept = new LinkedHashMap<List<Long>, TGScoredMeasure>();
		scored.forEach(entry -> kept.putIfAbsent(List.of(entry.getWhen(), (long) entry.getMeasure(), (long) entry.getTabTrack()), entry));
		return new ArrayList<TGScoredMeasure>(kept.values());
	}

	// the practised measures added up per measure, day and tempo, in that order of day, measure and tempo
	private static List<TGPractisedMeasure> addedUp(List<TGPractisedMeasure> practised) {
		Map<TGPractisedMeasure, Long> sums = new TreeMap<TGPractisedMeasure, Long>(BY_DAY_MEASURE_TEMPO);
		practised.forEach(entry -> sums.merge(entry, entry.getMillis(), Long::sum));
		return sums.entrySet().stream().map(sum -> TGPractisedMeasure.of(sum.getKey().getMeasure(), sum.getKey().getDate(), sum.getKey().getTempoPercent(), sum.getValue()))
			.collect(Collectors.toList());
	}

	// each measure's scores, the newest first (those of one moment in the order kept)
	private static Map<Integer, List<TGScoredMeasure>> newestFirst(List<TGScoredMeasure> scored) {
		Comparator<TGScoredMeasure> newest = Comparator.comparingLong(TGScoredMeasure::getWhen).reversed();
		return scored.stream().sorted(newest).collect(Collectors.groupingBy(TGScoredMeasure::getMeasure, Collectors.collectingAndThen(Collectors.toList(),
			Collections::unmodifiableList)));
	}

	// this history and the other as one
	public TGPracticeHistory with(TGPracticeHistory other) {
		List<TGScoredMeasure> allScored = new ArrayList<TGScoredMeasure>(this.scored);
		allScored.addAll(other.scored);
		List<TGPractisedMeasure> allPractised = new ArrayList<TGPractisedMeasure>(this.practised);
		allPractised.addAll(other.practised);
		return of(allScored, allPractised);
	}

	// whether it holds no entry
	public boolean isEmpty() {
		return (this.scored.isEmpty() && this.practised.isEmpty());
	}

	// the scored measures, in the order kept
	public List<TGScoredMeasure> getScored() {
		return this.scored;
	}

	// the practised measures, added up per measure, day and tempo, by day, then measure, then tempo
	public List<TGPractisedMeasure> getPractised() {
		return this.practised;
	}

	// the measure's (from 1) scores, the newest first, whether they count or not
	public List<TGScoredMeasure> scores(int measure) {
		return this.scores.getOrDefault(measure, Collections.emptyList());
	}

	// the average of each measure's last scores that count: those whose tab is now what it was when they were scored
	public TGScoreAverages averages(TGTabDigests now) {
		return (measure, count) -> this.scores(measure).stream().filter(entry -> entry.getTabDigest().equals(now.of(entry.getTabTrack(), entry.getMeasure())))
			.limit(count).mapToInt(TGScoredMeasure::getScore).average();
	}

	// the trend of the measures from and to (from 1): each day that has a scored or a practised measure of them, in
	// order; a scored measure's day is the day it was scored in the zone
	public List<TGPracticeDay> days(int from, int to, ZoneId zone) {
		Map<LocalDate, List<TGScoredMeasure>> scoredOn = this.scored.stream().filter(entry -> within(entry.getMeasure(), from, to))
			.collect(Collectors.groupingBy(entry -> Instant.ofEpochMilli(entry.getWhen()).atZone(zone).toLocalDate()));
		Map<LocalDate, List<TGPractisedMeasure>> practisedOn = this.practised.stream().filter(entry -> within(entry.getMeasure(), from, to))
			.collect(Collectors.groupingBy(TGPractisedMeasure::getDate));
		return Stream.concat(scoredOn.keySet().stream(), practisedOn.keySet().stream()).distinct().sorted()
			.map(date -> day(date, scoredOn.getOrDefault(date, Collections.emptyList()), practisedOn.getOrDefault(date, Collections.emptyList())))
			.collect(Collectors.toList());
	}

	private static boolean within(int measure, int from, int to) {
		return (measure >= from && measure <= to);
	}

	// the day of those entries: the average of the scores, the tempos' average, each counted by its time, the time
	private static TGPracticeDay day(LocalDate date, List<TGScoredMeasure> scored, List<TGPractisedMeasure> practised) {
		long millis = practised.stream().mapToLong(TGPractisedMeasure::getMillis).sum();
		double tempoTime = practised.stream().mapToDouble(entry -> (double) entry.getTempoPercent() * entry.getMillis()).sum();
		return new TGPracticeDay(date, scored.stream().mapToInt(TGScoredMeasure::getScore).average(),
			(practised.isEmpty() ? OptionalDouble.empty() : OptionalDouble.of(tempoTime / millis)), millis);
	}
}
