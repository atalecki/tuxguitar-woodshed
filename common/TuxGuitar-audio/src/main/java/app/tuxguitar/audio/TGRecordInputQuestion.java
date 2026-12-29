package app.tuxguitar.audio;

import java.util.function.IntConsumer;

/**
 * The question which input channel to record from, as an app asks it (a dialog, with each channel's level).
 */
public interface TGRecordInputQuestion {

	// on the input device of so many channels: chosen is told the channel, from 1, or nothing when declined
	void ask(String device, int channels, IntConsumer chosen);
}
