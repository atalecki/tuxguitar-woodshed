package app.tuxguitar.audio.scoring;

/**
 * The offer to download the note detector, made when it is not installed (or is damaged) and I turn on scoring my takes
 * or score a take: the app shows the offer (its download dialog) and the answer is whether I accept it. Scoring my takes
 * stays off while it is asked.
 */
public interface TGDetectorOffer {

	// headless, with no one to ask: declined
	TGDetectorOffer DECLINE = offer -> false;

	boolean accept(String offer);

	// what is told how far the download has got once the offer is accepted, and can cancel it (the download dialog):
	// none, unless the offer says
	default TGDownloadWatch watch() {
		return TGDownloadWatch.ON;
	}
}
