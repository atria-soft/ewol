package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;

/**
 * The steps of a task that takes several stages, the stage the user is in shown: a form in several pages, an
 * installation, an order.
 *
 * <pre>{@code
 * final Stepper stepper = Stepper.create()
 *         .step("Account", "Your name and your e-mail")
 *         .step("Address")
 *         .step("Payment")
 *         .linear(true)
 *         .onStepSelect(index -> showPage(index));
 * stepper.next();                      // from the code: no STEP_SELECT
 * stepper.setStepState(1, StepState.ERROR);
 * }</pre>
 *
 * <p>A step is a circle with its number (a check mark when it is done, an alert when it failed, or the icon given with
 * the step), a label and an optional description; the steps are joined by lines. The line is horizontal, or vertical
 * with {@link #vertical(boolean)}. The state of a step is {@link StepState#DONE} before the current step,
 * {@link StepState#CURRENT} for it and {@link StepState#UPCOMING} after it, unless the application sets it with
 * {@link #setStepState(int, StepState)} ({@code null} brings the automatic state back): a step in error, or one
 * that cannot be reached.</p>
 *
 * <p>The user clicks a step to go to it: back to a step that is done or in error, or forward. With
 * {@link #linear(boolean) linear(true)} the user goes back to a step that is done, or forward to the next step only
 * (the others do not answer). A disabled step takes no click and no focus. The application moves the current step
 * with {@link #setCurrent(int)}, {@link #next()} and {@link #previous()}: they are not bound by the linear mode.</p>
 *
 * <p>Keyboard: the steps are tab stops; Left and Right (Up and Down in the vertical form) move the focus to the step
 * before and after, Home and End to the first and the last; Enter and Space go to the step.</p>
 *
 * <p>Event (the user's click or key only, a setter never emits): {@link #STEP_SELECT} ({@link #onStepSelect}), the
 * index of the step chosen. Its look: the styles {@code Stepper} (the metrics: {@code circle-size},
 * {@code line-width}, {@code line-length}, {@code gap}), {@code Stepper.step} (a button style: its "checked" state is
 * the current step; {@code .error} for a step in error), {@code Stepper.circle} (with the suffixes {@code .current},
 * {@code .done}, {@code .error}, {@code .disabled}), {@code Stepper.line} ({@code .done} for a line after a step
 * done) and {@code Stepper.description}.</p>
 */
public final class Stepper extends CompoundWidget {
	/** The user chose a step (a click, a key; never a setter): its index. */
	public static final WidgetEvent<Integer> STEP_SELECT = WidgetEvent.of(Stepper.class, "STEP_SELECT");
	/** The style of a step (a button style: its "checked" state is the current step). */
	public static final String STEP_STYLE = "Stepper.step";
	/** The style of the circle of a step; the suffix of a state is added ({@code Stepper.circle.done}). */
	public static final String CIRCLE_STYLE = "Stepper.circle";
	/** The style of the line between two steps; {@code .done} after a step that is done. */
	public static final String LINE_STYLE = "Stepper.line";
	/** The style of the description of a step. */
	public static final String DESCRIPTION_STYLE = "Stepper.description";
	private static final float DEFAULT_CIRCLE = 28.0f;
	private static final float DEFAULT_LINE_WIDTH = 2.0f;
	private static final float DEFAULT_LINE_LENGTH = 24.0f;
	private static final float DEFAULT_GAP = 8.0f;

	/** A step: its label, its description (null for none) and its icon (null for its number). */
	private record Step(String label, String description, String icon) {
	}

	private final List<Step> steps = new ArrayList<>();
	/** The state the application gave to a step, null for the automatic one. */
	private final List<StepState> given = new ArrayList<>();
	private final List<Button> buttons = new ArrayList<>();
	private int current = 0;
	private boolean linear = false;
	private boolean vertical = false;

	/**
	 * An empty stepper: add its steps with {@link #step(String)}.
	 */
	public Stepper() {
		this.propertyStretch = true;
		rebuild(-1);
	}

	/**
	 * Create an empty stepper.
	 * @return a new Stepper
	 */
	public static Stepper create() {
		return new Stepper();
	}

	// ========================================================================
	// Steps
	// ========================================================================

