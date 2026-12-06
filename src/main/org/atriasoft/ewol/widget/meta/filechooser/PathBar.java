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
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyStatus;

/**
 * The path of the folder shown, as clickable segments in a field: "Home › Documents › Projects".
 * A click on a segment opens it; a click on the free end of the field asks to type a path
 * ({@link #EDIT}). The first segments give way to "…" when the path is too long.
 *
 * <p>Theme style {@code PathBar}: {@code background}, {@code border-color}, {@code border-width},
 * {@code border-radius}, {@code text} (the folder shown), {@code text-muted} (its parents),
 * {@code separator}, {@code hover}, {@code height}.</p>
 */
public final class PathBar extends Widget {
	private static final List<String> ICONS = List.of("home", "computer", "chevron-right");
	private static final int ICON_SIZE = 16;
	private static final float PAD_X = 6.0f;
	private static final float CRUMB_PAD = 6.0f;
	private static final float SEPARATOR = 14.0f;

	/** The user clicked a folder of the path: the folder. */
	public static final WidgetEvent<Path> NAVIGATE = WidgetEvent.of(PathBar.class, "NAVIGATE");
	/** The user asked to type the path. */
	public static final WidgetEvent<Void> EDIT = WidgetEvent.of(PathBar.class, "EDIT");

	private final List<PathCrumb> crumbs = new ArrayList<>();
	/** Left and right of each segment drawn (index in crumbs), from the last layout. */
	private final List<float[]> hits = new ArrayList<>();
	private final List<Path> hitPaths = new ArrayList<>();
	private int hoverHit = -1;

	private final CompositingGC base = new CompositingGC();
	private final CompositingIcons icons = new CompositingIcons();
	private final CompositingText text = new CompositingText();

	public PathBar() {
		setFocusable(false);
	}

	/**
	 * @param newCrumbs the segments of the folder shown, the folder last
	 */
	public void setCrumbs(final List<PathCrumb> newCrumbs) {
		this.crumbs.clear();
		this.crumbs.addAll(newCrumbs);
		this.hoverHit = -1;
		requestRedraw();
	}

	@Override
	protected void measure() {
		final float height = px(getStyle().number("height", getStyleState(), 32.0f));
		this.minSize = new Vector2f(px(120.0f), height);
	}

	@Override
	protected void onLayout() {
		super.onLayout();
		requestRedraw();
	}

	private int hitAt(final float xxx) {
		for (int iii = 0; iii < this.hits.size(); iii++) {
			final float[] hit = this.hits.get(iii);
			if (xxx >= hit[0] && xxx < hit[1]) {
				return iii;
			}
		}
		return -1;
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		final Vector2f rel = relativePosition(event.pos());
		if (event.status() == KeyStatus.leave) {
			setHover(-1);
			return false;
		}
		if (event.inputId() == 0) {
			setHover(hitAt(rel.x()));
			return false;
		}
		if (event.inputId() != 1) {
			return false;
		}
		if (event.status() == KeyStatus.pressSingle) {
			final int hit = hitAt(rel.x());
			if (hit >= 0) {
				emit(NAVIGATE, this.hitPaths.get(hit));
			} else {
				emit(EDIT);
			}
		}
		return true;
	}

	private void setHover(final int hit) {
		if (hit != this.hoverHit) {
			this.hoverHit = hit;
			requestRedraw();
		}
	}

	/** The icons' size in pixels of the screen (whole pixels: an atlas of that size). */
	private static int iconSize() {
		return Math.round(px(ICON_SIZE));
	}

	private float crumbWidth(final PathCrumb crumb, final boolean last) {
		if (last) {
			this.text.setFontMode(FontMode.BOLD);
		}
		float width = this.text.calculateSize(crumb.label()).x() + 2 * px(CRUMB_PAD);
		this.text.setFontMode(FontMode.REGULAR);
		if (crumb.icon() != null) {
			width += iconSize() + px(6.0f);
		}
		return width;
	}

