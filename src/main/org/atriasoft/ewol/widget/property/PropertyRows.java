/**
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.property;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.FocusCause;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.MultiContainer;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.WidgetManager;
import org.atriasoft.ewol.widget.meta.SearchMatch;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeyStatus;

/**
 * The rows of the grid: the names, the editors, the sections, the split between the two columns.
 */
final class PropertyRows extends MultiContainer implements PropertyHost {
	/** A row. */
	private static final class Row {
		private final Property<?> property;
		private final PropertyName name;
		private final PropertyEditor<?> editor;
		private final Button reset;
		private final Label error = Label.error("");
		private String errorText = null;
		private boolean shown = true;
		private boolean foldedAway = false;
		private float mainHeight = 0.0f;
		private float height = 0.0f;

		Row(final Property<?> property, final PropertyName name, final PropertyEditor<?> editor, final Button reset) {
			this.property = property;
			this.name = name;
			this.editor = editor;
			this.reset = reset;
		}
	}

	/** A section. */
	private static final class Section {
		private final String title;
		private final PropertySectionHeader header;
		private final List<Row> rows = new ArrayList<>();
		private boolean headerShown = false;
		private float headerHeight = 0.0f;

		Section(final String title, final PropertySectionHeader header) {
			this.title = title;
			this.header = header;
		}
	}

	private final List<Section> sections = new ArrayList<>();
	private final Map<String, Boolean> folds = new HashMap<>();
	private final CompositingGC backgroundDraw = new CompositingGC();
	private Consumer<PropertyChange> listener = null;
	private Consumer<Boolean> emptyListener = null;
	private String query = "";
	/** The share a drag of the split set, -1 while the user never dragged: the theme gives it then (read each time). */
	private float share = -1.0f;
	private boolean dragging = false;
	private boolean hover = false;

	PropertyRows() {
		setStyleName("PropertyGrid");
		this.sections.add(new Section(null, null));
	}

	void setListener(final Consumer<PropertyChange> listener) {
		this.listener = listener;
	}

	void setEmptyListener(final Consumer<Boolean> listener) {
		this.emptyListener = listener;
	}

	/** @return the share of the width the names take (0 to 1) */
	float share() {
		if (this.share >= 0.0f) {
			return this.share;
		}
		return getStyle().number("name-share", getStyleState(), 40.0f) / 100.0f;
	}

	/** @return a length of the theme (a number of logical pixels), in pixels of the screen */
	private float metric(final String key, final float fallback) {
		return px(getStyle().number(key, getStyleState(), fallback));
	}

	void addLoose(final Property<?> property) {
		addRow(this.sections.get(0), property);
	}

	void addSection(final String title, final Property<?>[] properties) {
		Section section = null;
		for (final Section candidate : this.sections) {
			if (title.equals(candidate.title)) {
				section = candidate;
			}
		}
		if (section == null) {
			final PropertySectionHeader header = new PropertySectionHeader(title, this.folds.getOrDefault(title, false),
					() -> {
						setCollapsed(title, findHeader(title).isCollapsed());
					});
			section = new Section(title, header);
			this.sections.add(section);
			add(header);
		}
		for (final Property<?> property : properties) {
			addRow(section, property);
		}
		applyVisibility();
	}

	private PropertySectionHeader findHeader(final String title) {
		for (final Section section : this.sections) {
			if (title.equals(section.title)) {
				return section.header;
			}
		}
		return null;
	}

	void setCollapsed(final String title, final boolean collapsed) {
		this.folds.put(title, collapsed);
		final PropertySectionHeader header = findHeader(title);
		if (header != null) {
			header.setCollapsed(collapsed);
		}
		applyVisibility();
	}

	void setQuery(final String query) {
		this.query = query == null ? "" : query;
		applyVisibility();
	}

	private <T> void addRow(final Section section, final Property<T> property) {
		final PropertyName name = new PropertyName(property.name(), -1);
		name.setHelp(property.help());
		final PropertyEditor<T> editor = property.createEditor(this);
		name.setScrub(editor.nameScrub());
		name.setFocusTarget(() -> firstEditable(editor));
		final Button reset = Button.icon("history", () -> resetRow(property));
		reset.setTooltip("_T{ewol.property.reset}");
		final Row row = new Row(property, name, editor, reset);
		row.error.setVisible(false);
		// the children stay in the order they are drawn in (the loose rows, then each section: its header and its rows),
		// which is the order of the Tab key
		int index = endIndex(section);
		section.rows.add(row);
		insert(index++, name);
		for (final PropertyEditor.Part part : editor.parts()) {
			insert(index++, part.widget());
		}
		insert(index++, reset);
		insert(index, row.error);
		editor.reload();
		applyVisibility();
	}

