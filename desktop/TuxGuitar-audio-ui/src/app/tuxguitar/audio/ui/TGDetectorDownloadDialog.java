package app.tuxguitar.audio.ui;

import java.util.concurrent.CompletableFuture;

import app.tuxguitar.app.TuxGuitar;
import app.tuxguitar.app.ui.TGApplication;
import app.tuxguitar.app.view.main.TGWindow;
import app.tuxguitar.app.view.util.TGDialogUtil;
import app.tuxguitar.audio.scoring.TGDetectorOffer;
import app.tuxguitar.audio.scoring.TGDownloadWatch;
import app.tuxguitar.ui.UIFactory;
import app.tuxguitar.ui.layout.UITableLayout;
import app.tuxguitar.ui.widget.UIButton;
import app.tuxguitar.ui.widget.UILabel;
import app.tuxguitar.ui.widget.UIProgressBar;
import app.tuxguitar.ui.widget.UIWindow;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.TGSynchronizer;

/**
 * The offer to download the note detector, as a dialog that does not hold up the app (not modal): asked by scoring's
 * own thread, which waits for the answer while the dialog is shown on the UI thread. It says the offer (with its size),
 * then, once I choose Download, how far the download has got (a bar and "12.3 of 48.8 MB") with Cancel; it closes when
 * the download ends. Cancel, or closing it, declines the offer or cancels the download.
 */
final class TGDetectorDownloadDialog implements TGDetectorOffer {

	private static final int BAR = 1000;

	private final TGContext context;
	private volatile boolean cancelled;
	// on the UI thread
	private UIWindow dialog;
	private UILabel text;
	private UIProgressBar bar;

	TGDetectorDownloadDialog(TGContext context) {
		this.context = context;
	}

	// asked off the UI thread: the dialog opens on it, and the answer is waited for
	public boolean accept(String offer) {
		CompletableFuture<Boolean> answer = new CompletableFuture<Boolean>();
		this.cancelled = false;
		this.later(() -> this.open(offer, answer));
		return answer.join();
	}

	private void later(Runnable runnable) {
		TGSynchronizer.getInstance(this.context).executeLater(runnable);
	}

	private void open(String offer, CompletableFuture<Boolean> answer) {
		UIFactory factory = TGApplication.getInstance(this.context).getFactory();
		UITableLayout layout = new UITableLayout();
		this.dialog = factory.createWindow(TGWindow.getInstance(this.context).getWindow(), false, false);
		this.dialog.setLayout(layout);
		this.dialog.setText(TuxGuitar.getProperty("audio.scoring.download.title"));
		this.text = factory.createLabel(this.dialog);
		this.text.setText(offer);
		layout.set(this.text, 1, 1, UITableLayout.ALIGN_LEFT, UITableLayout.ALIGN_CENTER, true, false, 1, 2, 360f, null, null);
		this.bar = factory.createProgressBar(this.dialog);
		this.bar.setMaximum(BAR);
		layout.set(this.bar, 2, 1, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_CENTER, true, false, 1, 2);
		UIButton download = TGDialogParts.button(factory, this.dialog, 3, 1, "audio.scoring.download.accept", () -> answer.complete(Boolean.TRUE));
		download.addSelectionListener(event -> download.setEnabled(false));
		TGDialogParts.button(factory, this.dialog, 3, 2, "cancel", this.dialog::dispose);
		this.dialog.addDisposeListener(event -> this.cancel(answer));
		TGDialogUtil.openDialog(this.dialog, TGDialogUtil.OPEN_STYLE_CENTER | TGDialogUtil.OPEN_STYLE_PACK);
	}

	// declined, or the download cancelled (after it ended: nothing left to cancel)
	private void cancel(CompletableFuture<Boolean> answer) {
		this.cancelled = true;
		answer.complete(Boolean.FALSE);
	}

	public TGDownloadWatch watch() {
		return new TGDownloadWatch() {
			public boolean got(long bytes, long total) {
				later(() -> shown(bytes, total));
				return !cancelled;
			}

			public void ended() {
				later(TGDetectorDownloadDialog.this::close);
			}
		};
	}

	// on the UI thread, while the dialog is open
	private void shown(long bytes, long total) {
		if (!this.dialog.isDisposed()) {
			this.text.setText(TGDownloadWatch.reading(bytes, total));
			this.bar.setValue((int) (BAR * bytes / Math.max(1, total)));
		}
	}

	private void close() {
		if (!this.dialog.isDisposed()) {
			this.dialog.dispose();
		}
	}
}
