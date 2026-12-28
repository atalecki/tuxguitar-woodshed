package app.tuxguitar.io.tg;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.w3c.dom.Document;
import org.w3c.dom.Element;

import app.tuxguitar.song.models.TGExtraNote;
import app.tuxguitar.song.models.TGNoteVerdict;
import app.tuxguitar.song.models.TGScoredNote;
import app.tuxguitar.song.models.TGTakeScore;

/**
 * A take's result in content.xml (format 3.0), under its audio track's TGAudioTrack node: a TGTakeScore node naming
 * its take by id, with the tab track, the preset's name, when it was scored and the tuning offset; then a TGTabDigest
 * node for each measure the take covers (what the tab held there), a TGNoteVerdict node for each verdict in order (its
 * scored note, its kind and what that kind holds: how far off and the credits, or what was played), and a TGExtraNote
 * node for each extra note. The credits are saved, not worked out again, so a result reads the same whatever a later
 * TuxGuitar's presets say. Numbers are written as Java writes them, so they read back the same. A reader that does not
 * know these nodes skips them, as it reads child nodes by name; a result whose nodes this reader cannot read is left
 * out (IllegalArgumentException), its take kept.
 */
final class TGTakeScorePart {

	static final String TAG_SCORE = "TGTakeScore";

	private static final String TAG_DIGEST = "TGTabDigest";
	private static final String TAG_VERDICT = "TGNoteVerdict";
	private static final String TAG_EXTRA = "TGExtraNote";

	private TGTakeScorePart() {
	}

	// the result of the take of the id, under the audio track's node
	static void write(Document document, Element nodeTrack, int take, TGTakeScore score) {
		Element nodeScore = TGAudioPart.add(document, nodeTrack, TAG_SCORE, "take", take, "tabTrack", score.getTabTrack(), "preset", score.getPreset(),
			"scoredAt", score.getScoredAt(), "tuning", score.getTuning());
		score.getTabDigests().forEach((measure, digest) -> TGAudioPart.add(document, nodeScore, TAG_DIGEST, "measure", measure, "digest", digest));
		score.getVerdicts().forEach(verdict -> verdict(document, nodeScore, verdict));
		score.getExtraNotes().forEach(extra -> TGAudioPart.add(document, nodeScore, TAG_EXTRA, "measure", extra.getMeasure(), "beat", extra.getBeat(), "offset",
			extra.getOffset(), "cents", extra.getCents()));
	}

	private static void verdict(Document document, Element nodeScore, TGNoteVerdict verdict) {
		TGScoredNote note = verdict.getNote();
		Element nodeVerdict = TGAudioPart.add(document, nodeScore, TAG_VERDICT, "kind", verdict.getKind(), "measure", note.getMeasure(), "beat", note.getBeat(),
			"string", note.getString(), "fret", note.getFret(), "grace", note.isGrace(), "key", note.getKey(), "judgedOnLength", note.isJudgedOnLength(),
			"timingOnly", note.isTimingOnly());
		if (verdict instanceof TGNoteVerdict.Played) {
			TGNoteVerdict.Played played = (TGNoteVerdict.Played) verdict;
			set(nodeVerdict, "offset", played.getOffset(), "timingCredit", played.getTimingCredit(), "held", played.getHeld(), "lengthCredit", played.getLengthCredit());
		}
		if (verdict instanceof TGNoteVerdict.WrongPitched) {
			TGNoteVerdict.WrongPitched wrong = (TGNoteVerdict.WrongPitched) verdict;
			set(nodeVerdict, "why", wrong.getWhy(), "played", wrong.getPlayedCents(), "expected", wrong.getExpectedCents());
		}
	}

	private static void set(Element element, Object... attributes) {
		for (int i = 0; i < attributes.length; i += 2) {
			element.setAttribute((String) attributes[i], String.valueOf(attributes[i + 1]));
		}
	}

	// the result a TGTakeScore node holds; refused (IllegalArgumentException) when a value is not one this reader knows
	static TGTakeScore read(Element nodeScore) {
		Map<Integer, String> digests = new LinkedHashMap<Integer, String>();
		TGAudioPart.elements(nodeScore, TAG_DIGEST).forEach(digest -> digests.put(TGAudioPart.integer(digest, "measure"), digest.getAttribute("digest")));
		List<TGNoteVerdict> verdicts = new ArrayList<TGNoteVerdict>();
		TGAudioPart.elements(nodeScore, TAG_VERDICT).forEach(verdict -> verdicts.add(verdict(verdict)));
		List<TGExtraNote> extras = new ArrayList<TGExtraNote>();
		TGAudioPart.elements(nodeScore, TAG_EXTRA).forEach(extra -> extras.add(new TGExtraNote(TGAudioPart.integer(extra, "measure"), number(extra, "beat"),
			real(extra, "offset"), TGAudioPart.integer(extra, "cents"))));
		return new TGTakeScore(TGAudioPart.integer(nodeScore, "tabTrack"), nodeScore.getAttribute("preset"), number(nodeScore, "scoredAt"), real(nodeScore, "tuning"),
			verdicts, extras, digests);
	}

	private static TGNoteVerdict verdict(Element node) {
		TGScoredNote note = new TGScoredNote(TGAudioPart.integer(node, "measure"), number(node, "beat"), TGAudioPart.integer(node, "string"),
			TGAudioPart.integer(node, "fret"), bool(node, "grace"), TGAudioPart.integer(node, "key"), bool(node, "judgedOnLength"), bool(node, "timingOnly"));
		switch (TGNoteVerdict.Kind.valueOf(node.getAttribute("kind"))) {
		case PLAYED:
			return TGNoteVerdict.played(note, real(node, "offset"), real(node, "timingCredit"), real(node, "held"), real(node, "lengthCredit"));
		case WRONG_PITCH:
			return TGNoteVerdict.wrongPitch(note, TGNoteVerdict.WrongPitch.valueOf(node.getAttribute("why")), TGAudioPart.integer(node, "played"),
				TGAudioPart.integer(node, "expected"));
		case MISSED:
			return TGNoteVerdict.missed(note);
		default:
			return TGNoteVerdict.notScored(note);
		}
	}

	private static long number(Element element, String attribute) {
		return Long.parseLong(element.getAttribute(attribute));
	}

	private static double real(Element element, String attribute) {
		return Double.parseDouble(element.getAttribute(attribute));
	}

	// "true" or "false", nothing else
	private static boolean bool(Element element, String attribute) {
		String value = element.getAttribute(attribute);
		if (!value.equals("true") && !value.equals("false")) {
			throw new IllegalArgumentException(attribute + "=" + value);
		}
		return value.equals("true");
	}
}