	/** @return the first editor part of a row that can take the focus (shown, enabled), null if none */
	private static Widget firstEditable(final PropertyEditor<?> editor) {
		for (final PropertyEditor.Part part : editor.parts()) {
			final Widget widget = part.widget();
			if (!(widget instanceof PropertyName) && widget.isVisible() && !widget.isDisabled()) {
				return widget;
			}
		}
		return null;
	}

	/** @return the position in the children after the last widget of a section (its header, its rows) */
	private int endIndex(final Section section) {
		Widget last = section.header;
		if (!section.rows.isEmpty()) {
			last = section.rows.get(section.rows.size() - 1).error;
		}
		return last == null ? 0 : getChildren().indexOf(last) + 1;
	}

	private <T> void resetRow(final Property<T> property) {
		final T value = property.defaultOrNull();
		if (value != null) {
			commit(property, value);
		}
	}

	/** Read every getter again: never calls a setter, emits nothing. */
	void refresh() {
		for (final Section section : this.sections) {
			for (final Row row : section.rows) {
				row.errorText = null;
				row.editor.setInvalid(false);
				row.error.setVisible(false);
				row.editor.load();
			}
		}
		applyVisibility();
	}

	/**
	 * @param propertyName the name of a row
	 * @return its reset button, null when there is no such row
	 */
	Button resetOf(final String propertyName) {
		for (final Section section : this.sections) {
			for (final Row row : section.rows) {
				if (row.property.name().equals(propertyName)) {
					return row.reset;
				}
			}
		}
		return null;
	}

	private Row rowOf(final Property<?> property) {
		for (final Section section : this.sections) {
			for (final Row row : section.rows) {
				if (row.property == property) {
					return row;
				}
			}
		}
		return null;
	}

	@Override
	public boolean isEditable(final Property<?> property) {
		return !property.isReadOnly() && property.isEnabledNow();
	}

	@Override
	public void reject(final Property<?> property, final String message) {
		setError(rowOf(property), message);
	}

	@Override
	public <T> boolean commit(final Property<T> property, final T value) {
		return write(property, value, true);
	}

	@Override
	public <T> boolean commitLive(final Property<T> property, final T value) {
		return write(property, value, false);
	}

	@Override
	public <T> void endLive(final Property<T> property, final T before) {
		final T now = property.read();
		if (this.listener != null && !Objects.equals(before, now)) {
			this.listener.accept(new PropertyChange(property, before, now));
		}
	}

	private <T> boolean write(final Property<T> property, final T value, final boolean tell) {
		if (!isEditable(property)) {
			return false;
		}
		final Row row = rowOf(property);
		final T old = property.read();
		if (Objects.equals(old, value)) {
			setError(row, null);
			return true;
		}
		final String message = property.check(value);
		if (message != null) {
			setError(row, message);
			return false;
		}
		property.write(value);
		setError(row, null);
		if (tell && this.listener != null) {
			// the value the setter kept (it may round or clamp what it was given): undo compares the getter with it
			this.listener.accept(new PropertyChange(property, old, property.readBack(value)));
		}
		reloadRows();
		return true;
	}

	/** Every row not in error reads its getter again, and the rows shown follow their {@code visible} rule. */
	private void reloadRows() {
		for (final Section section : this.sections) {
			for (final Row other : section.rows) {
				if (other.errorText == null) {
					other.editor.load();
				}
			}
		}
		applyVisibility();
	}

	private void setError(final Row row, final String message) {
		if (row == null) {
			return;
		}
		row.errorText = message;
		row.error.setText(message == null ? "" : message);
		row.error.setVisible(message != null && row.shown);
		requestLayout();
	}

	private boolean matches(final Row row) {
		if (this.query.isEmpty()) {
			return true;
		}
		final String needle = SearchMatch.fold(this.query);
		final String help = row.property.help();
		return SearchMatch.fold(row.property.name()).contains(needle)
				|| help != null && SearchMatch.fold(help).contains(needle);
	}

