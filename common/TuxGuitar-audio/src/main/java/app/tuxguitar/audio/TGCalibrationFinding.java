package app.tuxguitar.audio;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;

import app.tuxguitar.util.TGMessagesManager;

/**
 * What a calibration found: a recording offset, with how takes were landing before it and whether the audio device's
 * delay stayed the same when it was opened again, or how even the player's hits were; or nothing, and why. It says so in TuxGuitar's language.
 */
public abstract class TGCalibrationFinding {

	/** Why a calibration found nothing. */
	public enum Problem {
		NOT_HEARD("no click was heard", "audio.calibration.not-heard"),
		TOO_FEW("too few clicks were heard", "audio.calibration.too-few"),
		DISAGREEING("the clicks do not agree", "audio.calibration.disagreeing"),
		TOO_FEW_HITS("too few hits were heard", "audio.calibration.too-few-hits"),
		UNEVEN_HITS("the hits are too uneven", "audio.calibration.uneven-hits"),
		LATE_HITS("the hits may be a beat late", "audio.calibration.late-hits"),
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
		return new Echoed(channel, first.countHeard() + again.countHeard(), offset, offset - before, Math.abs(other - one), first.getSampleRate());
	}

	// by so many of the player's hits heard on the channel, half of them within so many samples of the offset
	static TGCalibrationFinding played(int channel, int heard, int offset, int before, int within, int sampleRate) {
		return new Played(channel, heard, offset, offset - before, within, sampleRate);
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

	/** An offset, and how takes were landing before it. */
	private abstract static class Offset extends TGCalibrationFinding {
		// milliseconds
		private static final double IN_TIME = 0.05;

		// "clicks" or "hits", as the log reads it
		private final String what;
		private final int heard;
		private final int channel;
		private final int offset;
		// samples: how much later than now takes were landing
		private final int late;
		private final int sampleRate;

		Offset(String what, int heard, int channel, int offset, int late, int sampleRate) {
			this.what = what;
			this.heard = heard;
			this.channel = channel;
			this.offset = offset;
			this.late = late;
			this.sampleRate = sampleRate;
		}

		public final OptionalInt getRecordingOffset() {
			return OptionalInt.of(this.offset);
		}

		final boolean isProblem(Problem problem) {
			return false;
		}

		public final List<String> say() {
			return Arrays.asList(this.sayHeard(this.heard, this.channel), sayLanding(this.milliseconds(this.late)), this.sayHowSure());
		}

		abstract String sayHeard(int heard, int channel);

		// how far to trust it
		abstract String sayHowSure();

		private static String sayLanding(double late) {
			if (Math.abs(late) < IN_TIME) {
				return TGCalibrationFinding.say("audio.calibration.in-time");
			}
			return TGCalibrationFinding.say(late > 0 ? "audio.calibration.late" : "audio.calibration.early", number(Math.abs(late)));
		}

		static String number(double milliseconds) {
			return String.format(Locale.ROOT, "%.1f", milliseconds);
		}

		final double milliseconds(int samples) {
			return 1000.0 * samples / this.sampleRate;
		}

		// as the log reads it
		public String toString() {
			return "a recording offset of " + this.offset + " samples, " + this.heard + " " + this.what + " heard on input " + this.channel;
		}
	}

	/** By the clicks heard back. */
	private static final class Echoed extends Offset {
		// samples: how far apart the two openings' delays were
		private final int change;

		Echoed(int channel, int heard, int offset, int late, int change, int sampleRate) {
			super("clicks", heard, channel, offset, late, sampleRate);
			this.change = change;
		}

		String sayHeard(int heard, int channel) {
			return TGCalibrationFinding.say("audio.calibration.heard", heard, TGCalibration.CLICKS, channel);
		}

		// whether the device's delay was the same both times it was opened
		String sayHowSure() {
			double change = this.milliseconds(this.change);
			return TGCalibrationFinding.say(change <= 1000 * TGCalibrationRun.SAME ? "audio.calibration.steady" : "audio.calibration.unsteady", number(change));
		}

		public String toString() {
			return super.toString() + ", " + this.change + " samples between openings";
		}
	}

	/** By the hits of a player who played along. */
	private static final class Played extends Offset {
		// samples
		private final int within;

		Played(int channel, int heard, int offset, int late, int within, int sampleRate) {
			super("hits", heard, channel, offset, late, sampleRate);
			this.within = within;
		}

		String sayHeard(int heard, int channel) {
			return TGCalibrationFinding.say("audio.calibration.hits-heard", heard, TGPlayAlongRun.CLICKS, channel);
		}

		String sayHowSure() {
			return TGCalibrationFinding.say("audio.calibration.evenness", number(this.milliseconds(this.within)));
		}

		public String toString() {
			return super.toString() + ", half within " + this.within + " samples";
		}
	}
}
