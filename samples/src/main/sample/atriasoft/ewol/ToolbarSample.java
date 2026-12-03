package sample.atriasoft.ewol;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.Row;

/** The toolbar of icon buttons of {@link ThemeGallery}, shared with the {@link Showcase}. */
final class ToolbarSample {
	/** eMapFactory's toolbar colors, set by the application on its icon buttons. */
	private static final Color TOOLBAR_GREY = new Color(0.2f, 0.2f, 0.2f, 1.0f);
	private static final Color TOOLBAR_SELECTED = new Color(0.3f, 0.5f, 0.8f, 1.0f);

	/**
	 * Icon buttons like eMapFactory's toolbar: 30 x 30 around a 24 px icon
	 * (the compact style Button.icon), painted by the application; their icons
	 * stay readable on it. The last one keeps the theme's background.
	 */
	static LinearLayout create() {
		final Row bar = Row.create();
		final String[] icons = { "home", "edit", "search", "settings", "save" };
		for (int iii = 0; iii < icons.length; iii++) {
			final Button button = Button.icon(icons[iii], () -> {});
			((Icon) button.getSubWidget()).setPropertyIconSize(new Dimension2f(new Vector2f(24, 24)));
			button.setPropertyMaxSize(new Dimension2f(new Vector2f(30, 30)));
			if (iii < icons.length - 1) {
				button.setPropertyColor(iii == 1 ? ToolbarSample.TOOLBAR_SELECTED : ToolbarSample.TOOLBAR_GREY);
			}
			bar.add(button);
		}
		return bar.gap(3).expand(false, false).fill(false, false).gravity(Gravity.LEFT);
	}

	private ToolbarSample() {}
}
