package app.tuxguitar.audio;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import app.tuxguitar.util.TGMessagesManager;

/**
 * What a calibration found: a recording offset, with how takes were landing before it and whether the audio device's
 * delay stayed the same when it was opened again; or nothing, and why. It says so in TuxGuitar's language.
 */
public final class TGCalibrationFinding {

	/** Why a calibration found nothing. */
	public enum Problem {
		NOT_HEARD("no click was heard", "audio.calibration.not-heard"),
		TOO_FEW("too few clicks were heard", "audio.calibration.too-few"),
		DISAGREEING("the clicks do not agree", "audio.calibration.disagreeing"),
		DEVICE_STOPPED("the audio device stopped", "audio.calibration.device-stopped");

		private final String english;
		private final String message;

		Problem(String english, String message) {
			this.english = english;
			this.message = message;
		}

		// as the log reads it
		public String toString() {
			return this.english;
		}
	}

	private static final double IN_TIME = 0.05;

	// null when it found an offset
	private final Problem problem;
	// null when it found nothing
	private final Measured measured;

	private TGCalibrationFinding(Problem problem, Measured measured) {
		this.problem = problem;
		this.measured = measured;
	}

	static TGCalibrationFinding nothing(Problem problem) {
		return new TGCalibrationFinding(problem, null);
	}

	// on the channel, of the offsets both openings of the device ask for: the middle; before: the offset takes had
	static TGCalibrationFinding of(int channel, TGCalibrationRun first, TGCalibrationRun again, int before) {
		int one = first.getOffset().get();
		int other = again.getOffset().get();
		int offset = (int) Math.round((one + other) / 2.0);
		return new TGCalibrationFinding(null, new Measured(channel, first.countHeard() + again.countHeard(), offset, offset - before, Math.abs(other - one), first.getSampleRate()));
	}

	public boolean isFound() {
		return this.problem == null;
	}

	// samples; only of a finding that found one
	public int getRecordingOffset() {
		return this.measured.offset;
	}

	// what the player is told, a line each
	public List<String> say() {
		if (!this.isFound()) {
			return Collections.singletonList(TGMessagesManager.getProperty(this.problem.message));
		}
		return Arrays.asList(say("audio.calibration.heard", this.measured.heard, TGCalibration.CLICKS, this.measured.channel), sayLanding(this.measured.milliseconds(this.measured.late)),
			say(this.measured.isSteady() ? "audio.calibration.steady" : "audio.calibration.unsteady", number(this.measured.milliseconds(this.measured.change))));
	}

	private static String sayLanding(double late) {
		if (Math.abs(late) < IN_TIME) {
			return say("audio.calibration.in-time");
		}
		return say(late > 0 ? "audio.calibration.late" : "audio.calibration.early", number(Math.abs(late)));
	}

	private static String number(double milliseconds) {
		return String.format(Locale.ROOT, "%.1f", milliseconds);
	}

	private static String say(String message, Object... values) {
		return TGMessagesManager.getProperty(message, values);
	}

	// as the log reads it
	public String toString() {
		return (this.isFound() ? this.measured.toString() : "nothing: " + this.problem);
	}

	/** What was measured: an offset, on which channel, by how many clicks heard. */
	private static final class Measured {
		private final int channel;
		private final int heard;
		private final int offset;
		// samples: how much later than now takes were landing, and how far apart the two openings' delays were
		private final int late;
		private final int change;
		private final int sampleRate;

		Measured(int channel, int heard, int offset, int late, int change, int sampleRate) {
			this.channel = channel;
			this.heard = heard;
			this.offset = offset;
			this.late = late;
			this.change = change;
			this.sampleRate = sampleRate;
		}

		// whether the device's delay was the same both times it was opened
		boolean isSteady() {
			return this.change <= TGCalibrationRun.SAME * this.sampleRate;
		}

		double milliseconds(int samples) {
			return 1000.0 * samples / this.sampleRate;
		}

		public String toString() {
			return "a recording offset of " + this.offset + " samples, " + this.heard + " clicks heard on input " + this.channel + ", " + this.change + " samples between openings";
		}
	}
}
