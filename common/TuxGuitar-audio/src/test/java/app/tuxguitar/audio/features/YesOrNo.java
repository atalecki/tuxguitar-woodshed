package app.tuxguitar.audio.features;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import io.cucumber.java.ParameterType;

/**
 * The pairs of words a step says yes or no with, one parameter type for every step that takes one: "turned on/off",
 * "move track up/down", "I enable / have disabled". True for the first word of each pair.
 */
public class YesOrNo {

	private static final Set<String> YES = new HashSet<String>(Arrays.asList("on", "up", "enable"));

	@ParameterType("on|off|up|down|enable|have disabled")
	public Boolean yesOrNo(String word) {
		return YES.contains(word);
	}
}
