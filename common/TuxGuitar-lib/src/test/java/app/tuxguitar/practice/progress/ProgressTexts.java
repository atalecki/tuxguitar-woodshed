package app.tuxguitar.practice.progress;

import java.util.function.ToDoubleFunction;

import app.tuxguitar.practice.TGPracticeWording.Messages;

/** The app's part in the Progress tests: its messages and how wide it writes a text. */
final class ProgressTexts {

	// a message reads as its key, without "transport.progress.", and its arguments: "summary(Whole song, 12.5 min)"
	static final Messages MESSAGES = (key, arguments) -> key.substring("transport.progress.".length()) + (arguments.length > 0 ? "(" + String.join(", ", arguments) + ")" : "");
	// every character is 7 wide
	static final ToDoubleFunction<String> WIDTH = text -> 7.0 * text.length();

	private ProgressTexts() {
	}
}
