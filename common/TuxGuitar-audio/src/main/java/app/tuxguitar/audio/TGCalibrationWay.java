package app.tuxguitar.audio;

import java.util.Arrays;

/**
 * How a calibration finds the recording offset.
 */
public enum TGCalibrationWay {
	/** The clicks come back on an input, over a cable or a microphone. */
	ECHO("echo"),
	/** The player hits the strings on each click, for an input nothing but the guitar reaches. */
	PLAY_ALONG("play-along");

	private final String kept;

	TGCalibrationWay(String kept) {
		this.kept = kept;
	}

	// as TuxGuitar's configuration keeps it
	String toKept() {
		return this.kept;
	}

	// the clicks' echo for one not known
	static TGCalibrationWay fromKept(String kept) {
		return Arrays.stream(values()).filter(way -> way.kept.equals(kept)).findFirst().orElse(ECHO);
	}
}
