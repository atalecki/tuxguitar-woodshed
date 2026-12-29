package app.tuxguitar.audio;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;

import app.tuxguitar.util.TGMessagesManager;

/**
 * What a calibration found: a recording offset, with how takes were landing before it and whether the audio device's
 * delay stayed the same when it was opened again; or nothing, and why. It says so in TuxGuitar's language.
 */
public abstract class TGCalibrationFinding {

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

	private TGCalibrationFinding() {
	}

	static TGCalibrationFinding nothing(Problem problem) {
		return new Nothing(problem);
	}

	// on the channel, of the offsets both openings of the device ask for: the middle; before: the offset takes had
	static TGCalibrationFinding of(int channel, TGCalibrationRun first, TGCalibrationRun again, int before) {
		int one = first.getOffset().get();
		int other = again.getOffset().get();
		int offset = (int) Math.round((one + other) / 2.0);
		return new Offset(channel, first.countHeard() + again.countHeard(), offset, offset - before, Math.abs(other - one), first.getSampleRate());
	}

	public final boolean isFound() {
		return this.getRecordingOffset().isPresent();
	}

	// samples; none when nothing was found
	public abstract OptionalInt getRecordingOffset();

	// whether nothing was found, because of the problem
	abstract boolean isProblem(Problem problem);

	// what the player is told, a line each
	public abstract List<String> say();

	private static String say(String message, Object... values) {
		return TGMessagesManager.getProperty(message, values);
	}

	/** Nothing, and why. */
	private static final class Nothing extends TGCalibrationFinding {
		private final Problem problem;

		Nothing(Problem problem) {
			this.problem = problem;
		}

		public OptionalInt getRecordingOffset() {
			return OptionalInt.empty();
		}

		boolean isProblem(Problem problem) {
			return this.problem == problem;
		}

		public List<String> say() {
			return Collections.singletonList(TGMessagesManager.getProperty(this.problem.message));
		}

		// as the log reads it
		public String toString() {
			return "nothing: " + this.problem;
		}
	}

	/** An offset, on which channel, by how many clicks heard. */
	private static final class Offset extends TGCalibrationFinding {
		// milliseconds
		private static final double IN_TIME = 0.05;

		private final int channel;
		private final int heard;
		private final int offset;
		// samples: how much later than now takes were landing, and how far apart the two openings' delays were
		private final int late;
		private final int change;
		private final int sampleRate;

		Offset(int channel, int heard, int offset, int late, int change, int sampleRate) {
			this.channel = channel;
			this.heard = heard;
			this.offset = offset;
			this.late = late;
			this.change = change;
			this.sampleRate = sampleRate;
		}

		public OptionalInt getRecordingOffset() {
			return OptionalInt.of(this.offset);
		}

		boolean isProblem(Problem problem) {
			return false;
		}

		public List<String> say() {
			return Arrays.asList(TGCalibrationFinding.say("audio.calibration.heard", this.heard, TGCalibration.CLICKS, this.channel), sayLanding(this.milliseconds(this.late)),
				TGCalibrationFinding.say(this.isSteady() ? "audio.calibration.steady" : "audio.calibration.unsteady", number(this.milliseconds(this.change))));
		}

		private static String sayLanding(double late) {
			if (Math.abs(late) < IN_TIME) {
				return TGCalibrationFinding.say("audio.calibration.in-time");
			}
			return TGCalibrationFinding.say(late > 0 ? "audio.calibration.late" : "audio.calibration.early", number(Math.abs(late)));
		}

		private static String number(double milliseconds) {
			return String.format(Locale.ROOT, "%.1f", milliseconds);
		}

		// whether the device's delay was the same both times it was opened
		private boolean isSteady() {
			return this.change <= TGCalibrationRun.SAME * this.sampleRate;
		}

		private double milliseconds(int samples) {
			return 1000.0 * samples / this.sampleRate;
		}

		// as the log reads it
		public String toString() {
			return "a recording offset of " + this.offset + " samples, " + this.heard + " clicks heard on input " + this.channel + ", " + this.change + " samples between openings";
		}
	}
}
