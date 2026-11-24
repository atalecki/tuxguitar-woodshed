package app.tuxguitar.app.view.dialog.transport;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;

import app.tuxguitar.app.TuxGuitar;
import app.tuxguitar.app.action.impl.caret.TGMoveToAction;
import app.tuxguitar.app.document.TGDocument;
import app.tuxguitar.app.document.TGDocumentListManager;
import app.tuxguitar.app.system.config.TGConfigKeys;
import app.tuxguitar.app.system.config.TGConfigManager;
import app.tuxguitar.app.ui.TGApplication;
import app.tuxguitar.app.view.controller.TGViewContext;
import app.tuxguitar.app.view.util.TGDialogUtil;
import app.tuxguitar.document.TGDocumentContextAttributes;
import app.tuxguitar.editor.action.TGActionProcessor;
import app.tuxguitar.editor.action.transport.TGTransportClickUpAction;
import app.tuxguitar.editor.action.transport.TGTransportModeAction;
import app.tuxguitar.editor.action.transport.TGTransportModeChoice;
import app.tuxguitar.editor.action.transport.TGTransportPractiseAction;
import app.tuxguitar.player.base.MidiPlayer;
import app.tuxguitar.player.base.MidiPlayerMode;
import app.tuxguitar.song.models.TGBeat;
import app.tuxguitar.song.models.TGMeasureHeader;
import app.tuxguitar.song.models.TGSong;
import app.tuxguitar.song.models.TGTrack;
import app.tuxguitar.ui.UIFactory;
import app.tuxguitar.ui.event.UIDisposeEvent;
import app.tuxguitar.ui.event.UIDisposeListener;
import app.tuxguitar.ui.event.UISelectionEvent;
import app.tuxguitar.ui.event.UISelectionListener;
import app.tuxguitar.ui.layout.UITableLayout;
import app.tuxguitar.ui.resource.UIColor;
import app.tuxguitar.ui.resource.UIColorModel;
import app.tuxguitar.ui.widget.UIButton;
import app.tuxguitar.ui.widget.UICheckBox;
import app.tuxguitar.ui.widget.UIControl;
import app.tuxguitar.ui.widget.UIDropDownSelect;
import app.tuxguitar.ui.widget.UILabel;
import app.tuxguitar.ui.widget.UILayoutContainer;
import app.tuxguitar.ui.widget.UILegendPanel;
import app.tuxguitar.ui.widget.UIPanel;
import app.tuxguitar.ui.widget.UIRadioButton;
import app.tuxguitar.ui.widget.UISelectItem;
import app.tuxguitar.ui.widget.UISpinner;
import app.tuxguitar.ui.widget.UIWindow;
import app.tuxguitar.util.TGBeatRange;

/**
 * Transport > Play Mode: a radio for each mode (Simple, Training, Interleaved Practice, Interleaved Click-Up) and, under
 * them, the settings of the one chosen only, with the Loop Range for Simple and Training. OK sets Simple or Training as
 * the player's mode; for Interleaved Practice and Interleaved Click-Up the button reads Start and starts the session at
 * once (a refusal shows as the app's error message). It opens on the mode asked for (ATTRIBUTE_CHOICE), else on the one
 * last started (TGTransportModeChoice.opening).
 */
public class TGTransportModeDialog {

	// the mode to open on, a TGTransportModeChoice
	public static final String ATTRIBUTE_CHOICE = TGTransportModeChoice.class.getName();

	protected static final int MIN_SELECTION = 1;
	protected static final int MAX_SELECTION = 500;

	private static final Map<TGTransportModeChoice, String> LABELS = Map.of(
		TGTransportModeChoice.SIMPLE, "transport.mode.simple",
		TGTransportModeChoice.TRAINING, "transport.mode.trainer",
		TGTransportModeChoice.INTERLEAVED_PRACTICE, "transport.practice.title",
		TGTransportModeChoice.INTERLEAVED_CLICK_UP, "transport.click-up.title");

