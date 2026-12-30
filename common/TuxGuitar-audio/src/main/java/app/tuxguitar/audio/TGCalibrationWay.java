package app.tuxguitar.audio;

import java.util.Arrays;

/**
 * How a calibration finds the recording offset.
 */
public enum TGCalibrationWay {
	/** The clicks come back on an input, over a cable or a microphone. */
	ECHO("echo", "clicks", 0, 2 * TGEchoRun.CLICKS),
	/** The player hits the strings on each click, for an input nothing but the guitar reaches. */
	PLAY_ALONG("play-along", "hits", TGPlayAlongRun.COUNT_IN, TGPlayAlongRun.CLICKS);

	private final String key;
	private final String heard;
	private final int countIn;
	private final int clicks;

	TGCalibrationWay(String key, String heard, int countIn, int clicks) {
		this.key = key;
		this.heard = heard;
		this.countIn = countIn;
		this.clicks = clicks;
	}

	// as TuxGuitar's configuration keeps it, and as the names of its messages end
	public String getKey() {
		return this.key;
	}

	// what it hears, as the log reads it
	String getHeard() {
		return this.heard;
	}

	// how many clicks give the tempo before those that count
	public int getCountIn() {
		return this.countIn;
	}

	// how many clicks, or hits, a measure that hears them all hears
	public int getClicks() {
		return this.clicks;
	}

	// the clicks' echo for one not known
	static TGCalibrationWay ofKey(String key) {
		return Arrays.stream(values()).filter(way -> way.key.equals(key)).findFirst().orElse(ECHO);
	}
}
