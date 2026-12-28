package app.tuxguitar.audio.scoring;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

/**
 * The computers ONNX Runtime 1.31.1 runs on, by the system's name and processor as Java names them: Windows x64, Linux
 * x64 and arm64, macOS arm64.
 */
public class TestComputer {

	private static String runs(String os, String... arches) {
		return Arrays.stream(arches).map(arch -> arch + " " + new TGComputer(os, arch).runsTheDetector()).collect(Collectors.joining(", "));
	}

	@Test
	public void windowsOnX64Only() {
		assertEquals("amd64 true, x86_64 true, aarch64 false, x86 false", runs("Windows 11", "amd64", "x86_64", "aarch64", "x86"));
	}

	@Test
	public void linuxOnX64AndArm64() {
		assertEquals("amd64 true, x86_64 true, aarch64 true, arm64 true, arm false", runs("Linux", "amd64", "x86_64", "aarch64", "arm64", "arm"));
	}

	@Test
	public void macOsOnArm64Only() {
		assertEquals("aarch64 true, arm64 true, x86_64 false, amd64 false", runs("Mac OS X", "aarch64", "arm64", "x86_64", "amd64"));
	}

	@Test
	public void noOtherSystem() {
		assertEquals("amd64 false", runs("FreeBSD", "amd64"));
	}

	@Test
	public void thisComputerIsTheOneJavaRunsOn() {
		TGComputer current = TGComputer.current();
		assertEquals(System.getProperty("os.name") + " " + System.getProperty("os.arch"), current.toString());
	}
}
