package app.tuxguitar.audio.scoring;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.LongPredicate;

/**
 * Downloading a pinned file: a GET of its address and nothing else, with a generic user agent and no cookie, query or
 * anything about the user or the song (the README's "Installing the note detector").
 */
final class TGDownload {

	static final String USER_AGENT = "TuxGuitar";

	private static final int CONNECT_MS = 15000;
	private static final int READ_MS = 60000;

	private TGDownload() {
	}

	/** The download was cancelled: its watch said not to go on. */
	static final class Cancelled extends IOException {
		private static final long serialVersionUID = 1L;
	}

	// the file at the address into the path given, at most so many bytes (one more than a pinned file's size tells it is
	// too long), telling the watch how many it has got after each read; refused (an IOException) when it cannot be
	// reached or answers anything but the file, Cancelled when the watch says not to go on
	static void fetch(URL url, Path to, long most, LongPredicate watch) throws IOException {
		HttpURLConnection connection = (HttpURLConnection) url.openConnection();
		connection.setRequestProperty("User-Agent", USER_AGENT);
		connection.setRequestProperty("Accept", "*/*");
		connection.setUseCaches(false);
		connection.setConnectTimeout(CONNECT_MS);
		connection.setReadTimeout(READ_MS);
		try {
			if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
				throw new IOException(url + " answered " + connection.getResponseCode());
			}
			try (InputStream in = connection.getInputStream(); OutputStream out = Files.newOutputStream(to)) {
				copy(in, out, most, watch);
			}
		} finally {
			connection.disconnect();
		}
	}

	// the stream's bytes, at most so many, the watch told how many it has got after each read
	static void copy(InputStream in, OutputStream out, long most, LongPredicate watch) throws IOException {
		byte[] buffer = new byte[1 << 16];
		long left = most;
		for (int read = in.read(buffer, 0, chunk(buffer, left)); read > 0; read = in.read(buffer, 0, chunk(buffer, left))) {
			out.write(buffer, 0, read);
			left -= read;
			goOn(watch, most - left);
		}
	}

	private static void goOn(LongPredicate watch, long got) throws Cancelled {
		if (!watch.test(got)) {
			throw new Cancelled();
		}
	}

	// how much to read next: the buffer, or what is left when less (none: nothing more is read)
	private static int chunk(byte[] buffer, long left) {
		return (int) Math.min(buffer.length, left);
	}
}
