package app.tuxguitar.practice.progress;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.DoubleFunction;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

import app.tuxguitar.practice.TGPracticeWording.Messages;
import app.tuxguitar.practice.history.TGPracticeDay;
import app.tuxguitar.practice.progress.TGProgressMark.Align;
import app.tuxguitar.practice.progress.TGProgressMark.Role;

/**
 * How the trend chart looks at a given size, as marks an app only paints (TGProgressMark), and which day lies where.
 * Two panels over one row of dates, each with one axis of its own: above, the score (0 to 100) and the top tempo (in
 * percent of the written tempo) as two lines on one percent axis, which starts at 0 and ends at 100 or, when a tempo
 * was higher, at the next step above it; below, the minutes practised as bars from their own baseline. A day lies
 * across by its date, so days apart in time are apart on the chart; a single day lies in the middle. A line joins the
 * days that have its value; each of those has a dot while they are few, so a single day shows as a dot. Above the
 * panels a legend names the three series; the last value of each line is written at its end (unless the two would
 * run into each other). Under the bars the dates, as many as fit side by side. A trend without a day is one line of
 * text: nothing yet.
 */
public final class TGProgressChartLook {

	static final float PAD = 6f;
	// the room left of the panels for the axes' numbers, right of them for the lines' last values
	static final float LEFT = 40f;
	static final float RIGHT = 44f;
	static final float LEGEND = 22f;
	static final float MINUTES = 60f;
	static final float PANEL_GAP = 16f;
	static final float DATES = 20f;
	// how far inside a panel's sides the first and the last day lie
	static final float INSET = 14f;
	// between an axis and its numbers, a line's end and its value, two dates
	static final float TICK_GAP = 6f;
	static final float END_GAP = 10f;
	static final float DATE_GAP = 8f;
	// two values at the lines' ends closer than this run into each other
	static final float END_APART = 14f;
	static final float HAIRLINE = 1f;
	// a dot and the ring of the background around it
	static final float DOT = 8f;
	static final float RING = 12f;
	// a line of more days than this has no dots
	static final int MOST_DOTS = 40;
	static final float BAR_MOST = 24f;
	static final float BAR_LEAST = 2f;
	static final float BAR_GAP = 2f;
	// a legend's key, the room after it, and between two entries
	static final float KEY = 18f;
	static final float KEY_GAP = 4f;
	static final float ENTRY_GAP = 14f;
	static final float SWATCH = 10f;
	private static final double MINUTE = 60000.0;

	private final List<TGProgressMark> marks = new ArrayList<TGProgressMark>();
	private final List<TGPracticeDay> days;
	private final float left;
	private final float right;
	// where each day lies across
	private final float[] xs;

	private TGProgressChartLook(List<TGPracticeDay> days, float width) {
		this.days = days;
		this.left = LEFT;
		this.right = width - RIGHT;
		this.xs = new float[days.size()];
	}

	// the chart of the trend, as wide and high as given, in the app's words; texts are as wide as the function says
	public static TGProgressChartLook of(TGProgressTrend trend, float width, float height, Messages messages, ToDoubleFunction<String> textWidth) {
		TGProgressChartLook look = new TGProgressChartLook(trend.getDays(), width);
		if (trend.isEmpty()) {
			look.marks.add(TGProgressMark.text(Role.MUTED, TGProgressWording.nothingYet(messages), width / 2, height / 2, Align.MIDDLE));
		} else {
			look.draw(height, messages, textWidth);
		}
		return look;
	}

	private void draw(float height, Messages messages, ToDoubleFunction<String> textWidth) {
		float top = PAD + LEGEND;
		float bottom = height - PAD - DATES;
		this.place();
		this.legend(messages, textWidth);
		this.percents(top, bottom - MINUTES - PANEL_GAP, messages);
		this.minutes(bottom - MINUTES, bottom);
		this.dates(bottom + DATES / 2, textWidth);
	}

	// each day across by its date, the first and the last INSET inside the panel; a single day in the middle
	private void place() {
		long first = this.days.get(0).getDate().toEpochDay();
		long span = this.days.get(this.days.size() - 1).getDate().toEpochDay() - first;
		for (int index = 0; index < this.xs.length; index++) {
			long since = this.days.get(index).getDate().toEpochDay() - first;
			this.xs[index] = (span == 0 ? (this.left + this.right) / 2 : this.left + INSET + since * (this.right - this.left - 2 * INSET) / span);
		}
	}

