package test.atriasoft.ewol.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.resource.ResourceColorFile;
import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.Label;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * The current theme on widgets: what the application sets wins over the
 * theme, before and after a switch; the theme's values follow the switch.
 */
class ThemeManagerTest {

	/** A box that paints itself without the setter, like Dementia's CursorFrame. */
	private static final class PaintedBox extends Box {
		void paint(final Color color) {
			if (this.propertyColor.equals(color)) {
				return;
			}
			this.propertyColor = color;
			requestRedraw();
		}
	}

	/** An application class the theme does not know: it takes the style of its superclass (TextField: @surface). */
	private static final class MyField extends TextField {}

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void setUp() {
		ThemeManager.set(Theme.LIGHT);
	}

	@AfterEach
	void tearDown() {
		ThemeManager.reset();
	}

	@Test
	void themeValuesFollowTheSwitch() {
		final Button button = new Button();
		final Theme light = ThemeManager.get();
		assertEquals(light.color("surface"), button.getBackground());
		ThemeManager.set(Theme.DARK);
		final Theme dark = ThemeManager.get();
		assertEquals(dark.color("surface"), button.getBackground());
		assertEquals(dark.color("borderControl"), button.getBorderColor());
	}

	@Test
	void explicitValuesWinBeforeAndAfterTheSwitch() {
		final Button button = new Button();
		final Insets padding = new Insets(9);
		button.setBackground(Color.RED);
		button.setPadding(padding);
		ThemeManager.set(Theme.DARK);
		assertEquals(Color.RED, button.getBackground());
		assertEquals(padding, button.getPadding());
		// Not set: the theme's.
		assertEquals(ThemeManager.get().color("borderControl"), button.getBorderColor());
		ThemeManager.set(Theme.LIGHT);
		assertEquals(Color.RED, button.getBackground());
	}

	@Test
	void anExplicitValueEqualToTheNeutralOneIsStillExplicit() {
		final Button button = new Button();
		button.setBackground(Color.NONE);
		button.setBorderWidth(Insets.ZERO);
		assertEquals(Color.NONE, button.getBackground());
		assertEquals(Insets.ZERO, button.getBorderWidth());
		ThemeManager.set(Theme.DARK);
		assertEquals(Color.NONE, button.getBackground());
	}

	@Test
	void nullGivesThePropertyBackToTheTheme() {
		final Button button = new Button();
		button.setBackground(Color.RED);
		button.setBackground(null);
		assertEquals(ThemeManager.get().color("surface"), button.getBackground());
	}

	@Test
	void aSubclassWritingTheFieldSetsTheValue() {
		final PaintedBox box = new PaintedBox();
		// The field reads like before: Color.NONE.
		box.paint(Color.NONE);
		assertEquals(Color.NONE, box.getBackground());
		box.paint(Color.GREEN);
		ThemeManager.set(Theme.DARK);
		assertEquals(Color.GREEN, box.getBackground());
	}

	@Test
	void variantsAndClassStyles() {
		final Button button = new Button().variant(ButtonVariant.PRIMARY);
		assertEquals("Button.primary", button.getStyleName());
		assertEquals(ThemeManager.get().color("primary"), button.getBackground());
		final MyField mine = new MyField();
		assertEquals(ThemeManager.get().color("surface"), mine.getBackground());
		final Box box = new Box();
		assertEquals(Color.NONE, box.getBackground());
	}

	@Test
	void applicationStylesSurviveASwitchAndFollowThePalette() {
		ThemeManager.defineStyle("cta", StyleDefinition.create()
				.extend("Button.primary")
				.set("border-radius", 12)
				.set("padding", 10, 24)
				.set(StyleState.HOVER, "background", "@success"));
		final Button button = new Button().style("cta");
		assertEquals(new Insets(10, 24, 10, 24), button.getPadding());
		assertEquals(12.0f, button.getCornerRadius().topLeft());
		assertEquals(ThemeManager.get().color("primary"), button.getBackground());
		ThemeManager.set(Theme.parse("{ \"extends\": \"dark\", \"palette\": { \"primary\": \"#7C3AED\" } }"));
		assertEquals(new Insets(10, 24, 10, 24), button.getPadding());
		assertEquals(new Color(0x7C, 0x3A, 0xED, 0xFF), button.getBackground());
		assertEquals(ThemeManager.get().color("success"),
				ThemeManager.style("cta").color("background", StyleState.HOVER));
		ThemeManager.removeStyle("cta");
		// Gone: the name now resolves to nothing, its parent is not implied.
		assertEquals(Color.NONE, button.getBackground());
	}

