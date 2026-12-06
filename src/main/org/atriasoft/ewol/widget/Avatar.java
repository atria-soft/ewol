package org.atriasoft.ewol.widget;

import java.util.Locale;
import java.util.Objects;

import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.BackgroundImage;
import org.atriasoft.ewol.compositing.BackgroundImage.Length;
import org.atriasoft.ewol.compositing.BackgroundImage.Size;
import org.atriasoft.ewol.compositing.BackgroundImage.SizeKind;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.gale.context.Cursor;

/**
 * A person or a thing as a disc: a picture cropped to the circle, or the initials of a name on a color. The color
 * comes from the palette of the theme and is chosen from the name, so the same name always gets the same one.
 * <pre>{@code
 * Avatar.of("Ada Lovelace");                                   // "AL" on a color
 * Avatar.of("Ada Lovelace", new Uri("DATA", "ada.png"));       // the picture, on the color of the name
 * Avatar.of("Grace Hopper").variant(AvatarSize.LARGE).status(AvatarStatus.ONLINE);
 * }</pre>
 *
 * <p>The initials are the first letter of the first and of the last word of the name ({@link #initialsOf(String)}:
 * "Ada Lovelace" gives "AL", "Ada" gives "A"); {@link #setInitials(String)} gives other ones. With a picture the
 * initials are hidden. The size is a variant ({@link AvatarSize}: a style of the theme), the presence dot
 * {@link AvatarStatus} is a small disc at the bottom right.</p>
 *
 * <p>Theme ({@code Avatar}, {@code Avatar.small}, {@code Avatar.large}): {@code size} (the diameter), {@code font-size},
 * {@code text-color}, {@code color-0} to {@code color-5} (the colors the name chooses from), {@code background} (when
 * {@link #setColorByName(boolean)} is off), {@code status-size}, {@code ring-width} and {@code ring-color} (the ring
 * around the dot), {@code status-online}, {@code status-away}, {@code status-busy} and {@code status-offline}.</p>
 */
public final class Avatar extends AbstractBox {
	/** The number of {@code color-N} keys the name chooses from. */
	static final int COLOR_COUNT = 6;
	private static final float DEFAULT_SIZE = 40.0f;
	private static final float DEFAULT_STATUS_SIZE = 10.0f;
	private static final float DEFAULT_RING_WIDTH = 2.0f;

	private final Label label = new Label("");
	private final CompositingGC statusDraw = new CompositingGC();
	private String name = "";
	private String initials = "";
	private boolean customInitials = false;
	private Uri image = null;
	private boolean colorByName = true;
	private AvatarStatus status = AvatarStatus.NONE;
	private AvatarSize avatarSize = AvatarSize.MEDIUM;
	/** The "+N" of a group: the style of the size with ".more". */
	private boolean more = false;
	/** What the dot was drawn with, to draw it again only when one changes. */
	private Color drawnStatusColor = null;
	private Color drawnRingColor = null;
	private Vector2f drawnSize = null;
	private float drawnDiameter = -1.0f;
	private float drawnRingWidth = -1.0f;

	/** An avatar without name or picture. */
	public Avatar() {
		this.label.setAlign(Alignment.CENTER);
		setPart(this.label);
		setFocusable(false);
		setTabStop(false);
	}

	// ========================================================================
	// Content
	// ========================================================================

	/**
	 * The initials of a name: the first letter of the first and of the last word, in capitals.
	 * @param name the name, null for none
	 * @return the initials, empty for a name without letter
	 */
	public static String initialsOf(final String name) {
		if (name == null) {
			return "";
		}
		String first = "";
		String last = "";
		for (final String word : name.trim().split("\\s+")) {
			final int start = firstLetter(word);
			if (start < 0) {
				continue;
			}
			final String letter = new String(Character.toChars(word.codePointAt(start))).toUpperCase(Locale.ROOT);
			if (first.isEmpty()) {
				first = letter;
			} else {
				last = letter;
			}
		}
		return first + last;
	}

	private static int firstLetter(final String word) {
		for (int iii = 0; iii < word.length(); iii = word.offsetByCodePoints(iii, 1)) {
			if (Character.isLetterOrDigit(word.codePointAt(iii))) {
				return iii;
			}
		}
		return -1;
	}

	/** @return the name, empty for none */
	public String getName() {
		return this.name;
	}

	/**
	 * Set the name: the initials follow (unless {@link #setInitials(String)} gave others) and so does the color.
	 * @param name the name, null for none
	 */
	public void setName(final String name) {
		this.name = name == null ? "" : name;
		if (!this.customInitials) {
			this.initials = initialsOf(this.name);
		}
		showText();
		requestRedraw();
	}

