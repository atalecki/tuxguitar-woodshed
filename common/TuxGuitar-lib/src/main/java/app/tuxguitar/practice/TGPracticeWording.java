package app.tuxguitar.practice;

import java.util.Optional;
import java.util.stream.Stream;

import app.tuxguitar.util.TGMessagesManager;

/**
 * The words the app shows for practice, looked up in its messages (keys and their arguments) so that it words them in
 * its own language. A turn under the Transport window's position: of interleaved practice, "Turn 3 of 12: Line 5"
 * (transport.practice.turn; of more than one play, "Turn 3 of 12: Line 5 (play 2 of 3)", transport.practice.play), with the interval clock "Turn 3: Line 5, 1:42 left" (transport.practice.timed-turn) or in
 * a break "Break, 0:12 left. Next: Line 7" (transport.practice.break), and the rest over the main window in that break
 * "Next: Line 7" (transport.practice.rest-next) under its clock "0:12", a beat named by its measure and beat
 * (transport.practice.beat-turn, beat-timed-turn, beat-break), a block of more than one unit by its first and last unit,
 * capitalised as a unit is, "Turn 3 of 12: Lines 4–5" (transport.practice.block-turn, block-timed-turn, block-break,
 * the run by transport.practice.block.&lt;kind&gt;: "Lines 4–5", "Measure 3 beat 4 to measure 4 beat 1"), a marked
 * section by its marker's title alone, in a block's keys, "Turn 3 of 12: Lick 14" (a run of them "Lick 14 to Lick 15"); a click-up
 * step, "Step 7 of 23: lines 2-3 at 84 bpm"
 * (transport.click-up.step: the step's place in the ladder, of the ladder's steps), a try of it after the first at its
 * tempo "Step 7 of 23: lines 2-3 at 84 bpm · try 2" (transport.click-up.try), a slower try "... · slower try at 80 bpm"
 * (transport.click-up.slower-try), and the gap after it while the course waits for its scores, "Scoring…"
 * (transport.click-up.scoring); a pass not scored in place of its score "not scored" (transport.practice.not-scored); its sections one alone (transport.click-up.section.&lt;kind&gt;: "line 3", "measure 2 beat
 * 3") or a run (transport.click-up.sections.&lt;kind&gt;), its tempo by transport.click-up.tempo.&lt;mode&gt;. And the
 * label of the units per block by the kind (transport.practice.units-per-block.&lt;kind&gt;: "Measures per block"). And the parts of a refusal (TGPracticeRefusal):
 * a kind's noun for so many units (transport.practice.noun.&lt;kind&gt; for one, nouns for any other count: "measure",
 * "measures"), a block by its unit (transport.practice.refusal.unit.&lt;kind&gt;: "Line 3", "Measure 2 beat 3") or by its
 * first and last unit (transport.practice.refusal.block.&lt;kind&gt;: "The block of lines 1–2"), a tempo of the ladder
 * ("1%", "1 bpm").
 */
public final class TGPracticeWording {

	// the app's messages: the text of the key, the arguments in place of {0}, {1}...
	public interface Messages {
		String get(String key, String[] arguments);
	}

	// TuxGuitar's own messages, in its language: English where the language does not say a message (TGMessagesManager)
	public static final Messages APP = TGMessagesManager::getProperty;

	private static final String[] NONE = new String[0];

	private TGPracticeWording() {
	}

	public static String turn(TGPracticeTurn turn, Messages messages) {
		if (turn.isScoring()) {
			return messages.get("transport.click-up.scoring", NONE);
		}
		return turn.getTry().map(tried -> tried(tried, turn.getTurns(), messages)).orElseGet(() -> practice(turn, messages));
	}

	// the turn, and once a pass of the session is scored, that pass's section (named as the turn names its own: a turn of
	// interleaved practice "Lick 7", a click-up step "measures 2–3") and its score: "Turn 5 of 20: Lick 3 · last: Lick 7
	// 82" (transport.practice.last); the gap after a step says only that it is scoring
	public static String turn(TGPracticeTurn turn, Optional<TGPassScore> last, Messages messages) {
		String worded = turn(turn, messages);
		return last.filter(score -> !turn.isScoring()).map(score -> messages.get("transport.practice.last", new String[] {worded, lastSection(turn, score.getPlan(), messages), score(score, messages)}))
			.orElse(worded);
	}