	/**
	 * Add a step at the end.
	 * @param label the text of the step: a plain text or a {@code _T{key}}
	 * @return this stepper for chaining
	 */
	public Stepper step(final String label) {
		addStep(label, null, null);
		return this;
	}

	/**
	 * Add a step at the end.
	 * @param label the text of the step: a plain text or a {@code _T{key}}
	 * @param description a line under the label, null for none
	 * @return this stepper for chaining
	 */
	public Stepper step(final String label, final String description) {
		addStep(label, description, null);
		return this;
	}

	/**
	 * Add a step at the end, with an icon in its circle in place of its number.
	 * @param label the text of the step: a plain text or a {@code _T{key}}
	 * @param description a line under the label, null for none
	 * @param iconName the icon of the circle (an icon of the theme), null for the number
	 * @return this stepper for chaining
	 */
	public Stepper step(final String label, final String description, final String iconName) {
		addStep(label, description, iconName);
		return this;
	}

	/**
	 * Add a step at the end.
	 * @param label the text of the step: a plain text or a {@code _T{key}}
	 * @param description a line under the label, null for none
	 * @param iconName the icon of the circle (an icon of the theme), null for the number
	 */
	public void addStep(final String label, final String description, final String iconName) {
		this.steps.add(new Step(label == null ? "" : label, description, iconName));
		this.given.add(null);
		rebuild(-1);
	}

	/** @return the number of steps */
	public int getStepCount() {
		return this.steps.size();
	}

	/** @return the index of the current step */
	public int getCurrent() {
		return this.current;
	}

	/**
	 * Go to a step from the code: no event, and the linear mode does not apply.
	 * @param index the index of the step
	 */
	public void setCurrent(final int index) {
		if (index < 0 || index >= Math.max(1, this.steps.size())) {
			throw new IndexOutOfBoundsException("Stepper step " + index + " of " + this.steps.size());
		}
		if (index == this.current) {
			return;
		}
		this.current = index;
		rebuild(-1);
	}

	/** Go to the next step, if there is one, from the code: no event. */
	public void next() {
		if (this.current + 1 < this.steps.size()) {
			setCurrent(this.current + 1);
		}
	}

	/** Go to the previous step, if there is one, from the code: no event. */
	public void previous() {
		if (this.current > 0) {
			setCurrent(this.current - 1);
		}
	}

	/**
	 * Give a step a state, from the code: no event.
	 * @param index the index of the step
	 * @param state the state, null for the automatic one (done before the current step, upcoming after it)
	 */
	public void setStepState(final int index, final StepState state) {
		stepAt(index);
		if (this.given.get(index) == state) {
			return;
		}
		this.given.set(index, state);
		rebuild(-1);
	}

	/**
	 * The state of a step as shown: the one the application gave, else the automatic one.
	 * @param index the index of the step
	 * @return the state
	 */
	public StepState getStepState(final int index) {
		stepAt(index);
		final StepState state = this.given.get(index);
		if (state != null) {
			return state;
		}
		return index < this.current ? StepState.DONE : index == this.current ? StepState.CURRENT : StepState.UPCOMING;
	}

	/** @return true when the user goes forward one step at a time */
	public boolean isLinear() {
		return this.linear;
	}

	/**
	 * Let the user go back to a step that is done, and forward to the next step only.
	 * @param linear true for the linear mode
	 */
	public void setLinear(final boolean linear) {
		this.linear = linear;
	}

	/**
	 * Let the user go back to a step that is done, and forward to the next step only.
	 * @param linear true for the linear mode
	 * @return this stepper for chaining
	 */
	public Stepper linear(final boolean linear) {
		setLinear(linear);
		return this;
	}

	/** @return true when the steps are in a column */
	public boolean isVertical() {
		return this.vertical;
	}

	/**
	 * Put the steps in a column, the lines going down, in place of a row.
	 * @param vertical true for a column
	 */
	public void setVertical(final boolean vertical) {
		if (vertical == this.vertical) {
			return;
		}
		this.vertical = vertical;
		rebuild(-1);
	}

	/**
	 * Put the steps in a column, the lines going down, in place of a row.
	 * @param vertical true for a column
	 * @return this stepper for chaining
	 */
	public Stepper vertical(final boolean vertical) {
		setVertical(vertical);
		return this;
	}

