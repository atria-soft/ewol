package org.atriasoft.ewol.widget.menu;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.CompositingSVG;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.compositing.SvgTint;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.EventShortCut;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.internal.TranslatedText;
import org.atriasoft.ewol.internal.Uris;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A menu item widget with optional icon, text label, and shortcut key badges.
 *
 * <p>Layout: {@code [icon 16x16 | text (expand) | shortcut badges]}</p>
 *
 * <p>Supports enabled/disabled state and hover highlighting.</p>
 */
public final class MenuItem extends Widget {
	private static final Logger LOGGER = LoggerFactory.getLogger(MenuItem.class);

	// Dimensions
	private static final float ITEM_HEIGHT = 28.0f;
	private static final float ICON_SIZE = 16.0f;
	private static final float ICON_MARGIN_RIGHT = 8.0f;
	private static final float BADGE_MARGIN_LEFT = 16.0f;
	private static final float BADGE_GAP = 3.0f;
	private static final float BADGE_PADDING_H = 4.0f;
	private static final float BADGE_PADDING_V = 2.0f;
	private static final float BADGE_CORNER_RADIUS = 3.0f;
	private static final float HORIZONTAL_PADDING = 10.0f;
	private static final int FONT_SIZE = 12;
	private static final int BADGE_FONT_SIZE = 11;
	/** The value of {@code shortcut-style} that writes the shortcut as text. */
	private static final String SHORTCUT_TEXT = "text";

	// Colors
	// Colors: the theme's "MenuItem" style (background, text-color, badge-background,
	// badge-border-color, badge-text-color; hover and disabled states)

	// Signal
	/** The user chose the item (click, Enter, its shortcut). */
	public static final WidgetEvent<Void> CLICK = WidgetEvent.of(MenuItem.class, "CLICK");

	// State
	private boolean hovered = false;

	private boolean reserveIconSpace = false;
	private final TranslatedText text = new TranslatedText();
	private String iconName = null;
	/** The SVG of the icon, drawn again when the scale changes. */
	private String iconSvg = null;
	/** The SVG of the icon with its black taken by the color of the text, and the color it was made for. */
	private String iconTinted = null;
	private Color iconTintedWith = null;
	/** The file the icon's name gave in the theme it was read with. */
	private Uri iconSource = null;
	private String shortcut = null;
	private List<String> shortcutTokens = Collections.emptyList();

	// Drawing
	private final CompositingGC backgroundDraw = new CompositingGC();
	private final CompositingText textDraw = new CompositingText();
	private final CompositingGC badgeDraw = new CompositingGC();
	private final CompositingText badgeTextDraw = new CompositingText();
	private CompositingSVG iconDraw = null;

	public MenuItem() {
		setMaxClickCount(1);
	}

	// ========================================================================
	// Factory and fluent API
	// ========================================================================

	/**
	 * Create a menu item with text.
	 * @param text the label text
	 * @return a new MenuItem
	 */
	public static MenuItem create(final String text) {
		final MenuItem item = new MenuItem();
		item.text.set(text);
		return item;
	}

	/**
	 * Set the icon name (loads from THEME/icon/).
	 * @param iconName icon name without .svg extension, or null
	 * @return this item for chaining
	 */
	public MenuItem icon(final String iconName) {
		this.iconName = iconName;
		// The previous icon is drawn by this item only: its texture goes now.
		if (this.iconDraw != null) {
			this.iconDraw.release();
		}
		if (iconName != null && !iconName.isEmpty()) {
			this.iconDraw = new CompositingSVG();
			loadIcon(ThemeManager.iconUri(iconName));
		} else {
			this.iconDraw = null;
			this.iconSvg = null;
			this.iconSource = null;
		}
		requestRedraw();
		requestLayout();
		return this;
	}

	/** Read the SVG of the icon and give it to its layer. */
	private void loadIcon(final Uri source) {
		this.iconSource = source;
		final String svgData = Uri.getAllDataString(source);
		this.iconSvg = svgData;
		this.iconTinted = null;
		this.iconTintedWith = null;
		if (svgData != null) {
			final int iconPx = iconSize();
			this.iconDraw.setSource(svgData, new Vector2i(iconPx, iconPx));
		}
	}

	/** The icon is a name of the theme's "icons" section: a new theme may give another file. */
	@Override
	protected void onThemeChange() {
		if (this.iconDraw == null || this.iconName == null || this.iconName.isEmpty()) {
			return;
		}
		final Uri source = ThemeManager.iconUri(this.iconName);
		if (!Uris.same(source, this.iconSource)) {
			loadIcon(source);
		}
	}

