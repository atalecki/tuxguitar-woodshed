package app.tuxguitar.audio.ui;

import app.tuxguitar.audio.TGScoringQueue;
import app.tuxguitar.audio.scoring.TGScoringSettings;
import app.tuxguitar.audio.scoring.TGTakeScoring;
import app.tuxguitar.util.TGContext;
import app.tuxguitar.util.TGSynchronizer;
import app.tuxguitar.util.configuration.TGConfigManager;

/**
 * Scoring on the desktop, set up at startup: takes are heard and judged on a thread of their own, one job after
 * another, and kept on the UI thread (TGScoringQueue); the question which tab track is a dialog
 * (TGScoringQuestionDialog), the download offer too (TGDetectorDownloadDialog); each result kept last is shown in the
 * Results window, and the summary of a practice session that recorded once it has kept its best takes; scoring my takes and its preset are remembered in the audio module's settings, and started from
 * them. Glue only: every decision is in common/TuxGuitar-audio.
 */
final class TGScoringWiring {

	private TGScoringWiring() {
	}

	static void install(TGContext context) {
		TGScoringQueue queue = TGScoringQueue.getInstance(context);
		queue.setWorker(TGAudioPlugin.scheduler("TuxGuitar scoring"));
		queue.setSongThread(TGSynchronizer.getInstance(context)::executeLater);
		queue.setShown(scored -> TGScoreResultsWindow.getInstance(context).show(scored.getTrack(), scored.getTake().getNumber()));
		queue.setSessionShown(TGScoreResultsWindow.getInstance(context)::showSession);
		TGTakeScoring scoring = TGTakeScoring.getInstance(context);
		scoring.setQuestion(new TGScoringQuestionDialog(context));
		scoring.setOffer(new TGDetectorDownloadDialog(context));
		TGConfigManager config = TGAudioPlugin.config(context);
		scoring.setRemembered(settings -> remember(config, settings));
		queue.start(TGScoringSettings.read(config), () -> {
		});
	}

	private static void remember(TGConfigManager config, TGScoringSettings settings) {
		settings.write(config);
		config.save();
	}
}
