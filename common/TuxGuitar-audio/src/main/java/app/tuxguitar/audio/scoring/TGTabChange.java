package app.tuxguitar.audio.scoring;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import app.tuxguitar.audio.scoring.TGExpectedNote.Rule;
import app.tuxguitar.song.models.TGScoredNote;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTakeScore;
import app.tuxguitar.song.models.TGTrack;

/**
 * Whether the tab has changed since a take was scored, measure by measure. A take's result keeps, for each measure the
 * take covers, the digest of the expected notes it gave then: what scoring compares (each note's place in the tab,
 * fret and key, start and written length to a tenth of a millisecond, the rules its effects bring, its bend and its
 * trill's other key). A measure has changed since when the expected notes it gives now have another digest, or the
 * take no longer covers it, or the tab track is gone. A pure function of the song.
 */
public final class TGTabChange {

	// a digest is the first so many hexadecimal digits of the SHA-256 of the notes' reading
	private static final int DIGITS = 16;

	private TGTabChange() {
	}

	// the digest of the expected notes of each measure the take covers, in its order, by measure number
	public static Map<Integer, String> digests(TGTakePlacement placement, List<TGExpectedNote> expected) {
		Map<Integer, String> digests = new LinkedHashMap<Integer, String>();
		for (int placed = 0; placed < placement.count(); placed++) {
			int measure = placement.getHeader(placed).getNumber();
			digests.put(measure, digest(expected.stream().filter(note -> note.getNote().getMeasure() == measure).collect(Collectors.toList())));
		}
		return digests;
	}

	// the measures of the take's result whose tab has changed since it was scored, in the take's order
	public static List<Integer> changed(TGSong song, TGTrack track, TGTake take, TGTakeScore score) {
		Map<Integer, String> now = now(song, track, take, score.getTabTrack());
		return score.getTabDigests().entrySet().stream().filter(scored -> !scored.getValue().equals(now.get(scored.getKey()))).map(Map.Entry::getKey)
			.collect(Collectors.toList());
	}

	// the digests the tab track gives now where the take is; none when the song has no such tab track
	private static Map<Integer, String> now(TGSong song, TGTrack track, TGTake take, int tabTrack) {
		Iterator<TGTrack> tracks = song.getTracks();
		while (tracks.hasNext()) {
			TGTrack tab = tracks.next();
			if (tab.getNumber() == tabTrack && !tab.isAudio()) {
				TGTakePlacement placement = TGTakePlacement.of(track, take);
				return digests(placement, TGExpectedNotes.of(tab, placement));
			}
		}
		return Collections.emptyMap();
	}

	// the digest of the notes' reading
	static String digest(List<TGExpectedNote> notes) {
		List<String> read = new ArrayList<String>();
		notes.forEach(note -> read.add(read(note)));
		try {
			byte[] hash = MessageDigest.getInstance("SHA-256").digest(String.join("\n", read).getBytes(StandardCharsets.UTF_8));
			StringBuilder hex = new StringBuilder();
			for (int index = 0; index < DIGITS / 2; index++) {
				hex.append(String.format("%02x", hash[index]));
			}
			return hex.toString();
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("every Java has SHA-256", e);
		}
	}

	// "b960 s1 f2 g0 k66 at 5000 for 5000 [] bend 0 0.0 0.0 trill 0": what scoring compares of the note, its times in
	// tenths of a millisecond
	static String read(TGExpectedNote note) {
		TGScoredNote scored = note.getNote();
		TGExpectedNote.Bend bend = note.getBendHold();
		List<Rule> rules = Arrays.stream(Rule.values()).filter(note::has).collect(Collectors.toList());
		return "b" + scored.getBeat() + " s" + scored.getString() + " f" + scored.getFret() + " g" + (scored.isGrace() ? 1 : 0) + " k" + scored.getKey() + " at "
			+ Math.round(note.getStart() * 10000) + " for " + Math.round(note.getLength() * 10000) + " " + rules + " bend " + bend.getCents() + " " + bend.getFrom() + " "
			+ bend.getTo() + " trill " + note.getTrillKey();
	}
}