	private TGViewContext context;
	private UIFactory uiFactory;
	private UIWindow dialog;
	private final Map<TGTransportModeChoice, UIRadioButton> radios = new EnumMap<TGTransportModeChoice, UIRadioButton>(TGTransportModeChoice.class);
	private final Map<TGTransportModeChoice, UIControl> groups = new EnumMap<TGTransportModeChoice, UIControl>(TGTransportModeChoice.class);
	private final Map<TGTransportModeChoice, Runnable> confirms = new EnumMap<TGTransportModeChoice, Runnable>(TGTransportModeChoice.class);
	protected UIRadioButton simple;
	protected UICheckBox simpleLoop;
	protected UISpinner simplePercent;

	protected UIRadioButton custom;
	protected UISpinner customFrom;
	protected UISpinner customTo;
	protected UISpinner customIncrement;

	protected UIButton buttonOK;
	private UIButton buttonStart;
	protected UIColorModel colorModelErr;
	protected UIColor colorErr;
	protected UIColor colorOK;

	private UILegendPanel rangeGroup;
	protected UIDropDownSelect<Integer> loopSHeader;
	protected UIDropDownSelect<Integer> loopEHeader;

	private TGPracticePanel practice;
	private TGClickUpPanel clickUp;

	public TGTransportModeDialog(TGViewContext context){
		this.context = context;
		this.colorModelErr = TGConfigManager.getInstance(context.getContext()).getColorModelConfigValue(TGConfigKeys.COLOR_INVALID_ENTRY);
	}

	public void show(){
		final MidiPlayerMode mode = MidiPlayer.getInstance(this.context.getContext()).getMode();
		final UIWindow uiParent = this.context.getAttribute(TGViewContext.ATTRIBUTE_PARENT);
		final UITableLayout dialogLayout = new UITableLayout();
		this.uiFactory = TGApplication.getInstance(context.getContext()).getFactory();
		this.dialog = this.uiFactory.createWindow(uiParent, true, false);
		this.colorErr = this.uiFactory.createColor(this.colorModelErr);

		this.dialog.setLayout(dialogLayout);
		this.dialog.setText(TuxGuitar.getProperty("transport.mode"));
		this.dialog.addDisposeListener(new UIDisposeListener() {
			@Override
			public void onDispose(UIDisposeEvent event) {
				if ((TGTransportModeDialog.this.colorErr != null) && !TGTransportModeDialog.this.colorErr.isDisposed()) {
					TGTransportModeDialog.this.colorErr.dispose();
				}
			}
		});

		this.createRadios(dialogLayout);

		UIPanel settings = this.uiFactory.createPanel(this.dialog, false);
		settings.setLayout(new UITableLayout(0f));
		dialogLayout.set(settings, 2, 1, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_FILL, true, true);
		this.createSimpleGroup(settings, mode);
		this.createTrainingGroup(settings, mode);
		this.practice = new TGPracticePanel(this.context, this.dialog, this.group(settings, TGTransportModeChoice.INTERLEAVED_PRACTICE));
		this.practice.build();
		this.clickUp = new TGClickUpPanel(this.context, this.dialog, this.group(settings, TGTransportModeChoice.INTERLEAVED_CLICK_UP));
		this.clickUp.build();

		this.createRangeGroup(dialogLayout, mode);
		this.createButtons(dialogLayout);
		this.createConfirms();

		this.colorOK = this.customFrom.getBgColor();
		TGTransportModeChoice opening = this.opening();
		this.radios.get(opening).setSelected(true);
		this.select(opening);
		TGDialogUtil.openDialog(this.dialog, TGDialogUtil.OPEN_STYLE_CENTER | TGDialogUtil.OPEN_STYLE_PACK);
	}