	/**
	 * Set the shortcut: the keys shown at the right of the item, that run it from anywhere in the window.
	 * @param shortcut the keys joined by {@code +}, e.g. "ctrl+s" (see {@link EventShortCut#parse(String, String)}),
	 *        null for none
	 * @return this item for chaining
	 * @throws IllegalArgumentException when the text is no shortcut (the message lists the keys there are)
	 */
	public MenuItem shortcut(final String shortcut) {
		if (shortcut != null) {
			EventShortCut.parseOrThrow("MenuItem.shortcut(\"" + shortcut + "\")", shortcut);
		}
		this.shortcut = shortcut;
		this.shortcutTokens = ShortcutFormatter.parse(shortcut);
		requestRedraw();
		requestLayout();
		return this;
	}

	/**
	 * Add a listener of {@link #CLICK}, called for each time the user chooses the item. It lives as long as the widget,
	 * with nothing to keep; {@code subscribe(CLICK, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public MenuItem onClick(final Runnable listener) {
		subscribe(CLICK, listener);
		return this;
	}

	/**
	 * Refused on a menu item: its shortcut runs the item from anywhere in the window, not while the item has the
	 * focus. Give the keys with {@link #shortcut(String)} and the action with {@link #onClick(Runnable)}.
	 * @throws IllegalArgumentException always, with the fix
	 */
	@Override
	public MenuItem shortcut(final String keys, final Runnable action) {
		throw new IllegalArgumentException("MenuItem.shortcut(\"" + keys + "\", action): a menu item runs its shortcut"
				+ " from the whole window; give the keys with shortcut(\"" + keys + "\") and the action with onClick(...)");
	}

	/** The shortcut given to {@link #shortcut(String)}, null for none. */
	String getShortcut() {
		return this.shortcut;
	}

	/**
	 * Whether its shortcut may run it: not disabled (itself or its parents).
	 */
	boolean isActivable() {
		return !isDisabled();
	}

	/** @return the text of the item */
	public String getText() {
		return this.text.source();
	}

	/**
	 * @return the text as the item shows it: {@link #getText()} with its {@code _T{key}} markers translated in the
	 *         language of the moment (the same text when there is none)
	 */
	public String getDisplayedText() {
		return this.text.get();
	}

	/**
	 * Change the text of the item.
	 * @param text the text (null: none)
	 */
	public void setText(final String text) {
		this.text.set(text);
		requestRedraw();
		requestLayout();
	}

	/**
	 * Fluent form of {@link #setText(String)}.
	 * @param text the text
	 * @return this item for chaining
	 */
	public MenuItem text(final String text) {
		setText(text);
		return this;
	}

	public boolean hasIcon() {
		return this.iconDraw != null;
	}

	/**
	 * Set whether this item should reserve space for an icon column,
	 * even if it has no icon itself. Used by Menu to align all items
	 * when at least one item in the menu has an icon.
	 * @param reserve true to reserve icon space
	 */
	public void setReserveIconSpace(final boolean reserve) {
		if (this.reserveIconSpace != reserve) {
			this.reserveIconSpace = reserve;
			requestRedraw();
			requestLayout();
		}
	}

	// ========================================================================
	// Hover state (used by Menu for manual hover routing)
	// ========================================================================

	public void setHovered(final boolean hovered) {
		if (this.hovered != hovered) {
			this.hovered = hovered;
			requestRedraw();
		}
	}

	/**
	 * Whether the item is the one shown hovered in its menu: the menu moves it with the pointer and with the arrows
	 * ({@link #setHovered(boolean)}), in place of the pointer tracking of the base widget. A disabled item
	 * ({@code disabled(true)}, or a disabled parent) is grayed and never shown hovered.
	 * @return true while the item is shown hovered
	 */
	@Override
	public boolean isHovered() {
		return this.hovered;
	}

	// ========================================================================
	// Layout
	// ========================================================================

	/** The icon's size in pixels of the screen (whole pixels: the SVG is drawn at that size). */
	private static int iconSize() {
		return Math.round(px(ICON_SIZE));
	}

	@Override
	protected void measure() {
		this.textDraw.setFontSize(FONT_SIZE);
		final Vector2f textSize = this.textDraw.calculateSize(this.text.get());

		float width = px(HORIZONTAL_PADDING);
		// Icon area (reserve space if this item has an icon, or if aligned with other items that do)
		if (this.iconDraw != null || this.reserveIconSpace) {
			width += iconSize() + px(ICON_MARGIN_RIGHT);
		}
		// Text
		width += textSize.x();
		// Badges
		if (!this.shortcutTokens.isEmpty()) {
			width += px(BADGE_MARGIN_LEFT);
			this.badgeTextDraw.setFontSize(BADGE_FONT_SIZE);
			if (isShortcutText()) {
				width += this.badgeTextDraw.calculateSize(shortcutText()).x();
			} else {
				for (final String token : this.shortcutTokens) {
					final Vector2f tokenSize = this.badgeTextDraw.calculateSize(token);
					final float badgeWidth = Math.max(px(18.0f), tokenSize.x() + px(BADGE_PADDING_H) * 2);
					width += badgeWidth + px(BADGE_GAP);
				}
				width -= px(BADGE_GAP);
			}
		}
		width += px(HORIZONTAL_PADDING);

		final float height = getItemHeight();
		this.minSize = new Vector2f(width, height);
		this.maxSize = new Vector2f(Float.MAX_VALUE, height);
	}

