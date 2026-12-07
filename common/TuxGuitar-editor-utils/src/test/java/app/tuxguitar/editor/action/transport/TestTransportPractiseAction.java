package app.tuxguitar.editor.action.transport;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.io.TempDir;

import app.tuxguitar.practice.history.TGPracticeHistory;
import app.tuxguitar.practice.history.TGPracticeHistoryLog;
import app.tuxguitar.practice.history.TGPracticeHistoryStore;
import app.tuxguitar.practice.history.TGPracticeJournal;
import app.tuxguitar.practice.history.TGScoredMeasure;
import app.tuxguitar.practice.history.TGTabDigest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;

import org.junit.jupiter.api.Test;

import app.tuxguitar.action.TGActionException;
import app.tuxguitar.editor.TuxGuitarMessages;
import app.tuxguitar.player.impl.sequencer.MidiSequencerImpl;
import app.tuxguitar.practice.TGPracticeRefusal;
import app.tuxguitar.practice.TGPracticeSession;
import app.tuxguitar.practice.TGPracticeSettings;

/**
 * TGTransportPractiseAction starts an interleaved practice session live, as Play Mode runs it (Interleaved Practice):
 * the session as set plays on TuxGuitar's sequencer; one that cannot be played, or a sequencer that cannot play it, is
 * refused with the reason (a TGActionException, the app's error message). The settings of the last start, refused or
 * not, are the ones the dialog shows next (at first measures 1 to 4, 12 turns). Its turns are chosen from a new random
 * seed, or from the seed given (ATTRIBUTE_SEED). The song has 4 measures.
 */
public class TestTransportPractiseAction extends PracticeActionTest {

	private static TGPracticeSettings settings(int from, int to, int turns) {
		TGPracticeSettings settings = new TGPracticeSettings();
		settings.setPool(from, to);
		settings.setTurns(turns);
		return settings;
	}

	// starts the session: the refusal's message in English, or "started"; then whether a session is held and the
	// settings shown next
	private String start(TGPracticeSettings settings) {
		return start(Map.of(), settings);
	}

	// the same, the refusal in English but for the messages the language says its own way
	private String start(Map<String, String> said, TGPracticeSettings settings) {
		fixture.actionContext.setAttribute(TGTransportPractiseAction.ATTRIBUTE_SETTINGS, settings);
		String outcome = TuxGuitarMessages.said(said, () -> {
			try {
				fixture.execute(new TGTransportPractiseAction(fixture.context));
				return "started";
			} catch (TGActionException refused) {
				return refused.getMessage();
			}
		});
		return outcome + " | " + player.isPractising() + " | " + shown();
	}

	private String shown() {
		TGPracticeSettings last = TGTransportPractiseAction.getLastSettings(fixture.context);
		return last.getUnit().getName() + " " + last.getPoolFrom() + "-" + last.getPoolTo() + " " + last.getTurns();
	}

	@Test
	public void atFirstTheDialogShowsMeasures1To4For12Turns() {
		assertEquals("measure 1-4 12", shown());
	}

	@Test
	public void aSessionAsSetStartsOnTuxGuitarsSequencer() {
		player.loadSequencer(new MidiSequencerImpl(fixture.context));
		assertEquals("started | true | measure 2-3 5 | success", start(settings(2, 3, 5)) + " | " + fixture.outcome());
	}

	@Test
	public void aSessionThatCannotBePlayedIsRefusedSayingWhy() {
		player.loadSequencer(new MidiSequencerImpl(fixture.context));
		assertEquals("The pool reaches past the song's 4 measures. | false | measure 3-9 6", start(settings(3, 9, 6)));
	}

	@Test
	public void aSequencerThatCannotPlayASessionRefusesItSayingWhy() {
		assertEquals("Interleaved practice needs a sequencer that takes turns added while it plays, and \"" + player.getSequencer().getName()
			+ "\" does not: choose the TuxGuitar Sequencer in Settings > Sound. | false | measure 1-4 6", start(settings(1, 4, 6)));
	}

	// a made-up German, the practice named in it too
	@Test
	public void aSequencersRefusalIsSaidInTuxGuitarsLanguage() {
		Map<String, String> german = Map.of("transport.practice.refusal.sequencer", "{0} braucht einen anderen Sequencer als \"{1}\".",
			"transport.practice.mode", "Verschachteltes Üben");
		assertEquals("Verschachteltes Üben braucht einen anderen Sequencer als \"" + player.getSequencer().getName() + "\". | false | measure 1-4 6",
			start(german, settings(1, 4, 6)));
	}

	// measure 1 of the song scored 70 three times, against its tab as it is: an automatic weight of 3x
	private TGPracticeHistory weakMeasure1() {
		String tab = TGTabDigest.of(fixture.song).of(1, 1);
		return TGPracticeHistory.of(List.of(TGScoredMeasure.of(1, 1000, 70, 100, 1, tab, "Normal"), TGScoredMeasure.of(1, 2000, 70, 100, 1, tab, "Normal"),
			TGScoredMeasure.of(1, 3000, 70, 100, 1, tab, "Normal")), List.of());
	}

	// the session weighs the measures by the song's practice history: measure 1 at 3x cannot keep "No consecutive
	// repeats" over 6 turns of measures 1 to 3 (without its scores the same session starts)
	@Test
	public void aSessionWeighsTheMeasuresByTheSongsPracticeHistory(@TempDir Path folder) {
		player.loadSequencer(new MidiSequencerImpl(fixture.context));
		assertEquals("started | true | measure 1-3 6", start(settings(1, 3, 6)));
		player.stop();
		TGPracticeJournal.getInstance(fixture.context).setStore(TGPracticeHistoryLog.inConfigDir(folder.toString()));
		TGPracticeJournal.getInstance(fixture.context).add(fixture.song, weakMeasure1());

		assertEquals("Measure 1 comes up 3 times in a cycle of 5 turns and would come twice in a row. | false | measure 1-3 6", start(settings(1, 3, 6)));
	}

	// a practice history that cannot be read does not stop a session: it starts with no measure weighed by its scores
	@Test
	public void aSessionStartsWithoutAutomaticWeightsWhenThePracticeHistoryCannotBeRead() {
		player.loadSequencer(new MidiSequencerImpl(fixture.context));
		fixture.song.setProgressId("song-1");
		TGPracticeJournal.getInstance(fixture.context).setStore(new TGPracticeHistoryStore() {
			public TGPracticeHistory read(String id) throws IOException {
				throw new IOException("the folder is gone");
			}

			public void add(String id, TGPracticeHistory entries) {
			}
		});

		assertEquals("started | true | measure 1-3 6", start(settings(1, 3, 6)));
	}

	// seeds 1 to 4 given: the first turn of each is the one its seed chooses
	@Test
	public void aSessionGivenASeedChoosesItsTurnsFromIt() throws TGPracticeRefusal {
		player.loadSequencer(new MidiSequencerImpl(fixture.context));
		List<Integer> expected = new ArrayList<Integer>();
		List<Integer> started = new ArrayList<Integer>();
		for (long seed = 1; seed <= 4; seed++) {
			expected.add(TGPracticeSession.start(settings(1, 4, 6), fixture.song).course(seed, header -> 0).ahead().getFirstMeasure());
			fixture.actionContext.setAttribute(TGTransportPractiseAction.ATTRIBUTE_SEED, seed);
			start(settings(1, 4, 6));
			started.add(player.getPracticeTurns().get(0).getFirst().getNumber());
			player.stop();
		}
		assertEquals(expected, started);
	}
}
