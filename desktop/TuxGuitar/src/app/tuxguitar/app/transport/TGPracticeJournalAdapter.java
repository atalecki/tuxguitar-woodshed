package app.tuxguitar.app.transport;

import java.net.URI;
import java.util.ArrayList;

import app.tuxguitar.app.document.TGDocument;
import app.tuxguitar.app.document.TGDocumentListManager;
import app.tuxguitar.app.util.TGFileUtils;
import app.tuxguitar.practice.history.TGPracticeHistoryLog;
import app.tuxguitar.practice.history.TGPracticeJournal;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.util.TGContext;

/**
 * What the app tells TuxGuitar's practice journal (TGPracticeJournal) as it starts: where the practice histories are
 * kept, in TuxGuitar's own folder of the user (its "progress" folder), and where a song's file is, by the document
 * that holds the song. Until then nothing is kept. Glue only.
 */
public final class TGPracticeJournalAdapter {

	private TGPracticeJournalAdapter() {
	}

	public static void initialize(TGContext context) {
		TGPracticeJournal journal = TGPracticeJournal.getInstance(context);
		journal.setStore(TGPracticeHistoryLog.inConfigDir(TGFileUtils.PATH_USER_CONFIG));
		journal.setPlaces(song -> place(context, song));
	}

	// where the file of the document that holds the song is; null for a song never saved or held by no document (asked
	// on action threads: the documents are read from a copy of their list, and none is made for the song)
	private static URI place(TGContext context, TGSong song) {
		return new ArrayList<TGDocument>(TGDocumentListManager.getInstance(context).getDocuments()).stream().filter(document -> document.getSong() == song)
			.map(TGDocument::getUri).filter(uri -> uri != null).findFirst().orElse(null);
	}
}
