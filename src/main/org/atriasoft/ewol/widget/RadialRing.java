/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.CompositingSVG;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.compositing.FontFamily;
import org.atriasoft.ewol.compositing.SvgTint;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;

/**
 * The drawing of a {@link RadialMenu}: the slices of the ring, their icons and labels, and the dead zone with the label
 * of the item under the pointer. A square widget centered on the ring that the menu places; it draws what the menu
 * says (the items of the open level, the highlight) with the colors and sizes of the menu's style. Internal: it takes no
 * input, the menu does.
 */
final class RadialRing extends Widget {
	private static final float DEFAULT_ICON_SIZE = 28.0f;
	private static final float DEFAULT_FONT_SIZE = 13.0f;
	private static final float DEFAULT_CENTER_FONT_SIZE = 15.0f;
	private static final float DEFAULT_HINT_FONT_SIZE = 11.0f;
	private static final float DEFAULT_GAP = 4.0f;
	private static final float MARK_THICKNESS = 3.0f;
	private static final float LABEL_SPACING = 2.0f;

	private final RadialMenu menu;
	private final CompositingGC shapes = new CompositingGC();
	// one text per font size: changing the font of a CompositingText clears what it already printed
	private final CompositingText texts = new CompositingText();
	private final CompositingText titles = new CompositingText();
	private final CompositingText hints = new CompositingText();
	private final List<CompositingSVG> icons = new ArrayList<>();
	private final Map<String, String> svgCache = new HashMap<>();

	RadialRing(final RadialMenu menu) {
		this.menu = menu;
	}

	@Override
	protected void measure() {
		this.minSize = Vector2f.ZERO;
		this.maxSize = Vector2f.MAX_VALUE;
	}

	@Override
	protected void onDraw() {
		this.shapes.draw(true);
		for (final CompositingSVG icon : this.icons) {
			icon.draw(true);
		}
		this.texts.draw(true);
		this.titles.draw(true);
		this.hints.draw(true);
	}

	@Override
	protected void onThemeChange() {
		this.svgCache.clear();
	}

