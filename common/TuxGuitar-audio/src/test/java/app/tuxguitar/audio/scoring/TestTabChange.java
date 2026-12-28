package app.tuxguitar.audio.scoring;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;

import org.junit.jupiter.api.Test;

import app.tuxguitar.audio.scoring.TGExpectedNote.Rule;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGAudioInput;
import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGNote;
import app.tuxguitar.song.models.TGScoredNote;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTakeClip;
import app.tuxguitar.song.models.TGTakeScore;
import app.tuxguitar.song.models.TGTrack;

/**
 * Whether the tab has changed since a take was scored, measure by measure: the take's result keeps a digest of the
 * expected notes of each measure the take covers, and a measure has changed when they give another one now.
 *
 * Three measures of 4/4; track 1 (the tab) has a quarter note on each measure's first beat; track 2 is an audio track
 * whose take covers measures 1 and 2, at 120 bpm.
 */
public class TestTabChange {

	private final TGSongManager songManager = new TGSongManager();
	private final TGSong song = songManager.newSong();
	private final TGTrack tab = song.getTrack(0);
	private final TGTrack audio;
	private final TGTake take = new TGTake(1, new float[4 * 48000], 48000);

	public TestTabChange() {
		songManager.addNewMeasureBeforeEnd(song);
		songManager.addNewMeasureBeforeEnd(song);
		audio = songManager.addAudioTrack(song, TGAudioInput.mono(1));
		for (int index = 0; index < 3; index++) {
			TGMeasure measure = tab.getMeasure(index);
			TGBeat beat = songManager.getFactory().newBeat();
			beat.setPreciseStart(TGDuration.toPreciseTime(measure.getStart()));
			songManager.getMeasureManager().addBeat(measure, beat);
			beat.getVoice(0).setEmpty(false);
			TGNote note = songManager.getFactory().newNote();
			note.setString(1);
			note.setValue(index);
			beat.getVoice(0).addNote(note);
		}
		audio.getMeasure(0).addTakeClip(new TGTakeClip(take, 0, 3840, 0, 120));
		audio.getMeasure(1).addTakeClip(new TGTakeClip(take, 0, 3840, 96000, 120));
	}

	private TGNote note(int measure) {
		return tab.getMeasure(measure - 1).getBeat(0).getVoice(0).getNote(0);
	}

	// the take's result as scored now against track 1: only what the tab held matters here
	private TGTakeScore scored(int tabTrack) {
		TGTakePlacement placement = TGTakePlacement.of(audio, take);
		return new TGTakeScore(tabTrack, "Normal", 0, 0, Collections.emptyList(), Collections.emptyList(), TGTabChange.digests(placement, TGExpectedNotes.of(tab, placement)));
	}

	private List<Integer> changed(TGTakeScore score) {
		return TGTabChange.changed(song, audio, take, score);
	}

	@Test
	public void eachMeasureTheTakeCoversHasADigestOfItsNotesAndNoneHasChangedUntilTheTabDoes() {
		TGTakeScore score = scored(1);
		assertEquals("[1, 2]", score.getTabDigests().keySet().toString());
		assertEquals(false, score.getTabDigests().get(1).equals(score.getTabDigests().get(2)));
		assertEquals(Collections.emptyList(), changed(score));
	}

	@Test
	public void aMeasureWhoseNotesChangedInWhatScoringComparesHasChanged() {
		TGTakeScore score = scored(1);
		note(2).setValue(5);
		assertEquals(List.of(2), changed(score));
		note(1).getEffect().setStaccato(true);
		assertEquals(List.of(1, 2), changed(score));
	}

	@Test
	public void anEffectScoringDoesNotCompareOrAMeasureTheTakeDoesNotCoverIsNoChange() {
		TGTakeScore score = scored(1);
		note(1).getEffect().setAccentuatedNote(true);
		note(3).setValue(7);
		assertEquals(Collections.emptyList(), changed(score));
	}

	@Test
	public void aMeasureTheTakeNoLongerCoversHasChanged() {
		TGTakeScore score = scored(1);
		audio.getMeasure(1).removeTake(take);
		assertEquals(List.of(2), changed(score));
	}

	// the tab track gone (no track of its number), or the number now an audio track's
	@Test
	public void everyMeasureHasChangedWhenTheTabTrackIsGone() {
		assertEquals(List.of(1, 2), changed(scored(5)));
		assertEquals(List.of(1, 2), changed(scored(2)));
	}

	// what scoring compares of a note; its digest, the first 16 hexadecimal digits of the SHA-256 of the notes' reading
	@Test
	public void aNotesReadingAndTheDigestOfReadings() {
		EnumSet<Rule> rules = EnumSet.of(Rule.BEND, Rule.VIBRATO);
		TGExpectedNote note = new TGExpectedNote(new TGScoredNote(2, 960, 3, 4, true, 59, false, false), 0.12345, 0.25, rules, new TGExpectedNote.Bend(200, 0.5, 1), 61);
		assertEquals("b960 s3 f4 g1 k59 at 1235 for 2500 [VIBRATO, BEND] bend 200 0.5 1.0 trill 61", TGTabChange.read(note));
		assertEquals("e3b0c44298fc1c14", TGTabChange.digest(Collections.emptyList()));
		assertEquals(16, TGTabChange.digest(List.of(note)).length());
	}
}