	// a pass's score, or that it was not scored (transport.practice.not-scored)
	private static String score(TGPassScore score, Messages messages) {
		return (score.isScored() ? String.valueOf(score.getScore()) : messages.get("transport.practice.not-scored", NONE));
	}

	// the section of the plan named as the turn names its own
	private static String lastSection(TGPracticeTurn turn, TGPracticePlan plan, Messages messages) {
		return (turn.getStep().isPresent() ? sections(plan.getFrom(), plan.getTo(), messages) : section(plan, messages));
	}

	// the section the plan's turn plays, named as the turn names it: "Line 5", "Measure 2 beat 3", "Lines 4–5", "Lick 14"
	// (transport.practice.section, beat-section, block-section)
	public static String section(TGPracticePlan plan, Messages messages) {
		return worded(plan.getFrom(), plan.getTo(), "section", NONE, NONE, messages);
	}

	// the lines of the rest over the window in the break before the turn: "Rest", the time left ("0:12"), what comes next
	// ("Next: Line 7"), then, once a pass of the session is scored, its score ("Last: 82", transport.practice.rest-last)
	public static String[] rest(TGPracticeTurn rest, Optional<TGPassScore> last, Messages messages) {
		Stream<String> lines = Stream.of(messages.get("transport.practice.rest", NONE), clock(rest.getSecondsLeft()), restNext(rest, messages));
		Stream<String> scored = last.map(score -> messages.get("transport.practice.rest-last", new String[] {score(score, messages)})).stream();
		return Stream.concat(lines, scored).toArray(String[]::new);
	}

	// what the rest over the window says comes next, named as the break names it: "Next: Line 7"
	// (transport.practice.rest-next, beat-rest-next, block-rest-next)
	public static String restNext(TGPracticeTurn turn, Messages messages) {
		return timed(turn, "rest-next", messages);
	}

	// so many seconds in minutes and two-digit seconds: "0:12", "10:05"
	public static String clock(int seconds) {
		return String.format("%d:%02d", seconds / 60, seconds % 60);
	}

	// the label of the units per block, by the kind of unit: "Measures per block"
	public static String blockField(TGPracticeUnitKind kind, Messages messages) {
		return messages.get("transport.practice.units-per-block." + kind.getName(), NONE);
	}

	// the noun of the kind for so many units: "measure" for one, "measures" for any other count
	static String noun(TGPracticeUnitKind kind, int count, Messages messages) {
		return messages.get("transport.practice." + (count == 1 ? "noun." : "nouns.") + kind.getName(), NONE);
	}

	// a block of one unit by the unit, "Line 3"; of more, by its first and last, "The block of lines 1–2"
	static String block(TGPracticeBlock block, Messages messages) {
		if (block.getFrom().equals(block.getTo())) {
			return messages.get("transport.practice.refusal.unit." + block.getFrom().getKind().getName(), place(block.getFrom()));
		}
		return run("transport.practice.refusal.block.", block.getFrom(), block.getTo(), messages);
	}

	// a tempo of the ladder in its mode: "60%", "60 bpm"
	static String tempo(TGTempoMode mode, int value, Messages messages) {
		return messages.get("transport.click-up.tempo." + mode.getName(), new String[] {String.valueOf(value)});
	}

	// a try of a step of the ladder of so many: the step, then which try it is after the first at its tempo, or the tempo
	// a slower try plays at
	private static String tried(TGClickUpTry tried, int steps, Messages messages) {
		TGClickUpStep step = tried.getStep();
		String worded = step(step, steps, messages);
		if (tried.isSlower()) {
			return messages.get("transport.click-up.slower-try", new String[] {worded, tempo(step.getTempoMode(), tried.getRung(), messages)});
		}
		if (tried.getAttempt() > 1) {
			return messages.get("transport.click-up.try", new String[] {worded, String.valueOf(tried.getAttempt())});
		}
		return worded;
	}

	// the step by its place in the ladder of so many steps, its sections and its own tempo
	private static String step(TGClickUpStep step, int steps, Messages messages) {
		String tempo = tempo(step.getTempoMode(), step.getRung(), messages);
		return messages.get("transport.click-up.step", new String[] {String.valueOf(step.getNumber()), String.valueOf(steps), sections(step.from, step.to, messages), tempo});
	}

