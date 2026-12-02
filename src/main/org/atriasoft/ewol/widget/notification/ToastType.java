package org.atriasoft.ewol.widget.notification;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;

/**
 * Type of toast notification. Its colors come from the theme (styles "Toast.info",
 * "Toast.warning", "Toast.error": background, border-color, text-color); the colors
 * given here are used when the theme has none.
 */
public enum ToastType {
	INFO(
		new Color(0x21 / 255f, 0x96 / 255f, 0xF3 / 255f, 1f),
		Color.WHITE,
		new Color(0x19 / 255f, 0x76 / 255f, 0xD2 / 255f, 1f)
	),
	WARNING(
		new Color(0xFF / 255f, 0x98 / 255f, 0x00 / 255f, 1f),
		Color.WHITE,
		new Color(0xF5 / 255f, 0x7C / 255f, 0x00 / 255f, 1f)
	),
	ERROR(
		new Color(0xF4 / 255f, 0x43 / 255f, 0x36 / 255f, 1f),
		Color.WHITE,
		new Color(0xD3 / 255f, 0x2F / 255f, 0x2F / 255f, 1f)
	);

	private final Color backgroundColor;
	private final Color textColor;
	private final Color borderColor;

	ToastType(final Color backgroundColor, final Color textColor, final Color borderColor) {
		this.backgroundColor = backgroundColor;
		this.textColor = textColor;
		this.borderColor = borderColor;
	}

	/**
	 * @return the name of the theme style of this type ("Toast.info"...)
	 */
	public String styleName() {
		return "Toast." + name().toLowerCase();
	}

	/**
	 * @return the name of the icon of this type, in theme/icon/ ("information", "alert", "alert-circle")
	 */
	public String iconName() {
		return switch (this) {
			case INFO -> "information";
			case WARNING -> "alert";
			case ERROR -> "alert-circle";
		};
	}

	/**
	 * @return the color that tells the type (the icon of the toast): the {@code accent-color} of its style,
	 *         else its border color
	 */
	public Color getAccentColor() {
		return ThemeManager.style(styleName()).color("accent-color", StyleState.NORMAL, getBorderColor());
	}

	public Color getBackgroundColor() {
		return ThemeManager.style(styleName()).color("background", StyleState.NORMAL, this.backgroundColor);
	}

	public Color getTextColor() {
		return ThemeManager.style(styleName()).color("text-color", StyleState.NORMAL, this.textColor);
	}

	public Color getBorderColor() {
		return ThemeManager.style(styleName()).color("border-color", StyleState.NORMAL, this.borderColor);
	}
}
