package app.tuxguitar.audio.undo;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import app.tuxguitar.audio.action.TGAddVst3EffectAction;
import app.tuxguitar.audio.action.TGChooseGeneralMidiAction;
import app.tuxguitar.audio.action.TGChooseVst3InstrumentAction;
import app.tuxguitar.audio.action.TGKeepDefaultInstrumentAction;
import app.tuxguitar.audio.action.TGMoveEffectUpAction;
import app.tuxguitar.audio.action.TGRemoveEffectAction;
import app.tuxguitar.audio.action.TGSetEffectEnabledAction;
import app.tuxguitar.audio.action.TGSetMidiSoundAction;
import app.tuxguitar.audio.action.TGSetPluginParameterAction;
import app.tuxguitar.audio.action.TGSetPluginStateAction;
import app.tuxguitar.audio.action.TGSetVst3SoundAction;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.editor.action.SongActionFixture;
import app.tuxguitar.editor.action.TGActionBase;
import app.tuxguitar.editor.undo.TGUndoableActionController;
import app.tuxguitar.editor.undo.TGUndoableEdit;
import app.tuxguitar.editor.undo.impl.channel.TGUndoablePluginSettings;

/**
 * A change of a plugin's settings (its state kept from its window, the default instrument kept in the song by it, a
 * parameter set, an effect bypassed) is one undo step of plugin settings, which an interleaved practice session goes on
 * through; every other change of the sound chain is one undo step of its channel. Either is no step when refused.
 */
public class TestSoundChainUndo {

	private final SongActionFixture fixture = SongActionFixture.onDocument();

	public TestSoundChainUndo() {
		fixture.actionContext.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_CHANNEL, fixture.song.getChannel(0));
	}

	// "plugin settings" or "channel": the kind of undo step the action's change makes
	private String kind(String action) {
		TGUndoableActionController controller = TGSoundChainUndo.controller(action);
		fixture.actionContext.setAttribute(TGActionBase.ATTRIBUTE_SUCCESS, Boolean.TRUE);
		TGUndoableEdit step = controller.endUndoable(fixture.context, fixture.actionContext, controller.startUndoable(fixture.context, fixture.actionContext));
		return (step instanceof TGUndoablePluginSettings ? "plugin settings" : "channel");
	}

	private String kinds(String... actions) {
		return Stream.of(actions).map(this::kind).collect(Collectors.joining(" "));
	}

	@Test
	public void aPluginsSettingsAreOneStepOfPluginSettings() {
		assertEquals("plugin settings plugin settings plugin settings plugin settings",
			kinds(TGSetPluginStateAction.NAME, TGKeepDefaultInstrumentAction.NAME, TGSetPluginParameterAction.NAME, TGSetEffectEnabledAction.NAME));
	}

	@Test
	public void everyOtherChangeOfTheSoundChainIsOneStepOfItsChannel() {
		assertEquals("channel channel channel channel channel channel channel",
			kinds(TGAddVst3EffectAction.NAME, TGChooseVst3InstrumentAction.NAME, TGChooseGeneralMidiAction.NAME, TGMoveEffectUpAction.NAME,
				TGRemoveEffectAction.NAME, TGSetMidiSoundAction.NAME, TGSetVst3SoundAction.NAME));
	}

	@Test
	public void aRefusedChangeIsNoStep() {
		TGUndoableActionController controller = TGSoundChainUndo.controller(TGSetPluginStateAction.NAME);
		TGUndoableEdit started = controller.startUndoable(fixture.context, fixture.actionContext);
		fixture.actionContext.setAttribute(TGActionBase.ATTRIBUTE_SUCCESS, null);
		assertEquals(null, controller.endUndoable(fixture.context, fixture.actionContext, started));
	}
}
