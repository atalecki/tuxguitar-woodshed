package app.tuxguitar.practice.history;

import java.io.File;
import java.net.URI;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

import app.tuxguitar.song.models.TGSong;

/**
 * The id a song's practice history is kept under, the one place that decides it: the id the song carries
 * (TGSong.getProgressId, saved in a TuxGuitar file); else, for a song opened from a file, an id worked out from where
 * that file is, the same each time (so a file of another format, or one saved before there were ids, finds its history
 * again as long as it stays there); else none, until the history gets its first entry: decide then gives the song a
 * new one. A song carries the id decided for it, so saving it as a TuxGuitar file writes the id and the history
 * follows the file. Giving a song its id is no edit: no undo step, and the song is not marked modified.
 */
public final class TGProgressIds {

	// an id names a file of the store
	private static final Pattern ID = Pattern.compile("[A-Za-z0-9-]{1,64}");
	private static final String AT = "at-";
	// an id worked out from a place holds so many bytes of the SHA-256 of the place, in hexadecimal
	private static final int BYTES = 16;
	private static final String FILE = "file";
	// on Windows a file's path is one place however its case is written ("C:/Songs" and "c:/songs")
	private static final boolean FOLDS_CASE = (File.separatorChar == '\\');

	private TGProgressIds() {
	}

	// whether the text is an id: letters, digits and hyphens, from 1 to 64 of them
	public static boolean isId(String text) {
		return (text != null && ID.matcher(text).matches());
	}

	// the id to read the song's history under: the one it carries, else the one of the file it was opened from (null:
	// from none); empty when it has neither, and so no history yet. The song is left as it is
	public static Optional<String> find(TGSong song, URI location) {
		return find(song, location, FOLDS_CASE);
	}

	// as find, where a file's place is read without its case or with it
	static Optional<String> find(TGSong song, URI location, boolean foldsCase) {
		if (song.getProgressId() != null) {
			return Optional.of(song.getProgressId());
		}
		return Optional.ofNullable(location).map(place -> AT + TGHistoryDigest.hex(place(place, foldsCase), BYTES));
	}

	// the id to add to the song's history under: the one find gives, else a new one. The song carries it from now on
	public static String decide(TGSong song, URI location) {
		String id = find(song, location).orElseGet(() -> UUID.randomUUID().toString());
		song.setProgressId(id);
		return id;
	}

	// the place as one text, however it is written ("file:/C:/a/../b" and "file:///C:/b" are "file:///C:/b"): its
	// scheme, authority and path; a place without a path (mailto:someone) as it is; a file's without its case where
	// the case of a path tells nothing
	private static String place(URI location, boolean foldsCase) {
		URI place = location.normalize();
		String text = (place.isOpaque() ? place.toString() : place.getScheme() + "://" + Objects.toString(place.getRawAuthority(), "") + place.getRawPath());
		return (foldsCase && FILE.equalsIgnoreCase(place.getScheme()) ? text.toLowerCase(Locale.ROOT) : text);
	}
}
