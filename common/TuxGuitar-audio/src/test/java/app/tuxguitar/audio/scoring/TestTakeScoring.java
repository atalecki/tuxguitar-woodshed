package app.tuxguitar.audio.scoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;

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

import app.tuxguitar.song.models.TGTakeClip;
import app.tuxguitar.practice.history.TGTabDigest;
import app.tuxguitar.practice.history.TGScoredMeasure;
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
		return TGTakes.record(audio, samples, timeline, 0, timeline.count() - 1, 0L);
	}

	private TGTake record(int from, int to) {
		return record(from, to, new float[RATE * 2 * (to - from)]);
	}

	private void answer(TGTrack answer) {
		scoring.setQuestion((offered, first, chosen) -> {
			asked.add(offered.stream().map(track -> String.valueOf(track.getNumber())).collect(Collectors.joining(" ")) + " first " + first.getNumber());
			if (answer != null) {
				chosen.chosen(answer);
			}
		});
	}

	// the tab track chosen (none: declined)
	private TGTrack choose() throws TGScoringRefusal {
		List<TGTrack> chosen = new ArrayList<TGTrack>();
		scoring.chooseTabTrack(song, chosen::add);
		return (chosen.isEmpty() ? null : chosen.get(0));
	}

	// the take prepared, scored and its result kept through the keeping, as the app does it
	private TGTakeScore score(TGTake take, TGScoreKeeping keeping) throws TGScoringRefusal {
		TGScoredTake scored = scoring.score(Arrays.asList(scoring.prepare(audio, take, tab)), (scoredTake, share) -> {
		}).get(0);
		assertTrue(scored.keepIn(song, keeping));
		return scored.getScore();
	}

	// a recording's takes scored from the first take number given, their results kept on their tracks
	private void scoreRecording(int first) {
		scoring.scoreRecording(song, firstTakes(first), tasks -> {
			try {
				scoring.score(tasks, (take, share) -> {
				}).forEach(scored -> scored.keepIn(song, TGTrack::setTakeScore));
			} catch (TGScoringRefusal refused) {
				throw new IllegalStateException(refused);
			}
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
		TGScoringRefusal refused = assertThrows(TGScoringRefusal.class, this::choose);
		assertEquals("There is no tab track to score against.", refused.getMessage());
	}

	@Test
	public void theOnlyTabTrackIsChosenWithoutAsking() throws TGScoringRefusal {
		answer(null);
		assertSame(tab, choose());
		assertEquals(new ArrayList<String>(), asked);
	}

	@Test
	public void ofSeveralTheOneChosenIsAskedTheOneChosenLastOfferedFirst() throws TGScoringRefusal {
		TGTrack lead = addTrack();
		answer(lead);
		assertSame(lead, choose());
		answer(null);
		assertNull(choose());
		assertNull(choose());
		assertEquals(Arrays.asList("1 3 first 1", "1 3 first 3", "1 3 first 3"), asked);
	}

	@Test
	public void theTrackChosenLastIsOfferedFirstOnlyWhileItIsATabTrack() throws TGScoringRefusal {
		TGTrack lead = addTrack();
		answer(lead);
		choose();
		songManager.removeTrack(song, lead);
		addTrack();
		answer(null);
		choose();
		assertEquals("1 3 first 1", asked.get(1));
	}

	@Test
	public void aTakeWhereTheTabTrackHasNoNotesIsRefusedSayingWhy() {
		TGTake take = record(3, 4);
		TGScoringRefusal refused = assertThrows(TGScoringRefusal.class, () -> score(take, TGTrack::setTakeScore));
		assertEquals("Track 1 has no notes where take 1 is.", refused.getMessage());
	}

	@Test
	public void withoutANoteDetectorScoringIsRefusedSayingWhy() throws java.io.IOException {
		TGTake take = record(1, 2);
		scoring.setDetector(null);
		scoring.setInstall(new TGDetectorInstall(TGDetectorPins.PRODUCTION, java.nio.file.Files.createTempDirectory("none-"), null));
		scoring.setComputer(new TGComputer("Windows 11", "amd64"));
		TGScoringRefusal refused = assertThrows(TGScoringRefusal.class, () -> score(take, TGTrack::setTakeScore));
		assertEquals("There is no note detector to hear the take with.", refused.getMessage());
	}

	@Test
	public void aScoredTakeKeepsItsResultWithThePresetAndWhenItWasScored() throws TGScoringRefusal {
		TGTake take = record(1, 3);
		heard = Arrays.asList(new TGPlayedNote(0.5, 0.99, new double[] {6600}), new TGPlayedNote(2.07, 2.56, new double[] {6400}));
		scoring.setPreset(TGScoringPreset.STRICT);
		TGTakeScore score = score(take, TGTrack::setTakeScore);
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
		TGTakeScore score = score(take, (track, scored, result) -> kept.add(track.getNumber() + " " + scored.getNumber() + " " + result.getPreset()));
		assertEquals(Arrays.asList("2 1 Normal"), kept);
		assertEquals(null, audio.getTakeScore(take));
		assertEquals("[1, 2]", score.getTabDigests().keySet().toString());
		assertEquals(TGTabChange.digests(TGTakePlacement.of(audio, take), TGExpectedNotes.of(tab, TGTakePlacement.of(audio, take))), score.getTabDigests());
	}

	// deleting a take deletes its result
	@Test
	public void aDeletedTakesResultGoesWithIt() throws TGScoringRefusal {
		TGTake take = record(1, 2);
		score(take, TGTrack::setTakeScore);
		TGTakes.delete(audio, take);
		assertEquals(null, audio.getTakeScore(take));
	}

	@Test
	public void scoringATakeAgainReplacesItsResult() throws TGScoringRefusal {
		TGTake take = record(1, 2);
		score(take, TGTrack::setTakeScore);
		heard = Arrays.asList(new TGPlayedNote(0.5, 0.99, new double[] {6600}));
		TGTakeScore again = score(take, TGTrack::setTakeScore);
		assertSame(again, audio.getTakeScore(take));
		assertEquals("score 100: pitch 100, timing 100, length 100; against track 1, Normal", TGScoreReadings.score(again));
	}

	@Test
	public void anExtraNoteIsWhereItStartsInsideTheTakesMeasures() throws TGScoringRefusal {
		TGTake take = record(1, 3);
		heard = Arrays.asList(new TGPlayedNote(-0.2, -0.1, new double[] {6900}), new TGPlayedNote(0.5, 0.99, new double[] {6600}), new TGPlayedNote(2.0, 2.49, new double[] {6400}),
			new TGPlayedNote(3.16, 3.3, new double[] {6900}), new TGPlayedNote(4.0, 4.2, new double[] {6900}));
		TGTakeScore score = score(take, TGTrack::setTakeScore);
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
		scoreRecording(1);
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
		scoreRecording(2);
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
		scoreRecording(1);
		assertEquals(new ArrayList<String>(), asked);
		TGTake take = record(3, 4);
		scoreRecording(1);
		assertNull(audio.getTakeScore(take));
		assertEquals(1, asked.size());
	}

	@Test
	public void declinedOrWithoutATabTrackARecordingsTakesAreNotScored() throws TGScoringRefusal {
		addTrack();
		answer(null);
		scoring.turnOn();
		TGTake take = record(1, 2);
		scoreRecording(1);
		assertNull(audio.getTakeScore(take));
		songManager.removeTrack(song, tab);
		songManager.removeTrack(song, song.getTrack(1));
		scoreRecording(1);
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
		assertEquals("0.5 0.0", TGScoringTask.mono(take)[0] + " " + TGScoringTask.mono(take)[1]);
		assertEquals("0.25", String.valueOf(TGScoringTask.mono(new TGTake(1, new float[] {0.25f}, RATE))[0]));
	}

	// the settings remembered: told each change of scoring my takes or its preset, a refused turning on as off
	@Test
	public void eachChangeIsRememberedInTuxGuitarsSettings() throws TGScoringRefusal {
		List<String> remembered = new ArrayList<String>();
		scoring.setRemembered(settings -> remembered.add(settings.isOn() + " " + settings.getPreset()));
		scoring.setPreset(TGScoringPreset.STRICT);
		scoring.turnOn();
		scoring.turnOff();
		scoring.setDetector(null);
		scoring.setComputer(new TGComputer("Mac OS X", "x86_64"));
		assertThrows(TGScoringRefusal.class, scoring::turnOn);
		assertEquals(Arrays.asList("false STRICT", "true STRICT", "false STRICT", "false STRICT"), remembered);
	}

	// starting: the preset remembered, and on only with a note detector given or installed, nothing offered
	@Test
	public void startingTakesThePresetAndIsOnQuietlyOnlyWithANoteDetector() throws java.io.IOException {
		List<String> offered = new ArrayList<String>();
		scoring.setOffer(offer -> offered.add(offer));
		scoring.start(new TGScoringSettings(true, TGScoringPreset.RELAXED));
		assertEquals("true RELAXED", scoring.isOn() + " " + scoring.getPreset());
		scoring.start(new TGScoringSettings(false, TGScoringPreset.STRICT));
		assertEquals("false STRICT", scoring.isOn() + " " + scoring.getPreset());
		scoring.setDetector(null);
		scoring.setInstall(new TGDetectorInstall(TGDetectorPins.PRODUCTION, java.nio.file.Files.createTempDirectory("none-"), null));
		scoring.setComputer(new TGComputer("Windows 11", "amd64"));
		scoring.start(new TGScoringSettings(true, TGScoringPreset.NORMAL));
		assertFalse(scoring.isOn());
		assertEquals(new ArrayList<String>(), offered);
	}

	// scoring tells which take it hears and how far the tasks have got: each an equal share, done as far as heard
	@Test
	public void scoringTellsWhichTakeItHearsAndHowFarItHasGot() throws TGScoringRefusal {
		TGTake first = record(1, 2);
		TGTake second = record(2, 3);
		scoring.setDetector(new TGNoteDetector() {
			public List<TGPlayedNote> detect(float[] samples, int rate) {
				return heard;
			}

			public List<TGPlayedNote> detect(float[] samples, int rate, java.util.function.DoubleConsumer told) {
				told.accept(0.5);
				return heard;
			}
		});
		List<String> told = new ArrayList<String>();
		List<TGScoredTake> scored = scoring.score(Arrays.asList(scoring.prepare(audio, first, tab), scoring.prepare(audio, second, tab)), (take, share) -> told.add(take.getNumber() + " " + share));
		assertEquals(Arrays.asList("1 0.0", "1 0.25", "2 0.5", "2 0.75"), told);
		assertEquals("1 2", scored.get(0).getTake().getNumber() + " " + scored.get(1).getTake().getNumber());
		assertEquals("2 2", scored.get(0).getTrack() + " " + scored.get(1).getTrack());
	}

	// a task is apart from the song: its measures are copies, so a change of the song's does not reach it
	@Test
	public void aTaskReadsTheSongWhenPreparedAndNotAfter() throws TGScoringRefusal {
		TGTake take = record(1, 3);
		TGScoringTask task = scoring.prepare(audio, take, tab);
		scoring.setPreset(TGScoringPreset.STRICT);
		heard = Arrays.asList(new TGPlayedNote(0.5, 0.99, new double[] {6600}), new TGPlayedNote(2.0, 2.49, new double[] {6400}), new TGPlayedNote(3.4, 3.5, new double[] {6900}));
		song.getMeasureHeader(1).getTimeSignature().getDenominator().setValue(8);
		quarter(tab, 0, 2, 1, 3);
		TGScoredTake scored = scoring.score(Arrays.asList(task), (scoredTake, share) -> {
		}).get(0);
		assertEquals("score 75: pitch 100, timing 100, length 100; against track 1, Normal", TGScoreReadings.score(scored.getScore()));
		// in quarters, as prepared (in the eighths the song has now: 2400, 150 ms)
		assertEquals("2 1920 400", scored.getScore().getExtraNotes().get(0).getMeasure() + " " + scored.getScore().getExtraNotes().get(0).getBeat() + " " + Math.round(scored.getScore().getExtraNotes().get(0).getOffset()));
		TGTakePlacement placement = TGTakePlacement.of(audio, take);
		assertNotSame(placement.getHeader(0), placement.copy().getHeader(0));
		assertEquals(placement.getHeader(1).getNumber(), placement.copy().getHeader(1).getNumber());
	}

	// a result is kept only while its take is on its track
	@Test
	public void aResultIsKeptOnlyWhileItsTakeIsOnItsTrack() throws TGScoringRefusal {
		TGTake take = record(1, 2);
		TGScoredTake scored = scoring.score(Arrays.asList(scoring.prepare(audio, take, tab)), (scoredTake, share) -> {
		}).get(0);
		TGTakes.delete(audio, take);
		List<String> kept = new ArrayList<String>();
		assertFalse(scored.keepIn(song, (track, kept1, score) -> kept.add("kept")));
		assertFalse(new TGScoredTake(1, take, scored.getScore(), scored.getMeasures()).keepIn(song, (track, kept1, score) -> kept.add("kept")));
		assertEquals(new ArrayList<String>(), kept);
	}

	// the scored take of a take of the measures, scored against the tab track
	private TGScoredTake scored(int from, int to) throws TGScoringRefusal {
		return scoring.score(Arrays.asList(scoring.prepare(audio, record(from, to), tab)), (scoredTake, share) -> {
		}).get(0);
	}

	// what a result leaves in the practice history: a scored measure for each measure of its take that has expected
	// notes (measure 3 has none), its score rounded (measure 2's note, 70 ms late, scores 96.5), scored when the take
	// was, against the tab track and the tab each measure holds, with the preset, at the tempo recorded at
	@Test
	public void aResultLeavesAScoredMeasureForEachMeasureOfItsTakeThatHasNotes() throws TGScoringRefusal {
		heard = Arrays.asList(new TGPlayedNote(0.5, 0.99, new double[] {6600}), new TGPlayedNote(2.07, 2.56, new double[] {6400}));
		scoring.setPreset(TGScoringPreset.STRICT);

		TGScoredTake scored = scored(1, 4);

		assertEquals(Math.round(TGScoreTotals.measure(scored.getScore(), 2)), scored.getMeasures().get(1).getScore());
		assertEquals("[m1 100 at 100%, track 1, Strict, tab " + TGTabDigest.of(tab, tab.getMeasure(0)) + ", when 1234, m2 " + scored.getMeasures().get(1).getScore()
			+ " at 100%, track 1, Strict, tab " + TGTabDigest.of(tab, tab.getMeasure(1)) + ", when 1234]", scored.getMeasures().toString());
		assertNotEquals(100, scored.getMeasures().get(1).getScore());
	}

	// a measure whose notes were all missed scores 0: it has a score
	@Test
	public void aMeasureWhoseNotesWereMissedLeavesAScoreOfZero() throws TGScoringRefusal {
		assertEquals("m2 0 at 100%", scored(2, 3).getMeasures().get(0).toString().substring(0, 12));
	}

	// the tab is the one the task read: an edit made while the take is heard does not reach the scored measure
	@Test
	public void aScoredMeasuresTabIsTheOneReadWhenTheTakeWasPrepared() throws TGScoringRefusal {
		TGScoringTask task = scoring.prepare(audio, record(1, 2), tab);
		String before = TGTabDigest.of(tab, tab.getMeasure(0));
		quarter(tab, 0, 2, 1, 5);

		TGScoredTake scored = scoring.score(Arrays.asList(task), (scoredTake, share) -> {
		}).get(0);

		assertEquals(before, scored.getMeasures().get(0).getTabDigest());
		assertNotEquals(before, TGTabDigest.of(tab, tab.getMeasure(0)));
	}

	// a take recorded at 80% of the tempo (its clips keep 96 bpm of the written 120) leaves its scores at 80%; the
	// tempo is read against each measure's own written tempo, to the nearest percent, at least 1
	@Test
	public void aScoredMeasureKeepsTheTempoItsTakeWasRecordedAtInPercentOfItsMeasures() throws TGScoringRefusal {
		TGTake take = record(1, 3);
		retempo(take, 0, 96);
		retempo(take, 1, 0.4);
		song.getMeasureHeader(0).getTempo().setQuarterValue(120);

		List<TGScoredMeasure> measures = scoring.score(Arrays.asList(scoring.prepare(audio, take, tab)), (scoredTake, share) -> {
		}).get(0).getMeasures();

		assertEquals("80 1", measures.get(0).getTempoPercent() + " " + measures.get(1).getTempoPercent());
	}

	// the take's clip in the measure (from 0), as recorded at the tempo
	private void retempo(TGTake take, int measure, double tempo) {
		TGMeasure held = audio.getMeasure(measure);
		TGTakeClip clip = held.getTakeClips().stream().filter(of -> of.getTake() == take).findFirst().get();
		held.removeTake(take);
		held.addTakeClip(new TGTakeClip(take, clip.getStart(), clip.getEnd(), clip.getFirstSample(), tempo));
	}

	// no two takes are scored at the same moment, whatever the clock reads: a take is scored a millisecond after the
	// one before it at the earliest (the practice history knows a scored measure by its moment, measure and tab track)
	@Test
	public void eachTakeIsScoredAtAMomentOfItsOwn() throws TGScoringRefusal {
		List<TGScoredTake> scored = scoring.score(Arrays.asList(scoring.prepare(audio, record(1, 2), tab), scoring.prepare(audio, record(1, 2), tab)), (scoredTake, share) -> {
		});
		long again = scored(1, 2).getScore().getScoredAt();

		assertEquals("1234 1235 1236", scored.get(0).getScore().getScoredAt() + " " + scored.get(1).getScore().getScoredAt() + " " + again);
		scoring.setClock(Clock.fixed(Instant.ofEpochMilli(5000), ZoneOffset.UTC));
		assertEquals(5000L, scored(1, 2).getScore().getScoredAt());
	}
}