	// the mode asked for, else the one last started
	private TGTransportModeChoice opening() {
		return Optional.ofNullable(this.context.<TGTransportModeChoice>getAttribute(ATTRIBUTE_CHOICE)).orElseGet(() -> TGTransportModeChoice.opening(this.context.getContext()));
	}

	// a radio for each mode, in one panel, so that one only is chosen
	private void createRadios(UITableLayout dialogLayout) {
		UITableLayout modesLayout = new UITableLayout();
		UIPanel modes = this.uiFactory.createPanel(this.dialog, false);
		modes.setLayout(modesLayout);
		dialogLayout.set(modes, 1, 1, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_FILL, true, false);
		for (TGTransportModeChoice choice : TGTransportModeChoice.values()) {
			UIRadioButton radio = this.uiFactory.createRadioButton(modes);
			radio.setText(TuxGuitar.getProperty(LABELS.get(choice)));
			radio.addSelectionListener(event -> this.select(this.chosen()));
			modesLayout.set(radio, choice.ordinal() + 1, 1, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_FILL, true, false);
			this.radios.put(choice, radio);
		}
		this.simple = this.radios.get(TGTransportModeChoice.SIMPLE);
		this.custom = this.radios.get(TGTransportModeChoice.TRAINING);
	}

	// the mode whose radio is selected (a radio being deselected reports too, before the next one is selected)
	private TGTransportModeChoice chosen() {
		return this.radios.entrySet().stream().filter(entry -> entry.getValue().isSelected()).map(Map.Entry::getKey).findFirst().orElse(TGTransportModeChoice.SIMPLE);
	}

	// the settings of the mode given shown, the others hidden; the Loop Range with Simple and Training; OK for them,
	// Start for a session
	private void select(TGTransportModeChoice choice) {
		this.groups.forEach((each, group) -> this.show(group, each == choice));
		this.show(this.rangeGroup, !choice.isSession());
		this.show(this.buttonOK, !choice.isSession());
		this.show(this.buttonStart, choice.isSession());
		(choice.isSession() ? this.buttonStart : this.buttonOK).setDefaultButton();
		this.dialog.pack();
	}

	// the control shown, or hidden and given no room (a size limit, as a control reads as hidden until its window opens)
	private void show(UIControl control, boolean shown) {
		Float most = (shown ? null : 0f);
		UITableLayout layout = (UITableLayout) ((UILayoutContainer) control.getParent()).getLayout();
		layout.set(control, UITableLayout.MAXIMUM_PACKED_WIDTH, most);
		layout.set(control, UITableLayout.MAXIMUM_PACKED_HEIGHT, most);
		control.setVisible(shown);
	}

	// the mode's settings panel, titled as its radio, in the one cell all modes' panels share
	private UILegendPanel group(UIPanel settings, TGTransportModeChoice choice) {
		UILegendPanel group = this.uiFactory.createLegendPanel(settings);
		group.setText(TuxGuitar.getProperty(LABELS.get(choice)));
		((UITableLayout) settings.getLayout()).set(group, 1, 1, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_FILL, true, true);
		this.groups.put(choice, group);
		return group;
	}

	private UITableLayout layoutOf(UILegendPanel group) {
		UITableLayout layout = new UITableLayout();
		group.setLayout(layout);
		return layout;
	}

	// a label in the group's row and column, the text given
	private void label(UILegendPanel group, String text, int row, int column, int alignX) {
		UILabel label = this.uiFactory.createLabel(group);
		label.setText(text);
		((UITableLayout) group.getLayout()).set(label, row, column, alignX, UITableLayout.ALIGN_CENTER, false, true);
	}

	// a percentage in the group's row and column, with "%" after it
	private UISpinner percent(UILegendPanel group, int value, int row, int column) {
		UISpinner spinner = this.uiFactory.createSpinner(group);
		spinner.setMinimum(MIN_SELECTION);
		spinner.setMaximum(MAX_SELECTION);
		spinner.setValue(value);
		((UITableLayout) group.getLayout()).set(spinner, row, column, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_FILL, true, true);
		this.label(group, "%", row, column + 1, UITableLayout.ALIGN_LEFT);
		return spinner;
	}

