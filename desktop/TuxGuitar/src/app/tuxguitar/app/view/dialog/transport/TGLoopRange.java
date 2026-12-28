package app.tuxguitar.app.view.dialog.transport;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import app.tuxguitar.app.TuxGuitar;
import app.tuxguitar.app.view.controller.TGViewContext;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.practice.TGPracticeGrouping;
import app.tuxguitar.practice.TGPracticeUnitKind;
import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.ui.UIFactory;
import app.tuxguitar.ui.layout.UITableLayout;
import app.tuxguitar.ui.widget.UIContainer;
import app.tuxguitar.ui.widget.UIControl;
import app.tuxguitar.ui.widget.UIDropDownSelect;
import app.tuxguitar.ui.widget.UILabel;
import app.tuxguitar.ui.widget.UILegendPanel;
import app.tuxguitar.ui.widget.UISelectItem;
import app.tuxguitar.util.TGBeatRange;

/**
 * A Loop Range of Transport > Play Mode: "Play from Measure" and "Play to Measure" drop-downs, the start's list the
 * song's measures after "From the beginning", the end's those from the start on after "To the end" (both -1); choosing
 * a start past the end brings the end to it. Simple and Training set the player's loop with one; Interleaved Practice
 * and Interleaved Click-Up each have their own, for their pool or passage, which takes every line or page the measures
 * reach into (TGPracticeGrouping.formUnitAt).
 */
class TGLoopRange {

	// "From the beginning", "To the end"
	static final int WHOLE = -1;

	private final TGSong song;
	private final UIFactory factory;
	private final UILegendPanel group;
	private final UITableLayout layout;
	private final List<UIControl> controls = new ArrayList<UIControl>();
	private final List<Runnable> changes = new ArrayList<Runnable>();
	private final UIDropDownSelect<Integer> from;
	private final UIDropDownSelect<Integer> to;

	// the range's panel in the container given, for the song of the view
	TGLoopRange(TGViewContext context, UIFactory factory, UIContainer parent) {
		this.song = context.getAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG);
		this.factory = factory;
		this.group = factory.createLegendPanel(parent);
		this.layout = new UITableLayout();
		this.group.setLayout(this.layout);
		this.group.setText(TuxGuitar.getProperty("transport.mode.loop-range"));
		this.controls.add(this.group);
		this.from = this.dropDown(1, "transport.mode.loop-range.from");
		this.to = this.dropDown(2, "transport.mode.loop-range.to");
		this.from.addSelectionListener(event -> this.startChosen());
		this.to.addSelectionListener(event -> this.changed());
	}

	private UIDropDownSelect<Integer> dropDown(int row, String key) {
		UILabel label = this.factory.createLabel(this.group);
		label.setText(TuxGuitar.getProperty(key) + ":");
		this.layout.set(label, row, 1, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_CENTER, false, true);
		UIDropDownSelect<Integer> dropDown = this.factory.createDropDownSelect(this.group);
		this.layout.set(dropDown, row, 2, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_FILL, true, true);
		this.controls.add(label);
		this.controls.add(dropDown);
		return dropDown;
	}

	// the range from the first measure to the last (WHOLE: from the beginning, to the end)
	void select(int first, int last) {
		this.fill(this.from, "transport.mode.loop-range.from-default", Integer.MIN_VALUE, first);
		this.fill(this.to, "transport.mode.loop-range.to-default", first, last);
		this.changed();
	}

	// the measures of a highlight
	void select(TGBeatRange beats) {
		this.select(beats.firstMeasure().getNumber(), beats.lastMeasure().getNumber());
	}

	// the measures of the units of the kind's range numbered from and to, lines and pages grouped as given (a number
	// outside the song as its nearer end)
	void selectUnits(TGPracticeUnitKind kind, int measuresPerLine, int linesPerPage, int from, int to) {
		int measures = this.song.countMeasureHeaders();
		this.select(TGPracticeGrouping.formUnit(kind, measuresPerLine, linesPerPage, from, measures).getFirst(),
			TGPracticeGrouping.formUnit(kind, measuresPerLine, linesPerPage, to, measures).getLast());
	}

	// the number of the unit of the kind's range the first measure lies in
	int firstUnit(TGPracticeUnitKind kind, int measuresPerLine, int linesPerPage) {
		return TGPracticeGrouping.formUnitAt(kind, measuresPerLine, linesPerPage, this.firstMeasure());
	}

	// the first measure's number (1 from the beginning)
	int firstMeasure() {
		return Math.max(1, value(this.from));
	}

	// the number of the unit of the kind's range the last measure lies in
	int lastUnit(TGPracticeUnitKind kind, int measuresPerLine, int linesPerPage) {
		return TGPracticeGrouping.formUnitAt(kind, measuresPerLine, linesPerPage, this.lastMeasure());
	}

	private int lastMeasure() {
		int last = value(this.to);
		return (last == WHOLE ? this.song.countMeasureHeaders() : last);
	}

	// the measure chosen, WHOLE for none
	private static int value(UIDropDownSelect<Integer> dropDown) {
		return Optional.ofNullable(dropDown.getSelectedValue()).orElse(WHOLE);
	}

	// a start past the end brings the end to it
	private void startChosen() {
		int first = value(this.from);
		int last = value(this.to);
		this.fill(this.to, "transport.mode.loop-range.to-default", first, (last == WHOLE ? WHOLE : Math.max(first, last)));
		this.changed();
	}

	// the default (WHOLE), then the song's measures numbered from the least given, the one given chosen
	private void fill(UIDropDownSelect<Integer> dropDown, String defaultKey, int least, int chosen) {
		dropDown.removeItems();
		dropDown.addItem(new UISelectItem<Integer>(TuxGuitar.getProperty(defaultKey), WHOLE));
		IntStream.range(0, this.song.countMeasureHeaders()).mapToObj(this.song::getMeasureHeader).filter(header -> header.getNumber() >= least)
			.forEach(header -> dropDown.addItem(new UISelectItem<Integer>(itemText(header), header.getNumber())));
		dropDown.setSelectedValue(chosen);
	}

	// "#5", or "#5 (Chorus)" with a marker
	private static String itemText(TGMeasureHeader header) {
		String text = ("#" + header.getNumber());
		if( header.hasMarker() ){
			text += (" (" + header.getMarker().getTitle() + ")");
		}
		return text;
	}

	// what is told of every change, chosen or selected
	void onChange(Runnable change) {
		this.changes.add(change);
	}

	private void changed() {
		this.changes.forEach(Runnable::run);
	}

	// the panel, to lay out and show
	UIControl control() {
		return this.group;
	}

	// the panel, the labels and the drop-downs, to enable together
	List<UIControl> controls() {
		return this.controls;
	}

	UIDropDownSelect<Integer> fromDropDown() {
		return this.from;
	}

	UIDropDownSelect<Integer> toDropDown() {
		return this.to;
	}
}
