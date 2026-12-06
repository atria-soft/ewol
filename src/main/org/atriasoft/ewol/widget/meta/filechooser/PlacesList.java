/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.filechooser;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.CompositingIcons;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.compositing.IconAtlas;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.resource.font.FontMode;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.ScrollableWidget;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyStatus;

/**
 * The sidebar of the file chooser: the places (home and its folders), the devices, the bookmarks
 * of the application and the folders recently chosen, by groups under a title. A click opens a
 * place; the place of the folder shown is highlighted.
 *
 * <p>Theme style {@code PlacesList}: {@code background}, {@code border-radius} (of the panel),
 * {@code text}, {@code title} (the group titles), {@code icon}, {@code hover}, {@code selected},
 * {@code selected-text}, {@code row-height}, {@code row-radius}.</p>
 */
public final class PlacesList extends ScrollableWidget {
	/** The icons of the places (one atlas). */
	public static final List<String> ICONS = List.of("home", "desktop", "documents", "download", "pictures", "music",
			"videos", "computer", "drive", "bookmark", "history", "folder");
	private static final int ICON_SIZE = 18;
	private static final float PAD = 8.0f;
	private static final float TITLE_HEIGHT = 28.0f;
	private static final float GROUP_GAP = 8.0f;
	private static final String ELLIPSIS = "…";
	/**
	 * The width of the sidebar: at least this, more for the labels of a language that needs it, at most {@link
	 * #MAX_WIDTH}.
	 */
	private static final float MIN_WIDTH = 180.0f;
	private static final float MAX_WIDTH = 260.0f;

	/** The user chose a place: the place. */
	public static final WidgetEvent<Place> SELECT = WidgetEvent.of(PlacesList.class, "SELECT");

	private final List<Place> places = new ArrayList<>();
	/** The top of each row (from the top of the content) and its height; a title has no place. */
	private final List<float[]> rows = new ArrayList<>();
	private final List<Place> rowPlaces = new ArrayList<>();
	private final List<String> rowTitles = new ArrayList<>();
	private Path current = null;
	private int hoverRow = -1;
	private float rowHeight = 30.0f;
	private float width = MIN_WIDTH;

	private final CompositingGC base = new CompositingGC();
	private final CompositingIcons icons = new CompositingIcons();
	private final CompositingText text = new CompositingText();

	public PlacesList() {
		setLimitScrolling(new Vector2f(1.0f, 1.0f));
		setScrollingSize(40.0f);
	}

	/**
	 * Show places, in their order (a title starts each group).
	 * @param newPlaces the places
	 */
	public void setPlaces(final List<Place> newPlaces) {
		this.places.clear();
		this.places.addAll(newPlaces);
		this.hoverRow = -1;
		layoutRows();
		fitWidth();
		requestRedraw();
	}

	/**
	 * Fit the width of the sidebar to its labels: the words of a language may be longer than the usual width
	 * ("Téléchargements", "Dossier personnel"). A longer label is cut with an ellipsis.
	 */
	private void fitWidth() {
		final float next = computeWidth();
		if (next != this.width) {
			this.width = next;
			requestLayout();
		}
	}

	/** The width of the sidebar fitted to its labels, in pixels of the screen. */
	private float computeWidth() {
		final float pad = px(PAD);
		final float widest = widestLabel(pad);
		return Math.min(px(MAX_WIDTH), Math.max(px(MIN_WIDTH), (float) Math.ceil(widest)));
	}

	private float widestLabel(final float pad) {
		float widest = 0.0f;
		for (final Place place : this.places) {
			// the label, its icon and the room around them (see onRegenerateDisplay)
			widest = Math.max(widest, this.text.calculateSize(place.label()).x() + 2 * pad + px(8.0f) + iconSize() + px(10.0f) + px(18.0f));
		}
		this.text.setFontMode(FontMode.BOLD);
		for (final String title : this.rowTitles) {
			if (title != null) {
				widest = Math.max(widest, this.text.calculateSize(title).x() + 2 * pad + px(8.0f) + px(8.0f));
			}
		}
		this.text.setFontMode(FontMode.REGULAR);
		return widest;
	}