	/**
	 * The height of the item: the {@code height} of its style, else {@value #ITEM_HEIGHT}.
	 * @return the height in pixels of the screen
	 */
	private float getItemHeight() {
		return px(getStyle().number("height", StyleState.NORMAL, ITEM_HEIGHT));
	}

	/**
	 * Whether the shortcut is written as text ("Ctrl+S") rather than drawn as a key cap per key: the
	 * {@code shortcut-style} of the style, {@code "text"} or {@code "keys"} (the default).
	 * @return true for text
	 */
	private boolean isShortcutText() {
		return SHORTCUT_TEXT.equals(getStyle().text("shortcut-style", StyleState.NORMAL, "keys"));
	}

	/** @return the keys of the shortcut joined into one text ("Ctrl+Shift+Z") */
	private String shortcutText() {
		return String.join("+", this.shortcutTokens);
	}

	// ========================================================================
	// Event handling
	// ========================================================================

	/** Run the item as a click does (the keyboard of its menu, its shortcut): emit {@link #CLICK}. */
	void activate() {
		emit(CLICK);
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		final Vector2f relPos = relativePosition(event.pos());
		final boolean over = isInsideBounds(relPos);

		if (event.status() == KeyStatus.leave) {
			if (this.hovered) {
				this.hovered = false;
				requestRedraw();
			}
			return true;
		}

		if (event.inputId() == 0) {
			if (over && !this.hovered) {
				this.hovered = true;
				requestRedraw();
			} else if (!over && this.hovered) {
				this.hovered = false;
				requestRedraw();
			}
			return over;
		}

		if (event.inputId() == 1 && event.status() == KeyStatus.pressSingle && over) {
			if (!isDisabled()) {
				activate();
				return true;
			}
		}
		return false;
	}

	private boolean isInsideBounds(final Vector2f relPos) {
		return relPos.x() >= 0 && relPos.y() >= 0
				&& relPos.x() < this.size.x() && relPos.y() < this.size.y();
	}

	// ========================================================================
	// Rendering
	// ========================================================================