	@Override
	protected void onRegenerateDisplay() {
		if (!consumeRedraw()) {
			return;
		}
		this.shapes.clear();
		this.texts.clear();
		this.texts.reset();
		this.titles.clear();
		this.titles.reset();
		this.hints.clear();
		this.hints.reset();
		for (final CompositingSVG icon : this.icons) {
			icon.clear();
		}
		final List<RadialItem> items = this.menu.getCurrentItems();
		if (items.isEmpty()) {
			return;
		}
		final Style style = this.menu.getStyle();
		final int state = StyleState.NORMAL;
		final Vector2f middle = new Vector2f(this.size.x() * 0.5f, this.size.y() * 0.5f);
		final float inner = this.menu.getInnerRadiusPx();
		final float outer = this.menu.getOuterRadiusPx();
		final float gap = px(style.number("gap", state, DEFAULT_GAP));
		final float mid = (inner + outer) * 0.5f;
		final int count = items.size();
		final double width = 360.0 / count;
		// the gap between two slices, as an angle at the middle of the ring: half of it is taken off each side
		final double halfGap = count < 2 ? 0.0 : Math.toDegrees(gap * 0.5f / mid);
		final int highlighted = this.menu.getHighlightedIndex();
		final Object family = getInheritedTextStyle(Theme.FONT_FAMILY_KEY, true);
		final String font = family instanceof final FontFamily fonts ? fonts.pick() : "";
		final int fontSize = Math.round(style.number("font-size", state, DEFAULT_FONT_SIZE));
		final float iconSide = Math.round(px(style.number("icon-size", state, DEFAULT_ICON_SIZE)));
		final float spacing = px(LABEL_SPACING);

		this.shapes.setColorBg(Color.NONE);
		this.shapes.setPos(middle);
		this.shapes.setThickness(outer - inner);
		for (int iii = 0; iii < count; iii++) {
			final RadialItem item = items.get(iii);
			final String colorKey = item.isDisabled() ? "slice-disabled-color"
					: iii == highlighted ? "slice-hover-color" : "slice-color";
			this.shapes.setColor(style.color(colorKey, state, Color.NONE));
			final double centerAngle = RadialMenu.itemAngle(iii, count);
			// compass degrees to the drawing's: counter-clockwise from the right
			final float from = (float) Math.toRadians(90.0 - (centerAngle + width * 0.5 - halfGap));
			final float to = (float) Math.toRadians(90.0 - (centerAngle - width * 0.5 + halfGap));
			this.shapes.circle(outer, from, to);
		}
		// a small mark on the outer edge of the slices that open a sub-ring
		this.shapes.setThickness(px(MARK_THICKNESS));
		this.shapes.setColor(style.color("sub-mark-color", state, Color.NONE));
		for (int iii = 0; iii < count; iii++) {
			if (!items.get(iii).hasChildren() || this.menu.getLevel() > 0) {
				continue;
			}
			final double centerAngle = RadialMenu.itemAngle(iii, count);
			final double half = Math.max(width * 0.2, 1.0);
			final float from = (float) Math.toRadians(90.0 - (centerAngle + half));
			final float to = (float) Math.toRadians(90.0 - (centerAngle - half));
			this.shapes.circle(outer - px(3.0f), from, to);
		}
		// the dead zone: a disc with the item under the pointer
		this.shapes.setThickness(inner - gap * 0.5f);
		this.shapes.setColor(style.color("center-color", state, Color.NONE));
		this.shapes.circle(inner - gap * 0.5f);
		this.shapes.flush();

		// the content of each slice: the icon, the label under it
		this.texts.setFont(font, fontSize);
		for (int iii = 0; iii < count; iii++) {
			final RadialItem item = items.get(iii);
			final boolean disabled = item.isDisabled();
			final String colorKey = disabled ? "label-disabled-color" : iii == highlighted ? "label-hover-color" : "label-color";
			final Color color = style.color(colorKey, state, Color.BLACK);
			final double theta = Math.toRadians(RadialMenu.itemAngle(iii, count));
			final float centerX = middle.x() + mid * (float) Math.sin(theta);
			final float centerY = middle.y() + mid * (float) Math.cos(theta);
			final String text = this.menu.labelOf(item);
			final Vector2f textSize = this.texts.calculateSize(text);
			final boolean hasIcon = item.getIcon() != null || item.getIconUri() != null;
			final float block = hasIcon ? iconSide + spacing + textSize.y() : textSize.y();
			float top = centerY + block * 0.5f;
			if (hasIcon) {
				printIcon(iii, item, color, new Vector2f(centerX - iconSide * 0.5f, top - iconSide), iconSide);
				top -= iconSide + spacing;
			}
			this.texts.setColor(color);
			this.texts.setPos(new Vector2f(centerX - textSize.x() * 0.5f, top - textSize.y()));
			this.texts.print(text);
		}
		// the dead zone: the item under the pointer (or the level), then what a click there does
		final String title = this.menu.centerTitle();
		final String hint = this.menu.centerHint();
		final int centerSize = Math.round(style.number("center-font-size", state, DEFAULT_CENTER_FONT_SIZE));
		final int hintSize = Math.round(style.number("hint-font-size", state, DEFAULT_HINT_FONT_SIZE));
		this.hints.setFont(font, hintSize);
		final Vector2f hintBox = this.hints.calculateSize(hint);
		this.titles.setFont(font, centerSize);
		final Vector2f titleBox = title.isEmpty() ? Vector2f.ZERO : this.titles.calculateSize(title);
		final float both = titleBox.y() + (title.isEmpty() ? 0.0f : spacing) + hintBox.y();
		float line = middle.y() + both * 0.5f;
		if (!title.isEmpty()) {
			this.titles.setColor(style.color("center-label-color", state, Color.BLACK));
			this.titles.setPos(new Vector2f(middle.x() - titleBox.x() * 0.5f, line - titleBox.y()));
			this.titles.print(title);
			line -= titleBox.y() + spacing;
		}
		this.hints.setColor(style.color("hint-color", state, Color.BLACK));
		this.hints.setPos(new Vector2f(middle.x() - hintBox.x() * 0.5f, line - hintBox.y()));
		this.hints.print(hint);
		this.texts.flush();
		this.titles.flush();
		this.hints.flush();
	}

	/** Print the icon of an item, tinted with the color of its label. */
	private void printIcon(final int index, final RadialItem item, final Color tint, final Vector2f pos, final float side) {
		while (this.icons.size() <= index) {
			this.icons.add(new CompositingSVG());
		}
		final Uri source = item.getIconUri() != null ? item.getIconUri() : ThemeManager.iconUri(item.getIcon());
		if (source == null) {
			return;
		}
		final String key = source.toString();
		String data = this.svgCache.get(key);
		if (data == null) {
			data = Uri.getAllDataString(source);
			if (data == null) {
				return;
			}
			this.svgCache.put(key, data);
		}
		final CompositingSVG icon = this.icons.get(index);
		final Vector2f iconSize = new Vector2f(side, side);
		final Vector2i renderSize = iconSize.toVector2i();
		icon.setSource(SvgTint.apply(data, tint, Color.NONE), renderSize);
		icon.setPos(pos);
		icon.print(iconSize);
		icon.flush();
	}
}
