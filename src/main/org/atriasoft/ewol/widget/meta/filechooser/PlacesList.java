/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.filechooser;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.esignal.Signal;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.CompositingIcons;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.compositing.IconAtlas;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.resource.font.FontMode;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.widget.ScrollableWidget;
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
public class PlacesList extends ScrollableWidget {
	/** The icons of the places (one atlas). */
	public static final List<String> ICONS = List.of("home", "desktop", "documents", "download", "pictures", "music",
			"videos", "computer", "drive", "bookmark", "history", "folder");
	private static final int ICON_SIZE = 18;
	private static final float PAD = 8.0f;
	private static final float TITLE_HEIGHT = 28.0f;
	private static final float GROUP_GAP = 8.0f;
	private static final String ELLIPSIS = "…";
	/** The width of the sidebar: at least this, more for the labels of a language that needs it, at most {@link #MAX_WIDTH}. */
	private static final float MIN_WIDTH = 180.0f;
	private static final float MAX_WIDTH = 260.0f;

	/** A place is clicked. */
	public final Signal<Place> signalSelect = new Signal<>();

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
		markToRedraw();
	}

	/**
	 * Fit the width of the sidebar to its labels: the words of a language may be longer than the usual width
	 * ("Téléchargements", "Dossier personnel"). A longer label is cut with an ellipsis.
	 */
	private void fitWidth() {
		float widest = 0.0f;
		for (final Place place : this.places) {
			// the label, its icon and the room around them (see onRegenerateDisplay)
			widest = Math.max(widest, this.text.calculateSize(place.label()).x() + 2 * PAD + 8.0f + ICON_SIZE + 10.0f + 18.0f);
		}
		this.text.setFontMode(FontMode.BOLD);
		for (final String title : this.rowTitles) {
			if (title != null) {
				widest = Math.max(widest, this.text.calculateSize(title).x() + 2 * PAD + 8.0f + 8.0f);
			}
		}
		this.text.setFontMode(FontMode.REGULAR);
		final float next = Math.min(MAX_WIDTH, Math.max(MIN_WIDTH, (float) Math.ceil(widest)));
		if (next != this.width) {
			this.width = next;
			requestUpdateSize();
		}
	}

	/**
	 * Highlight the place of a folder.
	 * @param folder the folder shown
	 */
	public void setCurrent(final Path folder) {
		this.current = folder;
		markToRedraw();
	}

	private void layoutRows() {
		this.rows.clear();
		this.rowPlaces.clear();
		this.rowTitles.clear();
		float top = PAD;
		Place.Section section = null;
		for (final Place place : this.places) {
			if (place.section() != section) {
				if (section != null) {
					top += GROUP_GAP;
				}
				section = place.section();
				this.rows.add(new float[] { top, TITLE_HEIGHT });
				this.rowPlaces.add(null);
				this.rowTitles.add(section.title());
				top += TITLE_HEIGHT;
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
		return last[0] + last[1] + PAD;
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
	public void calculateMinMaxSize() {
		this.minSize = new Vector2f(this.width, 120);
	}

	@Override
	public void onChangeSize() {
		super.onChangeSize();
		markToRedraw();
	}

	@Override
	public boolean onEventInput(final EventInput event) {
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
				this.signalSelect.emit(this.rowPlaces.get(row));
			}
			return true;
		}
		return event.inputId() == 1;
	}

	private void setHover(final int row) {
		if (row != this.hoverRow) {
			this.hoverRow = row;
			markToRedraw();
		}
	}

	@Override
	public void onRegenerateDisplay() {
		if (!needRedraw()) {
			return;
		}
		final Style style = getStyle();
		final int state = getStyleState();
		final float height = style.number("row-height", state, 30.0f);
		if (height != this.rowHeight) {
			this.rowHeight = height;
			layoutRows();
		}
		this.base.clear();
		this.icons.clear();
		this.text.clear();
		this.icons.setAtlas(IconAtlas.get(ICON_SIZE, ICONS));
		this.maxSize = new Vector2f(this.size.x(), contentHeight());
		final float maxScroll = Math.max(0.0f, contentHeight() - this.size.y());
		this.scrollOrigin = new Vector2f(0.0f, Math.max(0.0f, Math.min(this.scrollOrigin.y(), maxScroll)));

		this.base.setColor(style.color("background", state, Color.NONE));
		this.base.setPos(Vector2f.ZERO);
		this.base.rectangleRadius(this.size, style.number("border-radius", state, 0.0f));

		final Color textColor = style.color("text", state, Color.BLACK);
		final Color titleColor = style.color("title", state, Color.GRAY);
		final Color iconColor = style.color("icon", state, titleColor);
		final Color selectedText = style.color("selected-text", state, textColor);
		final float rowRadius = style.number("row-radius", state, 6.0f);
		final float textHeight = this.text.calculateSize("Ay").y();
		final float right = this.size.x() - PAD;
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
				this.text.setPos(new Vector2f(PAD + 8.0f, bottom + Math.round((row[1] - textHeight) * 0.5f) - 2.0f));
				this.text.print(this.rowTitles.get(iii));
				this.text.setFontMode(FontMode.REGULAR);
				continue;
			}
			final boolean selected = iii == selectedRow;
			if (selected || iii == this.hoverRow) {
				this.base.setColor(style.color(selected ? "selected" : "hover", state, Color.NONE));
				this.base.setPos(new Vector2f(PAD, bottom + 1));
				this.base.rectangleRadius(new Vector2f(right, bottom + row[1] - 1), rowRadius);
			}
			final float left = PAD + 8.0f;
			this.icons.print(place.icon(), new Vector2f(left, bottom + Math.round((row[1] - ICON_SIZE) * 0.5f)),
					selected ? selectedText : iconColor);
			this.text.setColor(selected ? selectedText : textColor);
			this.text.setPos(new Vector2f(left + ICON_SIZE + 10.0f, bottom + Math.round((row[1] - textHeight) * 0.5f)));
			this.text.print(fit(place.label(), right - left - ICON_SIZE - 18.0f));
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

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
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
	public PlacesList expand(final boolean x, final boolean y) {
		super.expand(x, y);
		return this;
	}

	@Override
	public PlacesList expandX(final boolean expand) {
		super.expandX(expand);
		return this;
	}

	@Override
	public PlacesList expandY(final boolean expand) {
		super.expandY(expand);
		return this;
	}

	@Override
	public PlacesList fill(final boolean x, final boolean y) {
		super.fill(x, y);
		return this;
	}

	@Override
	public PlacesList fillX(final boolean fill) {
		super.fillX(fill);
		return this;
	}

	@Override
	public PlacesList fillY(final boolean fill) {
		super.fillY(fill);
		return this;
	}

	@Override
	public PlacesList expandIfFree(final boolean x, final boolean y) {
		super.expandIfFree(x, y);
		return this;
	}

	@Override
	public PlacesList expandIfFreeX(final boolean expand) {
		super.expandIfFreeX(expand);
		return this;
	}

	@Override
	public PlacesList expandIfFreeY(final boolean expand) {
		super.expandIfFreeY(expand);
		return this;
	}

	@Override
	public PlacesList gravity(final Gravity gravity) {
		super.gravity(gravity);
		return this;
	}

	@Override
	public PlacesList visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public PlacesList minSize(final Dimension2f size) {
		super.minSize(size);
		return this;
	}

	@Override
	public PlacesList minSizePixel(final float x, final float y) {
		super.minSizePixel(x, y);
		return this;
	}

	@Override
	public PlacesList minSizePixelX(final float x) {
		super.minSizePixelX(x);
		return this;
	}

	@Override
	public PlacesList minSizePixelY(final float y) {
		super.minSizePixelY(y);
		return this;
	}

	@Override
	public PlacesList maxSize(final Dimension2f size) {
		super.maxSize(size);
		return this;
	}

	@Override
	public PlacesList maxSizePixel(final float x, final float y) {
		super.maxSizePixel(x, y);
		return this;
	}

	@Override
	public PlacesList maxSizePixelX(final float x) {
		super.maxSizePixelX(x);
		return this;
	}

	@Override
	public PlacesList maxSizePixelY(final float y) {
		super.maxSizePixelY(y);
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
	// END fluent overrides
}
