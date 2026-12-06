package org.atriasoft.ewol.widget;

/** The presence dot of an {@link Avatar}: its color is a {@code status-*} key of the {@code Avatar} style. */
public enum AvatarStatus {
	/** No dot. */
	NONE(null),
	/** Connected ({@code status-online}). */
	ONLINE("status-online"),
	/** Away ({@code status-away}). */
	AWAY("status-away"),
	/** Busy, do not disturb ({@code status-busy}). */
	BUSY("status-busy"),
	/** Not connected ({@code status-offline}). */
	OFFLINE("status-offline");

	private final String colorKey;

	AvatarStatus(final String colorKey) {
		this.colorKey = colorKey;
	}

	/** The theme key of the color of the dot, null for none. */
	public String colorKey() {
		return this.colorKey;
	}
}