	private void createSimpleGroup(UIPanel settings, MidiPlayerMode mode) {
		UILegendPanel group = this.group(settings, TGTransportModeChoice.SIMPLE);
		UITableLayout layout = this.layoutOf(group);
		this.label(group, TuxGuitar.getProperty("transport.mode.simple.tempo-percent") + ":", 1, 1, UITableLayout.ALIGN_FILL);
		this.simplePercent = this.percent(group, mode.getSimplePercent(), 1, 2);

		this.simpleLoop = this.uiFactory.createCheckBox(group);
		this.simpleLoop.setText(TuxGuitar.getProperty("transport.mode.simple.loop"));
		this.simpleLoop.setSelected(mode.isLoop());
		layout.set(this.simpleLoop, 2, 1, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_FILL, true, true, 1, 2);
	}

	private void createTrainingGroup(UIPanel settings, MidiPlayerMode mode) {
		UILegendPanel group = this.group(settings, TGTransportModeChoice.TRAINING);
		UITableLayout layout = this.layoutOf(group);
		this.label(group, TuxGuitar.getProperty("composition.tempo") + ":", 1, 1, UITableLayout.ALIGN_FILL);
		this.customFrom = this.percent(group, mode.getCustomPercentFrom(), 1, 2);
		this.label(group, TuxGuitar.getProperty("edit.to"), 1, 4, UITableLayout.ALIGN_RIGHT);
		this.customTo = this.percent(group, mode.getCustomPercentTo(), 1, 5);

		UILabel incrementLabel = this.uiFactory.createLabel(group);
		incrementLabel.setText(TuxGuitar.getProperty("transport.mode.trainer.increment-description") + ":");
		layout.set(incrementLabel, 2, 1, UITableLayout.ALIGN_LEFT, UITableLayout.ALIGN_CENTER, false, true, 1, 4);
		this.customIncrement = this.percent(group, mode.getCustomPercentIncrement(), 2, 5);

		SpinnerSelectionAdapter spinnerAdapter = new SpinnerSelectionAdapter(this.customFrom, this.customTo, this.customIncrement);
		this.customFrom.addSelectionListener(spinnerAdapter);
		this.customTo.addSelectionListener(spinnerAdapter);
		this.customIncrement.addSelectionListener(spinnerAdapter);
	}

	private void createRangeGroup(UITableLayout dialogLayout, MidiPlayerMode mode) {
		MHeaderRangeStatus mHeaderRangeStatus = new MHeaderRangeStatus(this.simple, this.simpleLoop, this.custom);

		this.rangeGroup = this.uiFactory.createLegendPanel(this.dialog);
		UITableLayout rangeLayout = this.layoutOf(this.rangeGroup);
		this.rangeGroup.setText(TuxGuitar.getProperty("transport.mode.loop-range"));
		dialogLayout.set(this.rangeGroup, 3, 1, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_FILL, true, true);
		mHeaderRangeStatus.addControl(this.rangeGroup);

		this.label(this.rangeGroup, TuxGuitar.getProperty("transport.mode.loop-range.from") + ":", 1, 1, UITableLayout.ALIGN_FILL);
		this.loopSHeader = this.uiFactory.createDropDownSelect(this.rangeGroup);
		rangeLayout.set(this.loopSHeader, 1, 2, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_FILL, true, true);
		mHeaderRangeStatus.addControl(this.loopSHeader);

		this.label(this.rangeGroup, TuxGuitar.getProperty("transport.mode.loop-range.to") + ":", 2, 1, UITableLayout.ALIGN_FILL);
		this.loopEHeader = this.uiFactory.createDropDownSelect(this.rangeGroup);
		rangeLayout.set(this.loopEHeader, 2, 2, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_FILL, true, true);
		mHeaderRangeStatus.addControl(this.loopEHeader);

		this.loopOnSelection(mode);

		MHeaderComboController mHeaderController = new MHeaderComboController(this.loopSHeader, this.loopEHeader);
		mHeaderController.updateLoopSHeader( mode.getLoopSHeader() );
		mHeaderController.updateLoopEHeader( mode.getLoopSHeader() , mode.getLoopEHeader() );
		mHeaderController.appendListener();
		mHeaderRangeStatus.update();
	}

