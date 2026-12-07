package app.tuxguitar.audio;

import app.tuxguitar.audio.device.TGAudioDeviceException;

/**
 * The audio devices a session's start is tried on: one that is not live, and the live device on a double of the native
 * backend, the session's until closed.
 */
public final class SessionStartDevices {

	private SessionStartDevices() {
	}

	/** An audio device that is not live. */
	public static final class Silent extends SilentDevice {
	}

	/** The live device, the session's until closed. */
	public static final class Live implements AutoCloseable {

		private final TGAudioSession session;
		private final TGLiveDevice device;

		private Live(TGAudioSession session) throws TGAudioDeviceException {
			this.session = session;
			this.device = TGLiveDevice.open(new TestBackend(new SilentDevice(), 0, 0), 0, 1, 0);
			session.setDevice(this.device);
		}

		public void close() {
			this.session.setDevice(null);
			this.device.close();
		}
	}

	public static Live live(TGAudioSession session) throws TGAudioDeviceException {
		return new Live(session);
	}
}