	/** Evaluate the suppliers, the search and the folds again, and show or hide the widgets. */
	void applyVisibility() {
		final boolean searching = !this.query.isEmpty();
		boolean any = false;
		for (final Section section : this.sections) {
			boolean sectionHasRow = false;
			final boolean folded = section.header != null && section.header.isCollapsed();
			for (final Row row : section.rows) {
				final boolean passes = row.property.isVisibleNow() && matches(row);
				sectionHasRow |= passes;
				row.shown = passes && (!folded || searching);
				row.foldedAway = passes && !row.shown;
				any |= row.shown;
				row.name.setVisible(row.shown);
				row.error.setVisible(row.shown && row.errorText != null);
				for (final PropertyEditor.Part part : row.editor.parts()) {
					part.widget().setVisible(row.shown);
				}
				final boolean enabled = row.property.isEnabledNow() && (!row.editor.usesSetter() || !row.property.isReadOnly());
				row.editor.setEnabled(enabled);
				row.name.setScrubEnabled(enabled);
				for (final PropertyEditor.Part part : row.editor.parts()) {
					if (part.widget() instanceof PropertyName) {
						((PropertyName) part.widget()).setScrubEnabled(enabled);
					}
				}
				if ((!enabled || !row.shown) && row.editor.editing()) {
					// a draft of a field the user can no longer use is dropped, never given to the setter
					row.editor.reload();
				}
				final boolean modified = row.property.isModified();
				row.name.setModified(modified);
				row.reset.setVisible(row.shown && modified);
			}
			section.headerShown = section.header != null && sectionHasRow;
			if (section.header != null) {
				section.header.setVisible(section.headerShown);
			}
		}
		leaveHiddenFocus();
		if (this.emptyListener != null) {
			this.emptyListener.accept(searching && !any);
		}
		requestLayout();
		requestRedraw();
	}

	/**
	 * The focus does not stay on a widget that is hidden: when a row that holds it goes away, the focus goes to the header
	 * of its section when the fold is the cause, else nobody has it. What was typed is not given to the setter.
	 */
	private void leaveHiddenFocus() {
		final WidgetManager manager = getWidgetManager();
		final Widget focused = manager == null ? null : manager.focusGet();
		if (focused == null) {
			return;
		}
		for (final Section section : this.sections) {
			for (final Row row : section.rows) {
				if (row.shown || !holds(row, focused)) {
					continue;
				}
				if (row.foldedAway && section.headerShown) {
					section.header.requestFocus(FocusCause.OTHER);
				} else {
					manager.focusClear();
				}
				return;
			}
		}
	}

	/** @return whether the widget is one of the widgets of the row, or inside one of them (the entry of a number field) */
	private boolean holds(final Row row, final Widget widget) {
		for (Widget up = widget; up != null; up = WidgetInternals.parentOf(up)) {
			if (up == row.name || up == row.reset || up == row.error) {
				return true;
			}
			for (final PropertyEditor.Part part : row.editor.parts()) {
				if (up == part.widget()) {
					return true;
				}
			}
		}
		return false;
	}

	private float padding() {
		return px(getStyle().number("row-padding", getStyleState(), 2.0f));
	}

	@Override
	protected void measure() {
		final float pad = padding();
		float total = 0.0f;
		float editorsWidth = 0.0f;
		for (final Section section : this.sections) {
			section.headerHeight = 0.0f;
			if (section.header != null) {
				measureChild(section.header);
				if (section.headerShown) {
					section.headerHeight = section.header.getMeasuredMinSize().y();
					total += section.headerHeight;
				}
			}
			for (final Row row : section.rows) {
				measureChild(row.name);
				measureChild(row.reset);
				measureChild(row.error);
				float main = row.name.getMeasuredMinSize().y();
				for (final PropertyEditor.Part part : row.editor.parts()) {
					measureChild(part.widget());
					main = Math.max(main, part.widget().getMeasuredMinSize().y() + pad * 2);
				}
				row.mainHeight = main;
				row.height = row.shown ? main + (row.errorText != null ? row.error.getMeasuredMinSize().y() + pad : 0.0f) : 0.0f;
				total += row.height;
				if (row.shown) {
					editorsWidth = Math.max(editorsWidth, editorWidth(row, pad));
				}
			}
		}
		// the editors of a row take what is right of the split: the grid is wide enough for the widest of them (the split
		// at the share of the theme, a drag of the user does not widen the grid)
		final float shareRoom = Math.max(0.05f, 1.0f - getStyle().number("name-share", getStyleState(), 40.0f) / 100.0f);
		this.minSize = new Vector2f(Math.max(metric("min-width", 240.0f), editorsWidth / shareRoom), total);
		this.maxSize = new Vector2f(Float.MAX_VALUE, total);
	}

