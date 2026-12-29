package app.tuxguitar.editor.action.transport;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import app.tuxguitar.util.TGContext;

/**
 * TGSessionRecordingChoice: whether practice sessions are recorded and scored, off at first, offered once the audio
 * feature installs, kept as it changes. One per context.
 */
public class TestSessionRecordingChoice {

	private final TGContext context = new TGContext();
	private final TGSessionRecordingChoice choice = TGSessionRecordingChoice.getInstance(context);

	private String read(TGContext of) {
		TGSessionRecordingChoice read = TGSessionRecordingChoice.getInstance(of);
		return (read.isOffered() ? "offered " : "not offered ") + (read.isOn() ? "on" : "off");
	}

	@Test
	public void itIsOffAndOfferedOnlyOnceTheAudioFeatureInstalls() {
		String before = read(context);
		choice.offer();
		assertEquals("not offered off, offered off, not offered off", before + ", " + read(context) + ", " + read(new TGContext()));
	}

	@Test
	public void itStartsAsKeptAndEachChangeIsKept() {
		List<Boolean> kept = new ArrayList<Boolean>();
		choice.offer();
		choice.remember(true, kept::add);
		String remembered = read(context);
		choice.choose(true);
		choice.choose(false);
		String off = read(context);
		choice.choose(true);
		assertEquals("offered on, offered off, offered on [false, true]", remembered + ", " + off + ", " + read(context) + " " + kept);
	}
}
