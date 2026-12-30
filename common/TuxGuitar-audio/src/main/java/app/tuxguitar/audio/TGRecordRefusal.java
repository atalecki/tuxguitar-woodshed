package app.tuxguitar.audio;

import java.util.Arrays;
import java.util.function.Predicate;

import app.tuxguitar.util.TGMessagesManager;

/**
 * Why Record, pressed, cannot start a recording: a practice session is under way, no track is armed, the MIDI Port is
 * not the TuxGuitar Synthesizer, the input chosen was not found, there is no live audio device, or it has no input: each a cause that holds, or not, in what Record needs as it is (TGRecordConditions).
 * The log reads it in English (toString); the user is told what to do about it in TuxGuitar's language (say), on the
 * app's status line (TGStatusHint).
 */
public enum TGRecordRefusal {

	// {0} in its message: the practice under way
	PRACTICE("a practice session is under way", "transport.practice.refusal.record", now -> now.getPractice() != null),
	NO_ARMED_TRACK("no track is armed", "audio.record.refusal.no-armed-track", now -> !now.isArmed()),
	MIDI_PORT("the MIDI port is not the TuxGuitar Synthesizer", "audio.record.refusal.midi-port", now -> !now.isSynthesizerPort()),
	// {1} in its message: the input chosen. A default one may stand in for it, which is not recorded from
	INPUT_MISSING("the input device chosen was not found", "audio.record.refusal.input-missing", now -> now.getMissingInput().isPresent()),
	NO_DEVICE("no live audio device", "audio.record.refusal.no-device", now -> !now.hasDevice()),
	NO_INPUT("the audio device has no input", "audio.record.refusal.no-input", TGRecordConditions::lacksInput);

	private final String english;
	// what the user is told, its message
	private final String message;
	private final Predicate<TGRecordConditions> cause;

	TGRecordRefusal(String english, String message, Predicate<TGRecordConditions> cause) {
		this.english = english;
		this.message = message;
		this.cause = cause;
	}

	// why a recording cannot start, the first that holds; null when it can
	public static TGRecordRefusal of(TGRecordConditions now) {
		return first(now, refusal -> true);
	}

	// why Record, pressed, cannot start one: as above, but for no armed track, which it sets up itself (TGRecordStart)
	public static TGRecordRefusal ofPress(TGRecordConditions now) {
		return first(now, refusal -> refusal != NO_ARMED_TRACK);
	}

	// why a practice session cannot be recorded, of what Record needs too: the MIDI Port or the input (it says itself that
	// there is no live audio device, and a track is armed as it starts: TGSessionStart)
	public static TGRecordRefusal ofSession(TGRecordConditions now) {
		return first(now, refusal -> refusal == MIDI_PORT || refusal == NO_INPUT);
	}

	private static TGRecordRefusal first(TGRecordConditions now, Predicate<TGRecordRefusal> asked) {
		return Arrays.stream(values()).filter(asked).filter(refusal -> refusal.holds(now)).findFirst().orElse(null);
	}

	// whether looking for the devices connected now may end it
	boolean isMissingDevice() {
		return this == INPUT_MISSING || this == NO_DEVICE;
	}

	// whether its cause holds
	public boolean holds(TGRecordConditions now) {
		return this.cause.test(now);
	}

	// what the user is told while it holds, as TuxGuitar's language says it
	public String say(TGRecordConditions now) {
		return TGMessagesManager.getProperty(this.message, new Object[] {now.getPractice(), now.getMissingInput().orElse("")});
	}

	// as the log reads it, in English
	public String toString() {
		return this.english;
	}
}
