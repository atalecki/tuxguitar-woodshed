package app.tuxguitar.audio.scoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import app.tuxguitar.audio.TGSongTime;
import app.tuxguitar.audio.TGTakes;
import app.tuxguitar.audio.TGTimeline;
import app.tuxguitar.editor.TuxGuitarMessages;
import app.tuxguitar.player.base.MidiPlayerMode;
import app.tuxguitar.song.factory.TGFactory;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGAudioInput;
import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGChannel;
import app.tuxguitar.song.models.TGDuration;
import app.tuxguitar.song.models.TGMeasure;
import app.tuxguitar.song.models.TGNote;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTake;
import app.tuxguitar.song.models.TGTakeScore;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.util.TGContext;

/**
 * Scoring takes: which tracks are tab tracks, the question which one, scoring a take and keeping its result, the
 * extra notes where they start, scoring a recording's takes when scoring my takes is on, and the refusals. A song of
 * 3 measures of 4/4 at 120 bpm: track 1 a guitar track with a quarter note on beat 2 of measure 1 (1:2, F#4) and on
 * beat 1 of measure 2 (1:0, E4), track 2 an audio track; takes at 44100 Hz.
 */
public class TestTakeScoring {

	private static final int RATE = 44100;

	{
		TuxGuitarMessages.speak(Map.of());
	}

	private final TGSongManager songManager = new TGSongManager();
	private final TGFactory factory = songManager.getFactory();
	private final TGSong song = songManager.newSong();
	private final TGTrack tab = song.getTrack(0);
	private final TGTrack audio;
	private final TGTakeScoring scoring = TGTakeScoring.getInstance(new TGContext());
	private final List<String> asked = new ArrayList<String>();
	// what the detector hears, in the take's seconds
	private List<TGPlayedNote> heard = new ArrayList<TGPlayedNote>();

	public TestTakeScoring() {
		songManager.addNewMeasureBeforeEnd(song);
		songManager.addNewMeasureBeforeEnd(song);
		audio = songManager.addAudioTrack(song, TGAudioInput.mono(0));
		quarter(tab, 0, 1, 1, 2);
		quarter(tab, 1, 0, 1, 0);
		scoring.setDetector((samples, rate) -> heard);
		scoring.setClock(Clock.fixed(Instant.ofEpochMilli(1234), ZoneOffset.UTC));
	}

	private void quarter(TGTrack track, int measure, int quarter, int string, int fret) {
		TGMeasure tabMeasure = track.getMeasure(measure);
		TGBeat beat = factory.newBeat();
		beat.setPreciseStart(TGDuration.toPreciseTime(tabMeasure.getStart() + quarter * TGDuration.QUARTER_TIME));
		beat.getVoice(0).setEmpty(false);
		songManager.getMeasureManager().addBeat(tabMeasure, beat);
		TGNote note = factory.newNote();
		note.setString(string);
		note.setValue(fret);
		beat.getVoice(0).addNote(note);
	}

	// a take of the samples given (one array per side) recorded from the start of a measure to the start of another
	private TGTake record(int from, int to, float[]... samples) {
		long start = song.getMeasureHeader(from - 1).getStart();
		long stop = (to > song.countMeasureHeaders() ? Long.MAX_VALUE : song.getMeasureHeader(to - 1).getStart());
		TGTimeline timeline = new TGTimeline(song, TGSongTime.play(song, new MidiPlayerMode(), start, stop, 1), RATE);
		return TGTakes.record(audio, samples, timeline, 0, timeline.count() - 1);
	}

	private TGTake record(int from, int to) {
		return record(from, to, new float[RATE * 2 * (to - from)]);
	}

	private void answer(TGTrack answer) {
		scoring.setQuestion((offered, first) -> {
			asked.add(offered.stream().map(track -> String.valueOf(track.getNumber())).collect(Collectors.joining(" ")) + " first " + first.getNumber());
			return answer;
		});
	}

	private TGTrack addTrack() {
		TGTrack track = songManager.addTrack(song);
		return track;
	}

	@Test
	public void theTabTracksAreThoseNeitherAudioNorDrums() {
		TGTrack lead = addTrack();
		TGTrack drums = addTrack();
		TGChannel percussion = songManager.getChannel(song, drums.getChannelId());
		percussion.setBank(TGChannel.DEFAULT_PERCUSSION_BANK);
		assertEquals(Arrays.asList(tab, lead), TGTakeScoring.tabTracks(song));
	}

	@Test
	public void withNoTabTrackChoosingIsRefusedSayingWhy() {
		songManager.removeTrack(song, tab);
		TGScoringRefusal refused = assertThrows(TGScoringRefusal.class, () -> scoring.chooseTabTrack(song));
		assertEquals("There is no tab track to score against.", refused.getMessage());
	}

	@Test
	public void theOnlyTabTrackIsChosenWithoutAsking() throws TGScoringRefusal {
		answer(null);
		assertSame(tab, scoring.chooseTabTrack(song));
		assertEquals(new ArrayList<String>(), asked);
	}