	// the three series, each a key and its name, in a row from the panels' left
	private void legend(Messages messages, ToDoubleFunction<String> textWidth) {
		float y = PAD + LEGEND / 2;
		float x = this.left;
		for (Role series : new Role[] {Role.SCORE, Role.TEMPO}) {
			this.marks.add(TGProgressMark.path(series, new float[] {x, y, x + KEY, y}));
			this.marks.add(TGProgressMark.dot(series, x + KEY / 2, y, DOT));
			x = this.name(series, x, y, messages, textWidth);
		}
		this.marks.add(TGProgressMark.fill(Role.MINUTES, x + (KEY - SWATCH) / 2, y - SWATCH / 2, SWATCH, SWATCH));
		this.name(Role.MINUTES, x, y, messages, textWidth);
	}

	// the series' name after its key; where the next entry starts
	private float name(Role series, float x, float y, Messages messages, ToDoubleFunction<String> textWidth) {
		String name = TGProgressWording.series(series.name().toLowerCase(), messages);
		this.marks.add(TGProgressMark.text(Role.MUTED, name, x + KEY + KEY_GAP, y, Align.START));
		return x + KEY + KEY_GAP + (float) textWidth.applyAsDouble(name) + ENTRY_GAP;
	}

	// where the percent axis ends: at 100, or at the next step at or above the top tempo of any day
	static int percentTop(List<TGPracticeDay> days) {
		int most = days.stream().map(TGPracticeDay::getTempoPercent).filter(OptionalInt::isPresent).mapToInt(OptionalInt::getAsInt).reduce(100, Math::max);
		int step = percentStep(most);
		return (most + step - 1) / step * step;
	}

	// how far apart the percent axis' numbers are for an axis that reaches that far
	static int percentStep(int most) {
		if (most <= 150) {
			return 25;
		}
		return (most <= 300 ? 50 : 100);
	}

	// a line across a panel at that height with its number before it: the baseline, or a grid line
	private void tick(Role role, int number, float y) {
		this.marks.add(TGProgressMark.fill(role, this.left, y, this.right - this.left, HAIRLINE));
		this.marks.add(TGProgressMark.text(Role.MUTED, String.valueOf(number), this.left - TICK_GAP, y, Align.END));
	}

	// the panel of the score and the tempo, from the height of its axis' end down to its baseline
	private void percents(float top, float bottom, Messages messages) {
		int most = percentTop(this.days);
		for (int number = 0; number <= most; number += percentStep(most)) {
			this.tick(number == 0 ? Role.AXIS : Role.GRID, number, bottom - (bottom - top) * number / most);
		}
		Function<Double, Float> height = value -> (float) (bottom - (bottom - top) * value / most);
		float[] scores = this.line(Role.SCORE, TGPracticeDay::getScore, height);
		float[] tempos = this.line(Role.TEMPO, TGProgressChartLook::tempo, height);
		if (apart(scores, tempos)) {
			this.end(scores, TGPracticeDay::getScore, TGProgressWording::score);
			this.end(tempos, TGProgressChartLook::tempo, last -> TGProgressWording.tempo((int) last, messages));
		}
	}

	// the day's top tempo as a value of the percent axis
	private static OptionalDouble tempo(TGPracticeDay day) {
		return (day.getTempoPercent().isPresent() ? OptionalDouble.of(day.getTempoPercent().getAsInt()) : OptionalDouble.empty());
	}

	// the line of a series through the days that have its value, and their dots while they are few; its points
	private float[] line(Role series, Function<TGPracticeDay, OptionalDouble> value, Function<Double, Float> height) {
		List<Float> points = new ArrayList<Float>();
		for (int index = 0; index < this.xs.length; index++) {
			OptionalDouble valued = value.apply(this.days.get(index));
			if (valued.isPresent()) {
				points.add(this.xs[index]);
				points.add(height.apply(valued.getAsDouble()));
			}
		}
		float[] line = new float[points.size()];
		for (int index = 0; index < line.length; index++) {
			line[index] = points.get(index);
		}
		if (line.length > 2) {
			this.marks.add(TGProgressMark.path(series, line));
		}
		this.dots(series, line);
		return line;
	}