	/** The icons' size in pixels of the screen (whole pixels: an atlas of that size). */
	private static int iconSize() {
		return Math.round(px(ICON_SIZE));
	}

	/**
	 * Highlight the place of a folder.
	 * @param folder the folder shown
	 */
	public void setCurrent(final Path folder) {
		this.current = folder;
		requestRedraw();
	}

	private void layoutRows() {
		this.rows.clear();
		this.rowPlaces.clear();
		this.rowTitles.clear();
		final float titleHeight = px(TITLE_HEIGHT);
		float top = px(PAD);
		Place.Section section = null;
		for (final Place place : this.places) {
			if (place.section() != section) {
				if (section != null) {
					top += px(GROUP_GAP);
				}
				section = place.section();
				this.rows.add(new float[] { top, titleHeight });
				this.rowPlaces.add(null);
				this.rowTitles.add(section.title());
				top += titleHeight;
			}
			this.rows.add(new float[] { top, this.rowHeight });
			this.rowPlaces.add(place);
			this.rowTitles.add(null);
			top += this.rowHeight;
		}
	}

	private float contentHeight() {
		if (this.rows.isEmpty()) {
			return 0.0f;
		}
		final float[] last = this.rows.get(this.rows.size() - 1);
		return last[0] + last[1] + px(PAD);
	}

	private int rowAt(final float yyy) {
		final float fromTop = this.size.y() - yyy + this.scrollOrigin.y();
		for (int iii = 0; iii < this.rows.size(); iii++) {
			final float[] row = this.rows.get(iii);
			if (fromTop >= row[0] && fromTop < row[0] + row[1]) {
				return this.rowPlaces.get(iii) == null ? -1 : iii;
			}
		}
		return -1;
	}

	@Override
	protected void measure() {
		// the sizes of the rows and the width are in pixels of the screen: made again at each scale
		this.rowHeight = px(getStyle().number("row-height", getStyleState(), 30.0f));
		layoutRows();
		this.width = computeWidth();
		this.minSize = new Vector2f(this.width, px(120.0f));
	}

	@Override
	protected void onLayout() {
		super.onLayout();
		requestRedraw();
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		if (super.onEventInput(event)) {
			return true;
		}
		final Vector2f rel = relativePosition(event.pos());
		if (event.status() == KeyStatus.leave) {
			setHover(-1);
			return false;
		}
		if (event.inputId() == 0) {
			setHover(rowAt(rel.y()));
			return false;
		}
		if (event.inputId() == 1 && event.status() == KeyStatus.pressSingle) {
			final int row = rowAt(rel.y());
			if (row >= 0) {
				emit(SELECT, this.rowPlaces.get(row));
			}
			return true;
		}
		return event.inputId() == 1;
	}

	private void setHover(final int row) {
		if (row != this.hoverRow) {
			this.hoverRow = row;
			requestRedraw();
		}
	}

