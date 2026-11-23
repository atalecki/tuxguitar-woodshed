package app.tuxguitar.audio.scoring;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import app.tuxguitar.audio.scoring.TGExpectedNote.Rule;
import app.tuxguitar.song.factory.TGFactory;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.song.models.TGNote;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGStroke;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTakeClip;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.song.models.effects.TGEffectBend;
import app.tuxguitar.song.models.effects.TGEffectGrace;
import app.tuxguitar.song.models.effects.TGEffectHarmonic;
import app.tuxguitar.song.models.effects.TGEffectTremoloBar;
import app.tuxguitar.song.models.effects.TGEffectTrill;

/**
 * The expected notes of a tab track where a take is: what TuxGuitar plays there, at its key, where it starts in the
 * take and how long it sounds at the tempo the take was recorded at. A new song: 4/4, standard tuning (string 1 E4,
 * key 64, to string 6 E2, key 40); a take of 48000 Hz samples, its clips at 120 bpm (a quarter note: 0.5 s).
 */
public class TestExpectedNotes {

	private static final int RATE = 48000;

	private final TGSongManager songManager = new TGSongManager();
	private final TGFactory factory = songManager.getFactory();
	private final TGSong song = songManager.newSong();
	private final TGTrack track = song.getTrack(0);
	private final TGTake take = new TGTake(1, new float[] {0f}, RATE);

	public TestExpectedNotes() {
		songManager.addNewMeasureBeforeEnd(song);
		songManager.addNewMeasureBeforeEnd(song);
	}

	// a note on the measure's quarter (from 0) lasting the duration value
	private TGNote note(int measure, int quarter, int duration, int string, int fret) {
		return noteAt(measure, quarter * TGDuration.QUARTER_TIME, duration, string, fret);
	}

	// a note so many ticks into the measure, lasting the duration value
	private TGNote noteAt(int measure, long ticks, int duration, int string, int fret) {
		TGMeasure tab = track.getMeasure(measure);
		long start = tab.getStart() + ticks;
		TGBeat beat = songManager.getMeasureManager().getBeat(tab, start);
		if (beat == null) {
			beat = factory.newBeat();
			beat.setPreciseStart(TGDuration.toPreciseTime(start));
			songManager.getMeasureManager().addBeat(tab, beat);
		}
		beat.getVoice(0).setEmpty(false);
		beat.getVoice(0).getDuration().setValue(duration);
		TGNote note = factory.newNote();
		note.setString(string);
		note.setValue(fret);
		beat.getVoice(0).addNote(note);
		return note;
	}

	private TGNote quarter(int measure, int quarter, int string, int fret) {
		return note(measure, quarter, TGDuration.QUARTER, string, fret);
	}

	// the measures given wholly in the take, one after the other from its first sample, at the tempo
	private TGTakePlacement placement(double tempo, int... measures) {
		List<TGMeasureHeader> headers = new ArrayList<TGMeasureHeader>();
		List<TGTakeClip> clips = new ArrayList<TGTakeClip>();
		int first = 0;
		for (int measure : measures) {
			TGMeasureHeader header = song.getMeasureHeader(measure);
			headers.add(header);
			clips.add(new TGTakeClip(take, 0, header.getLength(), first, tempo));
			first += TGTakeClip.samples(header.getLength(), tempo, RATE);
		}
		return new TGTakePlacement(headers, clips);
	}

	private List<TGExpectedNote> expected(int... measures) {
		return TGExpectedNotes.of(track, placement(120, measures));
	}

	// "m1b2 1:2 66 at 0.5 for 0.5"
	private static String read(List<TGExpectedNote> notes) {
		return notes.stream().map(note -> "m" + note.getNote().getMeasure() + "b" + (note.getNote().getBeat() / TGDuration.QUARTER_TIME + 1) + (note.getNote().isGrace() ? " grace " : " ")
			+ note.getNote().getString() + ":" + note.getNote().getFret() + " " + note.getNote().getKey() + " at " + note.getStart() + " for " + note.getLength())
			.collect(Collectors.joining(", "));
	}

	@Test
	public void eachNoteWhereTheTakeIsAtItsKeyFromItsBeatForItsLength() {
		quarter(0, 0, 1, 0);
		quarter(0, 1, 1, 2);
		quarter(1, 0, 2, 1);
		quarter(2, 0, 1, 5);
		assertEquals("m1b1 1:0 64 at 0.0 for 0.5, m1b2 1:2 66 at 0.5 for 0.5, m2b1 2:1 60 at 2.0 for 0.5", read(expected(0, 1)));
		assertEquals("m3b1 1:5 69 at 0.0 for 0.5", read(expected(2)));
	}

	@Test
	public void aChordsNotesStartTogetherALowerStringFirst() {
		quarter(0, 0, 1, 0);
		quarter(0, 0, 6, 0);
		quarter(0, 0, 3, 2);
		assertEquals("6 3 1", expected(0).stream().map(note -> String.valueOf(note.getNote().getString())).collect(Collectors.joining(" ")));
	}

