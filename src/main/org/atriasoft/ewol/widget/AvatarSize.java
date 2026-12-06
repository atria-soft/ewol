package org.atriasoft.ewol.widget;

/** The sizes of an {@link Avatar}, each a style of the theme (the {@code size} and the {@code font-size} change). */
public enum AvatarSize {
	/** A small disc, for a dense list or a group ("Avatar.small"). */
	SMALL("Avatar.small"),
	/** The usual disc ("Avatar"). */
	MEDIUM("Avatar"),
	/** A large disc, for a profile ("Avatar.large"). */
	LARGE("Avatar.large");

	private final String styleName;

	AvatarSize(final String styleName) {
		this.styleName = styleName;
	}

	/** The theme style of the size. */
	public String styleName() {
		return this.styleName;
	}
}