	@Test
	public void ofSeveralTheOneChosenIsAskedTheOneChosenLastOfferedFirst() throws TGScoringRefusal {
		TGTrack lead = addTrack();
		answer(lead);
		assertSame(lead, scoring.chooseTabTrack(song));
		answer(null);
		assertNull(scoring.chooseTabTrack(song));
		assertNull(scoring.chooseTabTrack(song));
		assertEquals(Arrays.asList("1 3 first 1", "1 3 first 3", "1 3 first 3"), asked);
	}

	@Test
	public void theTrackChosenLastIsOfferedFirstOnlyWhileItIsATabTrack() throws TGScoringRefusal {
		TGTrack lead = addTrack();
		answer(lead);
		scoring.chooseTabTrack(song);
		songManager.removeTrack(song, lead);
		addTrack();
		answer(null);
		scoring.chooseTabTrack(song);
		assertEquals("1 3 first 1", asked.get(1));
	}

	@Test
	public void aTakeWhereTheTabTrackHasNoNotesIsRefusedSayingWhy() {
		TGTake take = record(3, 4);
		TGScoringRefusal refused = assertThrows(TGScoringRefusal.class, () -> scoring.score(audio, take, tab, TGTrack::setTakeScore));
		assertEquals("Track 1 has no notes where take 1 is.", refused.getMessage());
	}

	@Test
	public void withoutANoteDetectorScoringIsRefusedSayingWhy() throws java.io.IOException {
		TGTake take = record(1, 2);
		scoring.setDetector(null);
		scoring.setInstall(new TGDetectorInstall(TGDetectorPins.PRODUCTION, java.nio.file.Files.createTempDirectory("none-"), null));
		scoring.setComputer(new TGComputer("Windows 11", "amd64"));
		TGScoringRefusal refused = assertThrows(TGScoringRefusal.class, () -> scoring.score(audio, take, tab, TGTrack::setTakeScore));
		assertEquals("There is no note detector to hear the take with.", refused.getMessage());
	}

	@Test
	public void aScoredTakeKeepsItsResultWithThePresetAndWhenItWasScored() throws TGScoringRefusal {
		TGTake take = record(1, 3);
		heard = Arrays.asList(new TGPlayedNote(0.5, 0.99, new double[] {6600}), new TGPlayedNote(2.07, 2.56, new double[] {6400}));
		scoring.setPreset(TGScoringPreset.STRICT);
		TGTakeScore score = scoring.score(audio, take, tab, TGTrack::setTakeScore);
		assertSame(score, audio.getTakeScore(take));
		assertEquals("score 93: pitch 100, timing 71, length 100; against track 1, Strict", TGScoreReadings.score(score));
		assertEquals(1234L, score.getScoredAt());
		assertEquals(TGScoringPreset.STRICT, scoring.getPreset());
	}

	// kept through the keeping given (the undo step); with what the tab held in each measure the take covers
	@Test
	public void aResultIsKeptThroughTheKeepingWithWhatTheTabHeldInEachMeasure() throws TGScoringRefusal {
		TGTake take = record(1, 3);
		List<String> kept = new ArrayList<String>();
		TGTakeScore score = scoring.score(audio, take, tab, (track, scored, result) -> kept.add(track.getNumber() + " " + scored.getNumber() + " " + result.getPreset()));
		assertEquals(Arrays.asList("2 1 Normal"), kept);
		assertEquals(null, audio.getTakeScore(take));
		assertEquals("[1, 2]", score.getTabDigests().keySet().toString());
		assertEquals(TGTabChange.digests(TGTakePlacement.of(audio, take), TGExpectedNotes.of(tab, TGTakePlacement.of(audio, take))), score.getTabDigests());
	}

	// deleting a take deletes its result
	@Test
	public void aDeletedTakesResultGoesWithIt() throws TGScoringRefusal {
		TGTake take = record(1, 2);
		scoring.score(audio, take, tab, TGTrack::setTakeScore);
		TGTakes.delete(audio, take);
		assertEquals(null, audio.getTakeScore(take));
	}

	@Test
	public void scoringATakeAgainReplacesItsResult() throws TGScoringRefusal {
		TGTake take = record(1, 2);
		scoring.score(audio, take, tab, TGTrack::setTakeScore);
		heard = Arrays.asList(new TGPlayedNote(0.5, 0.99, new double[] {6600}));
		TGTakeScore again = scoring.score(audio, take, tab, TGTrack::setTakeScore);
		assertSame(again, audio.getTakeScore(take));
		assertEquals("score 100: pitch 100, timing 100, length 100; against track 1, Normal", TGScoreReadings.score(again));
	}

