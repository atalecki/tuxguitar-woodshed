package app.tuxguitar.audio.scoring;

import java.util.List;

/**
 * What hears the notes played in a take: given the take mixed to mono at its sample rate, the notes played, in the
 * order they start, in seconds from its first sample.
 */
public interface TGNoteDetector {

	List<TGPlayedNote> detect(float[] samples, int sampleRate);
}
