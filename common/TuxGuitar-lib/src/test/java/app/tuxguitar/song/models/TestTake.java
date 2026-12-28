package app.tuxguitar.song.models;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

/**
 * A take whose file entry could not be read, as the file reader makes it: no samples to play, the entry kept as it was
 * for saving, numbered 0 until the file gives it its number, as a take a codec reads is.
 */
public class TestTake {

	private static String entry(TGTake take) throws IOException {
		InputStream entry = take.getUnreadEntry();
		return (entry != null ? new String(entry.readAllBytes(), StandardCharsets.US_ASCII) : "none");
	}

	@Test
	public void aTakeThatCouldNotBeReadHasNoSamplesAndKeepsItsEntryUnderAnyNumber() throws IOException {
		TGTake unreadable = TGTake.unreadable("RIFF?".getBytes(StandardCharsets.US_ASCII));
		TGTake renumbered = unreadable.renumbered(3);

		assertEquals("take 0: 1 channel of 0 samples, entry RIFF? | take 3: entry RIFF? | recorded: entry none",
			"take " + unreadable.getNumber() + ": " + unreadable.countChannels() + " channel of " + unreadable.countSamples() + " samples, entry "
				+ entry(unreadable) + " | take " + renumbered.getNumber() + ": entry " + entry(renumbered) + " | recorded: entry "
				+ entry(new TGTake(1, new float[] {0.5f}, 44100)));
	}

	private static String recordedAt(TGTake take) {
		return (take.getRecordedAt().isPresent() ? String.valueOf(take.getRecordedAt().getAsLong()) : "none");
	}

	// when a take was recorded (milliseconds since 1970, UTC) goes with its samples under any number; a take made
	// without one (pasted, or read from a file that did not keep it) has none
	@Test
	public void aTakeKeepsWhenItWasRecordedUnderAnyNumberAndATakeMadeWithoutOneHasNone() {
		TGTake recorded = new TGTake(1, new float[][] {{0.5f, 0.25f}}, 44100, 1795421700000L);
		TGTake renumbered = recorded.renumbered(4);

		assertEquals("1795421700000 | take 4: 1795421700000, 2 samples at 44100 | none | 1795421700000",
			recordedAt(recorded) + " | take " + renumbered.getNumber() + ": " + recordedAt(renumbered) + ", " + renumbered.countSamples()
				+ " samples at " + renumbered.getSampleRate() + " | " + recordedAt(new TGTake(2, new float[] {0.5f}, 44100))
				+ " | " + recordedAt(new TGTake(2, new float[] {0.5f}, 44100).recordedAt(1795421700000L)));
	}

	// a take kept aside (a session's kept take: it plays only where chosen) stays aside under any number and with when
	// it was recorded; a take is not aside until it is kept so
	@Test
	public void aTakeKeptAsideStaysAsideUnderAnyNumber() {
		TGTake recorded = new TGTake(1, new float[][] {{0.5f, 0.25f}}, 44100, 1795421700000L);
		TGTake aside = recorded.aside();

		assertEquals("false | true 1 2 | true 4 1795421700000 | true", recorded.isAside() + " | " + aside.isAside() + " " + aside.getNumber() + " "
			+ aside.countSamples() + " | " + aside.renumbered(4).isAside() + " " + aside.renumbered(4).getNumber() + " " + recordedAt(aside.renumbered(4)) + " | "
			+ aside.recordedAt(1L).isAside());
	}
}
