package app.tuxguitar.song.models;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import app.tuxguitar.song.managers.TGSongManager;

/**
 * A take's score is kept by its audio track, per take, and goes along when the track is copied (cloned, or kept for
 * undo); a score holds what each note of the tab was judged, the extra notes, the tuning and what the tab held in each
 * measure, as given.
 */
public class TestTakeScore {

	private final TGSongManager songManager = new TGSongManager();
	private final TGSong song = songManager.newSong();
	private final TGTrack track = song.getTrack(0);
	private final TGTake take = new TGTake(1, new float[] {0f}, 44100);

	private static final TGScoredNote NOTE = new TGScoredNote(1, 480, 1, 2, false, 66, true, false);

	private static TGTakeScore score(List<TGNoteVerdict> verdicts, List<TGExtraNote> extras) {
		return new TGTakeScore(1, "Normal", 1000L, -20.0, verdicts, extras, Collections.emptyMap());
	}

	@Test
	public void aTrackKeepsNoScoreForATakeUntilOneIsSet() {
		assertNull(track.getTakeScore(take));
	}

	@Test
	public void aTrackKeepsTheScoreSetForEachTake() {
		TGTake other = new TGTake(2, new float[] {0f}, 44100);
		TGTakeScore first = score(Collections.emptyList(), Collections.emptyList());
		TGTakeScore second = score(Collections.emptyList(), Collections.emptyList());
		track.setTakeScore(take, first);
		track.setTakeScore(other, second);
		assertSame(first, track.getTakeScore(take));
		assertSame(second, track.getTakeScore(other));
	}

	@Test
	public void settingNoScoreTakesItAway() {
		track.setTakeScore(take, score(Collections.emptyList(), Collections.emptyList()));
		track.setTakeScore(take, null);
		assertNull(track.getTakeScore(take));
	}

	@Test
	public void aClonedTrackKeepsTheScoresOfItsTakes() {
		TGTakeScore score = score(Collections.emptyList(), Collections.emptyList());
		track.setTakeScore(take, score);
		TGTrack clone = track.clone(songManager.getFactory(), song);
		assertSame(score, clone.getTakeScore(take));
		clone.setTakeScore(take, null);
		assertSame(score, track.getTakeScore(take), "the clone's scores are its own");
	}

	@Test
	public void copyingATrackReplacesTheScoresItHad() {
		TGTrack other = track.clone(songManager.getFactory(), song);
		other.setTakeScore(take, score(Collections.emptyList(), Collections.emptyList()));
		other.copyFrom(songManager.getFactory(), song, track);
		assertNull(other.getTakeScore(take));
	}

	@Test
	public void aScoreHoldsWhatItWasGiven() {
		TGNoteVerdict missed = TGNoteVerdict.missed(NOTE);
		TGExtraNote extra = new TGExtraNote(2, 960, 100.0, 6900);
		java.util.Map<Integer, String> digests = new java.util.LinkedHashMap<Integer, String>();
		digests.put(3, "c0ffee");
		digests.put(2, "beef");
		TGTakeScore score = new TGTakeScore(3, "Strict", 1234L, 15.5, Arrays.asList(missed), Arrays.asList(extra), digests);
		digests.clear();
		assertEquals("3 Strict 1234 15.5", score.getTabTrack() + " " + score.getPreset() + " " + score.getScoredAt() + " " + score.getTuning());
		assertEquals("{3=c0ffee, 2=beef}", score.getTabDigests().toString());
		assertEquals(Arrays.asList(missed), score.getVerdicts());
		assertEquals(Arrays.asList(extra), score.getExtraNotes());
		assertEquals("2 960 100.0 6900", extra.getMeasure() + " " + extra.getBeat() + " " + extra.getOffset() + " " + extra.getCents());
	}

	@Test
	public void aScoresListsCannotBeChanged() {
		TGTakeScore score = score(new java.util.ArrayList<TGNoteVerdict>(Arrays.asList(TGNoteVerdict.missed(NOTE))), new java.util.ArrayList<TGExtraNote>());
		assertThrows(UnsupportedOperationException.class, () -> score.getVerdicts().clear());
		assertThrows(UnsupportedOperationException.class, () -> score.getExtraNotes().clear());
		assertThrows(UnsupportedOperationException.class, () -> score.getTabDigests().clear());
	}

	@Test
	public void aScoredNoteIsWhereTheTabHasIt() {
		TGScoredNote grace = new TGScoredNote(4, 240, 6, 12, true, 52, false, true);
		assertEquals("4 240 6 12 true 52 false true", grace.getMeasure() + " " + grace.getBeat() + " " + grace.getString() + " " + grace.getFret() + " "
			+ grace.isGrace() + " " + grace.getKey() + " " + grace.isJudgedOnLength() + " " + grace.isTimingOnly());
	}

	@Test
	public void aPlayedNoteHasItsCreditsAndHowFarOffItWas() {
		TGNoteVerdict.Played played = TGNoteVerdict.played(NOTE, 100.0, 0.5, 0.25, 0.75);
		assertEquals(TGNoteVerdict.Kind.PLAYED, played.getKind());
		assertSame(NOTE, played.getNote());
		assertEquals("100.0 0.5 0.25 0.75", played.getOffset() + " " + played.getTimingCredit() + " " + played.getHeld() + " " + played.getLengthCredit());
	}

	@Test
	public void aWrongPitchEarnsNoCreditsAndSaysWhatWasPlayed() {
		TGNoteVerdict.WrongPitched wrong = TGNoteVerdict.wrongPitch(NOTE, TGNoteVerdict.WrongPitch.BENT, 6700, 6800);
		assertEquals(TGNoteVerdict.Kind.WRONG_PITCH, wrong.getKind());
		assertEquals("BENT 6700 6800 0.0 0.0", wrong.getWhy() + " " + wrong.getPlayedCents() + " " + wrong.getExpectedCents() + " " + wrong.getTimingCredit() + " " + wrong.getLengthCredit());
	}

	@Test
	public void aMissedOrUnscoredNoteEarnsNoCredits() {
		for (TGNoteVerdict verdict : Arrays.asList(TGNoteVerdict.missed(NOTE), TGNoteVerdict.notScored(NOTE))) {
			assertEquals("0.0 0.0", verdict.getTimingCredit() + " " + verdict.getLengthCredit());
		}
		assertEquals(TGNoteVerdict.Kind.MISSED, TGNoteVerdict.missed(NOTE).getKind());
		assertEquals(TGNoteVerdict.Kind.NOT_SCORED, TGNoteVerdict.notScored(NOTE).getKind());
	}

	@Test
	public void onlyAPlayedNoteIsAtTheRightPitch() {
		assertTrue(TGNoteVerdict.played(NOTE, 0, 1, 1, 1).isRightPitch());
		assertFalse(TGNoteVerdict.wrongPitch(NOTE, TGNoteVerdict.WrongPitch.PLAYED, 6500, 6600).isRightPitch());
		assertFalse(TGNoteVerdict.missed(NOTE).isRightPitch());
	}
}
