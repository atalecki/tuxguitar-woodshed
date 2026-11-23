package app.tuxguitar.audio.scoring;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * The computer TuxGuitar runs on, as Java names it (os.name, os.arch), and whether the note detector runs on it: ONNX
 * Runtime 1.31.1's jar holds Windows x64, Linux x64 and arm64, and macOS arm64 only. Immutable.
 */
public final class TGComputer {

	private static final Set<String> RUNS = new HashSet<String>(Arrays.asList("windows x64", "linux x64", "linux arm64", "mac arm64"));
	private static final Set<String> X64 = new HashSet<String>(Arrays.asList("amd64", "x86_64"));
	private static final Set<String> ARM64 = new HashSet<String>(Arrays.asList("aarch64", "arm64"));

	private final String os;
	private final String arch;

	public TGComputer(String os, String arch) {
		this.os = os;
		this.arch = arch;
	}

	public static TGComputer current() {
		return new TGComputer(System.getProperty("os.name", ""), System.getProperty("os.arch", ""));
	}

	public boolean runsTheDetector() {
		return RUNS.contains(system(this.os) + " " + processor(this.arch));
	}

	// the system's first word, in lowercase ("windows", "linux", "mac")
	private static String system(String os) {
		return os.toLowerCase(Locale.ROOT).split(" ")[0];
	}

	private static String processor(String arch) {
		String name = arch.toLowerCase(Locale.ROOT);
		return (X64.contains(name) ? "x64" : ARM64.contains(name) ? "arm64" : name);
	}

	public String toString() {
		return this.os + " " + this.arch;
	}
}
