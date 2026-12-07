package app.tuxguitar.practice.history;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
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

	private TGProgressIds() {
	}

	// whether the text is an id: letters, digits and hyphens, from 1 to 64 of them
	public static boolean isId(String text) {
		return (text != null && ID.matcher(text).matches());
	}

	// the id to read the song's history under: the one it carries, else the one of the file it was opened from (null:
	// from none); empty when it has neither, and so no history yet. The song is left as it is
	public static Optional<String> find(TGSong song, URI location) {
		if (song.getProgressId() != null) {
			return Optional.of(song.getProgressId());
		}
		return Optional.ofNullable(location).map(TGProgressIds::at);
	}

	// the id to add to the song's history under: the one find gives, else a new one. The song carries it from now on
	public static String decide(TGSong song, URI location) {
		String id = find(song, location).orElseGet(() -> UUID.randomUUID().toString());
		song.setProgressId(id);
		return id;
	}

	// the place as one text, however it is written ("file:/C:/a/../b" and "file:///C:/b" are "file:///C:/b"): its
	// scheme, authority and path; a place without a path (mailto:someone) as it is
	private static String place(URI location) {
		URI place = location.normalize();
		return (place.isOpaque() ? place.toString() : place.getScheme() + "://" + Objects.toString(place.getRawAuthority(), "") + place.getRawPath());
	}

	// the id of the place: the same for the same place, however it is written
	private static String at(URI location) {
		try {
			byte[] hash = MessageDigest.getInstance("SHA-256").digest(place(location).getBytes(StandardCharsets.UTF_8));
			StringBuilder id = new StringBuilder(AT);
			for (int index = 0; index < BYTES; index++) {
				id.append(String.format("%02x", hash[index]));
			}
			return id.toString();
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("every Java has SHA-256", e);
		}
	}
}
