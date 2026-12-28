package app.tuxguitar.practice.history;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.Consumer;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import app.tuxguitar.song.factory.TGFactory;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGAudioInput;
import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGNote;
import app.tuxguitar.song.models.TGNoteEffect;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGStroke;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.song.models.effects.TGEffectBend;
import app.tuxguitar.song.models.effects.TGEffectGrace;
import app.tuxguitar.song.models.effects.TGEffectHarmonic;
import app.tuxguitar.song.models.effects.TGEffectTremoloBar;
import app.tuxguitar.song.models.effects.TGEffectTrill;

/**
 * The digest of a measure's tab on its own (TGTabDigest): what it reads of the measure's notes as written, that two
 * measures holding the same notes have the same digest whatever the tempo and wherever they are, and that the digests
 * of a song are read from it as it is when asked.
 */
public class TestTabDigest {

	private static final String TUNING = "tuning 64 59 55 50 45 40 +0";

	private final TGSongManager manager = new TGSongManager();
	private final TGFactory factory = manager.getFactory();
	private final TGSong song = manager.newSong();
	private final TGTrack tab = song.getTrack(0);

	public TestTabDigest() {
		manager.addNewMeasureBeforeEnd(song);
	}

	private TGMeasure measure(int number) {
		return tab.getMeasure(number - 1);
	}

	// a quarter note on the beat (from 1) of the measure (from 1), in the voice
	private TGNote note(int measure, int beat, int voice, int string, int fret) {
		TGNote note = factory.newNote();
		note.setString(string);
		note.setValue(fret);
		TGMeasure written = measure(measure);
		long start = written.getStart() + (beat - 1) * TGDuration.QUARTER_TIME;
		TGBeat at = written.getBeats().stream().filter(added -> added.getStart() == start).findFirst().orElseGet(() -> {
			TGBeat added = factory.newBeat();
			added.setStart(start);
			manager.getMeasureManager().addBeat(written, added);
			return added;
		});
		at.getVoice(voice).addNote(note);
		return note;
	}

	private String read(int measure) {
		return TGTabDigest.read(tab, measure(measure));
	}

	@Test
	public void aMeasureWithoutNotesReadsItsTrackTuningAlone() {
		assertEquals(TUNING, read(1));
	}

	@Test
	public void eachNoteIsReadWhereItIsWrittenByBeatVoiceAndString() {
		note(1, 2, 0, 2, 0);
		note(1, 2, 0, 1, 3);
		note(1, 1, 1, 6, 12);
		assertEquals(TUNING + "\n0 v1 4 1/1 s6 f12\n960 v0 4 1/1 s1 f3\n960 v0 4 1/1 s2 f0", read(1));
	}

	@Test
	public void aNotesWrittenLengthIsRead() {
		TGDuration duration = note(1, 1, 0, 1, 3).getVoice().getDuration();
		duration.setValue(TGDuration.EIGHTH);
		duration.setDotted(true);
		duration.getDivision().setEnters(3);
		duration.getDivision().setTimes(2);
		assertEquals(TUNING + "\n0 v0 8. 3/2 s1 f3", read(1));
		duration.setDotted(false);
		duration.setDoubleDotted(true);
		assertEquals(TUNING + "\n0 v0 8.. 3/2 s1 f3", read(1));
	}

	@Test
	public void aTiedNoteAndItsBeatsStrokeAreRead() {
		TGNote note = note(1, 1, 0, 1, 3);
		note.setTiedNote(true);
		TGBeat beat = note.getVoice().getBeat();
		beat.getStroke().setDirection(TGStroke.STROKE_DOWN);
		beat.getStroke().setValue(TGDuration.EIGHTH);
		assertEquals(TUNING + "\n0 stroke-1:8 v0 4 1/1 s1 f3 tied", read(1));
	}

	@Test
	public void theTracksTuningAndTranspositionAreRead() {
		tab.getStrings().get(5).setValue(38);
		tab.setOffset(2);
		assertEquals("tuning 64 59 55 50 45 38 +2", read(1));
	}

