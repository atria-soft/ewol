/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import org.atriasoft.etk.Color;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.Unset;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.ewol.compositing.CompositingSVG;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Icon widget that displays SVG icons with customizable fill and background colors.
 *
 * The colors are applied by replacing reference colors in the SVG:
 * - Black colors (#000, #000000, black) are replaced with fillColor
 * - White colors (#FFF, #FFFFFF, white) are replaced with backgroundColor
 *
 * Example usage:
 * <pre>
 * Icon.create("Home")
 *     .fill(Color.RED)
 *     .background(Color.TRANSPARENT)
 *     .iconSize(32)
 *     .onPressed(() -> navigateHome());
 * </pre>
 */
public class Icon extends Widget {
	private static final Logger LOGGER = LoggerFactory.getLogger(Icon.class);
	
	/** Compositing for SVG rendering */
	private final CompositingSVG compositing = new CompositingSVG();
	
	/** Source URI of the icon SVG */
	private Uri propertySource = null;
	
	/** Icon name (simple name like "Home", "Search", etc.) */
	private String propertyIcon = null;
	
	/** Fill color (replaces black colors in SVG); Unset: the text color around the icon (theme). */
	private Color propertyFillColor = Unset.COLOR;

	/** The fill color {@link #cachedColoredSvgData} was made with. */
	private Color coloredWith = null;
	
	/** Background color (replaces white colors in SVG) */
	private Color propertyBackgroundColor = Color.BLACK;
	
	/** Icon display size */
	/** The side of the icon, in logical pixels. */
	private float propertyIconSize = 24.0f;
	
	/** Cached SVG data */
	private String cachedSvgData = null;
	
	/** Cached colored SVG data */
	private String cachedColoredSvgData = null;
	
	/** The user clicked the icon. */
	public static final WidgetEvent<Void> CLICK = WidgetEvent.of(Icon.class, "CLICK");

	
	/**
	 * Default constructor.
	 */
	public Icon() {
		setMouseLimit(1);
	}
	
	// ========================================================================
	// Property accessors
	// ========================================================================
	
	@JsonProperty("src")
	@JacksonXmlProperty(isAttribute = true, localName = "src")
	public Uri getSource() {
		return this.propertySource;
	}
	
	public void setSource(final Uri source) {
		if (this.propertySource != null && this.propertySource.equals(source)) {
			return;
		}
		this.propertySource = source;
		this.propertyIcon = null; // Clear icon name when setting source directly
		this.cachedSvgData = null;
		this.cachedColoredSvgData = null;
		markToRedraw();
		requestUpdateSize();
	}
	
	@JsonProperty("icon")
	@JacksonXmlProperty(isAttribute = true, localName = "icon")
	public String getIcon() {
		return this.propertyIcon;
	}
	
	public void setIcon(final String iconName) {
		if (this.propertyIcon != null && this.propertyIcon.equals(iconName)) {
			return;
		}
		this.propertyIcon = iconName;
		if (iconName != null && !iconName.isEmpty()) {
			this.propertySource = new Uri("THEME", "icon/" + iconName + ".svg", "ewol");
		} else {
			this.propertySource = null;
		}
		this.cachedSvgData = null;
		this.cachedColoredSvgData = null;
		markToRedraw();
		requestUpdateSize();
	}
	
	@JsonProperty("fill-color")
	@JacksonXmlProperty(isAttribute = true, localName = "fill-color")
	public Color getTint() {
		if (Unset.isSet(this.propertyFillColor)) {
			return this.propertyFillColor;
		}
		// Like CSS currentColor: the icon of a primary button is drawn in its text color.
		return getInheritedTextColor();
	}

	/**
	 * Set the fill color (it replaces black in the SVG); it wins over the theme.
	 * @param color the color, null to take the text color around the icon again
	 */
	public void setTint(final Color color) {
		final Color next = color == null ? Unset.COLOR : color;
		if (this.propertyFillColor == next) {
			return;
		}
		this.propertyFillColor = next;
		this.cachedColoredSvgData = null;
		markToRedraw();
	}
	
	@JsonProperty("background-color")
	@JacksonXmlProperty(isAttribute = true, localName = "background-color")
	public Color getSecondaryTint() {
		return this.propertyBackgroundColor;
	}
	
	/**
	 * Set the color of the second part of the icon (its background, in the two-color icons).
	 * @param color the color ({@link Color#NONE} for none)
	 * @throws IllegalArgumentException for a null color
	 */
	public void setSecondaryTint(final Color color) {
		if (color == null) {
			throw new IllegalArgumentException("Icon.setSecondaryTint(null): give a color (Color.NONE for none)");
		}
		if (this.propertyBackgroundColor.equals(color)) {
			return;
		}
		this.propertyBackgroundColor = color;
		this.cachedColoredSvgData = null;
		markToRedraw();
	}
	
	@JsonProperty("icon-size")
	@JacksonXmlProperty(isAttribute = true, localName = "icon-size")
	public float getIconSize() {
		return this.propertyIconSize;
	}

	/**
	 * Set the side of the icon (it is square), in logical pixels.
	 * @param size the side, 24 by default
	 */
	public void setIconSize(final float size) {
		if (this.propertyIconSize == size) {
			return;
		}
		this.propertyIconSize = size;
		markToRedraw();
		requestUpdateSize();
	}
	
	// ========================================================================
	// Color replacement
	// ========================================================================

	/**
	 * Regex matching color attribute values that are black or white.
	 * Captures: attribute name (group 1), color value (group 2).
	 * Handles: fill="black", stroke="#000000", fill="#FFF", etc.
	 */
	private static final Pattern COLOR_ATTR_PATTERN = Pattern.compile(
			"((?:fill|stroke|stop-color|flood-color|lighting-color)\\s*[=:]\\s*[\"']?)"
			+ "(#000(?:000)?|#fff(?:fff)?|black|white)",
			Pattern.CASE_INSENSITIVE);

	/**
	 * Apply fill and background colors to SVG data using string replacement.
	 * - Black colors (#000, #000000, black) are replaced with fillColor
	 * - White colors (#FFF, #FFFFFF, white) are replaced with backgroundColor
	 * @param svgData Original SVG data
	 * @return SVG data with colors applied, or null if input is null
	 */
	private String applyColors(final String svgData, final Color fill) {
		if (svgData == null) {
			return null;
		}
		final String fillHex = colorToHex(fill);
		final String backgroundHex = colorToHex(this.propertyBackgroundColor);

		final Matcher matcher = COLOR_ATTR_PATTERN.matcher(svgData);
		final StringBuilder result = new StringBuilder();
		while (matcher.find()) {
			final String colorValue = matcher.group(2).toLowerCase();
			final String replacement;
			if ("#000".equals(colorValue) || "#000000".equals(colorValue) || "black".equals(colorValue)) {
				replacement = matcher.group(1) + fillHex;
			} else {
				replacement = matcher.group(1) + backgroundHex;
			}
			matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
		}
		matcher.appendTail(result);
		return result.toString();
	}

	/**
	 * Convert a Color to hexadecimal string.
	 * @param color Color to convert
	 * @return Hex string like "#RRGGBB"
	 */
	private String colorToHex(final Color color) {
		return String.format("#%02X%02X%02X", (int) (color.r() * 255), (int) (color.g() * 255),
				(int) (color.b() * 255));
	}
	
	// ========================================================================
	// Widget lifecycle
	// ========================================================================
	
	@Override
	public void calculateMinMaxSize() {
		final float side = Math.round(px(this.propertyIconSize));
		this.minSize = new Vector2f(side, side);
		this.maxSize = Vector2f.MAX_VALUE;
		LOGGER.trace("Icon min size = {}", this.minSize);
	}
	
	@Override
	public void onRegenerateDisplay() {
		if (!needRedraw()) {
			return;
		}
		
		this.compositing.clear();
		
		if (this.propertySource == null) {
			return;
		}
		
		// Load SVG data if not cached
		if (this.cachedSvgData == null) {
			this.cachedSvgData = Uri.getAllDataString(this.propertySource);
			this.cachedColoredSvgData = null;
		}
		
		if (this.cachedSvgData == null) {
			LOGGER.warn("Failed to load icon: {}", this.propertySource);
			return;
		}
		
		// Apply colors if not cached (the fill follows the theme and the state of the widgets around)
		final Color fill = getTint();
		if (this.cachedColoredSvgData == null || !fill.equals(this.coloredWith)) {
			this.cachedColoredSvgData = applyColors(this.cachedSvgData, fill);
			this.coloredWith = fill;
		}
		
		// Calculate position and size
		final float side = Math.round(px(this.propertyIconSize));
		final Vector2f iconSize = new Vector2f(side, side);
		final Vector2i renderSize = iconSize.toVector2i();

		// the icon keeps its size; it sits in the widget by the alignment (the icon's, else its parent's)
		final Vector2f delta = getContentAlign().offset(this.size.less(iconSize));
		
		this.compositing.setSource(this.cachedColoredSvgData, renderSize);
		this.compositing.setPos(delta);
		this.compositing.print(iconSize);
		this.compositing.flush();
	}
	
	@Override
	protected void onDraw() {
		this.compositing.draw(true);
	}
	
	@Override
	public boolean onEventInput(final EventInput event) {
		if (event.inputId() == 1 && event.status() == KeyStatus.pressSingle) {
			final Vector2f relPos = relativePosition(event.pos());
			// Check if click is inside widget bounds
			if (relPos.x() >= 0 && relPos.y() >= 0 && relPos.x() < this.size.x() && relPos.y() < this.size.y()) {
				emit(CLICK);
				return true;
			}
		}
		return false;
	}
	
	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================
	
	/**
	 * Create a new Icon from the theme/icon/ directory.
	 * @param iconName Name of the icon (without .svg extension)
	 * @return A new Icon instance
	 */
	public static Icon create(final String iconName) {
		final Icon icon = new Icon();
		icon.setSource(new Uri("THEME", "icon/" + iconName + ".svg", "ewol"));
		return icon;
	}
	
	/**
	 * Create a new Icon from a custom URI.
	 * @param source URI of the SVG icon
	 * @return A new Icon instance
	 */
	public static Icon create(final Uri source) {
		final Icon icon = new Icon();
		icon.setSource(source);
		return icon;
	}
	
	/**
	 * Set the icon by name (from theme/icon/).
	 * @param iconName Name of the icon
	 * @return This icon for chaining
	 */
	public Icon icon(final String iconName) {
		setSource(new Uri("THEME", "icon/" + iconName + ".svg", "ewol"));
		return this;
	}
	
	/**
	 * Set the icon source URI.
	 * @param source URI of the SVG icon
	 * @return This icon for chaining
	 */
	public Icon source(final Uri source) {
		setSource(source);
		return this;
	}
	
	/**
	 * Set the fill color.
	 * @param color Fill color
	 * @return This icon for chaining
	 */
	public Icon tint(final Color color) {
		setTint(color);
		return this;
	}
	
	/**
	 * Set the background color.
	 * @param color Background color
	 * @return This icon for chaining
	 */
	public Icon secondaryTint(final Color color) {
		setSecondaryTint(color);
		return this;
	}
	
	/**
	 * Set both fill and background colors.
	 * @param fillColor Fill color
	 * @param backgroundColor Background color
	 * @return This icon for chaining
	 */
	public Icon color(final Color fillColor, final Color backgroundColor) {
		setTint(fillColor);
		setSecondaryTint(backgroundColor);
		return this;
	}
	
	/**
	 * Set the icon display size.
	 * @param size Icon size
	 * @return This icon for chaining
	 */
	public Icon iconSize(final float size) {
		setIconSize(size);
		return this;
	}
	
	/**
	 * Add a listener of {@link #CLICK}, called for each click. It lives as long as the widget, with nothing
	 * to keep; {@code subscribe(CLICK, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public Icon onClick(final Runnable listener) {
		subscribe(CLICK, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public Icon onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Icon onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Icon tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Icon tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Icon shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Icon visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Icon grow() {
		super.grow();
		return this;
	}

	@Override
	public Icon grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Icon stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Icon stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Icon align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Icon minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Icon minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Icon minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Icon maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Icon maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Icon maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Icon width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Icon height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Icon widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Icon heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Icon clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Icon clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Icon focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Icon tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Icon style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Icon disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}
	// END fluent overrides
}