	@Override
	protected void onRegenerateDisplay() {
		// the language changed since the text was translated (as Label does): the item is measured again, with the new text
		if (this.text.refresh()) {
			requestRedraw();
			requestLayout();
		}
		if (!consumeRedraw()) {
			return;
		}
		this.backgroundDraw.clear();
		this.textDraw.clear();
		this.textDraw.reset();
		this.badgeDraw.clear();
		this.badgeTextDraw.clear();
		this.badgeTextDraw.reset();

		final Style style = getStyle();
		final int state = getStyleState();
		final Color fgColor = style.color("text-color", state, Color.BLACK);

		// 1. Hover background, rounded by the style's border-radius
		final Color background = style.color("background", state, Color.NONE);
		if (background.a() > 0.0f) {
			final float radius = Math.min(px(style.number("border-radius", state, 0.0f)), this.size.y() * 0.5f);
			this.backgroundDraw.setPaintFillColor(background);
			this.backgroundDraw.setPaintStrokeWidth(0);
			this.backgroundDraw.addRectangle(Vector2f.ZERO, this.size, new Vector2f(radius, radius));
		}
		this.backgroundDraw.flush();

		final float horizontalPadding = px(HORIZONTAL_PADDING);
		float xCursor = horizontalPadding;

		// 2. Icon (advance cursor if icon is present or space is reserved for alignment)
		if (this.iconDraw != null) {
			final int iconPx = iconSize();
			if (this.iconSvg != null) {
				// the black of the icon takes the color of the text (the disabled one for a disabled item), like Icon and CheckMark
				if (this.iconTinted == null || !fgColor.equals(this.iconTintedWith)) {
					this.iconTinted = SvgTint.apply(this.iconSvg, fgColor, null);
					this.iconTintedWith = fgColor;
				}
				// drawn again (and sharp) when the scale changed
				this.iconDraw.setSource(this.iconTinted, new Vector2i(iconPx, iconPx));
			}
			this.iconDraw.clear();
			final float iconY = (this.size.y() - iconPx) * 0.5f;
			this.iconDraw.setPos(new Vector2f(xCursor, iconY));
			this.iconDraw.print(new Vector2f(iconPx, iconPx));
			this.iconDraw.flush();
		}
		if (this.iconDraw != null || this.reserveIconSpace) {
			xCursor += iconSize() + px(ICON_MARGIN_RIGHT);
		}

		// 3. Text
		this.textDraw.setFontSize(FONT_SIZE);
		this.textDraw.setColor(fgColor);
		final float textHeight = this.textDraw.getHeight();
		final float textY = (this.size.y() - textHeight) * 0.5f;
		this.textDraw.setPos(new Vector2f(xCursor, textY));
		this.textDraw.print(this.text.current());
		this.textDraw.flush();

		// 4. Shortcut (right-aligned): text, or a key cap per key
		if (!this.shortcutTokens.isEmpty() && isShortcutText()) {
			this.badgeTextDraw.setFontSize(BADGE_FONT_SIZE);
			final String shortcutText = shortcutText();
			final Vector2f shortcutSize = this.badgeTextDraw.calculateSize(shortcutText);
			this.badgeTextDraw.setColor(style.color("badge-text-color", state, fgColor));
			// on the baseline of the label: both texts are centered on the same line
			this.badgeTextDraw.setPos(new Vector2f(this.size.x() - horizontalPadding - shortcutSize.x(),
					(this.size.y() - this.badgeTextDraw.getHeight()) * 0.5f));
			this.badgeTextDraw.print(shortcutText);
			this.badgeTextDraw.flush();
			this.badgeDraw.flush();
		} else if (!this.shortcutTokens.isEmpty()) {
			this.badgeTextDraw.setFontSize(BADGE_FONT_SIZE);
			final Color badgeFg = style.color("badge-text-color", state, fgColor);
			final Color badgeBg = style.color("badge-background", state, Color.NONE);
			final Color badgeBorder = style.color("badge-border-color", state, fgColor);

			// Calculate total width of all badges
			float totalBadgesWidth = 0;
			final List<Float> badgeWidths = new ArrayList<>();
			for (final String token : this.shortcutTokens) {
				final Vector2f tokenSize = this.badgeTextDraw.calculateSize(token);
				final float badgeWidth = Math.max(px(18.0f), tokenSize.x() + px(BADGE_PADDING_H) * 2);
				badgeWidths.add(badgeWidth);
				totalBadgesWidth += badgeWidth + px(BADGE_GAP);
			}
			totalBadgesWidth -= px(BADGE_GAP);

			float badgeX = this.size.x() - horizontalPadding - totalBadgesWidth;
			for (int i = 0; i < this.shortcutTokens.size(); i++) {
				final String token = this.shortcutTokens.get(i);
				final float badgeWidth = badgeWidths.get(i);
				final Vector2f tokenSize = this.badgeTextDraw.calculateSize(token);
				final float badgeHeight = tokenSize.y() + px(BADGE_PADDING_V) * 2;
				final float badgeY = (this.size.y() - badgeHeight) * 0.5f;

				// Badge background
				this.badgeDraw.setPaintFillColor(badgeBg);
				this.badgeDraw.setPaintStrokeColor(badgeBorder);
				this.badgeDraw.setPaintStrokeWidth(px(1.0f));
				this.badgeDraw.addRectangle(
						new Vector2f(badgeX, badgeY),
						new Vector2f(badgeWidth, badgeHeight),
						new Vector2f(px(BADGE_CORNER_RADIUS), px(BADGE_CORNER_RADIUS)));

				// Badge text (centered in badge)
				final float textXInBadge = badgeX + (badgeWidth - tokenSize.x()) * 0.5f;
				final float textYInBadge = badgeY + px(BADGE_PADDING_V);
				this.badgeTextDraw.setColor(badgeFg);
				this.badgeTextDraw.setPos(new Vector2f(textXInBadge, textYInBadge));
				this.badgeTextDraw.print(token);

				badgeX += badgeWidth + px(BADGE_GAP);
			}
			this.badgeDraw.flush();
			this.badgeTextDraw.flush();
		}
	}

	@Override
	protected void onDraw() {
		this.backgroundDraw.draw(true);
		if (this.iconDraw != null) {
			this.iconDraw.draw(true);
		}
		this.textDraw.draw(true);
		this.badgeDraw.draw(true);
		this.badgeTextDraw.draw(true);
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public MenuItem onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public MenuItem onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public MenuItem id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public MenuItem tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public MenuItem tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public MenuItem visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public MenuItem grow() {
		super.grow();
		return this;
	}

	@Override
	public MenuItem grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public MenuItem stretch() {
		super.stretch();
		return this;
	}

	@Override
	public MenuItem stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public MenuItem align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public MenuItem minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public MenuItem minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public MenuItem minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public MenuItem maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public MenuItem maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public MenuItem maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public MenuItem width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public MenuItem height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public MenuItem widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public MenuItem heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public MenuItem clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public MenuItem clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public MenuItem focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public MenuItem tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public MenuItem style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public MenuItem disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public MenuItem cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