	@Override
	protected void onRegenerateDisplay() {
		if (!consumeRedraw()) {
			return;
		}
		final Style style = getStyle();
		final int state = getStyleState();
		this.base.clear();
		this.icons.clear();
		this.text.clear();
		this.icons.setAtlas(IconAtlas.get(iconSize(), ICONS));
		this.hits.clear();
		this.hitPaths.clear();
		final float radius = px(style.number("border-radius", state, 6.0f));
		final float border = px(style.number("border-width", state, 1.0f));
		final float padX = px(PAD_X);
		final float crumbPad = px(CRUMB_PAD);
		final float separatorWidth = px(SEPARATOR);
		if (border > 0) {
			this.base.setColor(style.color("border-color", state, Color.GRAY));
			this.base.setPos(Vector2f.ZERO);
			this.base.rectangleRadius(this.size, radius);
		}
		this.base.setColor(style.color("background", state, Color.WHITE));
		this.base.setPos(new Vector2f(border, border));
		this.base.rectangleRadius(this.size.less(border), Math.max(0.0f, radius - border));

		// the segments that fit, from the folder shown backward
		final float room = this.size.x() - 2 * padX;
		final float ellipsisWidth = this.text.calculateSize("…").x() + 2 * crumbPad + separatorWidth;
		int first = this.crumbs.size();
		float used = 0.0f;
		while (first > 0) {
			final float width = crumbWidth(this.crumbs.get(first - 1), first == this.crumbs.size())
					+ (first < this.crumbs.size() ? separatorWidth : 0.0f);
			final float reserve = first - 1 > 0 ? ellipsisWidth : 0.0f;
			if (used + width + reserve > room && first < this.crumbs.size()) {
				break;
			}
			used += width;
			first--;
		}
		final float textHeight = this.text.calculateSize("Ay").y();
		final float textY = Math.round((this.size.y() - textHeight) * 0.5f);
		final float iconY = Math.round((this.size.y() - iconSize()) * 0.5f);
		final Color muted = style.color("text-muted", state, Color.GRAY);
		final Color strong = style.color("text", state, Color.BLACK);
		final Color separator = style.color("separator", state, muted);
		final Color hover = style.color("hover", state, Color.NONE);
		this.text.setClipping(new Vector2f(padX, 0), new Vector2f(this.size.x() - padX, this.size.y()));
		float xxx = padX;
		final int hoverHitBefore = this.hoverHit;
		if (first > 0) {
			// "…": the folders hidden, a click opens the nearest of them
			final float width = this.text.calculateSize("…").x() + 2 * crumbPad;
			addHit(xxx, xxx + width, this.crumbs.get(first - 1).path(), hoverHitBefore, hover);
			this.text.setColor(muted);
			this.text.setPos(new Vector2f(xxx + crumbPad, textY));
			this.text.print("…");
			xxx += width;
			this.icons.print("chevron-right", new Vector2f(xxx - px(1.0f), iconY), separator);
			xxx += separatorWidth;
		}
		for (int iii = first; iii < this.crumbs.size(); iii++) {
			final PathCrumb crumb = this.crumbs.get(iii);
			final boolean last = iii == this.crumbs.size() - 1;
			final float width = Math.min(crumbWidth(crumb, last), this.size.x() - padX - xxx);
			addHit(xxx, xxx + width, crumb.path(), hoverHitBefore, hover);
			float left = xxx + crumbPad;
			if (crumb.icon() != null) {
				this.icons.print(crumb.icon(), new Vector2f(left, iconY), last ? strong : muted);
				left += iconSize() + px(6.0f);
			}
			if (last) {
				this.text.setFontMode(FontMode.BOLD);
			}
			this.text.setColor(last ? strong : muted);
			this.text.setPos(new Vector2f(left, textY));
			this.text.print(crumb.label());
			this.text.setFontMode(FontMode.REGULAR);
			xxx += width;
			if (!last) {
				this.icons.print("chevron-right", new Vector2f(xxx - px(1.0f), iconY), separator);
				xxx += separatorWidth;
			}
		}
		this.base.flush();
		this.icons.flush();
		this.text.flush();
	}

	private void addHit(final float left, final float right, final Path path, final int hover, final Color hoverColor) {
		if (this.hits.size() == hover) {
			this.base.setColor(hoverColor);
			this.base.setPos(new Vector2f(left, px(4.0f)));
			this.base.rectangleRadius(new Vector2f(right, this.size.y() - px(4.0f)), px(4.0f));
		}
		this.hits.add(new float[] { left, right });
		this.hitPaths.add(path);
	}

	@Override
	protected void onDraw() {
		this.base.draw();
		this.icons.draw();
		this.text.draw();
	}

	/**
	 * Add a listener of {@link #NAVIGATE}, called for each folder the user clicks. It lives as long as the widget, with
	 * nothing to keep; {@code subscribe(NAVIGATE, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public PathBar onNavigate(final Consumer<Path> listener) {
		subscribe(NAVIGATE, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #EDIT}, called for each request to type the path. It lives as long as the widget, with
	 * nothing to keep; {@code subscribe(EDIT, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public PathBar onEdit(final Runnable listener) {
		subscribe(EDIT, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public PathBar onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public PathBar onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public PathBar id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public PathBar tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public PathBar tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public PathBar shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public PathBar visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public PathBar grow() {
		super.grow();
		return this;
	}

	@Override
	public PathBar grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public PathBar stretch() {
		super.stretch();
		return this;
	}

	@Override
	public PathBar stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public PathBar align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public PathBar minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public PathBar minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public PathBar minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public PathBar maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public PathBar maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public PathBar maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public PathBar width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public PathBar height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public PathBar widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public PathBar heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public PathBar clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public PathBar clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public PathBar focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public PathBar tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public PathBar style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public PathBar disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public PathBar cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
