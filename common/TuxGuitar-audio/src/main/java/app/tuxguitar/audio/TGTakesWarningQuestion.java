package app.tuxguitar.audio;

/**
 * What to do with a song whose takes the format chosen cannot hold, as an app asks it (a dialog; TGTakesWarning).
 */
public interface TGTakesWarningQuestion {

	// the text says what would be left out: asTuxGuitar saves the song as a TuxGuitar file instead, withoutTakes goes on
	// in the format chosen; declined, neither runs. Asked where the song is edited, it answers later
	void ask(String text, Runnable asTuxGuitar, Runnable withoutTakes);
}
