package app.tuxguitar.practice;

/**
 * A course that decides each turn on the scores of the passes of the turn before (TGPracticeCourse.getAdapting:
 * interleaved click-up adapting to my scores). Its first turn is decided at once; once a turn is planned (ahead, next),
 * the one after it is decided when every pass of it has its result on every track recorded, or as soon as one misses.
 * Meanwhile the player waits (README, The gap) and plans nothing; a course decided that no turn follows (the ladder
 * climbed) has played its last. A result of a turn other than the one planned last (one Repeat step or Previous step
 * replaced, or a pass's result once the turn is decided) is not looked at. Results are told where the song is edited
 * and read where the player plans: it is safe on both threads.
 */
public interface TGPracticeAdapting {

	// a pass of the plan's turn on one track it records scored so (TGPassScore: rounded, as the app shows it)
	void scored(TGPassScore score);

	// a pass of the plan's turn on one track it records had nothing to score: it counts as made
	void unscored(TGPracticePlan plan);

	// the plan's turn waited too long for its results (the player's gap: README, The gap): those not told count as made
	void overdue(TGPracticePlan plan);

	// whether the turn after the one planned last is decided
	boolean isDecided();

	// whether it is decided that no turn follows: the last step made
	boolean isClimbed();
}
