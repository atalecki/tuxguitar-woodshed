package app.tuxguitar.practice.history;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** The digest the practice history knows a text by: the first bytes of its SHA-256, in hexadecimal. */
final class TGHistoryDigest {

	private TGHistoryDigest() {
	}

	// so many bytes of the SHA-256 of the text, two hexadecimal digits each
	static String hex(String text, int bytes) {
		try {
			byte[] hash = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
			StringBuilder hex = new StringBuilder();
			for (int index = 0; index < bytes; index++) {
				hex.append(String.format("%02x", hash[index]));
			}
			return hex.toString();
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("every Java has SHA-256", e);
		}
	}
}
