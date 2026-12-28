package app.tuxguitar.audio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import app.tuxguitar.audio.scoring.TGScoreReadings;
import app.tuxguitar.audio.scoring.TGScoreTotals;
import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTakeScore;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGMessagesManager;

/**
 * The Takes list of an audio track (README, Scoring: takes list reading), read from the song as it is now: a row per
 * take, newest first, with its number, the measures it covers, whether it is scored, and its reading in TuxGuitar's
 * language: from where to where it is (`m<measure>b<beat>`, the end of the song reading as the first beat after the
 * last measure), its length in seconds (one decimal), when it was recorded (in the zone given; left out when the take
 * does not know), its score rounded, or "not scored". A copy, apart from the song.
 */
public final class TGTakesList {

	private static final DateTimeFormatter MINUTES = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

	/** A take in the list. */
	public static final class Row {
		private final TGTakeSpan span;
		private final boolean scored;
		private final String reading;

		private Row(TGTakeSpan span, boolean scored, String reading) {
			this.span = span;
			this.scored = scored;
			this.reading = reading;
		}

		public int getNumber() {
			return this.span.getTake().getNumber();
		}

		public int getFirstMeasure() {
			return this.span.getFirstMeasure();
		}

		public int getLastMeasure() {
			return this.span.getLastMeasure();
		}

		public boolean isScored() {
			return this.scored;
		}

		// "take 2: m1b1 to m5b1, 8.0 s, 2026-11-23 10:20, score 100"
		public String getReading() {
			return this.reading;
		}
	}

	private TGTakesList() {
	}

	// the rows of the audio track's takes in the song, newest first; none without a track
	public static List<Row> of(TGSong song, TGTrack track, ZoneId zone) {
		List<Row> rows = new ArrayList<Row>();
		List<TGTakeSpan> spans = (track != null ? TGTakes.list(track) : Collections.<TGTakeSpan>emptyList());
		spans.forEach(span -> rows.add(row(song, span, track.getTakeScore(span.getTake()), zone)));
		return rows;
	}

	private static Row row(TGSong song, TGTakeSpan span, TGTakeScore score, ZoneId zone) {
		TGTake take = span.getTake();
		String where = say("audio.takes.row", take.getNumber(), position(song, span.getStart()), position(song, span.getEnd()), seconds(take));
		return new Row(span, score != null, where + recordedAt(take, zone) + ", " + score(score));
	}

	private static String say(String key, Object... arguments) {
		return TGMessagesManager.getProperty(key, arguments);
	}

	// ", 2026-11-23 10:20", or nothing when the take does not know
	private static String recordedAt(TGTake take, ZoneId zone) {
		return take.getRecordedAt().stream().mapToObj(at -> ", " + MINUTES.format(Instant.ofEpochMilli(at).atZone(zone))).collect(Collectors.joining());
	}

	// "score 96", "not scored"
	private static String score(TGTakeScore score) {
		return (score != null ? say("audio.takes.score", TGScoreReadings.whole(TGScoreTotals.score(score))) : say("audio.takes.not-scored"));
	}

	// what the window says over an empty list, in TuxGuitar's language: the song has no audio track (none shown), the
	// track has no takes; nothing when there are rows
	public static String hint(TGTrack track, List<Row> rows) {
		String key = (track == null ? "audio.takes.no-audio-track" : "audio.takes.no-takes");
		return (rows.isEmpty() ? say(key) : "");
	}

	// the rows' readings joined by "; "
	public static String reading(List<Row> rows) {
		return rows.stream().map(Row::getReading).collect(Collectors.joining("; "));
	}

	// the row of the take of that number, else none (-1)
	public static int indexOf(List<Row> rows, int number) {
		int index = rows.size() - 1;
		while (index >= 0 && rows.get(index).getNumber() != number) {
			index--;
		}
		return index;
	}

	// "m2b3", "m2b2.5"; the song's end, the first beat after its last measure
	static String position(TGSong song, long tick) {
		TGMeasureHeader header = headerAt(song, tick);
		boolean after = (tick >= header.getStart() + header.getLength());
		return (after ? "m" + (header.getNumber() + 1) + "b1" : "m" + header.getNumber() + "b" + beat(header, tick));
	}

	// the last measure starting at or before the tick
	private static TGMeasureHeader headerAt(TGSong song, long tick) {
		int index = 0;
		while (index + 1 < song.countMeasureHeaders() && song.getMeasureHeader(index + 1).getStart() <= tick) {
			index++;
		}
		return song.getMeasureHeader(index);
	}

	// the beat the tick is on in the measure, from 1, in the unit of its time signature: "3", "2.5"
	private static String beat(TGMeasureHeader header, long tick) {
		BigDecimal beats = BigDecimal.valueOf(tick - header.getStart()).divide(BigDecimal.valueOf(header.getTimeSignature().getDenominator().getTime()), 3, RoundingMode.HALF_UP);
		return beats.add(BigDecimal.ONE).stripTrailingZeros().toPlainString();
	}

	// "8.0": the take's samples at its rate, one decimal
	private static String seconds(TGTake take) {
		return String.format(Locale.ROOT, "%.1f", (double) take.countSamples() / take.getSampleRate());
	}
}