	/**
	 * Fluent {@link #setName(String)}.
	 * @param name the name
	 * @return this avatar
	 */
	public Avatar name(final String name) {
		setName(name);
		return this;
	}

	/** @return the initials shown when there is no picture */
	public String getInitials() {
		return this.initials;
	}

	/**
	 * Give other initials than the ones of the name (an abbreviation, an emoji, a symbol).
	 * @param initials the text, null to take the ones of the name again
	 */
	public void setInitials(final String initials) {
		this.customInitials = initials != null;
		this.initials = initials == null ? initialsOf(this.name) : initials;
		showText();
	}

	/**
	 * Fluent {@link #setInitials(String)}.
	 * @param initials the text
	 * @return this avatar
	 */
	public Avatar initials(final String initials) {
		setInitials(initials);
		return this;
	}

	/** @return the picture, null for none */
	public Uri getImage() {
		return this.image;
	}

	/**
	 * Show a picture, cropped to the circle (it covers the disc, its middle shown).
	 * @param image the picture, null to show the initials
	 */
	public void setImage(final Uri image) {
		this.image = image;
		showText();
		requestRedraw();
	}

	/**
	 * Fluent {@link #setImage(Uri)}.
	 * @param image the picture
	 * @return this avatar
	 */
	public Avatar image(final Uri image) {
		setImage(image);
		return this;
	}

	private void showText() {
		this.label.setText(this.initials);
		this.label.setVisible(this.image == null);
	}

	/** @return whether the color is chosen from the name (true by default) */
	public boolean isColorByName() {
		return this.colorByName;
	}

	/**
	 * Choose the color from the name (the same name always gets the same one), or take the {@code background} of the
	 * style.
	 * @param colorByName true to choose from the name
	 */
	public void setColorByName(final boolean colorByName) {
		this.colorByName = colorByName;
		requestRedraw();
	}

	/**
	 * Fluent {@link #setColorByName(boolean)}.
	 * @param colorByName true to choose from the name
	 * @return this avatar
	 */
	public Avatar colorByName(final boolean colorByName) {
		setColorByName(colorByName);
		return this;
	}

	/**
	 * @param name a name
	 * @return the index (0 to 5) of the {@code color-N} key the name gets: the same for the same name, whatever the
	 *         case and the spaces around
	 */
	public static int colorIndexOf(final String name) {
		return Math.floorMod(name == null ? 0 : name.trim().toLowerCase(Locale.ROOT).hashCode(), COLOR_COUNT);
	}

	/** @return the index of the {@code color-N} key this avatar takes (0 for an avatar without name) */
	public int getColorIndex() {
		return colorIndexOf(this.name);
	}

	@Override
	public Color getBackground() {
		// the color the application set wins; the "+N" avatar of a group takes its style's background
		if (!isBackgroundSet() && !this.more && this.colorByName && this.image == null && !this.name.isEmpty()) {
			final Color chosen = getStyle().color("color-" + getColorIndex(), getStyleState());
			if (chosen != null) {
				return chosen;
			}
		}
		return super.getBackground();
	}

	@Override
	protected BackgroundImage getBackgroundImage() {
		if (this.image == null) {
			return super.getBackgroundImage();
		}
		final Length middle = new Length(50.0f, true);
		return new BackgroundImage(this.image, false, new Size(SizeKind.COVER, null, null), Boolean.FALSE, Boolean.FALSE,
				middle, middle);
	}

	// ========================================================================
	// Size and presence
	// ========================================================================

	/** @return the size variant */
	public AvatarSize getVariant() {
		return this.avatarSize;
	}

	/**
	 * Choose the size.
	 * @param variant the size (null for {@link AvatarSize#MEDIUM})
	 */
	public void setVariant(final AvatarSize variant) {
		this.avatarSize = variant == null ? AvatarSize.MEDIUM : variant;
		applyStyleName();
	}

	private void applyStyleName() {
		setStyleName(this.more ? this.avatarSize.styleName() + ".more" : this.avatarSize.styleName());
	}

	/** The "+N" avatar of an {@link AvatarGroup}: the quiet style of its size ({@code Avatar.more}). */
	void setMore(final boolean more) {
		this.more = more;
		applyStyleName();
	}

	/**
	 * Fluent {@link #setVariant(AvatarSize)}.
	 * @param variant the size
	 * @return this avatar
	 */
	public Avatar variant(final AvatarSize variant) {
		setVariant(variant);
		return this;
	}