	private void stepAt(final int index) {
		if (index < 0 || index >= this.steps.size()) {
			throw new IndexOutOfBoundsException("Stepper step " + index + " of " + this.steps.size());
		}
	}

	// ========================================================================
	// The line of steps
	// ========================================================================

	@Override
	protected void onThemeOrTextsChange() {
		// the size of the circles, the lines and the gaps come from the theme
		rebuild(-1);
	}

	private static String suffixOf(final StepState state) {
		return switch (state) {
			case DONE -> ".done";
			case CURRENT -> ".current";
			case ERROR -> ".error";
			case DISABLED -> ".disabled";
			default -> "";
		};
	}

	private Widget circleOf(final int index, final StepState state, final float size) {
		final Step step = this.steps.get(index);
		final Widget content;
		if (state == StepState.DONE) {
			content = Icon.create("check").secondaryTint(Color.NONE).iconSize(size * 0.6f);
		} else if (state == StepState.ERROR) {
			content = Icon.create("alert").secondaryTint(Color.NONE).iconSize(size * 0.6f);
		} else if (step.icon() != null) {
			content = Icon.create(step.icon()).secondaryTint(Color.NONE).iconSize(size * 0.6f);
		} else {
			content = Label.create(String.valueOf(index + 1));
		}
		final Box circle = new Box(content);
		circle.setStyleName(CIRCLE_STYLE + suffixOf(state));
		circle.minSize(size, size);
		circle.maxSize(size, size);
		// a disc whatever the size of the theme
		circle.cornerRadius(size / 2.0f);
		return circle;
	}

	private Button buttonOf(final int index, final StepState state, final float size, final float gap) {
		final Step step = this.steps.get(index);
		final Column texts = Column.create();
		texts.add(Label.create(step.label()));
		if (step.description() != null) {
			final Label description = Label.create(step.description());
			description.setStyleName(DESCRIPTION_STYLE);
			texts.add(description);
		}
		final Row content = Row.create().gap(gap);
		content.add(circleOf(index, state, size), texts);
		final Button button = new Button();
		button.setStyleName(state == StepState.ERROR ? STEP_STYLE + ".error" : STEP_STYLE);
		button.setContent(content);
		button.setChecked(state == StepState.CURRENT);
		button.setDisabled(state == StepState.DISABLED);
		button.onClick(() -> selectByUser(index));
		return button;
	}

	private Widget lineOf(final int index, final float width, final float length, final float size, final Button before) {
		final boolean done = getStepState(index) == StepState.DONE;
		final Box line = new Box(Row.create());
		line.setStyleName(done ? LINE_STYLE + ".done" : LINE_STYLE);
		if (!this.vertical) {
			line.minSize(length, width);
			line.maxSize(Float.MAX_VALUE, width);
			line.grow();
			return line;
		}
		line.minSize(width, length);
		line.maxSize(width, length);
		final Box spacer = new Box(Row.create());
		spacer.setStyleName(LINE_STYLE + ".spacer");
		final float indent = before.getPadding().left() + (size - width) / 2.0f;
		spacer.minSize(indent, 1.0f);
		spacer.maxSize(indent, 1.0f);
		return Row.create().add(spacer, line);
	}

	/**
	 * Build the steps again from the state. The step that had the focus keeps it.
	 * @param focus the index of the step to focus, -1 to keep the one that had the focus
	 */
	private void rebuild(final int focus) {
		int had = -1;
		if (!isDisposed()) {
			had = this.buttons.indexOf(getWidgetManager().focusGet());
		}
		this.buttons.clear();
		final float size = getStyle().number("circle-size", StyleState.NORMAL, DEFAULT_CIRCLE);
		final float width = getStyle().number("line-width", StyleState.NORMAL, DEFAULT_LINE_WIDTH);
		final float length = getStyle().number("line-length", StyleState.NORMAL, DEFAULT_LINE_LENGTH);
		final float gap = getStyle().number("gap", StyleState.NORMAL, DEFAULT_GAP);
		final Row horizontalLine = Row.create().gap(gap);
		final Column verticalLine = Column.create();
		for (int iii = 0; iii < this.steps.size(); iii++) {
			final Button button = buttonOf(iii, getStepState(iii), size, gap);
			this.buttons.add(button);
			if (this.vertical) {
				verticalLine.add(button);
				if (iii < this.steps.size() - 1) {
					verticalLine.add(lineOf(iii, width, length, size, button));
				}
			} else {
				horizontalLine.add(button);
				if (iii < this.steps.size() - 1) {
					horizontalLine.add(lineOf(iii, width, length, size, button));
				}
			}
		}
		if (this.vertical) {
			verticalLine.stretch();
			setPart(verticalLine);
		} else {
			horizontalLine.stretch();
			setPart(horizontalLine);
		}
		final int wanted = focus >= 0 ? focus : had;
		if (wanted >= 0 && wanted < this.buttons.size()) {
			int index = wanted;
			while (index < this.buttons.size() && this.buttons.get(index).isDisabled()) {
				index++;
			}
			if (index < this.buttons.size()) {
				this.buttons.get(index).requestFocus(FocusCause.KEYBOARD);
			}
		}
	}