	// a selection made sets the loop to its measures
	private void loopOnSelection(MidiPlayerMode mode) {
		TGBeatRange beats = this.context.getAttribute(TGDocumentContextAttributes.ATTRIBUTE_BEAT_RANGE);
		boolean isSelectionActive = Boolean.TRUE.equals(this.context.getAttribute(TGDocumentContextAttributes.ATTRIBUTE_SELECTION_IS_ACTIVE));
		Optional.ofNullable(beats).filter(range -> isSelectionActive && !range.isEmpty()).ifPresent(range -> {
			mode.setLoopSHeader(range.firstMeasure().getNumber());
			mode.setLoopEHeader(range.lastMeasure().getNumber());
		});
	}

	// OK and Start share the first cell (one shows at a time), Cancel after them
	private void createButtons(UITableLayout dialogLayout) {
		UITableLayout buttonsLayout = new UITableLayout(0f);
		UIPanel buttons = this.uiFactory.createPanel(this.dialog, false);
		buttons.setLayout(buttonsLayout);
		dialogLayout.set(buttons, 4, 1, UITableLayout.ALIGN_RIGHT, UITableLayout.ALIGN_FILL, true, true);

		this.buttonOK = this.button(buttons, "ok", 1, this::confirm);
		this.buttonStart = this.button(buttons, "transport.practice.start", 1, this::confirm);
		UIButton buttonCancel = this.button(buttons, "cancel", 2, this.dialog::dispose);
		buttonsLayout.set(buttonCancel, UITableLayout.MARGIN_RIGHT, 0f);
	}

	private UIButton button(UIPanel buttons, String key, int column, Runnable press) {
		UIButton button = this.uiFactory.createButton(buttons);
		button.setText(TuxGuitar.getProperty(key));
		button.addSelectionListener(event -> press.run());
		((UITableLayout) buttons.getLayout()).set(button, 1, column, UITableLayout.ALIGN_FILL, UITableLayout.ALIGN_FILL, true, true, 1, 1, 80f, 25f, null);
		return button;
	}

	// what confirming each mode does: Simple and Training set the player's mode, the others start their session
	private void createConfirms() {
		Runnable setMode = () -> {
			this.changeTransportMode();
			this.dialog.dispose();
		};
		this.confirms.put(TGTransportModeChoice.SIMPLE, setMode);
		this.confirms.put(TGTransportModeChoice.TRAINING, setMode);
		this.confirms.put(TGTransportModeChoice.INTERLEAVED_PRACTICE,
			() -> this.start(TGTransportPractiseAction.NAME, TGTransportPractiseAction.ATTRIBUTE_SETTINGS, this.practice.settings()));
		this.confirms.put(TGTransportModeChoice.INTERLEAVED_CLICK_UP,
			() -> this.start(TGTransportClickUpAction.NAME, TGTransportClickUpAction.ATTRIBUTE_SETTINGS, this.clickUp.settings()));
	}

	// the mode chosen is kept for the next opening, then confirmed
	private void confirm() {
		TGTransportModeChoice choice = this.chosen();
		TGTransportModeChoice.choose(this.context.getContext(), choice);
		this.confirms.get(choice).run();
	}

	// the practice as set starts (or is refused, saying why), once the window has closed
	private void start(String action, String attribute, Object settings) {
		TGActionProcessor processor = new TGActionProcessor(this.context.getContext(), action);
		processor.setAttribute(attribute, settings);
		this.dialog.dispose();
		processor.process();
	}

