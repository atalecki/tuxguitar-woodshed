package app.tuxguitar.audio;

import java.util.OptionalInt;

import app.tuxguitar.util.configuration.TGConfigManager;

/**
 * The input channel (from 1) chosen to record from, and the input device it was chosen on: it serves that device only,
 * while the device has that channel. Kept in TuxGuitar's configuration.
 */
public final class TGRecordInput {

	public static final String DEVICE = "audio.record.input-device";
	public static final String CHANNEL = "audio.record.input-channel";

	// no channel chosen yet
	static final TGRecordInput NONE = new TGRecordInput("", 0);

	private final String device;
	private final int channel;

	public TGRecordInput(String device, int channel) {
		this.device = device;
		this.channel = channel;
	}

	public static TGRecordInput read(TGConfigManager config) {
		return new TGRecordInput(config.getStringValue(DEVICE, NONE.device), config.getIntegerValue(CHANNEL, NONE.channel));
	}

	public void write(TGConfigManager config) {
		config.setValue(DEVICE, this.device);
		config.setValue(CHANNEL, this.channel);
	}

	public String getDevice() {
		return this.device;
	}

	public int getChannel() {
		return this.channel;
	}

	// the channel to record from on the device of so many input channels; none when it has to be asked
	public OptionalInt on(String device, int channels) {
		boolean serves = (this.channel != NONE.channel && this.channel <= channels && this.device.equals(device));
		return (serves ? OptionalInt.of(this.channel) : OptionalInt.empty());
	}
}