	/** @return the width the editors of a row need right of the split: the gap, their parts, the reset button, the padding */
	private float editorWidth(final Row row, final float pad) {
		float width = metric("editor-gap", 4.0f) + pad;
		if (row.property.defaultOrNull() != null) {
			width += row.reset.getMeasuredMinSize().x() + pad;
		}
		final List<PropertyEditor.Part> parts = row.editor.parts();
		for (int i = 0; i < parts.size(); i++) {
			width += parts.get(i).widget().getMeasuredMinSize().x() + (i > 0 ? pad : 0.0f);
		}
		return width;
	}

	private float splitX() {
		// 0.3: a column never takes more than a third of a narrow grid for its minimum
		final float min = Math.min(metric("column-min-width", 60.0f), this.size.x() * 0.3f);
		return Math.max(min, Math.min(this.size.x() - min, this.size.x() * share()));
	}

	@Override
	protected void onLayout() {
		final float pad = padding();
		final float split = splitX();
		final float nameGap = metric("name-gap", 3.0f);
		final float editorGap = metric("editor-gap", 4.0f);
		final float editorMin = metric("editor-min-width", 20.0f);
		final Vector2f base = this.origin.add(this.offset);
		float top = this.size.y();
		for (final Section section : this.sections) {
			if (section.headerShown) {
				top -= section.headerHeight;
				placeChild(section.header, new Vector2f(base.x(), base.y() + top), new Vector2f(this.size.x(), section.headerHeight));
			}
			for (final Row row : section.rows) {
				if (!row.shown) {
					continue;
				}
				top -= row.height;
				final float bottom = base.y() + top + (row.height - row.mainHeight);
				placeChild(row.name, new Vector2f(base.x(), bottom), new Vector2f(split - nameGap, row.mainHeight));
				float right = this.size.x() - pad;
				if (row.property.defaultOrNull() != null) {
					final float resetWidth = row.reset.getMeasuredMinSize().x();
					placeChild(row.reset, new Vector2f(base.x() + right - resetWidth, bottom + (row.mainHeight - row.reset.getMeasuredMinSize().y()) * 0.5f),
							row.reset.getMeasuredMinSize());
					right -= resetWidth + pad;
				}
				final float left = split + editorGap;
				final List<PropertyEditor.Part> parts = row.editor.parts();
				float fixed = 0.0f;
				int flexCount = 0;
				for (final PropertyEditor.Part part : parts) {
					if (part.flex()) {
						flexCount++;
					} else {
						fixed += part.widget().getMeasuredMinSize().x() + pad;
					}
				}
				final float flexWidth = flexCount == 0 ? 0.0f : Math.max(editorMin, (right - left - fixed - pad * (flexCount - 1)) / flexCount);
				float x = left;
				for (final PropertyEditor.Part part : parts) {
					final Vector2f min = part.widget().getMeasuredMinSize();
					final float width = part.flex() ? flexWidth : min.x();
					placeChild(part.widget(), new Vector2f(base.x() + x, bottom + (row.mainHeight - min.y()) * 0.5f), new Vector2f(width, min.y()));
					x += width + pad;
				}
				if (row.errorText != null) {
					final Vector2f min = row.error.getMeasuredMinSize();
					placeChild(row.error, new Vector2f(base.x() + left, base.y() + top), new Vector2f(Math.max(0.0f, right - left), min.y()));
				}
			}
		}
		requestRedraw();
	}

