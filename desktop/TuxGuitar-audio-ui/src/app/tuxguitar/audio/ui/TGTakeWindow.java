package app.tuxguitar.audio.ui;

import app.tuxguitar.app.ui.TGApplication;
import app.tuxguitar.event.TGEvent;
import app.tuxguitar.event.TGEventListener;
import app.tuxguitar.ui.UIFactory;
import app.tuxguitar.ui.widget.UIWindow;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.TGSynchronizer;

/**
 * A window (not modal) on a take of an audio track, by numbers (0: none), one per TuxGuitar: showing a take opens it when
 * it is closed, then reads it again; it reads again on the UI thread each time it is told something changed, while it
 * is open.
 */
abstract class TGTakeWindow implements TGEventListener {

	protected final TGContext context;
	protected final UIFactory factory;
	protected UIWindow window;
	// the audio track and take shown, by numbers (0: none)
	protected int track;
	protected int take;

	TGTakeWindow(TGContext context) {
		this.context = context;
		this.factory = TGApplication.getInstance(context).getFactory();
	}

	// the take of the audio track (by numbers), the window opened when it is closed
	public void show(int track, int take) {
		this.track = track;
		this.take = take;
		if (this.isClosed()) {
			this.open();
			this.refreshToFit();
		} else {
			this.refresh();
		}
	}

	// read again, the window made as wide as what it then says
	protected void refreshToFit() {
		this.refresh();
		this.window.pack();
	}

	private boolean isClosed() {
		return (this.window == null || this.window.isDisposed());
	}

	protected abstract void open();

	protected abstract void refresh();

	// the song changed, or the caret moved: read again
	public void processEvent(TGEvent event) {
		this.refreshLater();
	}

	protected void refreshLater() {
		TGSynchronizer.getInstance(this.context).executeLater(this::refreshWhileOpen);
	}

	private void refreshWhileOpen() {
		if (!this.window.isDisposed()) {
			this.refresh();
		}
	}
}
