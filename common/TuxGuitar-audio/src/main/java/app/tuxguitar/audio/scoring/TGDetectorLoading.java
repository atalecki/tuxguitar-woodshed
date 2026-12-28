package app.tuxguitar.audio.scoring;

import java.nio.file.Path;

/**
 * Making the note detector from its installed files, once they are checked: ONNX Runtime's jar and Basic Pitch's model.
 * Refused, saying why, when it cannot be made.
 */
public interface TGDetectorLoading {

	TGNoteDetector load(Path runtime, Path model) throws TGScoringRefusal;

	// whether the runtime jar was loaded in this run (it stays open until TuxGuitar restarts: Windows will not let it be
	// written over); none is, unless the loading says so
	default boolean holds(Path runtime) {
		return false;
	}
}
