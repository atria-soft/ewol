/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.context.EwolContext;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.LinearLayout.DisplayMode;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyStatus;

/**
 * The strip at the bottom of a window: short texts in sections, on the left and on the right, a spinner or a progress
 * bar when something is busy, and a grip to resize the window.
 * <pre>{@code
 * final StatusBar status = StatusBar.create()
 *         .flexSection("message", "_T{app.ready}")        // takes the room left
 *         .section("selection", "0 selected")             // as wide as its text
 *         .rightSection("zoom", "100 %");
 * status.setText("selection", "3 selected");              // silent, the section follows its text
 * status.setWidget("zoom", ProgressBar.create());          // any widget in a section
 * }</pre>
 *
 * <p>A section is named by its {@code id}. A text is a plain text or holds {@code _T{key}} markers: it follows the
 * language (the section is a {@link Label}). Sections on the left are in the order they were added, then the room
 * left, then the sections on the right in the order they were added, then the grip ({@link #setGrip(boolean)}). A
 * {@link #flexSection} takes the room left, a {@link #fixedSection} keeps a width whatever its text.</p>
 *
 * <p>The setters ({@code setText}, {@code setWidget}) tell nothing and never fail on a text that did not change.</p>
 *
 * <p>The grip is three rows of dots in the corner at the end of the bar (the longest row at the bottom): dragging it
 * resizes the window, by the pointer's move, the way the corner of a window does. Put the bar at the bottom of the
 * window, its grip is then at the corner.</p>
 *
 * <p>Theme: {@code StatusBar} (the strip: background, border, padding), {@code StatusBar.section} (a section: padding,
 * the line on its left), {@code StatusBar.grip} ({@code grip-color}, {@code size}, {@code dot-size},
 * {@code dot-gap}).</p>
 */
public final class StatusBar extends AbstractBox {
	/** One section: its frame, its text, and where it sits. */
	private static final class Section {
		private final String id;
		private final Box box;
		/** The text of the section: null while it never had one (a spinner section). */
		private Label label;
		private final boolean right;
		private final boolean flex;

		Section(final String id, final Box box, final Label label, final boolean right, final boolean flex) {
			this.id = id;
			this.box = box;
			this.label = label;
			this.right = right;
			this.flex = flex;
		}
	}

	/**
	 * The dots of the corner of a window, from the theme ({@code StatusBar.grip}): a triangle whose longest row is at
	 * the bottom, its right angle in the bottom right corner. Dragging it resizes the window ({@code setSize} of the
	 * context), the way the corner of a window does.
	 */
	private static final class Grip extends Widget {
		private static final int ROWS = 3;
		/** The size of the grip: the style number {@code size}. */
		private static final float SIZE = 14.0f;
		/** The side of a dot: {@code dot-size}. */
		private static final float DOT_SIZE = 2.0f;
		/** The step between two dots: {@code dot-gap}. */
		private static final float DOT_GAP = 4.0f;
		private final CompositingGC dots = new CompositingGC();
		private boolean dragging = false;
		/** Where the pointer went down, from the bottom right corner of the grip, in pixels. */
		private Vector2f held = Vector2f.ZERO;

		Grip() {
			setStyleName("StatusBar.grip");
			setStretch(false);
		}

		@Override
		protected void measure() {
			final float size = px(getStyle().number("size", StyleState.NORMAL, SIZE));
			this.minSize = new Vector2f(size, size);
			this.maxSize = this.minSize;
		}

		@Override
		protected boolean onEventInput(final EventInput event) {
			if (event.inputId() != 1) {
				return false;
			}
			final EwolContext context = EwolContext.getContext();
			final Vector2f pos = event.pos();
			if (event.status() == KeyStatus.down) {
				this.dragging = true;
				this.held = new Vector2f(pos.x() - (this.origin.x() + this.size.x()), pos.y() - this.origin.y());
				return true;
			}
			if (!this.dragging) {
				return false;
			}
			if (event.status() == KeyStatus.move) {
				// the window grows by what the pointer went past the corner of the grip (the Y axis goes up)
				final Vector2f window = context.getSize();
				final float width = window.x() + pos.x() - this.held.x() - (this.origin.x() + this.size.x());
				final float height = window.y() + this.origin.y() + this.held.y() - pos.y();
				context.setSize(new Vector2f(Math.max(1.0f, width), Math.max(1.0f, height)));
				return true;
			}
			if (event.status() == KeyStatus.up) {
				this.dragging = false;
				return true;
			}
			return false;
		}