	@Test
	void labelsTakeTheTextColorOfTheirButton() {
		final Button button = Button.createLabelButton("ok");
		final Label label = (Label) button.getContent();
		assertEquals(ThemeManager.get().color("text"), label.getTextColor());
		button.setVariant(ButtonVariant.PRIMARY);
		assertEquals(ThemeManager.get().color("onPrimary"), label.getTextColor());
		button.setDisabled(true);
		assertTrue(label.isDisabled());
		// the disabled text of its variant (a dimmed text on a dimmed primary)
		assertEquals(ThemeManager.style("Button.primary").color("text-color", StyleState.DISABLED),
				label.getTextColor());
		label.setTextColor(Color.ORANGE);
		assertEquals(Color.ORANGE, label.getTextColor());
	}

	@Test
	void disabledWidgetsAreDrawnDisabled() {
		final Button button = new Button();
		assertFalse(button.isDisabled());
		button.setDisabled(true);
		assertTrue((button.getStyleState() & StyleState.DISABLED) != 0);
		assertEquals(ThemeManager.get().color("disabled"), button.getBackground());
	}

	@Test
	void aSwitchIsSignaledAndChangesTheGeneration() {
		final List<String> seen = new ArrayList<>();
		final Subscription subscription = ThemeManager.onChange(seen,
				(final List<String> names, final Theme theme) -> names.add(theme.getName()));
		final long before = ThemeManager.generation();
		ThemeManager.set(Theme.DARK);
		assertNotEquals(before, ThemeManager.generation());
		assertEquals(List.of("dark"), seen);
		subscription.unsubscribe();
	}

	@Test
	void theLegacyColorFilesOfTheThemeFollowTheSwitch() {
		// eMapFactory and ege read these Uris: they are served by the theme, the files are gone.
		final ResourceColorFile file = ResourceColorFile.create(new Uri("THEME", "/color/ListFileSystem.json", "ewol"));
		final int text = file.request("text");
		final int selected = file.request("selected");
		assertEquals(ThemeManager.get().color("text"), file.get(text));
		assertEquals(ThemeManager.style("ListFileSystem").color("selected", StyleState.NORMAL), file.get(selected));
		ThemeManager.set(Theme.DARK);
		assertEquals(ThemeManager.get().color("text"), file.get(text));
		file.release();
		// Any other file is still read as a file.
		assertEquals(null, ResourceColorFile.themeStyleOf(new Uri("DATA", "/color/ListFileSystem.json", "my-app")));
	}

	@Test
	void theStylesTheWidgetsNameExist() {
		for (final String themeName : new String[] { Theme.LIGHT, Theme.DARK }) {
			final Theme theme = Theme.builtin(themeName);
			for (final String name : new String[] { "Window", "Label", "Button", "Button.icon", "Button.primary",
					"Button.secondary", "Button.flat", "Button.danger", "TextField", "Select", "Select.arrow",
					"SelectPopup.frame", "SelectList", "CheckMark", "RadioMark", "Slider", "ProgressBar", "ColorPicker",
					"ColorPicker.preview", "Section", "Section.title", "ScrollView", "ScrollableWidget", "AbstractCellList",
					"ListFileSystem", "TreeView", "SplitPane", "Dialog", "Dialog.frame", "Dialog.header",
					"Dialog.title", "Dialog.content", "Dialog.footer", "Dialog.close", "Popover.frame", "MenuBar", "MenuBar.button",
					"Menu.frame", "MenuItem", "MenuSeparator", "ShortcutBadge", "NumberField.entry",
					"NumberField.down", "NumberField.up", "Toast", "Toast.info", "Toast.warning", "Toast.error",
					"Toast.description", "Toast.close" }) {
				assertTrue(theme.hasStyle(name), themeName + " has no style " + name);
			}
		}
	}

	@Test
	void aStyleNamedAfterAnotherWidgetTakesItsKeys() {
		// "MenuBar.button" extends "Button.flat", not "MenuBar": it takes its pressed fill.
		assertEquals(ThemeManager.style("Button.flat").color("background", StyleState.PRESSED),
				ThemeManager.style("MenuBar.button").color("background", StyleState.PRESSED));
		final Button button = new Button();
		button.setStyleName("MenuBar.button");
		assertEquals(0.0f, button.getBackground().a());
		// the item of an open menu: a neutral pill, as under the mouse
		button.setChecked(true);
		assertEquals(ThemeManager.get().color("hover"), button.getBackground());
		// "Dialog.content" does not take the overlay of "Dialog".
		final Box content = new Box();
		content.setStyleName("Dialog.content");
		assertEquals(ThemeManager.get().color("surface"), content.getBackground());
	}
}
