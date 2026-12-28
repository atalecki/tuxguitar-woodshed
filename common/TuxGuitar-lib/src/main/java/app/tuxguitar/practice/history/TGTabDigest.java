package app.tuxguitar.practice.history;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGNote;
import app.tuxguitar.song.models.TGNoteEffect;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGStroke;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.song.models.TGVoice;

/**
 * The digest of a measure's tab on its own: its notes as written on a tab track, whatever the tempo, whatever take
 * recorded it and whatever the other measures hold. What it reads (read): the track's tuning (each string's open key,
 * and the track's transposition), then each note, by beat, voice and string: where its beat starts in the measure, its
 * beat's stroke, its voice and written length, its string and fret, whether it is tied, and the effects that change
 * what is played or how it is scored (dead, ghost, palm mute, slide, vibrato, staccato, let ring, tremolo picking, a
 * trill's fret, a harmonic, a grace note, a bend's and a tremolo bar's points). Rests, dynamics, lyrics, chords and
 * text are no notes. Two measures holding the same notes have the same digest. A pure function of the measure.
 */
public final class TGTabDigest {

	// a digest is so many bytes of the SHA-256 of the reading, in hexadecimal
	private static final int BYTES = 8;

	// what a note's effect adds to its reading, by name: null or false for an effect it has not
	private static final Map<String, Function<TGNoteEffect, Object>> EFFECTS = new LinkedHashMap<String, Function<TGNoteEffect, Object>>();

	static {
		EFFECTS.put("dead", TGNoteEffect::isDeadNote);
		EFFECTS.put("ghost", TGNoteEffect::isGhostNote);
		EFFECTS.put("palm-mute", TGNoteEffect::isPalmMute);
		EFFECTS.put("slide", TGNoteEffect::isSlide);
		EFFECTS.put("vibrato", TGNoteEffect::isVibrato);
		EFFECTS.put("staccato", TGNoteEffect::isStaccato);
		EFFECTS.put("let-ring", TGNoteEffect::isLetRing);
		EFFECTS.put("tremolo-picking", TGNoteEffect::isTremoloPicking);
		EFFECTS.put("trill", effect -> (effect.isTrill() ? effect.getTrill().getFret() : null));
		EFFECTS.put("harmonic", effect -> (effect.isHarmonic() ? effect.getHarmonic().getType() + ":" + effect.getHarmonic().getData() : null));
		EFFECTS.put("grace", effect -> (effect.isGrace() ? effect.getGrace().getFret() + ":" + effect.getGrace().getDuration() + ":" + effect.getGrace().isOnBeat() + ":"
			+ effect.getGrace().isDead() : null));
		EFFECTS.put("bend", effect -> (effect.isBend() ? effect.getBend().getPoints().stream().map(point -> point.getPosition() + ":" + point.getValue())
			.collect(Collectors.joining(",")) : null));
		EFFECTS.put("tremolo-bar", effect -> (effect.isTremoloBar() ? effect.getTremoloBar().getPoints().stream().map(point -> point.getPosition() + ":" + point.getValue())
			.collect(Collectors.joining(",")) : null));
	}

	private TGTabDigest() {
	}

	// what the tab of each measure of each tab track of the song is, read from the song each time it is asked: none
	// for a track the song has not, an audio track, or a measure the song has not
	public static TGTabDigests of(TGSong song) {
		return (tabTrack, measure) -> {
			TGTrack tab = tabTrack(song, tabTrack);
			TGMeasure written = (tab != null ? tab.getMeasure(measure - 1) : null);
			return (written != null ? of(tab, written) : null);
		};
	}

	// the song's track of that number, unless it is an audio track; null when there is none
	private static TGTrack tabTrack(TGSong song, int number) {
		Iterator<TGTrack> tracks = song.getTracks();
		while (tracks.hasNext()) {
			TGTrack track = tracks.next();
			if (track.getNumber() == number && !track.isAudio()) {
				return track;
			}
		}
		return null;
	}

	// the digest of the tab track's measure
	public static String of(TGTrack tab, TGMeasure measure) {
		return TGHistoryDigest.hex(read(tab, measure), BYTES);
	}

	// "tuning 64 59 55 50 45 40 +0", then a line per note: "960 v0 4 1/1 s1 f3 vibrato trill=5" (a quarter note on
	// the measure's second beat, string 1 fret 3)
	static String read(TGTrack tab, TGMeasure measure) {
		List<String> lines = new ArrayList<String>();
		lines.add("tuning " + tab.getStrings().stream().map(string -> String.valueOf(string.getValue())).collect(Collectors.joining(" ")) + " +" + tab.getOffset());
		measure.getBeats().stream().sorted(Comparator.comparingLong(TGBeat::getStart)).forEach(beat -> {
			for (int index = 0; index < beat.countVoices(); index++) {
				TGVoice voice = beat.getVoice(index);
				voice.getNotes().stream().sorted(Comparator.comparingInt(TGNote::getString)).forEach(note -> lines.add((beat.getStart() - measure.getStart())
					+ read(beat.getStroke()) + " v" + voice.getIndex() + " " + read(voice.getDuration()) + " " + read(note)));
			}
		});
		return String.join("\n", lines);
	}

	// " stroke-1:8" for a stroke down of an eighth; nothing without a stroke
	private static String read(TGStroke stroke) {
		return (stroke.getDirection() != TGStroke.STROKE_NONE ? " stroke" + stroke.getDirection() + ":" + stroke.getValue() : "");
	}

	// "8. 3/2": a dotted eighth of a triplet
	private static String read(TGDuration duration) {
		return duration.getValue() + (duration.isDotted() ? "." : "") + (duration.isDoubleDotted() ? ".." : "") + " " + duration.getDivision().getEnters() + "/"
			+ duration.getDivision().getTimes();
	}

	// "s1 f3 tied vibrato trill=5"
	private static String read(TGNote note) {
		StringBuilder read = new StringBuilder("s" + note.getString() + " f" + note.getValue() + (note.isTiedNote() ? " tied" : ""));
		EFFECTS.forEach((name, reading) -> {
			Object effect = reading.apply(note.getEffect());
			if (Boolean.TRUE.equals(effect)) {
				read.append(" ").append(name);
			} else if (effect != null && !Boolean.FALSE.equals(effect)) {
				read.append(" ").append(name).append("=").append(effect);
			}
		});
		return read.toString();
	}
}
