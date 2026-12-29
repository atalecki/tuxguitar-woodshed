package app.tuxguitar.audio;

import app.tuxguitar.action.TGActionContext;
import app.tuxguitar.action.TGActionInterceptor;
import app.tuxguitar.action.TGActionManager;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.editor.action.file.TGWriteSongAction;
import app.tuxguitar.io.base.TGFileFormat;
import app.tuxguitar.io.base.TGFileFormatManager;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.thread.TGThreadManager;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.TGMessagesManager;

/**
 * Only TuxGuitar's own file format holds takes: saving a song with takes in another one asks first, every time
 * (TGTakesWarningQuestion), whether to save it as a TuxGuitar file instead, to go on without the takes, or not to save.
 * Asked before the file is chosen, so nothing is written yet. Only for a format TuxGuitar can open again (Guitar Pro,
 * MIDI, an older TuxGuitar), whose file may pass for the song; not for a page, a picture or sound made of it. Saving
 * with no format given is TuxGuitar's own. Installed with the name of the app's action that saves in a format chosen.
 */
public final class TGTakesWarning implements TGActionInterceptor {

	private static final String ATTRIBUTE_ANSWERED = TGTakesWarning.class.getName() + "-answered";

	private final TGContext context;
	private final String saveAs;
	// an app without a question saves without the takes
	private volatile TGTakesWarningQuestion question = (text, asTuxGuitar, withoutTakes) -> withoutTakes.run();

	private TGTakesWarning(TGContext context, String saveAs) {
		this.context = context;
		this.saveAs = saveAs;
	}

	public static TGTakesWarning install(TGContext context, String saveAs) {
		TGTakesWarning warning = new TGTakesWarning(context, saveAs);
		TGActionManager.getInstance(context).addInterceptor(warning);
		return warning;
	}

	public void setQuestion(TGTakesWarningQuestion question) {
		this.question = question;
	}

	public boolean intercept(String id, TGActionContext context) {
		boolean asks = (this.saveAs.equals(id) && !context.hasAttribute(ATTRIBUTE_ANSWERED));
		return asks && this.asks(context, context.getAttribute(TGWriteSongAction.ATTRIBUTE_FORMAT));
	}

	// whether it asked: the save goes on with the answer
	private boolean asks(TGActionContext context, TGFileFormat format) {
		int takes = (this.losesTakes(format) ? countTakes(context.getAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG)) : 0);
		if (takes > 0) {
			context.setAttribute(ATTRIBUTE_ANSWERED, Boolean.TRUE);
			String text = TGMessagesManager.getProperty(takes == 1 ? "audio.takes.warning.take" : "audio.takes.warning.takes", new Object[] {takes, format.getName()});
			this.question.ask(text, () -> this.save(TGActionManager.getInstance(this.context).createActionContext()), () -> this.save(context));
		}
		return takes > 0;
	}

	// on a thread of its own, as the menus start it: the song may still be locked where the answer is given
	private void save(TGActionContext context) {
		TGThreadManager.getInstance(this.context).start(() -> TGActionManager.getInstance(this.context).execute(this.saveAs, context));
	}

	private boolean losesTakes(TGFileFormat format) {
		TGFileFormatManager formats = TGFileFormatManager.getInstance(this.context);
		return formats.findSongReader(format) != null && !formats.isNativeFileFormat(format);
	}

	private static int countTakes(TGSong song) {
		return TGTakesTrack.audioTracks(song).stream().mapToInt(track -> TGTakes.list(track).size()).sum();
	}
}