	@Override
	protected void onRegenerateDisplay() {
		super.onRegenerateDisplay();
		if (!consumeRedraw()) {
			return;
		}
		final Style style = getStyle();
		final int state = getStyleState();
		this.backgroundDraw.clear();
		this.backgroundDraw.setPaintStrokeColor(Color.NONE);
		final Color stripe = style.color("stripe-color", state, Color.NONE);
		float top = this.size.y();
		int index = 0;
		for (final Section section : this.sections) {
			top -= section.headerHeight;
			for (final Row row : section.rows) {
				if (!row.shown) {
					continue;
				}
				top -= row.height;
				if (index % 2 == 1) {
					this.backgroundDraw.setPaintFillColor(stripe);
					this.backgroundDraw.addRectangle(new Vector2f(0.0f, top), new Vector2f(this.size.x(), row.height));
				}
				index++;
			}
		}
		final float split = splitX();
		this.backgroundDraw.setPaintFillColor(style.color("separator-color", state, Color.NONE));
		this.backgroundDraw.addRectangle(new Vector2f(split, 0.0f), new Vector2f(metric("separator-width", 1.0f), this.size.y()));
		final float handle = px(style.number("handle-width", state, 3.0f));
		this.backgroundDraw.setPaintFillColor(style.color(this.hover || this.dragging ? "handle-hover-color" : "handle-color", state, Color.NONE));
		this.backgroundDraw.addRectangle(new Vector2f(split - handle * 0.5f, 0.0f), new Vector2f(handle, this.size.y()));
		this.backgroundDraw.flush();
	}

	@Override
	protected void onDraw() {
		this.backgroundDraw.draw(true);
	}

	private boolean overHandle(final Vector2f pos) {
		final float x = pos.x() - this.origin.x() - this.offset.x();
		return Math.abs(x - splitX()) <= metric("handle-hit-width", 3.0f);
	}

	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		if (this.dragging || overHandle(pos)) {
			return this;
		}
		return super.getWidgetAtPos(pos);
	}

	@Override
	protected Cursor getCursorAt(final Vector2f pos) {
		if (this.dragging || overHandle(pos)) {
			return Cursor.resizeColumn;
		}
		return super.getCursorAt(pos);
	}

	@Override
	protected boolean hidesFocusRingOnPointer() {
		return true;
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		if (event.status() == KeyStatus.abort) {
			// the press went elsewhere (a pop-up opened): the split drag ends where it is
			if (this.dragging) {
				this.dragging = false;
				requestRedraw();
			}
			return false;
		}
		if (event.inputId() == 0) {
			final boolean now = event.status() != KeyStatus.leave && overHandle(event.pos());
			if (this.hover != now) {
				this.hover = now;
				requestRedraw();
			}
			return false;
		}
		if (event.inputId() != 1) {
			return false;
		}
		if (event.status() == KeyStatus.down) {
			if (!overHandle(event.pos())) {
				return false;
			}
			this.dragging = true;
			return true;
		}
		if (!this.dragging) {
			return false;
		}
		if (event.status() == KeyStatus.move) {
			final float x = event.pos().x() - this.origin.x() - this.offset.x();
			this.share = Math.max(0.05f, Math.min(0.95f, x / this.size.x()));
			onLayout();
			return true;
		}
		if (event.status() == KeyStatus.up) {
			this.dragging = false;
			requestRedraw();
			return true;
		}
		return false;
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down || event.type() != KeyKeyboard.CHARACTER) {
			return false;
		}
		final char typed = event.getChar();
		final boolean enter = typed == '\n' || typed == '\r';
		final boolean escape = typed == 0x1B;
		if (!enter && !escape) {
			return false;
		}
		if (escape && cancelScrubs()) {
			return true;
		}
		for (final Section section : this.sections) {
			for (final Row row : section.rows) {
				if (row.shown && row.editor.hasFocus()) {
					if (enter) {
						row.editor.commitPending();
						return false;
					}
					// Escape: what was typed, or the error shown, goes; with nothing to cancel the key is left to the others
					// (a dialog that closes on Escape)
					final boolean pending = row.editor.editing() || row.errorText != null;
					row.errorText = null;
					row.error.setVisible(false);
					row.editor.setInvalid(false);
					row.editor.reload();
					applyVisibility();
					return pending;
				}
			}
		}
		return false;
	}

	/** End the drag of a name (or of the letter of an axis) that is in progress, with no value given. */
	private boolean cancelScrubs() {
		boolean cancelled = false;
		for (final Section section : this.sections) {
			for (final Row row : section.rows) {
				cancelled |= row.name.cancelScrub();
				for (final PropertyEditor.Part part : row.editor.parts()) {
					if (part.widget() instanceof PropertyName) {
						cancelled |= ((PropertyName) part.widget()).cancelScrub();
					}
				}
			}
		}
		return cancelled;
	}
}
