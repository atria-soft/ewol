package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.gale.context.Cursor;

/**
 * Avatars side by side, each one lying under the end of the previous one (the first is on top). With {@link #setMax(int)} the first ones are
 * shown and a "+N" avatar stands for the others; its tooltip lists their names.
 * <pre>{@code
 * AvatarGroup.of(Avatar.of("Ada Lovelace"), Avatar.of("Grace Hopper"), Avatar.of("Alan Turing")).max(2);
 * }</pre>
 *
 * <p>The group owns the size of its avatars ({@link #setVariant(AvatarSize)}) and a ring around each one, in the
 * color of the surface, that separates them. Theme ({@code AvatarGroup} style): {@code overlap} (how much an avatar
 * lies over the previous one), {@code ring-width}, {@code ring-color}; the "+N" avatar is the {@code Avatar.more}
 * style of the size.</p>
 */
public final class AvatarGroup extends CompoundWidget {
	private static final float DEFAULT_OVERLAP = 6.0f;
	private static final float DEFAULT_RING_WIDTH = 2.0f;

	private final OverlapRow row = new OverlapRow();
	private final List<Avatar> avatars = new ArrayList<>();
	private int max = 0;
	private AvatarSize avatarSize = AvatarSize.MEDIUM;
	private Avatar more = null;

	/** An empty group. */
	public AvatarGroup() {
		setPart(this.row);
		setFocusable(false);
		setTabStop(false);
		this.propertyStretch = false;
	}

	/**
	 * A group of avatars.
	 * @param avatars the avatars, in order
	 * @return a new AvatarGroup
	 */
	public static AvatarGroup of(final Avatar... avatars) {
		final AvatarGroup group = new AvatarGroup();
		for (final Avatar avatar : avatars) {
			group.add(avatar);
		}
		return group;
	}

	/**
	 * Add an avatar at the end.
	 * @param avatar the avatar (not null); the group sets its size
	 * @return this group
	 * @throws IllegalArgumentException for a null avatar
	 */
	public AvatarGroup add(final Avatar avatar) {
		if (avatar == null) {
			throw new IllegalArgumentException("AvatarGroup.add(null): give the avatar to add");
		}
		this.avatars.add(avatar);
		avatar.setVariant(this.avatarSize);
		rebuild();
		return this;
	}

	/** @return the avatars given, in order (the hidden ones too) */
	public List<Avatar> getAvatars() {
		return List.copyOf(this.avatars);
	}

	/** @return the largest number of avatars shown, 0 for no limit */
	public int getMax() {
		return this.max;
	}

	/**
	 * Limit the avatars shown: the first ones stay, a "+N" avatar stands for the others.
	 * @param max the number of avatars shown, 0 for all
	 */
	public void setMax(final int max) {
		this.max = Math.max(0, max);
		rebuild();
	}

	/**
	 * Fluent {@link #setMax(int)}.
	 * @param max the number of avatars shown, 0 for all
	 * @return this group
	 */
	public AvatarGroup max(final int max) {
		setMax(max);
		return this;
	}

	/** @return how many avatars the "+N" stands for, 0 when all are shown */
	public int getHiddenCount() {
		return this.max > 0 && this.avatars.size() > this.max ? this.avatars.size() - this.max : 0;
	}

	/** @return the "+N" avatar, null when all the avatars are shown */
	public Avatar getMoreAvatar() {
		return this.more;
	}

	/** @return the size of the avatars */
	public AvatarSize getVariant() {
		return this.avatarSize;
	}

	/**
	 * Choose the size of all the avatars.
	 * @param variant the size (null for {@link AvatarSize#MEDIUM})
	 */
	public void setVariant(final AvatarSize variant) {
		this.avatarSize = variant == null ? AvatarSize.MEDIUM : variant;
		for (final Avatar avatar : this.avatars) {
			avatar.setVariant(this.avatarSize);
		}
		rebuild();
	}

	/**
	 * Fluent {@link #setVariant(AvatarSize)}.
	 * @param variant the size
	 * @return this group
	 */
	public AvatarGroup variant(final AvatarSize variant) {
		setVariant(variant);
		return this;
	}

	/** The avatars shown, then the "+N" one when some are hidden. */
	private void rebuild() {
		this.row.clear();
		final int hidden = getHiddenCount();
		final int shown = this.avatars.size() - hidden;
		for (int iii = 0; iii < shown; iii++) {
			this.row.add(this.avatars.get(iii));
		}
		if (hidden > 0) {
			final List<String> names = new ArrayList<>();
			for (int iii = shown; iii < this.avatars.size(); iii++) {
				final Avatar avatar = this.avatars.get(iii);
				names.add(avatar.getName().isEmpty() ? avatar.getInitials() : avatar.getName());
			}
			if (this.more == null) {
				this.more = new Avatar();
				this.more.setMore(true);
			}
			this.more.setVariant(this.avatarSize);
			this.more.setInitials("+" + hidden);
			this.more.tooltip(String.join(", ", names));
			this.row.add(this.more);
		} else {
			this.more = null;
		}
		requestLayout();
	}

	@Override
	protected void measure() {
		final float overlap = px(getStyle().number("overlap", StyleState.NORMAL, DEFAULT_OVERLAP));
		this.row.setOverlap(overlap);
		final float ring = getStyle().number("ring-width", StyleState.NORMAL, DEFAULT_RING_WIDTH);
		final Color ringColor = getStyle().color("ring-color", StyleState.NORMAL);
		for (final Widget child : this.row.getChildren()) {
			if (child instanceof final Avatar avatar) {
				avatar.setBorderWidth(new Insets(ring));
				if (ringColor != null) {
					avatar.setBorderColor(ringColor);
				}
			}
		}
		super.measure();
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public AvatarGroup onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public AvatarGroup onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public AvatarGroup id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public AvatarGroup tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public AvatarGroup tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public AvatarGroup shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public AvatarGroup visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public AvatarGroup grow() {
		super.grow();
		return this;
	}

	@Override
	public AvatarGroup grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public AvatarGroup stretch() {
		super.stretch();
		return this;
	}

	@Override
	public AvatarGroup stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public AvatarGroup align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public AvatarGroup minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public AvatarGroup minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public AvatarGroup minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public AvatarGroup maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public AvatarGroup maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public AvatarGroup maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public AvatarGroup width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public AvatarGroup height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public AvatarGroup widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public AvatarGroup heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public AvatarGroup clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public AvatarGroup clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public AvatarGroup focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public AvatarGroup tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public AvatarGroup style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public AvatarGroup disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public AvatarGroup cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
