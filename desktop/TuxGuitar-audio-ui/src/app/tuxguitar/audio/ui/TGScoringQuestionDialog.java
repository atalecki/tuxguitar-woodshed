package app.tuxguitar.audio.ui;

import java.util.List;

import app.tuxguitar.app.TuxGuitar;
import app.tuxguitar.app.ui.TGApplication;
import app.tuxguitar.app.util.TGMessageDialogUtil;
import app.tuxguitar.app.view.main.TGWindow;
import app.tuxguitar.app.view.util.TGDialogUtil;
import app.tuxguitar.audio.scoring.TGScoringAnswer;
import app.tuxguitar.audio.scoring.TGScoringQuestion;
import app.tuxguitar.audio.scoring.TGScoringRefusal;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.ui.UIFactory;
import app.tuxguitar.ui.layout.UITableLayout;
import app.tuxguitar.ui.widget.UIDropDownSelect;
import app.tuxguitar.ui.widget.UILabel;
import app.tuxguitar.ui.widget.UISelectItem;
import app.tuxguitar.ui.widget.UIWindow;
import app.tuxguitar.util.TGContext;

/**
 * The question which tab track to score a recording's takes against, as a dialog (asked where the song is edited, the
 * UI thread): the tracks offered, the one given chosen first, OK and Cancel. OK answers with the track chosen (a
 * refusal then is shown in an error message); Cancel, or closing it, declines.
 */
final class TGScoringQuestionDialog implements TGScoringQuestion {

	private final TGContext context;

	TGScoringQuestionDialog(TGContext context) {
		this.context = context;
	}

	public void ask(List<TGTrack> offered, TGTrack first, TGScoringAnswer answer) {
		UIFactory factory = TGApplication.getInstance(this.context).getFactory();
		UIWindow dialog = factory.createWindow(TGWindow.getInstance(this.context).getWindow(), true, false);
		UITableLayout layout = new UITableLayout();
		dialog.setLayout(layout);
		dialog.setText(TuxGuitar.getProperty("audio.scoring.question.title"));
		UILabel text = factory.createLabel(dialog);
		text.setText(TuxGuitar.getProperty("audio.scoring.question.text"));
		layout.set(text, 1, 1, UITableLayout.ALIGN_LEFT, UITableLayout.ALIGN_CENTER, true, false, 1, 2);
		UIDropDownSelect<TGTrack> tracks = factory.createDropDownSelect(dialog);
		offered.forEach(track -> tracks.addItem(new UISelectItem<TGTrack>(track.getNumber() + ": " + track.getName(), track)));
		tracks.setSelectedValue(first);
		layout.set(tracks, 2, 1, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_CENTER, true, false, 1, 2, 220f, null, null);
		TGDialogParts.button(factory, dialog, 3, 1, "ok", () -> this.chosen(dialog, answer, tracks.getSelectedValue()));
		TGDialogParts.button(factory, dialog, 3, 2, "cancel", dialog::dispose);
		TGDialogUtil.openDialog(dialog, TGDialogUtil.OPEN_STYLE_CENTER | TGDialogUtil.OPEN_STYLE_PACK);
	}

	private void chosen(UIWindow dialog, TGScoringAnswer answer, TGTrack tab) {
		dialog.dispose();
		try {
			answer.chosen(tab);
		} catch (TGScoringRefusal refused) {
			TGMessageDialogUtil.errorMessage(this.context, TGWindow.getInstance(this.context).getWindow(), refused.getMessage());
		}
	}
}