	// a dot on each point, in a ring of the background that keeps it apart from what it lies on
	private void dots(Role series, float[] line) {
		for (int index = 0; index < line.length && line.length <= 2 * MOST_DOTS; index += 2) {
			this.marks.add(TGProgressMark.dot(Role.SURFACE, line[index], line[index + 1], RING));
			this.marks.add(TGProgressMark.dot(series, line[index], line[index + 1], DOT));
		}
	}

	// whether the last values of the two lines can both be written at their ends: one of them has none, or their ends
	// are far enough apart
	static boolean apart(float[] one, float[] other) {
		return (one.length == 0 || other.length == 0 || Math.abs(one[one.length - 1] - other[other.length - 1]) >= END_APART);
	}

	// after the end of the line, the value of the last day that has one in words; nothing when no day has one
	private void end(float[] line, Function<TGPracticeDay, OptionalDouble> value, DoubleFunction<String> words) {
		this.days.stream().map(value).filter(OptionalDouble::isPresent).mapToDouble(OptionalDouble::getAsDouble).reduce((earlier, later) -> later)
			.ifPresent(last -> this.marks.add(TGProgressMark.text(Role.INK, words.apply(last), line[line.length - 2] + END_GAP, line[line.length - 1], Align.START)));
	}

	// where the minutes' axis ends: the first of 1, 2, 5, 10, 20, 50... that is not under the most minutes
	static int minutesTop(double most) {
		int top = 1;
		for (int index = 0; top < most; index++) {
			top = (index % 3 == 1 ? top * 5 / 2 : top * 2);
		}
		return top;
	}

	// the panel of the minutes: its baseline, a grid line where its axis ends, and a bar per day practised on
	private void minutes(float top, float bottom) {
		int most = minutesTop(this.days.stream().mapToDouble(day -> day.getMillis() / MINUTE).max().getAsDouble());
		this.tick(Role.GRID, most, top);
		this.tick(Role.AXIS, 0, bottom);
		float wide = this.barWidth();
		for (int index = 0; index < this.xs.length; index++) {
			float high = (float) ((bottom - top) * this.days.get(index).getMillis() / MINUTE / most);
			if (high > 0) {
				this.marks.add(TGProgressMark.fill(Role.MINUTES, this.xs[index] - wide / 2, bottom - Math.max(HAIRLINE, high), wide, Math.max(HAIRLINE, high)));
			}
		}
	}

	// as wide as the two closest days leave room for, a gap between them, from BAR_LEAST to BAR_MOST
	private float barWidth() {
		float room = BAR_MOST + BAR_GAP;
		for (int index = 1; index < this.xs.length; index++) {
			room = Math.min(room, this.xs[index] - this.xs[index - 1]);
		}
		return Math.max(BAR_LEAST, room - BAR_GAP);
	}

	// the dates under their days, each one that does not run into the one written before it
	private void dates(float y, ToDoubleFunction<String> textWidth) {
		float written = Float.NEGATIVE_INFINITY;
		for (int index = 0; index < this.xs.length; index++) {
			String date = this.days.get(index).getDate().toString();
			float half = (float) textWidth.applyAsDouble(date) / 2;
			if (this.xs[index] - half >= written + DATE_GAP) {
				this.marks.add(TGProgressMark.text(Role.MUTED, date, this.xs[index], y, Align.MIDDLE));
				written = this.xs[index] + half;
			}
		}
	}

	public List<TGProgressMark> getMarks() {
		return Collections.unmodifiableList(this.marks);
	}

	// the day nearest across to that point, between the panels' sides; none outside them or without a day
	public Optional<TGPracticeDay> dayAt(float x) {
		if (x < this.left || x > this.right) {
			return Optional.empty();
		}
		int nearest = -1;
		for (int index = 0; index < this.xs.length; index++) {
			if (nearest < 0 || Math.abs(this.xs[index] - x) < Math.abs(this.xs[nearest] - x)) {
				nearest = index;
			}
		}
		return (nearest < 0 ? Optional.empty() : Optional.of(this.days.get(nearest)));
	}
}
