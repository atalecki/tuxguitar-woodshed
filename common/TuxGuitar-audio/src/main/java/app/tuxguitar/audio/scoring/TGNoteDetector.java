package app.tuxguitar.audio.scoring;

import java.util.List;
import java.util.function.DoubleConsumer;

/**
 * What hears the notes played in a take: given the take mixed to mono at its sample rate, the notes played, in the
 * order they start, in seconds from its first sample. It may say how far it has heard the take as it goes (a share
 * from 0 to 1, never going back).
 */
public interface TGNoteDetector {

	List<TGPlayedNote> detect(float[] samples, int sampleRate);

	// as detect, telling how far it has heard: a note detector that does not say tells nothing
	default List<TGPlayedNote> detect(float[] samples, int sampleRate, DoubleConsumer heard) {
		return this.detect(samples, sampleRate);
	}
}
