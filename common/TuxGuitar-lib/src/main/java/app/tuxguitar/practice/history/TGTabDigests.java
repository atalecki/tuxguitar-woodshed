package app.tuxguitar.practice.history;

/**
 * What the tab of each measure of each tab track is now, as a digest: a scored measure counts only while its digest is
 * still the one its measure and tab track give. Made where the tab can be read (the practice history only compares).
 */
public interface TGTabDigests {

	// the digest of the tab of the measure (from 1) on the tab track (from 1) now; null when the song has no such tab
	// track or measure
	String of(int tabTrack, int measure);
}