		@Override
		protected void onRegenerateDisplay() {
			if (!consumeRedraw()) {
				return;
			}
			this.dots.clear();
			this.dots.setPaintFillColor(getStyle().color("grip-color", StyleState.NORMAL, Color.GRAY));
			this.dots.setPaintStrokeWidth(0);
			final float dot = px(getStyle().number("dot-size", StyleState.NORMAL, DOT_SIZE));
			final float step = px(getStyle().number("dot-gap", StyleState.NORMAL, DOT_GAP));
			for (int row = 0; row < ROWS; row++) {
				// the Y axis goes up: the row 0 is the lowest and the longest, the last has one dot
				for (int col = 0; col < ROWS - row; col++) {
					final float x = this.size.x() - step * (col + 1);
					final float y = step * (row + 0.5f) - dot * 0.5f;
					this.dots.addRectangle(new Vector2f(x, y), new Vector2f(dot, dot));
				}
			}
			this.dots.flush();
		}

		@Override
		protected void onDraw() {
			this.dots.draw(true);
		}
	}

	private final LinearLayout row = new LinearLayout(DisplayMode.HORIZONTAL);
	private final List<Section> sections = new ArrayList<>();
	private final Grip grip = new Grip();
	private final Spacer filler = Spacer.flex();
	private boolean showGrip = false;

	/** An empty status bar. */
	public StatusBar() {
		this.row.setAlign(Alignment.LEFT);
		setPart(this.row);
		setFocusable(false);
		setTabStop(false);
		this.propertyStretch = true;
		rebuild();
	}

	/** @return an empty status bar */
	public static StatusBar create() {
		return new StatusBar();
	}

	// ========================================================================
	// Sections
	// ========================================================================

	private Section add(final String id, final Widget content, final Label label, final boolean right, final boolean flex,
			final float width) {
		if (id == null || id.isEmpty()) {
			throw new IllegalArgumentException("StatusBar: a section needs an id");
		}
		for (final Section other : this.sections) {
			if (id.equals(other.id)) {
				throw new IllegalArgumentException("StatusBar: the id \"" + id + "\" is already used by a section");
			}
		}
		final Box box = new Box(content);
		box.setStyleName("StatusBar.section");
		if (width > 0.0f) {
			box.setMinWidth(width);
			box.setMaxWidth(width);
		}
		if (flex) {
			box.setGrow(1.0f);
			// the text starts at the left of the room it is given
			content.setAlign(Alignment.LEFT);
		}
		final Section section = new Section(id, box, content instanceof final Label own ? own : label, right, flex);
		this.sections.add(section);
		rebuild();
		return section;
	}

	/**
	 * Add a section on the left, as wide as its text.
	 * @param id the name of the section
	 * @param text its text (a plain text or {@code _T{key}} markers)
	 * @return this status bar
	 * @throws IllegalArgumentException when the id is empty or already used
	 */
	public StatusBar section(final String id, final String text) {
		add(id, Label.create(text), null, false, false, 0.0f);
		return this;
	}

	/**
	 * Add a section on the left that takes the room the others leave (the message of the application).
	 * @param id the name of the section
	 * @param text its text
	 * @return this status bar
	 * @throws IllegalArgumentException when the id is empty or already used
	 */
	public StatusBar flexSection(final String id, final String text) {
		add(id, Label.create(text), null, false, true, 0.0f);
		return this;
	}

	/**
	 * Add a section on the left that keeps a width whatever its text.
	 * @param id the name of the section
	 * @param text its text
	 * @param width its width in logical pixels
	 * @return this status bar
	 * @throws IllegalArgumentException when the id is empty or already used, or the width is not positive
	 */
	public StatusBar fixedSection(final String id, final String text, final float width) {
		if (width <= 0.0f) {
			throw new IllegalArgumentException("StatusBar.fixedSection(\"" + id + "\"): the width must be positive, not " + width);
		}
		add(id, Label.create(text), null, false, false, width);
		return this;
	}

	/**
	 * Add a section on the right, as wide as its text.
	 * @param id the name of the section
	 * @param text its text
	 * @return this status bar
	 * @throws IllegalArgumentException when the id is empty or already used
	 */
	public StatusBar rightSection(final String id, final String text) {
		add(id, Label.create(text), null, true, false, 0.0f);
		return this;
	}

	/**
	 * Add a section on the right that shows a {@link Spinner}, for something that takes time.
	 * @param id the name of the section
	 * @param text the text beside the ring, empty for none
	 * @return this status bar
	 * @throws IllegalArgumentException when the id is empty or already used
	 */
	public StatusBar spinner(final String id, final String text) {
		add(id, Spinner.create(text), null, true, false, 0.0f);
		return this;
	}

