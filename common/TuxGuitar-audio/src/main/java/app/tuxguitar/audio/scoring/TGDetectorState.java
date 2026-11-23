package app.tuxguitar.audio.scoring;

/**
 * Whether the note detector is installed (the README's "Installing the note detector"): every pinned file in its
 * folder with its pinned size and SHA-256; damaged when one is there but differs; not installed when one is missing.
 * Each but INSTALLED has the offer to download it, in TuxGuitar's language (audio.scoring.detector.offer.*).
 */
public enum TGDetectorState {

	INSTALLED(null),
	DAMAGED("audio.scoring.detector.offer.damaged"),
	NOT_INSTALLED("audio.scoring.detector.offer.missing");

	private final String offer;

	TGDetectorState(String offer) {
		this.offer = offer;
	}

	// the key of its offer ({0}: the size of the download in MB)
	String getOffer() {
		return this.offer;
	}
}
