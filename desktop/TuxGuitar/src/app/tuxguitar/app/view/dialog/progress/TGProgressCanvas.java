package app.tuxguitar.app.view.dialog.progress;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.ToDoubleFunction;

import app.tuxguitar.app.ui.TGApplication;
import app.tuxguitar.practice.progress.TGProgressMark;
import app.tuxguitar.practice.progress.TGProgressMark.Align;
import app.tuxguitar.practice.progress.TGProgressMark.Kind;
import app.tuxguitar.practice.progress.TGProgressMark.Role;
import app.tuxguitar.practice.progress.TGProgressPalette;
import app.tuxguitar.ui.UIFactory;
import app.tuxguitar.ui.appearance.UIAppearance;
import app.tuxguitar.ui.appearance.UIColorAppearance;
import app.tuxguitar.ui.resource.UIColor;
import app.tuxguitar.ui.resource.UIColorModel;
import app.tuxguitar.ui.resource.UIPainter;
import app.tuxguitar.ui.resource.UIRectangle;
import app.tuxguitar.ui.widget.UICanvas;
import app.tuxguitar.ui.widget.UIContainer;
import app.tuxguitar.util.TGContext;

/**
 * A canvas of the Progress window: it paints the marks its picture gives for its size (TGProgressMark: lib's
 * TGProgressMapLook, TGProgressLegend and TGProgressChartLook decide them), each role in its colour. The background
 * and the texts are the theme's (the app's input background and foreground, as a list's are: white and black unless
 * the system's theme says otherwise); the other colours are TGProgressPalette's for a dark or a light background, by
 * which of the two the theme's is. A picture higher than the canvas is scrolled
 * (setScroll). Glue only; on the UI thread.
 */
final class TGProgressCanvas {

	// what the canvas shows at a size, texts as wide as the function says
	interface Picture {
		List<TGProgressMark> marks(float width, float height, ToDoubleFunction<String> textWidth);
	}

	private final UICanvas canvas;
	private final Picture picture;
	private final Map<Role, UIColor> colours = new EnumMap<Role, UIColor>(Role.class);
	private final Map<Kind, BiConsumer<UIPainter, TGProgressMark>> painters = new EnumMap<Kind, BiConsumer<UIPainter, TGProgressMark>>(Kind.class);
	// how far down the picture the canvas starts
	private float scroll;
	// the tooltip shown last (null: none)
	private String tip;

	TGProgressCanvas(TGContext context, UIFactory factory, UIContainer parent, Picture picture) {
		this.canvas = factory.createCanvas(parent, false);
		this.picture = picture;
		this.loadColours(factory, TGApplication.getInstance(context).getAppearance());
		this.painters.put(Kind.FILL, this::fill);
		this.painters.put(Kind.FRAME, this::frame);
		this.painters.put(Kind.PATH, this::path);
		this.painters.put(Kind.DOT, this::dot);
		this.painters.put(Kind.TEXT, this::text);
		this.canvas.addPaintListener(event -> this.paint(event.getPainter()));
		this.canvas.addDisposeListener(event -> this.colours.values().forEach(UIColor::dispose));
	}

	private void loadColours(UIFactory factory, UIAppearance appearance) {
		UIColorModel surface = appearance.getColorModel(UIColorAppearance.InputBackground);
		boolean dark = TGProgressPalette.isDark((surface.getRed() << 16) | (surface.getGreen() << 8) | surface.getBlue());
		for (Role role : Role.values()) {
			int rgb = TGProgressPalette.rgb(role, dark);
			this.colours.put(role, factory.createColor((rgb >> 16) & 0xff, (rgb >> 8) & 0xff, rgb & 0xff));
		}
		this.colours.put(Role.SURFACE, factory.createColor(surface)).dispose();
		this.colours.put(Role.INK, factory.createColor(appearance.getColorModel(UIColorAppearance.InputForeground))).dispose();
	}

	UICanvas getControl() {
		return this.canvas;
	}

	float getScroll() {
		return this.scroll;
	}

	// the picture from that far down, drawn again
	void setScroll(float scroll) {
		this.scroll = scroll;
		this.canvas.redraw();
	}

	// the canvas' tooltip (null: none), set only when it is another
	void setTip(String tip) {
		if (!Objects.equals(tip, this.tip)) {
			this.tip = tip;
			this.canvas.setToolTipText(tip);
		}
	}

	private void paint(UIPainter painter) {
		UIRectangle size = this.canvas.getBounds();
		painter.setBackground(this.colours.get(Role.SURFACE));
		painter.initPath(UIPainter.PATH_FILL);
		painter.addRectangle(0, 0, size.getWidth(), size.getHeight());
		painter.closePath();
		this.picture.marks(size.getWidth(), size.getHeight(), text -> painter.getFMWidth(text)).forEach(mark -> this.painters.get(mark.getKind()).accept(painter, mark));
	}

	private void fill(UIPainter painter, TGProgressMark mark) {
		painter.setBackground(this.colours.get(mark.getRole()));
		this.rectangle(painter, mark, UIPainter.PATH_FILL);
	}

	private void frame(UIPainter painter, TGProgressMark mark) {
		painter.setForeground(this.colours.get(mark.getRole()));
		painter.setLineWidth(TGProgressMark.FRAME_WIDTH);
		this.rectangle(painter, mark, UIPainter.PATH_DRAW);
	}

	// the mark's rectangle, filled or drawn as the style says
	private void rectangle(UIPainter painter, TGProgressMark mark, int style) {
		painter.setAntialias(false);
		painter.initPath(style);
		painter.addRectangle(mark.getX(), mark.getY() - this.scroll, mark.getWidth(), mark.getHeight());
		painter.closePath();
	}

	private void path(UIPainter painter, TGProgressMark mark) {
		float[] points = mark.getPoints();
		painter.setForeground(this.colours.get(mark.getRole()));
		painter.setLineWidth(TGProgressMark.LINE_WIDTH);
		painter.setAntialias(true);
		painter.initPath(UIPainter.PATH_DRAW);
		painter.moveTo(points[0], points[1] - this.scroll);
		for (int index = 2; index < points.length; index += 2) {
			painter.lineTo(points[index], points[index + 1] - this.scroll);
		}
		painter.closePath();
	}

	private void dot(UIPainter painter, TGProgressMark mark) {
		painter.setBackground(this.colours.get(mark.getRole()));
		painter.setAntialias(true);
		painter.initPath(UIPainter.PATH_FILL);
		painter.addCircle(mark.getX(), mark.getY() - this.scroll, mark.getWidth());
		painter.closePath();
	}

	// the text's start, middle or end across at its point, its middle line down at it
	private void text(UIPainter painter, TGProgressMark mark) {
		painter.setForeground(this.colours.get(mark.getRole()));
		float before = painter.getFMWidth(mark.getText()) * mark.getAlign().ordinal() / (Align.values().length - 1f);
		painter.drawString(mark.getText(), mark.getX() - before, mark.getY() - this.scroll + painter.getFMMiddleLine());
	}
}