	@Test
	public void onlyTheNotesWithinTheTakesPartOfAMeasureAreExpected() {
		quarter(0, 0, 1, 0);
		quarter(0, 1, 1, 2);
		quarter(0, 2, 1, 3);
		List<TGMeasureHeader> headers = new ArrayList<TGMeasureHeader>();
		headers.add(song.getMeasureHeader(0));
		List<TGTakeClip> clips = new ArrayList<TGTakeClip>();
		clips.add(new TGTakeClip(take, TGDuration.QUARTER_TIME, 2 * TGDuration.QUARTER_TIME, 0, 120));
		assertEquals("m1b2 1:2 66 at 0.0 for 0.5", read(TGExpectedNotes.of(track, new TGTakePlacement(headers, clips))));
	}

	@Test
	public void theTempoTheTakeWasRecordedAtGivesTheSeconds() {
		quarter(0, 1, 1, 2);
		assertEquals("m1b2 1:2 66 at 1.0 for 1.0", read(TGExpectedNotes.of(track, placement(60, 0))));
	}

	@Test
	public void theTracksTranspositionAndANaturalHarmonicGiveTheKey() {
		TGNote harmonic = quarter(0, 0, 6, 12);
		TGEffectHarmonic natural = factory.newEffectHarmonic();
		natural.setType(TGEffectHarmonic.TYPE_NATURAL);
		harmonic.getEffect().setHarmonic(natural);
		quarter(0, 1, 1, 0);
		track.setOffset(2);
		assertEquals("54 66", expected(0).stream().map(note -> String.valueOf(note.getNote().getKey())).collect(Collectors.joining(" ")));
	}

	@Test
	public void aTiedNoteIsNotExpectedItLengthensTheNoteItContinues() {
		note(0, 0, TGDuration.HALF, 1, 0);
		note(0, 2, TGDuration.HALF, 1, 0).setTiedNote(true);
		note(1, 0, TGDuration.QUARTER, 1, 0).setTiedNote(true);
		assertEquals("m1b1 1:0 64 at 0.0 for 2.5", read(expected(0, 1)));
	}

	@Test
	public void staccatoHalvesTheWrittenLength() {
		quarter(0, 0, 1, 0).getEffect().setStaccato(true);
		assertEquals("m1b1 1:0 64 at 0.0 for 0.25", read(expected(0)));
	}

	@Test
	public void aGraceNoteIsANoteOfItsOwnBeforeTheBeatOrOnItWhenThereIsNoRoom() {
		TGEffectGrace grace = factory.newEffectGrace();
		grace.setFret(4);
		grace.setDuration(TGEffectGrace.DURATION_SIXTEENTH);
		quarter(0, 1, 1, 2).getEffect().setGrace(grace);
		quarter(0, 0, 1, 0).getEffect().setGrace(grace.clone(factory));
		assertEquals("m1b1 grace 1:4 68 at 0.0 for 0.125, m1b1 1:0 64 at 0.125 for 0.375, m1b2 grace 1:4 68 at 0.375 for 0.125, m1b2 1:2 66 at 0.5 for 0.5",
			read(expected(0)));
		TGExpectedNote first = expected(0).get(0);
		assertEquals("[GRACE] false", EnumRules.of(first) + " " + first.getNote().isJudgedOnLength());
	}

	@Test
	public void eachEffectBringsItsRules() {
		quarter(0, 0, 1, 0).getEffect().setDeadNote(true);
		quarter(0, 1, 2, 0).getEffect().setGhostNote(true);
		quarter(0, 2, 3, 0).getEffect().setPalmMute(true);
		quarter(0, 3, 4, 0).getEffect().setLetRing(true);
		quarter(1, 0, 1, 0).getEffect().setVibrato(true);
		quarter(1, 1, 1, 0).getEffect().setSlide(true);
		quarter(1, 2, 1, 0).getEffect().setTremoloPicking(factory.newEffectTremoloPicking());
		quarter(1, 3, 1, 0).getEffect().setHammer(true);
		assertEquals("[DEAD], [GHOST], [NEVER_SHORT], [], [VIBRATO], [NEVER_SHORT, SLIDE], [TREMOLO_PICKING], []",
			expected(0, 1).stream().map(EnumRules::of).collect(Collectors.joining(", ")));
		assertEquals("false true", expected(0).get(0).getNote().isJudgedOnLength() + " " + expected(0).get(0).getNote().isTimingOnly());
	}

	@Test
	public void aBendsFurthestPointATremoloBarsAndATrillsOtherKey() {
		TGEffectBend bend = factory.newEffectBend();
		bend.addPoint(0, 0);
		bend.addPoint(6, 4 * TGEffectBend.SEMITONE_LENGTH);
		bend.addPoint(12, 2 * TGEffectBend.SEMITONE_LENGTH);
		quarter(0, 0, 1, 2).getEffect().setBend(bend);
		TGEffectTremoloBar bar = factory.newEffectTremoloBar();
		bar.addPoint(0, 1);
		bar.addPoint(6, -2);
		bar.addPoint(12, 0);
		quarter(0, 1, 1, 2).getEffect().setTremoloBar(bar);
		TGEffectTrill trill = factory.newEffectTrill();
		trill.setFret(3);
		quarter(0, 2, 1, 2).getEffect().setTrill(trill);
		quarter(0, 3, 1, 2);
		assertEquals("[BEND] 200 0, [BEND] -200 0, [TRILL] 0 67, [] 0 0",
			expected(0).stream().map(note -> EnumRules.of(note) + " " + note.getBend() + " " + note.getTrillKey()).collect(Collectors.joining(", ")));
		assertEquals("0.5 0.5, 0.5 0.5, 0.0 0.0, 0.0 0.0", expected(0).stream().map(note -> note.getBendHold().getFrom() + " " + note.getBendHold().getTo()).collect(Collectors.joining(", ")));
	}

