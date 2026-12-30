package app.tuxguitar.audio;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.practice.TGPracticeUnderWay;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.TGMessagesManager;

/**
 * Why a calibration cannot start: the audio device is busy, there is none, or it has no input. The log reads it in
 * English (toString), the player in TuxGuitar's language (say).
 */
public enum TGCalibrationRefusal {

	CALIBRATING("a calibration is under way", "audio.calibration.refusal.calibrating", context -> TGCalibration.getInstance(context).isUnderWay()),
	PRACTICE("a practice session is under way", "audio.calibration.refusal.practice", context -> TGPracticeUnderWay.getInstance(context).getCourse() != null),
	RECORDING("TuxGuitar is recording", "audio.calibration.refusal.recording", context -> TGAudioSession.getInstance(context).isRecording()),
	PLAYING("the song is playing", "audio.calibration.refusal.playing", context -> MidiPlayer.getInstance(context).isRunning()),
	NO_DEVICE("there is no audio device", "audio.calibration.refusal.no-device", context -> !TGLiveAudio.getInstance(context).isOpen()),
	NO_INPUT("the audio device has no input", "audio.calibration.refusal.no-input", context -> TGLiveAudio.getInstance(context).countInputChannels() == 0);

	// the audio device is busy, whichever it is
	static final Set<TGCalibrationRefusal> BUSY = EnumSet.of(CALIBRATING, PRACTICE, RECORDING, PLAYING);

	// the player plays: stopping it ends that
	static final Set<TGCalibrationRefusal> PLAYS = EnumSet.of(PRACTICE, PLAYING);

	private final String english;
	private final String message;
	private final Predicate<TGContext> cause;

	TGCalibrationRefusal(String english, String message, Predicate<TGContext> cause) {
		this.english = english;
		this.message = message;
		this.cause = cause;
	}

	// the first of these that holds now
	static Optional<TGCalibrationRefusal> first(Set<TGCalibrationRefusal> refusals, TGContext context) {
		return refusals.stream().filter(refusal -> refusal.cause.test(context)).findFirst();
	}

	public String say() {
		return TGMessagesManager.getProperty(this.message);
	}

	public String toString() {
		return this.english;
	}
}
