package app.tuxguitar.audio;

import java.util.List;

import app.tuxguitar.audio.device.TGAudioDeviceException;
import app.tuxguitar.player.base.MidiOutputPort;
import app.tuxguitar.player.base.MidiOutputPortProvider;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.player.base.MidiPlayerException;
import app.tuxguitar.player.base.MidiSynthesizer;
import app.tuxguitar.thread.TGThreadHandler;
import app.tuxguitar.thread.TGThreadLoop;
import app.tuxguitar.thread.TGThreadPriority;

/**
 * What a session's start is tried on: an audio device that is not live, and the live device on a double of the native
 * backend, the session's until closed; MIDI Ports that play nothing, the TuxGuitar Synthesizer's and another; and what
 * keeps the threads started, for the test to run.
 */
public final class SessionStartDevices {

	public static final String OTHER_PORT = "test-midi-out";

	private SessionStartDevices() {
	}

	// the ports the player can open: the TuxGuitar Synthesizer's and OTHER_PORT
	public static void openPorts(MidiPlayer player) throws MidiPlayerException {
		player.addOutputPortProvider(new MidiOutputPortProvider() {
			public List<MidiOutputPort> listPorts() { return List.of(new Port(TGAudioSession.SYNTHESIZER_PORT_KEY), new Port(OTHER_PORT)); }
			public void closeAll() { }
		});
	}

	private static final class Port implements MidiOutputPort {

		private final String key;

		Port(String key) {
			this.key = key;
		}

		public String getKey() { return this.key; }
		public String getName() { return this.key; }
		public void open() { }
		public void close() { }
		public void check() { }
		public MidiSynthesizer getSynthesizer() { return null; }
	}

	/** Keeps the threads started; the loops handed on are dropped. */
	public static final class Threads implements TGThreadHandler {

		private final List<Runnable> started;

		public Threads(List<Runnable> started) {
			this.started = started;
		}

		public void start(TGThreadPriority priority, Runnable runnable) { this.started.add(runnable); }
		public void loop(TGThreadLoop loop) { }
		public void yield() { }
		public void dispose() { }
		public Object getThreadId() { return null; }
	}

	/** An audio device that is not live. */
	public static final class Silent extends SilentDevice {
	}

	/** The live device, the session's until closed. */
	public static final class Live implements AutoCloseable {

		private final TGAudioSession session;
		private final TGLiveDevice device;

		private Live(TGAudioSession session, int inputs) throws TGAudioDeviceException {
			this.session = session;
			this.device = TGLiveDevice.open(new TestBackend(new SilentDevice(), 0, 0), 0, inputs, 0);
			session.setDevice(this.device);
		}

		public void close() {
			this.session.setDevice(null);
			this.device.close();
		}
	}

	public static Live live(TGAudioSession session) throws TGAudioDeviceException {
		return live(session, 1);
	}

	// with so many input channels
	public static Live live(TGAudioSession session, int inputs) throws TGAudioDeviceException {
		return new Live(session, inputs);
	}
}
