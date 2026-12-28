package app.tuxguitar.editor.action.transport;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import app.tuxguitar.editor.action.SongActionFixture;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.player.base.MidiPlayerMode;

/**
 * Transport > Play Mode opens on the mode last started: Interleaved Practice or Interleaved Click-Up when one of them
 * was the last chosen there, else the player's own mode (Simple, or Training when the player is in it), for the app's
 * run. Only those two start a session.
 */
public class TestTransportModeChoice {

	private final SongActionFixture fixture = new SongActionFixture();

	// the mode Play Mode opens on once the ones given were chosen there, in turn
	private TGTransportModeChoice openingAfter(TGTransportModeChoice... chosen) {
		for (TGTransportModeChoice choice : chosen) {
			TGTransportModeChoice.choose(fixture.context, choice);
		}
		return TGTransportModeChoice.opening(fixture.context);
	}

	// the same, the player in Training (as a song loaded may set it)
	private TGTransportModeChoice openingInTrainingAfter(TGTransportModeChoice... chosen) {
		MidiPlayer.getInstance(fixture.context).getMode().setType(MidiPlayerMode.TYPE_CUSTOM);
		return openingAfter(chosen);
	}

	@Test
	public void atFirstItOpensOnSimpleMode() {
		assertEquals(TGTransportModeChoice.SIMPLE, openingAfter());
	}

	@Test
	public void itOpensOnTrainingWhileThePlayerIsInIt() {
		assertEquals(TGTransportModeChoice.TRAINING, openingInTrainingAfter());
	}

	@Test
	public void itOpensOnInterleavedPracticeOnceThatWasStartedWhateverThePlayersMode() {
		assertEquals(TGTransportModeChoice.INTERLEAVED_PRACTICE, openingInTrainingAfter(TGTransportModeChoice.INTERLEAVED_PRACTICE));
	}

	@Test
	public void itOpensOnInterleavedClickUpOnceThatWasStarted() {
		assertEquals(TGTransportModeChoice.INTERLEAVED_CLICK_UP, openingAfter(TGTransportModeChoice.INTERLEAVED_PRACTICE, TGTransportModeChoice.INTERLEAVED_CLICK_UP));
	}

	// the player's mode, not the one chosen
	@Test
	public void afterSimpleOrTrainingIsChosenItOpensOnThePlayersModeAgain() {
		assertEquals(TGTransportModeChoice.TRAINING, openingInTrainingAfter(TGTransportModeChoice.INTERLEAVED_CLICK_UP, TGTransportModeChoice.SIMPLE));
	}

	@Test
	public void theChoiceIsKeptPerApp() {
		openingAfter(TGTransportModeChoice.INTERLEAVED_PRACTICE);
		assertEquals(TGTransportModeChoice.SIMPLE, TGTransportModeChoice.opening(new SongActionFixture().context));
	}

	@Test
	public void onlyInterleavedPracticeAndClickUpStartASession() {
		assertEquals("[INTERLEAVED_PRACTICE, INTERLEAVED_CLICK_UP]",
			Arrays.stream(TGTransportModeChoice.values()).filter(TGTransportModeChoice::isSession).collect(Collectors.toList()).toString());
	}
}