	public void changeTransportMode() {
		Integer type = (this.custom.isSelected() ? MidiPlayerMode.TYPE_CUSTOM : MidiPlayerMode.TYPE_SIMPLE );
		Boolean loop = (type == MidiPlayerMode.TYPE_CUSTOM || (type == MidiPlayerMode.TYPE_SIMPLE && this.simpleLoop.isSelected()));
		Integer simplePercent = this.simplePercent.getValue();
		Integer loopSHeader = this.loopSHeader.getSelectedValue();
		Integer loopEHeader = this.loopEHeader.getSelectedValue();

		// move caret to loop start if loop defined
		if (loop && loopSHeader != null) {
			TGTrack track = (TGTrack) TGTransportModeDialog.this.context.getAttribute(TGDocumentContextAttributes.ATTRIBUTE_TRACK);
			TGBeat beat = track.getMeasure(loopSHeader > 0 ? loopSHeader-1 : 0).getBeat(0);
			TGActionProcessor tgActionProcessor = new TGActionProcessor(this.context.getContext(), TGMoveToAction.NAME);
			tgActionProcessor.setAttribute(TGDocumentContextAttributes.ATTRIBUTE_BEAT,beat);
			tgActionProcessor.process();
		}

		TGActionProcessor tgActionProcessor = new TGActionProcessor(this.context.getContext(), TGTransportModeAction.NAME);
		MidiPlayerMode mode = new MidiPlayerMode();
		mode.setType(type);
		mode.setLoop(loop);
		mode.setSimplePercent(simplePercent != null ? simplePercent : MidiPlayerMode.SIMPLE_DEFAULT_TEMPO_PERCENT);
		mode.setCustomPercentFrom(this.customFrom.getValue());
		mode.setCustomPercentTo(this.customTo.getValue());
		mode.setCustomPercentIncrement(this.customIncrement.getValue());
		mode.setLoopSHeader(loop && loopSHeader != null ? loopSHeader : -1 );
		mode.setLoopEHeader(loop && loopEHeader != null ? loopEHeader : -1 );
		tgActionProcessor.setAttribute(TGTransportModeAction.ATTRIBUTE_PLAYER_MODE, mode);
		tgActionProcessor.process();

		TGDocument document = TGDocumentListManager.getInstance(context.getContext()).findCurrentDocument();
		if (document != null) {
			document.setMidiPlayerMode(mode);
		}
	}

	private class SpinnerSelectionAdapter implements UISelectionListener {

		private UISpinner to;
		private UISpinner from;
		private UISpinner increment;

		public SpinnerSelectionAdapter(UISpinner from, UISpinner to, UISpinner increment) {
			this.from = from;
			this.to = to;
			this.increment = increment;
		}

		public void onSelect(UISelectionEvent event) {
			boolean ok = true;
			if (event.getComponent().equals(this.from)) {
				if( this.from.getValue() < MIN_SELECTION){
					this.from.setValue(MIN_SELECTION);
				}
				if (this.from.getValue() >= this.to.getValue()) {
					// invalid
					ok = false;
					this.from.setBgColor(TGTransportModeDialog.this.colorErr);
					this.to.setBgColor(TGTransportModeDialog.this.colorOK);
				}
			} else if (event.getComponent().equals(this.to)) {
				if (this.to.getValue() > MAX_SELECTION){
					this.to.setValue(MAX_SELECTION);
				}
				if(this.to.getValue() <= this.from.getValue()) {
					// invalid
					ok = false;
					this.to.setBgColor(TGTransportModeDialog.this.colorErr);
					this.from.setBgColor(TGTransportModeDialog.this.colorOK);
				}
			}
			if (ok) {
				this.from.setBgColor(TGTransportModeDialog.this.colorOK);
				this.to.setBgColor(TGTransportModeDialog.this.colorOK);
				if (this.increment.getValue() > (this.to.getValue() - this.from.getValue())) {
					ok = false;
					this.increment.setBgColor(colorErr);
				}
				else {
					this.increment.setBgColor(colorOK);
				}
			}
			TGTransportModeDialog.this.buttonOK.setEnabled(ok);
		}
	}

