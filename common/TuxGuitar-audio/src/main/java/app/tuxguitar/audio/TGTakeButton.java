package app.tuxguitar.audio;

/**
 * The Takes window's buttons and when each can be pressed, for the take chosen in the list (none: null), whether a
 * recording is under way and whether I listen to a take: playing, using, deleting and scoring a take need one chosen
 * and no recording (listening is refused while recording; the edits are too); Show Score needs a chosen take that is
 * scored; Stop needs listening. Score reads Score Again on a take that is scored.
 */
public enum TGTakeButton {

	PLAY_ALONE("audio.takes.play-alone"),
	PLAY_WITH_THE_SONG("audio.takes.play-with-the-song"),
	STOP("audio.takes.stop"),
	SHOW_SCORE("audio.takes.show-score"),
	USE("audio.takes.use"),
	DELETE("audio.takes.delete"),
	SCORE("audio.takes.score-take");

	private final String label;

	TGTakeButton(String label) {
		this.label = label;
	}

	// the key of its label in TuxGuitar's language, for the take chosen (Score Again on a scored one)
	public String getLabel(TGTakesList.Row chosen) {
		return (this == SCORE && chosen != null && chosen.isScored() ? "audio.takes.score-again" : this.label);
	}

	public boolean isEnabled(TGTakesList.Row chosen, boolean recording, boolean listening) {
		switch (this) {
			case STOP:
				return listening;
			case SHOW_SCORE:
				return chosen != null && chosen.isScored();
			default:
				return chosen != null && !recording;
		}
	}
}