	@Override
	protected void onRegenerateDisplay() {
		if (!consumeRedraw()) {
			return;
		}
		final Style style = getStyle();
		final int state = getStyleState();
		final float height = px(style.number("row-height", state, 30.0f));
		if (height != this.rowHeight) {
			this.rowHeight = height;
			layoutRows();
		}
		this.base.clear();
		this.icons.clear();
		this.text.clear();
		this.icons.setAtlas(IconAtlas.get(iconSize(), ICONS));
		this.maxSize = new Vector2f(this.size.x(), contentHeight());
		final float maxScroll = Math.max(0.0f, contentHeight() - this.size.y());
		this.scrollOrigin = new Vector2f(0.0f, Math.max(0.0f, Math.min(this.scrollOrigin.y(), maxScroll)));

		this.base.setColor(style.color("background", state, Color.NONE));
		this.base.setPos(Vector2f.ZERO);
		this.base.rectangleRadius(this.size, px(style.number("border-radius", state, 0.0f)));

		final Color textColor = style.color("text", state, Color.BLACK);
		final Color titleColor = style.color("title", state, Color.GRAY);
		final Color iconColor = style.color("icon", state, titleColor);
		final Color selectedText = style.color("selected-text", state, textColor);
		final float rowRadius = px(style.number("row-radius", state, 6.0f));
		final float pad = px(PAD);
		final int icon = iconSize();
		final float textHeight = this.text.calculateSize("Ay").y();
		final float right = this.size.x() - pad;
		int selectedRow = -1;
		for (int iii = 0; iii < this.rows.size(); iii++) {
			final Place place = this.rowPlaces.get(iii);
			if (place != null && place.path().equals(this.current) && selectedRow < 0) {
				selectedRow = iii;
			}
		}
		for (int iii = 0; iii < this.rows.size(); iii++) {
			final float[] row = this.rows.get(iii);
			final float bottom = Math.round(this.size.y() + this.scrollOrigin.y() - row[0] - row[1]);
			if (bottom > this.size.y() || bottom + row[1] < 0) {
				continue;
			}
			final Place place = this.rowPlaces.get(iii);
			if (place == null) {
				this.text.setFontMode(FontMode.BOLD);
				this.text.setColor(titleColor);
				this.text.setPos(new Vector2f(pad + px(8.0f), bottom + Math.round((row[1] - textHeight) * 0.5f) - px(2.0f)));
				this.text.print(this.rowTitles.get(iii));
				this.text.setFontMode(FontMode.REGULAR);
				continue;
			}
			final boolean selected = iii == selectedRow;
			if (selected || iii == this.hoverRow) {
				this.base.setColor(style.color(selected ? "selected" : "hover", state, Color.NONE));
				this.base.setPos(new Vector2f(pad, bottom + px(1.0f)));
				this.base.rectangleRadius(new Vector2f(right, bottom + row[1] - px(1.0f)), rowRadius);
			}
			final float left = pad + px(8.0f);
			this.icons.print(place.icon(), new Vector2f(left, bottom + Math.round((row[1] - icon) * 0.5f)),
					selected ? selectedText : iconColor);
			this.text.setColor(selected ? selectedText : textColor);
			this.text.setPos(new Vector2f(left + icon + px(10.0f), bottom + Math.round((row[1] - textHeight) * 0.5f)));
			this.text.print(fit(place.label(), right - left - icon - px(18.0f)));
		}
		super.onRegenerateDisplay();
		this.base.flush();
		this.icons.flush();
		this.text.flush();
	}

	private String fit(final String value, final float width) {
		if (this.text.calculateSize(value).x() <= width) {
			return value;
		}
		final float ellipsis = this.text.calculateSize(ELLIPSIS).x();
		int count = value.length();
		while (count > 0 && this.text.calculateSize(value.substring(0, count)).x() + ellipsis > width) {
			count--;
		}
		return value.substring(0, count).stripTrailing() + ELLIPSIS;
	}

	@Override
	protected void onDraw() {
		this.base.draw();
		this.icons.draw();
		this.text.draw();
		super.onDraw();
	}

	/**
	 * Add a listener of {@link #SELECT}, called for each place the user chooses. It lives as long as the widget, with
	 * nothing to keep; {@code subscribe(SELECT, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public PlacesList onSelect(final Consumer<Place> listener) {
		subscribe(SELECT, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public PlacesList onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public PlacesList onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public PlacesList id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public PlacesList tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public PlacesList tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public PlacesList shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public PlacesList visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public PlacesList grow() {
		super.grow();
		return this;
	}

	@Override
	public PlacesList grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public PlacesList stretch() {
		super.stretch();
		return this;
	}

	@Override
	public PlacesList stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public PlacesList align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public PlacesList minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public PlacesList minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public PlacesList minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public PlacesList maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public PlacesList maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public PlacesList maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public PlacesList width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public PlacesList height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public PlacesList widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public PlacesList heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public PlacesList clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public PlacesList clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public PlacesList focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public PlacesList tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public PlacesList style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public PlacesList disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public PlacesList cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