	private class MHeaderRangeStatus implements UISelectionListener {

		private List<UIControl> controls;
		private boolean enabled;

		private UIRadioButton simpleMode;
		private UICheckBox simpleLoop;
		private UIRadioButton customLoop;

		public MHeaderRangeStatus(UIRadioButton simpleMode, UICheckBox simpleLoop, UIRadioButton customLoop) {
			this.controls = new ArrayList<UIControl>();
			this.enabled = false;
			this.simpleMode = simpleMode;
			this.simpleLoop = simpleLoop;
			this.customLoop = customLoop;
			this.simpleMode.addSelectionListener(this);
			this.simpleLoop.addSelectionListener(this);
			this.customLoop.addSelectionListener(this);
		}

		public void addControl(UIControl control){
			this.controls.add(control);
		}

		public void update(){
			// Check enabled
			this.enabled = this.customLoop.isSelected();
			if( !this.enabled ){
				if( this.simpleMode.isSelected() ){
					this.enabled = this.simpleLoop.isSelected();
				}
			}

			// Update controls
			for(UIControl uiControl : this.controls) {
				uiControl.setEnabled( this.enabled );
			}
		}

		public void onSelect(UISelectionEvent event) {
			this.update();
		}
	}

	private class MHeaderComboController {

		protected UIDropDownSelect<Integer> loopSHeader;
		protected UIDropDownSelect<Integer> loopEHeader;

		public MHeaderComboController(UIDropDownSelect<Integer> loopSHeader, UIDropDownSelect<Integer> loopEHeader){
			this.loopSHeader = loopSHeader;
			this.loopEHeader = loopEHeader;
		}

		public void updateLoopSHeader( int sHeader ){
			this.fill(this.loopSHeader, "transport.mode.loop-range.from-default", Integer.MIN_VALUE, sHeader);
		}

		// the end's measures from the start's on (all with none)
		public void updateLoopEHeader(Integer sHeader, Integer eHeader){
			this.fill(this.loopEHeader, "transport.mode.loop-range.to-default", (sHeader == null ? Integer.MIN_VALUE : sHeader), eHeader);
		}

		// the default (-1), then the song's measures numbered from the least given, the one given chosen
		private void fill(UIDropDownSelect<Integer> select, String defaultKey, int least, Integer chosen) {
			TGSong song = TGTransportModeDialog.this.context.getAttribute(TGDocumentContextAttributes.ATTRIBUTE_SONG);
			select.removeItems();
			select.addItem(new UISelectItem<Integer>(TuxGuitar.getProperty(defaultKey), -1));
			IntStream.range(0, song.countMeasureHeaders()).mapToObj(song::getMeasureHeader).filter(header -> header.getNumber() >= least)
				.forEach(header -> select.addItem(new UISelectItem<Integer>(this.getItemText(header), header.getNumber())));
			select.setSelectedValue(chosen);
		}

		public void updateLoopEHeader(){
			Integer sHeader = this.loopSHeader.getSelectedValue();
			Integer eHeader = this.loopEHeader.getSelectedValue();
			if( eHeader != null && sHeader != null && sHeader > eHeader && eHeader != -1 ){
				eHeader = sHeader;
			}
			this.updateLoopEHeader(sHeader , eHeader);
		}

		public String getItemText(TGMeasureHeader header){
			String text = ("#" + header.getNumber());
			if( header.hasMarker() ){
				text += (" (" + header.getMarker().getTitle() + ")");
			}
			return text;
		}

		public void appendListener(){
			this.loopSHeader.addSelectionListener(new UISelectionListener() {
				public void onSelect(UISelectionEvent event) {
					updateLoopEHeader();
				}
			});
		}
	}
}
