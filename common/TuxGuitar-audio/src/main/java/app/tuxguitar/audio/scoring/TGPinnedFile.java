package app.tuxguitar.audio.scoring;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.regex.Pattern;

/**
 * A file the note detector downloads, pinned: its name in the note detector's folder, the address it is downloaded from
 * (http or https), its size in bytes and its SHA-256 (64 lowercase hexadecimal digits). Immutable.
 */
public final class TGPinnedFile {

	private static final Pattern SHA_256 = Pattern.compile("[0-9a-f]{64}");
	private static final Pattern WEB = Pattern.compile("https?");

	private final String name;
	private final URL url;
	private final long size;
	private final String sha256;

	public TGPinnedFile(String name, URL url, long size, String sha256) {
		if (size <= 0 || !SHA_256.matcher(sha256).matches() || !WEB.matcher(url.getProtocol()).matches()) {
			throw new IllegalArgumentException(name + " from " + url + ": " + size + " bytes, SHA-256 " + sha256);
		}
		this.name = name;
		this.url = url;
		this.size = size;
		this.sha256 = sha256;
	}

	public String getName() {
		return this.name;
	}

	public URL getUrl() {
		return this.url;
	}

	public long getSize() {
		return this.size;
	}

	public String getSha256() {
		return this.sha256;
	}

	// whether the file holds this one: its size, then its SHA-256; one that cannot be read does not
	public boolean isIn(Path file) {
		try {
			return Files.size(file) == this.size && this.sha256.equals(sha256(file));
		} catch (IOException unreadable) {
			return false;
		}
	}

	// the SHA-256 of the file's bytes, in lowercase hexadecimal
	public static String sha256(Path file) throws IOException {
		MessageDigest digest = sha256();
		try (InputStream in = Files.newInputStream(file)) {
			byte[] buffer = new byte[1 << 16];
			for (int read = in.read(buffer); read >= 0; read = in.read(buffer)) {
				digest.update(buffer, 0, read);
			}
		}
		StringBuilder hex = new StringBuilder();
		for (byte b : digest.digest()) {
			hex.append(String.format("%02x", b));
		}
		return hex.toString();
	}

	private static MessageDigest sha256() {
		try {
			return MessageDigest.getInstance("SHA-256");
		} catch (NoSuchAlgorithmException never) {
			// every Java platform has SHA-256 (MessageDigest's own contract)
			throw new IllegalStateException(never);
		}
	}
}
