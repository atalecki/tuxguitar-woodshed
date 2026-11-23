package app.tuxguitar.audio.scoring;

import java.nio.file.Path;

/**
 * Making the note detector from its installed files, once they are checked: ONNX Runtime's jar and Basic Pitch's model.
 * Refused, saying why, when it cannot be made.
 */
public interface TGDetectorLoading {

	TGNoteDetector load(Path runtime, Path model) throws TGScoringRefusal;
}