	// each effect read, by its reading
	private Map<String, Consumer<TGNoteEffect>> effects() {
		Map<String, Consumer<TGNoteEffect>> effects = new LinkedHashMap<String, Consumer<TGNoteEffect>>();
		effects.put("dead", effect -> effect.setDeadNote(true));
		effects.put("ghost", effect -> effect.setGhostNote(true));
		effects.put("palm-mute", effect -> effect.setPalmMute(true));
		effects.put("slide", effect -> effect.setSlide(true));
		effects.put("vibrato", effect -> effect.setVibrato(true));
		effects.put("staccato", effect -> effect.setStaccato(true));
		effects.put("let-ring", effect -> effect.setLetRing(true));
		effects.put("tremolo-picking", effect -> effect.setTremoloPicking(factory.newEffectTremoloPicking()));
		effects.put("trill=5", effect -> {
			TGEffectTrill trill = factory.newEffectTrill();
			trill.setFret(5);
			effect.setTrill(trill);
		});
		effects.put("harmonic=" + TGEffectHarmonic.TYPE_ARTIFICIAL + ":7", effect -> {
			TGEffectHarmonic harmonic = factory.newEffectHarmonic();
			harmonic.setType(TGEffectHarmonic.TYPE_ARTIFICIAL);
			harmonic.setData(7);
			effect.setHarmonic(harmonic);
		});
		effects.put("grace=2:3:true:true", effect -> {
			TGEffectGrace grace = factory.newEffectGrace();
			grace.setFret(2);
			grace.setDuration(3);
			grace.setOnBeat(true);
			grace.setDead(true);
			effect.setGrace(grace);
		});
		effects.put("bend=0:0,6:4", effect -> {
			TGEffectBend bend = factory.newEffectBend();
			bend.addPoint(0, 0);
			bend.addPoint(6, 4);
			effect.setBend(bend);
		});
		effects.put("tremolo-bar=0:0,9:-2", effect -> {
			TGEffectTremoloBar bar = factory.newEffectTremoloBar();
			bar.addPoint(0, 0);
			bar.addPoint(9, -2);
			effect.setTremoloBar(bar);
		});
		return effects;
	}

	// each on a note of its own: beat 1 of measure 1 has it, measure 2's the same note without
	@Test
	public void anEffectThatChangesWhatIsPlayedIsRead() {
		note(2, 1, 0, 1, 3);
		effects().forEach((reading, set) -> {
			TGNote note = note(1, 1, 0, 1, 3);
			set.accept(note.getEffect());
			assertEquals(TUNING + "\n0 v0 4 1/1 s1 f3 " + reading, read(1));
			assertEquals(TUNING + "\n0 v0 4 1/1 s1 f3", read(2));
			note.getVoice().removeNote(note);
		});
	}

	@Test
	public void effectsAreReadInOneOrder() {
		TGNoteEffect effect = note(1, 1, 0, 1, 3).getEffect();
		effect.setVibrato(true);
		effect.setGhostNote(true);
		assertEquals(TUNING + "\n0 v0 4 1/1 s1 f3 ghost vibrato", read(1));
	}

	@Test
	public void theDigestIs16HexadecimalDigitsOfTheReading() {
		note(1, 1, 0, 1, 3);
		String digest = TGTabDigest.of(tab, measure(1));
		assertTrue(digest.matches("[0-9a-f]{16}"), digest);
		assertEquals(TGHistoryDigest.hex(read(1), 8), digest);
	}

	@Test
	public void theSameNotesInAnotherMeasureAtAnotherTempoHaveTheSameDigest() {
		note(1, 2, 0, 1, 3);
		note(2, 2, 0, 1, 3);
		song.getMeasureHeader(1).getTempo().setQuarterValue(60);
		assertEquals(TGTabDigest.of(tab, measure(1)), TGTabDigest.of(tab, measure(2)));
	}

	@Test
	public void anotherFretAnotherDigest() {
		TGNote note = note(1, 2, 0, 1, 3);
		String before = TGTabDigest.of(tab, measure(1));
		note.setValue(4);
		assertNotEquals(before, TGTabDigest.of(tab, measure(1)));
	}

	@Test
	public void aSongsDigestsAreItsTabTracksMeasuresAsTheyAreWhenAsked() {
		TGTabDigests digests = TGTabDigest.of(song);
		String empty = digests.of(1, 2);
		assertEquals(TGTabDigest.of(tab, measure(2)), empty);
		note(2, 1, 0, 1, 3);
		assertNotEquals(empty, digests.of(1, 2));
		assertEquals(TGTabDigest.of(tab, measure(2)), digests.of(1, 2));
	}

	@Test
	public void aSongHasNoDigestOfATrackOrMeasureItHasNot() {
		TGTabDigests digests = TGTabDigest.of(song);
		assertNull(digests.of(2, 1));
		assertNull(digests.of(1, 0));
		assertNull(digests.of(1, 3));
	}

	@Test
	public void anAudioTrackHasNoTab() {
		TGTrack audio = manager.addTrack(song);
		assertEquals(TGTabDigest.of(audio, audio.getMeasure(0)), TGTabDigest.of(song).of(2, 1));
		manager.getChannel(song, audio.getChannelId()).setAudioInput(TGAudioInput.mono(1));
		assertNull(TGTabDigest.of(song).of(2, 1));
	}

	@Test
	public void theDigestOfATextIsTheFirstBytesOfItsSha256() {
		assertEquals("ba7816bf8f01cfea", TGHistoryDigest.hex("abc", 8));
		assertEquals("ba78", TGHistoryDigest.hex("abc", 2));
	}
}