	@Test
	public void aBendIsHeldAtItsFurthestPointFromTheFirstPointThereToTheLastOfItsRun() {
		quarter(0, 0, 1, 2).getEffect().setBend(bend(0, 0, 6, 4, 12, 4));
		quarter(0, 1, 1, 2).getEffect().setBend(bend(0, 0, 3, 4, 6, 4, 9, 0, 12, 0));
		quarter(0, 2, 1, 2).getEffect().setBend(bend(0, 0, 12, 4));
		quarter(0, 3, 1, 2).getEffect().setBend(bend(0, 0, 3, 4, 6, 2, 9, 4, 12, 4));
		assertEquals("200 0.5 1.0, 200 0.25 0.5, 200 1.0 1.0, 200 0.25 0.25",
			expected(0).stream().map(note -> note.getBend() + " " + note.getBendHold().getFrom() + " " + note.getBendHold().getTo()).collect(Collectors.joining(", ")));
	}

	// a bend of the points given as position, value pairs (a value counts quarter tones)
	private TGEffectBend bend(int... points) {
		TGEffectBend bend = factory.newEffectBend();
		for (int index = 0; index < points.length; index += 2) {
			bend.addPoint(points[index], points[index + 1] * TGEffectBend.SEMITONE_LENGTH);
		}
		return bend;
	}

	// each note's string, then where it starts and how long it sounds, in milliseconds to a tenth
	private static String times(List<TGExpectedNote> notes) {
		return notes.stream().map(note -> note.getNote().getString() + " " + Math.round(note.getStart() * 10000) / 10.0 + " " + Math.round(note.getLength() * 10000) / 10.0)
			.collect(Collectors.joining(", "));
	}

	@Test
	public void aTripletFeelSwingsAPairOfEighthsAsTuxGuitarPlaysThem() {
		song.getMeasureHeader(0).setTripletFeel(TGMeasureHeader.TRIPLET_FEEL_EIGHTH);
		noteAt(0, 0, TGDuration.EIGHTH, 1, 0);
		noteAt(0, TGDuration.QUARTER_TIME / 2, TGDuration.EIGHTH, 2, 0);
		assertEquals("1 0.0 333.3, 2 333.3 166.7", times(expected(0)));
		assertEquals("m1b1 1:0, m1b1 2:0", expected(0).stream().map(note -> "m1b" + (note.getNote().getBeat() / TGDuration.QUARTER_TIME + 1) + " " + note.getNote().getString() + ":" + note.getNote().getFret())
			.collect(Collectors.joining(", ")));
		assertEquals(TGDuration.QUARTER_TIME / 2, expected(0).get(1).getNote().getBeat());
	}

	@Test
	public void aStrokeDelaysEachStringAsTuxGuitarStrumsAndShortensItByAsMuch() {
		quarter(0, 0, 1, 0);
		quarter(0, 0, 2, 0);
		quarter(0, 0, 3, 0);
		TGBeat beat = track.getMeasure(0).getBeat(0);
		beat.getStroke().setDirection(TGStroke.STROKE_DOWN);
		beat.getStroke().setValue(TGDuration.SIXTEENTH);
		assertEquals("3 0.0 500.0, 2 15.6 484.4, 1 31.3 468.8", times(expected(0)));
		beat.getStroke().setDirection(TGStroke.STROKE_UP);
		assertEquals("1 0.0 500.0, 2 15.6 484.4, 3 31.3 468.8", times(expected(0)));
	}

	@Test
	public void aGraceNoteGoesBeforeItsNoteWhereTheStrokePlaysIt() {
		TGEffectGrace grace = factory.newEffectGrace();
		grace.setFret(4);
		grace.setDuration(TGEffectGrace.DURATION_SIXTEENTH);
		quarter(0, 1, 2, 0);
		quarter(0, 1, 1, 2).getEffect().setGrace(grace);
		TGBeat beat = track.getMeasure(0).getBeat(0);
		beat.getStroke().setDirection(TGStroke.STROKE_DOWN);
		beat.getStroke().setValue(TGDuration.SIXTEENTH);
		assertEquals("1 390.6 125.0, 2 500.0 500.0, 1 515.6 484.4", times(expected(0)));
	}

	/** The rules a note has, in the order they are declared. */
	private static final class EnumRules {
		static String of(TGExpectedNote note) {
			return java.util.Arrays.stream(Rule.values()).filter(note::has).collect(Collectors.toList()).toString();
		}
	}
}