	private Section find(final String id) {
		for (final Section section : this.sections) {
			if (section.id.equals(id)) {
				return section;
			}
		}
		throw new IllegalArgumentException("StatusBar: no section named \"" + id + "\"");
	}

	/**
	 * Change the text of a section; nothing is told. A section that holds a widget shows its text again.
	 * @param id the name of the section
	 * @param text the new text (a plain text or {@code _T{key}} markers)
	 * @throws IllegalArgumentException when no section has this name
	 */
	public void setText(final String id, final String text) {
		final Section section = find(id);
		if (section.label == null) {
			section.label = Label.create(text);
		}
		if (section.box.getContent() != section.label) {
			section.box.setContent(section.label);
		}
		section.label.setText(text);
	}

	/**
	 * @param id the name of the section
	 * @return its text (with the {@code _T{key}} markers as they were given): the last one set, kept while a widget
	 *         hides it; null for a section that never had a text (a spinner section)
	 * @throws IllegalArgumentException when no section has this name
	 */
	public String getText(final String id) {
		final Section section = find(id);
		return section.label == null ? null : section.label.getText();
	}

	/**
	 * Put a widget in a section, in place of its text (a progress bar, a button, a spinner); nothing is told. The text
	 * is kept ({@link #getText} still gives it) and comes back with {@link #setText}.
	 * @param id the name of the section
	 * @param widget the widget (not null)
	 * @throws IllegalArgumentException when no section has this name, or the widget is null
	 */
	public void setWidget(final String id, final Widget widget) {
		if (widget == null) {
			throw new IllegalArgumentException("StatusBar.setWidget(\"" + id + "\", null): give the widget, or setText to show a text");
		}
		find(id).box.setContent(widget);
	}

	/**
	 * @param id the name of the section
	 * @return what the section shows: its {@link Label}, or the widget given by {@link #setWidget}
	 * @throws IllegalArgumentException when no section has this name
	 */
	public Widget getWidget(final String id) {
		return find(id).box.getContent();
	}

	/** @return the number of sections */
	public int getSectionCount() {
		return this.sections.size();
	}

	/** @return whether the grip of the window corner is shown */
	public boolean isGrip() {
		return this.showGrip;
	}

	/**
	 * Show or hide the grip: three rows of dots in the right corner.
	 * @param grip true to show it
	 */
	public void setGrip(final boolean grip) {
		if (this.showGrip == grip) {
			return;
		}
		this.showGrip = grip;
		rebuild();
		requestLayout();
	}

	/**
	 * Fluent {@link #setGrip(boolean)}.
	 * @param grip true to show the grip
	 * @return this status bar
	 */
	public StatusBar grip(final boolean grip) {
		setGrip(grip);
		return this;
	}

	// ========================================================================
	// Layout
	// ========================================================================

	/** The line on the left of a section that is not the first of its side. */
	private void rebuild() {
		this.row.clear();
		boolean hasFlex = false;
		boolean firstLeft = true;
		for (final Section section : this.sections) {
			if (!section.right) {
				this.row.add(section.box);
				hasFlex |= section.flex;
				section.box.setBorderWidth(firstLeft ? Insets.ZERO : separatorOf(section));
				firstLeft = false;
			}
		}
		if (!hasFlex) {
			this.row.add(this.filler);
		}
		for (final Section section : this.sections) {
			if (section.right) {
				this.row.add(section.box);
				section.box.setBorderWidth(separatorOf(section));
			}
		}
		if (this.showGrip) {
			this.row.add(this.grip);
		}
	}

	private static Insets separatorOf(final Section section) {
		final Insets border = section.box.getStyle().insets("border-width", StyleState.NORMAL, Insets.ZERO);
		return new Insets(0.0f, 0.0f, 0.0f, border.left());
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public StatusBar borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public StatusBar borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public StatusBar background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public StatusBar transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public StatusBar border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public StatusBar cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public StatusBar padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public StatusBar padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public StatusBar padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public StatusBar margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public StatusBar margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public StatusBar margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public StatusBar onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public StatusBar onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public StatusBar id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public StatusBar tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public StatusBar tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public StatusBar shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public StatusBar visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public StatusBar grow() {
		super.grow();
		return this;
	}

	@Override
	public StatusBar grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public StatusBar stretch() {
		super.stretch();
		return this;
	}

	@Override
	public StatusBar stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public StatusBar align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public StatusBar minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public StatusBar minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public StatusBar minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public StatusBar maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public StatusBar maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public StatusBar maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public StatusBar width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public StatusBar height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public StatusBar widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public StatusBar heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public StatusBar clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public StatusBar clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public StatusBar focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public StatusBar tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public StatusBar style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public StatusBar disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public StatusBar cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
