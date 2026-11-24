package app.tuxguitar.editor.action.transport;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;

import org.junit.jupiter.api.Test;

import app.tuxguitar.action.TGActionException;
import app.tuxguitar.editor.TuxGuitarMessages;
import app.tuxguitar.player.impl.sequencer.MidiSequencerImpl;
import app.tuxguitar.practice.TGPracticeSettings;

/**
 * TGTransportPractiseAction starts an interleaved practice session live, as Play Mode runs it (Interleaved Practice):
 * the session as set plays on TuxGuitar's sequencer; one that cannot be played, or a sequencer that cannot play it, is
 * refused with the reason (a TGActionException, the app's error message). The settings of the last start, refused or
 * not, are the ones the dialog shows next (at first measures 1 to 4, 12 turns). The song has 4 measures.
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
}
