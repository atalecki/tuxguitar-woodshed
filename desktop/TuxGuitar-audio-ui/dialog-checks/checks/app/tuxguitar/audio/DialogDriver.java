package app.tuxguitar.audio;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Spinner;

import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.error.TGErrorManager;

/**
 * Uses TuxGuitar's dialogs through their own widgets: no keys and no mouse, so the desktop is left alone. It knows every
 * push button and radio button the dialogs showed, and which of them were pressed or chosen.
 */
final class DialogDriver {

	private static final long PATIENCE = 4000;

	private final Display display = Display.getDefault();
	// "dialog: button"
	private final Set<String> shown = new TreeSet<>();
	private final Set<String> pressed = new TreeSet<>();
	private volatile String error = "";

	// the errors TuxGuitar handles itself too: those of what a dialog left for later on the UI thread
	DialogDriver(TGContext context) {
		this.ui(() -> TGErrorManager.getInstance(context).addErrorHandler(this::note));
	}

	private void note(Throwable thrown) {
		this.error = " ERROR " + thrown;
	}

	// what a dialog's own code throws is its user's problem, not the driver's: kept for takeError
	void ui(Runnable action) {
		this.display.syncExec(() -> {
			this.noteButtons();
			try {
				action.run();
			} catch (RuntimeException | Error e) {
				this.note(e);
			}
			this.noteButtons();
		});
	}

	<T> T get(Supplier<T> read) {
		AtomicReference<T> value = new AtomicReference<>();
		this.ui(() -> value.set(read.get()));
		return value.get();
	}

	// the last error since the last call, "" without one
	String takeError() {
		String last = this.error;
		this.error = "";
		return last;
	}

	Set<String> getUnpressed() {
		Set<String> unpressed = new TreeSet<>(this.shown);
		unpressed.removeAll(this.pressed);
		return unpressed;
	}

	boolean isShown(String title) {
		return this.get(() -> this.find(title).isPresent());
	}

	Shell await(String title) {
		this.until("the dialog " + title, () -> this.isShown(title));
		return this.get(() -> this.find(title).get());
	}

	void until(String what, BooleanSupplier reached) {
		long end = System.currentTimeMillis() + PATIENCE;
		while (!reached.getAsBoolean()) {
			checkTime(what, end);
			pause(20);
		}
	}

	private static void checkTime(String what, long end) {
		if (System.currentTimeMillis() > end) {
			throw new IllegalStateException("waited in vain for " + what);
		}
	}

	static void pause(int milliseconds) {
		try {
			Thread.sleep(milliseconds);
		} catch (InterruptedException e) {
			throw new IllegalStateException(e);
		}
	}

	boolean isEnabled(Shell dialog, String text) {
		return this.get(() -> button(dialog, text).isEnabled());
	}

	void awaitEnabled(Shell dialog, String text) {
		this.until("the button " + text, () -> this.get(() -> buttons(dialog).anyMatch(button -> text(button).equals(text) && button.isEnabled())));
	}

	// a disabled button cannot be pressed, as for the user
	void press(Shell dialog, String text) {
		this.awaitEnabled(dialog, text);
		this.ui(() -> {
			this.pressed.add(name(dialog, text));
			button(dialog, text).notifyListeners(SWT.Selection, new Event());
		});
	}

	// a radio button; a disabled one cannot be chosen, as for the user
	void choose(Shell dialog, String text) {
		this.until("the choice " + text, () -> this.get(() -> choices(dialog).anyMatch(button -> text(button).equals(text) && button.isEnabled())));
		this.ui(() -> {
			this.pressed.add(name(dialog, text));
			choices(dialog).forEach(button -> button.setSelection(text(button).equals(text)));
			choices(dialog).filter(Button::getSelection).forEach(button -> button.notifyListeners(SWT.Selection, new Event()));
		});
	}

	// the radio button chosen
	String chosen(Shell dialog) {
		return this.get(() -> choices(dialog).filter(Button::getSelection).map(DialogDriver::text).collect(Collectors.joining(", ")));
	}

	// whether a text of the dialog holds it
	boolean says(Shell dialog, String text) {
		return this.get(() -> widgets(dialog, Label.class).stream().anyMatch(label -> label.getText().contains(text)));
	}

	void pick(Shell dialog, int dropDown, String item) {
		this.ui(() -> {
			Combo combo = widgets(dialog, Combo.class).get(dropDown);
			combo.select(Arrays.asList(combo.getItems()).indexOf(item));
			combo.notifyListeners(SWT.Selection, new Event());
		});
	}

	// the item selected, "" without one
	String picked(Shell dialog, int dropDown) {
		return this.get(() -> widgets(dialog, Combo.class).get(dropDown).getText());
	}

	void type(Shell dialog, int spinner, int value) {
		this.ui(() -> widgets(dialog, Spinner.class).get(spinner).setSelection(value));
	}

	int read(Shell dialog, int spinner) {
		return this.get(() -> widgets(dialog, Spinner.class).get(spinner).getSelection());
	}

	// the innermost first
	void closeAll() {
		this.ui(() -> {
			List<Shell> dialogs = this.dialogs().collect(Collectors.toList());
			Collections.reverse(dialogs);
			dialogs.forEach(Shell::dispose);
		});
	}

	private Optional<Shell> find(String title) {
		return this.dialogs().filter(dialog -> dialog.getText().equals(title)).findFirst();
	}

	// the windows opened over the main one
	private Stream<Shell> dialogs() {
		return Arrays.stream(this.display.getShells()).filter(shell -> shell.getParent() != null && shell.isVisible());
	}

	private void noteButtons() {
		this.dialogs().forEach(dialog -> buttons(dialog, SWT.PUSH | SWT.RADIO).forEach(button -> this.shown.add(name(dialog, text(button)))));
	}

	private static String name(Shell dialog, String button) {
		return dialog.getText() + ": " + button;
	}

	private static Button button(Shell dialog, String text) {
		return buttons(dialog).filter(button -> text(button).equals(text)).findFirst().orElseThrow(() -> new IllegalStateException("no button " + name(dialog, text)));
	}

	private static Stream<Button> buttons(Shell dialog) {
		return buttons(dialog, SWT.PUSH);
	}

	private static Stream<Button> choices(Shell dialog) {
		return buttons(dialog, SWT.RADIO);
	}

	private static Stream<Button> buttons(Shell dialog, int kind) {
		return widgets(dialog, Button.class).stream().filter(button -> (button.getStyle() & kind) != 0);
	}

	// without the mark of its shortcut key
	private static String text(Button button) {
		return button.getText().replace("&", "");
	}

	private static <T extends Control> List<T> widgets(Composite parent, Class<T> type) {
		return descendants(parent).filter(type::isInstance).map(type::cast).collect(Collectors.toList());
	}

	private static Stream<Control> descendants(Composite parent) {
		return Arrays.stream(parent.getChildren()).flatMap(child -> Stream.concat(Stream.of(child), (child instanceof Composite ? descendants((Composite) child) : Stream.empty())));
	}
}