	@Test
	public void anExtraNoteIsWhereItStartsInsideTheTakesMeasures() throws TGScoringRefusal {
		TGTake take = record(1, 3);
		heard = Arrays.asList(new TGPlayedNote(-0.2, -0.1, new double[] {6900}), new TGPlayedNote(0.5, 0.99, new double[] {6600}), new TGPlayedNote(2.0, 2.49, new double[] {6400}),
			new TGPlayedNote(3.16, 3.3, new double[] {6900}), new TGPlayedNote(4.0, 4.2, new double[] {6900}));
		TGTakeScore score = scoring.score(audio, take, tab, TGTrack::setTakeScore);
		assertEquals("A4 at m2b3 +160 ms", TGScoreReadings.extraNotes(song, score));
	}

	@Test
	public void theTakesMeasuresAreWhereItsClipsAre() {
		TGTake take = record(2, 4);
		TGTakePlacement placement = TGTakePlacement.of(audio, take);
		assertEquals("2 3 0.0 4.0", placement.getHeader(0).getNumber() + " " + placement.getHeader(1).getNumber() + " " + placement.start() + " " + placement.end());
		assertEquals("0 1 1 1", placement.placedAt(-1) + " " + placement.placedAt(2.0) + " " + placement.placedAt(2.5) + " " + placement.placedAt(9));
		assertEquals("960 2880 2880", placement.beatBefore(0, 0.99) + " " + placement.beatBefore(1, 3.5) + " " + placement.beatBefore(1, 9));
		assertEquals("1 0", placement.indexOf(0) + " " + placement.moveOf(1));
	}

	@Test
	public void withScoringOffARecordingsTakesAreNotScored() {
		TGTake take = record(1, 2);
		scoring.scoreRecording(song, firstTakes(1), TGTrack::setTakeScore);
		assertNull(audio.getTakeScore(take));
	}

	@Test
	public void withScoringOnTheTakesARecordingMadeAreScoredEachOnItsOwnAgainstTheTrackChosenOnce() throws TGScoringRefusal {
		TGTrack lead = addTrack();
		answer(tab);
		TGTake older = record(1, 2);
		TGTake first = record(1, 2);
		float[] second2 = new float[RATE * 2];
		second2[0] = 0.2f;
		TGTake second = record(2, 3, second2);
		// the take of measure 2 begins with an F#4, the others hear it on beat 2
		scoring.setDetector((samples, rate) -> Arrays.asList(new TGPlayedNote(samples[0] == 0.2f ? 0.0 : 0.5, 0.99, new double[] {6600})));
		scoring.turnOn();
		scoring.scoreRecording(song, firstTakes(2), TGTrack::setTakeScore);
		assertEquals(Arrays.asList("1 3 first 1"), asked);
		assertNull(audio.getTakeScore(older));
		assertEquals("score 100: pitch 100, timing 100, length 100; against track 1, Normal", TGScoreReadings.score(audio.getTakeScore(first)));
		assertEquals("wrong pitch (played F#4)", TGScoreReadings.verdict(audio.getTakeScore(second).getVerdicts().get(0)));
		assertEquals(3, lead.getNumber());
	}

	@Test
	public void aRecordingThatMadeNoTakeAsksNothingAndATakeThatCannotBeScoredIsLeftUnscored() throws TGScoringRefusal {
		addTrack();
		answer(tab);
		scoring.turnOn();
		scoring.scoreRecording(song, firstTakes(1), TGTrack::setTakeScore);
		assertEquals(new ArrayList<String>(), asked);
		TGTake take = record(3, 4);
		scoring.scoreRecording(song, firstTakes(1), TGTrack::setTakeScore);
		assertNull(audio.getTakeScore(take));
		assertEquals(1, asked.size());
	}

	@Test
	public void declinedOrWithoutATabTrackARecordingsTakesAreNotScored() throws TGScoringRefusal {
		addTrack();
		answer(null);
		scoring.turnOn();
		TGTake take = record(1, 2);
		scoring.scoreRecording(song, firstTakes(1), TGTrack::setTakeScore);
		assertNull(audio.getTakeScore(take));
		songManager.removeTrack(song, tab);
		songManager.removeTrack(song, song.getTrack(1));
		scoring.scoreRecording(song, firstTakes(1), TGTrack::setTakeScore);
		assertNull(audio.getTakeScore(take));
	}

	private Map<TGTrack, Integer> firstTakes(int first) {
		Map<TGTrack, Integer> firstTakes = new LinkedHashMap<TGTrack, Integer>();
		firstTakes.put(audio, first);
		return firstTakes;
	}

	@Test
	public void aStereoTakeIsHeardAsTheMeanOfItsSides() {
		TGTake take = new TGTake(1, new float[][] {{1f, 0.5f}, {0f, -0.5f}}, RATE);
		assertEquals("0.5 0.0", TGTakeScoring.mono(take)[0] + " " + TGTakeScoring.mono(take)[1]);
		assertEquals("0.25", String.valueOf(TGTakeScoring.mono(new TGTake(1, new float[] {0.25f}, RATE))[0]));
	}
}
