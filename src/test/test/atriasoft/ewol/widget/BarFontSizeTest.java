/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.TabView;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.menu.Menu;
import org.atriasoft.ewol.widget.menu.MenuBar;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The size of the text of a tab and of a menu title is the font-size of their style, not a size in the code. */
class BarFontSizeTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		ThemeManager.set(Theme.LIGHT);
		HeadlessUi.reset();
	}

	private static Label label(final HeadlessUi ui, final String text) {
		return ui.find(Label.class, (final Label label) -> text.equals(label.getText()));
	}

	@Test
	void theStockThemesGiveTwelveToTheTabsAndTheMenuTitles() {
		for (final String theme : new String[] { Theme.LIGHT, Theme.DARK }) {
			ThemeManager.set(theme);
			assertEquals(12.0f, ThemeManager.style(TabView.TAB_STYLE).number("font-size", StyleState.NORMAL, 0.0f));
			assertEquals(12.0f, ThemeManager.style("MenuBar.button").number("font-size", StyleState.NORMAL, 0.0f));
		}
	}

	@Test
	void theLabelsOfTheTabsAndOfTheMenuTitlesTakeTheSizeOfTheirStyle() {
		final TabView tabs = TabView.create().tab("Plain", Label.create("Plain page"))
				.tab("Closable", Label.create("Closable page")).tabClosable(1, true);
		final MenuBar bar = MenuBar.create().menu("File", () -> Menu.create().item("New", () -> {}));
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Bars").size(500, 300).content(Column.of(bar, tabs)));
		for (final String text : new String[] { "Plain", "Closable", "File" }) {
			final Label label = label(ui, text);
			assertEquals(0.0f, label.getFontSize(), text + ": no size set in the code");
			assertEquals(12.0f, label.getEffectiveFontSize(), text + ": the size of the style");
		}
	}
}
