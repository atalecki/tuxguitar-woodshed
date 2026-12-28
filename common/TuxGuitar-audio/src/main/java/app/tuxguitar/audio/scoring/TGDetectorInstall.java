package app.tuxguitar.audio.scoring;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.function.LongPredicate;

import app.tuxguitar.util.TGMessagesManager;
import app.tuxguitar.util.TGUserFileUtils;

/**
 * The note detector on this computer (the README's "Installing the note detector"): its pinned files, the folder they
 * are kept in, and how it is made from them. Installing downloads every pinned file into the folder as a part file and,
 * once all are there and each is its pinned file, gives them their names; a download that fails or is damaged leaves
 * the folder as it was (installing again starts over, so running it twice, or after a crash, ends the same). TuxGuitar's
 * is PRODUCTION's: note-detector in TuxGuitar's user folder, its detector code in note-detector in TuxGuitar's home.
 */
public final class TGDetectorInstall {

	private static final String PART = ".part";

	private final TGDetectorPins pins;
	private final Path folder;
	private final TGDetectorLoading loading;

	public TGDetectorInstall(TGDetectorPins pins, Path folder, TGDetectorLoading loading) {
		this.pins = pins;
		this.folder = folder;
		this.loading = loading;
	}

	public static TGDetectorInstall production() {
		Path code = Paths.get(TGUserFileUtils.PATH_HOME, "note-detector", "tuxguitar-audio-detector-basicpitch.jar");
		return new TGDetectorInstall(TGDetectorPins.PRODUCTION, Paths.get(TGUserFileUtils.PATH_USER_DIR, "note-detector"), new TGDetectorClassLoading(code));
	}

	public Path getFolder() {
		return this.folder;
	}

	public TGDetectorPins getPins() {
		return this.pins;
	}

	private Path file(TGPinnedFile pinned) {
		return this.folder.resolve(pinned.getName());
	}

	private Path part(TGPinnedFile pinned) {
		return this.folder.resolve(pinned.getName() + PART);
	}

	// not installed when a pinned file is missing; else damaged when one differs from its pin; else installed
	public TGDetectorState state() {
		if (this.pins.files().stream().anyMatch(pinned -> !Files.exists(this.file(pinned)))) {
			return TGDetectorState.NOT_INSTALLED;
		}
		return (this.pins.files().stream().allMatch(pinned -> pinned.isIn(this.file(pinned))) ? TGDetectorState.INSTALLED : TGDetectorState.DAMAGED);
	}

	// the offer to download it, in TuxGuitar's language, when it is in the state given (not installed or damaged)
	public String offer(TGDetectorState state) {
		return TGMessagesManager.getProperty(state.getOffer(), new Object[] {this.pins.megabytes()});
	}

	// downloads and installs every pinned file (see install(TGDownloadWatch)), with no one watching
	public void install() throws TGScoringRefusal {
		this.install(TGDownloadWatch.ON);
	}

	// downloads and installs every pinned file, telling the watch how far the download has got (from none); refused,
	// saying why, when its files were loaded in this run (Windows keeps them open until TuxGuitar restarts), the folder
	// cannot be written, the site cannot be reached, a download is damaged, or the watch cancels it: then no part file is
	// left
	public void install(TGDownloadWatch watch) throws TGScoringRefusal {
		try {
			this.writable();
			this.downloadAll(watch);
			for (TGPinnedFile pinned : this.pins.files()) {
				this.move(pinned);
			}
		} finally {
			this.pins.files().forEach(this::removePart);
			watch.ended();
		}
	}

	// the folder made, unless the runtime jar was loaded in this run
	private void writable() throws TGScoringRefusal {
		if (this.loading.holds(this.file(this.pins.getRuntime()))) {
			throw TGScoringRefusal.of(TGScoringRefusal.IN_USE);
		}
		try {
			Files.createDirectories(this.folder);
		} catch (IOException unwritable) {
			throw TGScoringRefusal.of(TGScoringRefusal.FOLDER, this.folder);
		}
	}

	private void downloadAll(TGDownloadWatch watch) throws TGScoringRefusal {
		long total = this.pins.bytes();
		long before = 0;
		this.goOn(watch, 0, total);
		for (TGPinnedFile pinned : this.pins.files()) {
			long done = before;
			this.download(pinned, got -> watch.got(done + got, total));
			before += pinned.getSize();
		}
	}

	private void goOn(TGDownloadWatch watch, long bytes, long total) throws TGScoringRefusal {
		if (!watch.got(bytes, total)) {
			throw TGScoringRefusal.of(TGScoringRefusal.CANCELLED);
		}
	}

	private void download(TGPinnedFile pinned, LongPredicate watch) throws TGScoringRefusal {
		try {
			TGDownload.fetch(pinned.getUrl(), this.part(pinned), pinned.getSize() + 1, watch);
		} catch (TGDownload.Cancelled cancelled) {
			throw TGScoringRefusal.of(TGScoringRefusal.CANCELLED);
		} catch (IOException unreachable) {
			throw TGScoringRefusal.of(TGScoringRefusal.UNREACHABLE);
		}
		if (!pinned.isIn(this.part(pinned))) {
			throw TGScoringRefusal.of(TGScoringRefusal.DAMAGED);
		}
	}

	private void move(TGPinnedFile pinned) throws TGScoringRefusal {
		try {
			Files.move(this.part(pinned), this.file(pinned), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException unwritable) {
			throw TGScoringRefusal.of(TGScoringRefusal.FOLDER, this.folder);
		}
	}

	private void removePart(TGPinnedFile pinned) {
		try {
			Files.deleteIfExists(this.part(pinned));
		} catch (IOException kept) {
			// left for the next install, which writes over it
		}
	}

	// the note detector made from the installed files (check them first: state)
	public TGNoteDetector load() throws TGScoringRefusal {
		return this.loading.load(this.file(this.pins.getRuntime()), this.file(this.pins.getModel()));
	}
}