	/** @return the presence dot */
	public AvatarStatus getStatus() {
		return this.status;
	}

	/**
	 * Show a presence dot at the bottom right, or none.
	 * @param status the dot (null for none)
	 */
	public void setStatus(final AvatarStatus status) {
		this.status = status == null ? AvatarStatus.NONE : status;
		requestRedraw();
	}

	/**
	 * Fluent {@link #setStatus(AvatarStatus)}.
	 * @param status the dot
	 * @return this avatar
	 */
	public Avatar status(final AvatarStatus status) {
		setStatus(status);
		return this;
	}

	@Override
	protected void measure() {
		final float diameter = getStyle().number("size", StyleState.NORMAL, DEFAULT_SIZE);
		setLeastInside(diameter, diameter);
		super.measure();
		// a disc: as wide as high, whatever the room (the padding of the theme is none)
		final float side = Math.max(this.minSize.x(), this.minSize.y());
		this.minSize = new Vector2f(side, side);
		this.maxSize = this.minSize;
	}

	// ========================================================================
	// The presence dot, over the disc
	// ========================================================================

	@Override
	protected void onRegenerateDisplay() {
		super.onRegenerateDisplay();
		final String key = this.status.colorKey();
		Color color = null;
		Color ring = null;
		float diameter = 0.0f;
		float ringWidth = 0.0f;
		if (key != null) {
			color = getStyle().color(key, StyleState.NORMAL);
			ring = getStyle().color("ring-color", StyleState.NORMAL);
			diameter = px(getStyle().number("status-size", StyleState.NORMAL, DEFAULT_STATUS_SIZE));
			ringWidth = px(getStyle().number("ring-width", StyleState.NORMAL, DEFAULT_RING_WIDTH));
		}
		if (Objects.equals(color, this.drawnStatusColor) && Objects.equals(ring, this.drawnRingColor) && diameter == this.drawnDiameter
				&& ringWidth == this.drawnRingWidth && this.size.equals(this.drawnSize)) {
			return;
		}
		this.drawnStatusColor = color;
		this.drawnRingColor = ring;
		this.drawnDiameter = diameter;
		this.drawnRingWidth = ringWidth;
		this.drawnSize = this.size;
		this.statusDraw.clear();
		if (color != null && diameter > 0.0f) {
			final Vector2f corner = new Vector2f(this.size.x() - diameter, 0.0f);
			this.statusDraw.setPaintFillColor(color);
			this.statusDraw.setPaintStrokeColor(ring == null ? Color.NONE : ring);
			this.statusDraw.addRectangle(corner, new Vector2f(diameter, diameter), new Insets(ring == null ? 0.0f : ringWidth),
					new BorderRadius(diameter / 2.0f));
		}
		this.statusDraw.flush();
	}

	@Override
	protected void onDraw() {
		super.onDraw();
		this.statusDraw.draw(true);
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * An avatar of a name: its initials on a color.
	 * @param name the name
	 * @return a new Avatar
	 */
	public static Avatar of(final String name) {
		final Avatar avatar = new Avatar();
		avatar.setName(name);
		return avatar;
	}

	/**
	 * An avatar with a picture, and a name: its color shows until the picture is, and the initials come back when
	 * the picture is taken away.
	 * @param name the name
	 * @param image the picture
	 * @return a new Avatar
	 */
	public static Avatar of(final String name, final Uri image) {
		final Avatar avatar = of(name);
		avatar.setImage(image);
		return avatar;
	}

	/**
	 * An avatar of a picture alone.
	 * @param image the picture
	 * @return a new Avatar
	 */
	public static Avatar of(final Uri image) {
		final Avatar avatar = new Avatar();
		avatar.setImage(image);
		return avatar;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public Avatar borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public Avatar borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public Avatar background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public Avatar transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public Avatar border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public Avatar cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public Avatar padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public Avatar padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public Avatar padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public Avatar margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public Avatar margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public Avatar margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public Avatar onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Avatar onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Avatar id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Avatar tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Avatar tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Avatar shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Avatar visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Avatar grow() {
		super.grow();
		return this;
	}

	@Override
	public Avatar grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Avatar stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Avatar stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Avatar align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Avatar minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Avatar minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Avatar minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Avatar maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Avatar maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Avatar maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Avatar width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Avatar height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Avatar widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Avatar heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Avatar clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Avatar clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Avatar focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Avatar tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Avatar style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Avatar disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Avatar cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
