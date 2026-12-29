package app.tuxguitar.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import app.tuxguitar.practice.TGPracticePlan;
import app.tuxguitar.practice.TGPracticeRefusal;
import app.tuxguitar.practice.TGPracticeSession;
import app.tuxguitar.practice.TGPracticeSettings;
import app.tuxguitar.practice.TGPracticeSpan;
import app.tuxguitar.practice.TGPracticeWording;
import app.tuxguitar.song.managers.TGSongManager;
import app.tuxguitar.song.models.TGSong;

/**
 * The summary of a practice session that recorded (TGSessionSummary), which Score Results opens on when its takes are
 * kept: a row per section, in the order first played, each the passes of it scored, their average and the best, rounded
 * (half up), named as its turn names it, and the tab track they were scored against. Here the messages read back as the key and its arguments; the song has 4
 * measures, its sections measures 1 and 2.
 */
public class TestSessionSummary {

	private static final TGPracticeWording.Messages MESSAGES = (key, arguments) -> key + "(" + String.join(", ", arguments) + ")";

	private final TGSongManager songManager = new TGSongManager();
	private final TGSong song = songManager.newSong();

	public TestSessionSummary() {
		for (int m = 1; m < 4; m++) {
			songManager.addNewMeasureBeforeEnd(song);
		}
	}

	private TGPracticeSpan section(int measure) {
		return TGPracticeSpan.measures(song.getMeasureHeader(measure - 1), song.getMeasureHeader(measure - 1));
	}

	// a turn of the measure, as a session of it plans it
	private TGPracticePlan plan(int measure) throws TGPracticeRefusal {
		TGPracticeSettings settings = new TGPracticeSettings();
		settings.setPool(measure, measure);
		settings.setTurns(1);
		return TGPracticeSession.start(settings, song).course(1, header -> 0).next();
	}

	@Test
	public void aRowPerSectionInTheOrderFirstPlayedWithItsPassesAverageAndBest() throws TGPracticeRefusal {
		TGSessionSummary summary = new TGSessionSummary(2, 1);
		summary.add(section(2), plan(2), 74.5);
		summary.add(section(1), plan(1), 75);
		summary.add(section(2), plan(2), 99.6);
		summary.add(section(1), plan(1), 100);

		assertEquals("audio.session.summary.passes(transport.practice.section(transport.practice.turn.measure(), 2), 2, 87, 100) | "
			+ "audio.session.summary.passes(transport.practice.section(transport.practice.turn.measure(), 1), 2, 88, 100) | 2 87 100 false 2",
			String.join(" | ", summary.read(MESSAGES)) + " | " + summary.getRows().size() + " " + summary.getRows().get(0).getAverage() + " "
				+ summary.getRows().get(0).getBest() + " " + summary.isEmpty() + " " + summary.getRows().get(0).getPlan().getFirstMeasure());
	}

	// the tab track the passes were scored against, by its number (a row's section is there in it)
	@Test
	public void itKnowsTheTabTrackItsPassesWereScoredAgainst() {
		assertEquals(3, new TGSessionSummary(2, 3).getTabTrack());
	}

	// the audio track the session recorded on (of several, the first), by its number: its takes are there. Passes not
	// scored have no row
	@Test
	public void itKnowsTheAudioTrackItsPassesWereRecordedOn() {
		List<TGSessionTake> takes = List.of(new TGSessionTake(4, null, null, null, null, null), new TGSessionTake(5, null, null, null, null, null));

		TGSessionSummary summary = TGSessionSummary.of(takes, 1);

		assertEquals("4 true 0", summary.getAudioTrack() + " " + summary.isEmpty() + " " + TGSessionSummary.of(List.of(), 1).getAudioTrack());
	}

	// one pass: "1 pass"; no pass scored: no row
	@Test
	public void aSectionOfOnePassSaysPassAndNoneScoredIsEmpty() throws TGPracticeRefusal {
		TGSessionSummary summary = new TGSessionSummary(2, 1);
		boolean empty = summary.isEmpty();
		summary.add(section(1), plan(1), 62.4);

		assertEquals("true audio.session.summary.pass(transport.practice.section(transport.practice.turn.measure(), 1), 1, 62, 62)",
			empty + " " + summary.read(MESSAGES).stream().collect(Collectors.joining(" | ")));
	}
}