	// ========================================================================
	// The user
	// ========================================================================

	/** Whether the user can go to a step: not the current one, not a disabled one; in the linear mode, back or next. */
	private boolean canSelect(final int index) {
		if (index == this.current || getStepState(index) == StepState.DISABLED) {
			return false;
		}
		return !this.linear || index < this.current || index == this.current + 1;
	}

	private void selectByUser(final int index) {
		if (!canSelect(index)) {
			return;
		}
		this.current = index;
		rebuild(index);
		emit(STEP_SELECT, index);
	}

	/**
	 * Left and Right (Up and Down for the vertical form) move the focus to the step before and after, Home and End to
	 * the first and the last; Space presses the step (Enter does it by itself).
	 */
	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down) {
			return super.onEventEntry(event);
		}
		final KeySpecial special = event.specialKey();
		if (special != null && (special.getCtrl() || special.getAlt() || special.getMeta())) {
			return super.onEventEntry(event);
		}
		final int index = this.buttons.indexOf(getWidgetManager().focusGet());
		if (index < 0) {
			return super.onEventEntry(event);
		}
		if (event.type() == KeyKeyboard.CHARACTER && event.getChar() != null && event.getChar() == ' ') {
			if (!event.repeat()) {
				this.buttons.get(index).activate();
			}
			return true;
		}
		final int target = switch (event.type()) {
			case LEFT -> this.vertical ? -2 : nextEnabled(index, -1);
			case RIGHT -> this.vertical ? -2 : nextEnabled(index, 1);
			case UP -> this.vertical ? nextEnabled(index, -1) : -2;
			case DOWN -> this.vertical ? nextEnabled(index, 1) : -2;
			case START -> nextEnabled(-1, 1);
			case END -> nextEnabled(this.buttons.size(), -1);
			default -> -2;
		};
		if (target == -2) {
			return super.onEventEntry(event);
		}
		if (target >= 0) {
			this.buttons.get(target).requestFocus(FocusCause.KEYBOARD);
		}
		return true;
	}

	/** The next step the keys reach (not disabled), from an index by a step; -1 when there is none. */
	private int nextEnabled(final int from, final int step) {
		for (int iii = from + step; iii >= 0 && iii < this.buttons.size(); iii += step) {
			if (!this.buttons.get(iii).isDisabled()) {
				return iii;
			}
		}
		return -1;
	}

	// ========================================================================
	// Events
	// ========================================================================

	/**
	 * Add a listener of {@link #STEP_SELECT}, called when the user chooses a step, with its index.
	 * @param listener the listener (not null)
	 * @return this stepper for chaining
	 */
	public Stepper onStepSelect(final IntConsumer listener) {
		subscribe(STEP_SELECT, listener == null ? null : (final Integer index) -> listener.accept(index));
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public Stepper onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Stepper onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Stepper id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Stepper tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Stepper tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Stepper shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Stepper visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Stepper grow() {
		super.grow();
		return this;
	}

	@Override
	public Stepper grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Stepper stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Stepper stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Stepper align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Stepper minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Stepper minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Stepper minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Stepper maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Stepper maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Stepper maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Stepper width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Stepper height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Stepper widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Stepper heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Stepper clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Stepper clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Stepper focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Stepper tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Stepper style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Stepper disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Stepper cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