	// a step's sections from one to the other: one by its place ("line 3", "measure 2 beat 3"), a run by the places of
	// its first and last ("lines 2–3")
	private static String sections(TGPracticeUnit from, TGPracticeUnit to, Messages messages) {
		if (isRun(from, to)) {
			return run("transport.click-up.sections.", from, to, messages);
		}
		return messages.get("transport.click-up.section." + from.getKind().getName(), place(from));
	}

	// a run by the places of its first and last unit, in the key of the prefix and their kind
	private static String run(String prefix, TGPracticeUnit from, TGPracticeUnit to, Messages messages) {
		return messages.get(prefix + from.getKind().getName(), arguments(place(from), place(to), NONE));
	}

	// a beat's measure and its beat in it; a marked section's title; any other unit's number
	private static String[] place(TGPracticeUnit unit) {
		if (unit.getKind() == TGPracticeUnitKind.BEAT) {
			return new String[] {String.valueOf(unit.getFirst()), String.valueOf(unit.getNumber())};
		}
		if (unit.getKind() == TGPracticeUnitKind.SECTION) {
			return new String[] {unit.getTitle()};
		}
		return new String[] {String.valueOf(unit.getNumber())};
	}

	// a turn of interleaved practice, counted or timed: its block named as named says, in the keys of its form
	private static String practice(TGPracticeTurn turn, Messages messages) {
		if (!turn.isTimed()) {
			return played(turn, worded(turn, "turn", new String[] {String.valueOf(turn.getTurn()), String.valueOf(turn.getTurns())}, NONE, messages), messages);
		}
		return timed(turn, (turn.isBreak() ? "break" : "timed-turn"), messages);
	}

	// a counted turn of more than one play with the play that sounds, "Turn 3 of 12: Line 5 (play 2 of 3)"
	// (transport.practice.play); of one play, as worded
	private static String played(TGPracticeTurn turn, String worded, Messages messages) {
		if (turn.getPlays() > 1) {
			return messages.get("transport.practice.play", new String[] {worded, String.valueOf(turn.getPlay()), String.valueOf(turn.getPlays())});
		}
		return worded;
	}

	// a timed turn in the key of the name: its number, its block named, the time left
	private static String timed(TGPracticeTurn turn, String name, Messages messages) {
		return worded(turn, name, new String[] {String.valueOf(turn.getTurn())}, new String[] {clock(turn.getSecondsLeft())}, messages);
	}

	// the turn in the key of the name in its form (transport.practice.block-break), its block named between the arguments
	// before and after
	private static String worded(TGPracticeTurn turn, String name, String[] before, String[] after, Messages messages) {
		return worded(turn.getFrom(), turn.getTo(), name, before, after, messages);
	}

	// the units from one to the other in the key of the name in their form, named between the arguments before and after
	private static String worded(TGPracticeUnit from, TGPracticeUnit to, String name, String[] before, String[] after, Messages messages) {
		return messages.get("transport.practice." + form(from, to) + name, arguments(before, named(from, to, messages), after));
	}

	// whether the units from one to the other are a run of more than one (a block, a step's sections)
	private static boolean isRun(TGPracticeUnit from, TGPracticeUnit to) {
		return !from.equals(to);
	}

	// the keys' form: block- for what one name names (a block of more than one unit, a marked section), beat- for a
	// beat, none for any other unit
	private static String form(TGPracticeUnit from, TGPracticeUnit to) {
		TGPracticeUnitKind kind = from.getKind();
		if (isRun(from, to) || kind == TGPracticeUnitKind.SECTION) {
			return "block-";
		}
		return (kind == TGPracticeUnitKind.BEAT ? "beat-" : "");
	}

	// a block of more than one unit by its run ("Lines 4–5"); a beat by its measure and beat and a marked section by its
	// title (their place); any other unit by its kind's word and its number
	private static String[] named(TGPracticeUnit unit, TGPracticeUnit to, Messages messages) {
		if (isRun(unit, to)) {
			return new String[] {run("transport.practice.block.", unit, to, messages)};
		}
		if (unit.getKind() == TGPracticeUnitKind.BEAT || unit.getKind() == TGPracticeUnitKind.SECTION) {
			return place(unit);
		}
		return new String[] {messages.get("transport.practice.turn." + unit.getKind().getName(), NONE), String.valueOf(unit.getNumber())};
	}

	// the arguments before, in between and after, in that order
	private static String[] arguments(String[] before, String[] named, String[] after) {
		return Stream.of(before, named, after).flatMap(Stream::of).toArray(String[]::new);
	}
}
