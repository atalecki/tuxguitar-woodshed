package app.tuxguitar.audio.scoring;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * The test site (the README's): a web server on this computer (127.0.0.1, a free port) serving stand-ins of the pinned
 * files at their pinned paths, each of its pinned file's size but of made-up bytes (the same for a name each time), and
 * the test manifest that pins them with their own SHA-256. It can change one byte of the model, serve the runtime cut to
 * half, or stop (then it cannot be reached), and records each request: its method, path (with any query) and headers.
 */
public final class DetectorTestSite implements AutoCloseable {

	/** A request the site was sent. */
	public static final class Request {

		public final String method;
		public final String path;
		// by lowercase name
		public final Map<String, List<String>> headers;

		Request(String method, String path, Map<String, List<String>> headers) {
			this.method = method;
			this.path = path;
			this.headers = headers;
		}
	}

	// the stand-ins made so far, by name and size: made once per test run
	private static final Map<String, byte[]> STAND_INS = new ConcurrentHashMap<String, byte[]>();

	private final HttpServer server;
	private final TGDetectorPins pins;
	private final Map<String, byte[]> served = new ConcurrentHashMap<String, byte[]>();
	private final List<Request> requests = Collections.synchronizedList(new ArrayList<Request>());

	public DetectorTestSite(TGDetectorPins pinned) throws IOException {
		this.server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		this.server.createContext("/", this::answer);
		this.server.start();
		this.pins = new TGDetectorPins(this.standIn(pinned.getRuntime()), this.standIn(pinned.getModel()));
	}

	// the stand-in of the pinned file: its name, path and size, its made-up bytes' SHA-256, served here
	private TGPinnedFile standIn(TGPinnedFile pinned) throws IOException {
		byte[] bytes = STAND_INS.computeIfAbsent(pinned.getName() + " " + pinned.getSize(), name -> madeUp(name, pinned.getSize()));
		this.served.put(pinned.getUrl().getPath(), bytes);
		return new TGPinnedFile(pinned.getName(), this.url(pinned.getUrl().getPath()), pinned.getSize(), sha256(bytes));
	}

	private static byte[] madeUp(String name, long size) {
		byte[] bytes = new byte[Math.toIntExact(size)];
		new Random(name.hashCode()).nextBytes(bytes);
		return bytes;
	}

	public static String sha256(byte[] bytes) throws IOException {
		Path file = Files.createTempFile("stand-in", ".bin");
		try {
			Files.write(file, bytes);
			return TGPinnedFile.sha256(file);
		} finally {
			Files.delete(file);
		}
	}

	private URL url(String path) throws MalformedURLException {
		return new URL("http", this.server.getAddress().getHostString(), this.server.getAddress().getPort(), path);
	}

	// the test manifest
	public TGDetectorPins getPins() {
		return this.pins;
	}

	// the bytes a pinned file is served as
	public byte[] served(TGPinnedFile pinned) {
		return this.served.get(pinned.getUrl().getPath());
	}

	public void changeAByteOfTheModel() {
		byte[] changed = this.served(this.pins.getModel()).clone();
		changed[changed.length / 2] ^= 1;
		this.served.put(this.pins.getModel().getUrl().getPath(), changed);
	}

	public void cutTheRuntimeShort() {
		byte[] whole = this.served(this.pins.getRuntime());
		this.served.put(this.pins.getRuntime().getUrl().getPath(), Arrays.copyOf(whole, whole.length / 2));
	}

	// the files as pinned again
	public void serveAsPinned() {
		this.pins.files().forEach(pinned -> this.served.put(pinned.getUrl().getPath(), STAND_INS.get(pinned.getName() + " " + pinned.getSize())));
	}

	public List<Request> getRequests() {
		return new ArrayList<Request>(this.requests);
	}

	// the requests recorded so far are forgotten
	public void forgetRequests() {
		this.requests.clear();
	}

	private void answer(HttpExchange exchange) throws IOException {
		this.requests.add(request(exchange));
		byte[] bytes = this.served.get(exchange.getRequestURI().getPath());
		if (bytes == null) {
			exchange.sendResponseHeaders(404, -1);
			exchange.close();
			return;
		}
		exchange.sendResponseHeaders(200, bytes.length);
		try (OutputStream out = exchange.getResponseBody()) {
			out.write(bytes);
		}
	}

	private static Request request(HttpExchange exchange) {
		Map<String, List<String>> headers = new TreeMap<String, List<String>>();
		exchange.getRequestHeaders().forEach((name, values) -> headers.put(name.toLowerCase(Locale.ROOT), values));
		return new Request(exchange.getRequestMethod(), exchange.getRequestURI().toString(), headers);
	}

	// it cannot be reached from now on
	public void close() {
		this.server.stop(0);
	}

}
