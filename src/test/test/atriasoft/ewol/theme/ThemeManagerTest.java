package test.atriasoft.ewol.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.esignal.Connection;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.DimensionInsets;
import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.resource.ResourceColorFile;
import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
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
			markToRedraw();
		}
	}

	/** An application class the theme does not know: it takes the style of its superclass. */
	private static final class MyButton extends Button {}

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
		assertEquals(light.color("surface"), button.getPropertyColor());
		ThemeManager.set(Theme.DARK);
		final Theme dark = ThemeManager.get();
		assertEquals(dark.color("surface"), button.getPropertyColor());
		assertEquals(dark.color("borderControl"), button.getPropertyBorderColor());
	}

	@Test
	void explicitValuesWinBeforeAndAfterTheSwitch() {
		final Button button = new Button();
		final DimensionInsets padding = new DimensionInsets(9);
		button.setPropertyColor(Color.RED);
		button.setPropertyPadding(padding);
		ThemeManager.set(Theme.DARK);
		assertEquals(Color.RED, button.getPropertyColor());
		assertEquals(padding, button.getPropertyPadding());
		// Not set: the theme's.
		assertEquals(ThemeManager.get().color("borderControl"), button.getPropertyBorderColor());
		ThemeManager.set(Theme.LIGHT);
		assertEquals(Color.RED, button.getPropertyColor());
	}

	@Test
	void anExplicitValueEqualToTheNeutralOneIsStillExplicit() {
		final Button button = new Button();
		button.setPropertyColor(Color.NONE);
		button.setPropertyBorderWidth(DimensionInsets.ZERO);
		assertEquals(Color.NONE, button.getPropertyColor());
		assertEquals(DimensionInsets.ZERO, button.getPropertyBorderWidth());
		ThemeManager.set(Theme.DARK);
		assertEquals(Color.NONE, button.getPropertyColor());
	}

	@Test
	void nullGivesThePropertyBackToTheTheme() {
		final Button button = new Button();
		button.setPropertyColor(Color.RED);
		button.setPropertyColor(null);
		assertEquals(ThemeManager.get().color("surface"), button.getPropertyColor());
	}

	@Test
	void aSubclassWritingTheFieldSetsTheValue() {
		final PaintedBox box = new PaintedBox();
		// The field reads like before: Color.NONE.
		box.paint(Color.NONE);
		assertEquals(Color.NONE, box.getPropertyColor());
		box.paint(Color.GREEN);
		ThemeManager.set(Theme.DARK);
		assertEquals(Color.GREEN, box.getPropertyColor());
	}

	@Test
	void variantsAndClassStyles() {
		final Button button = new Button().variant(ButtonVariant.PRIMARY);
		assertEquals("Button.primary", button.getPropertyStyle());
		assertEquals(ThemeManager.get().color("primary"), button.getPropertyColor());
		final MyButton mine = new MyButton();
		assertEquals(ThemeManager.get().color("surface"), mine.getPropertyColor());
		final Box box = new Box();
		assertEquals(Color.NONE, box.getPropertyColor());
	}

	@Test
	void applicationStylesSurviveASwitchAndFollowThePalette() {
		ThemeManager.defineStyle("cta", StyleDefinition.create()
				.extend("Button.primary")
				.set("border-radius", 12)
				.set("padding", 10, 24)
				.set(StyleState.HOVER, "background", "@success"));
		final Button button = new Button().style("cta");
		assertEquals(new DimensionInsets(10, 24, 10, 24), button.getPropertyPadding());
		assertEquals(12.0f, button.getPropertyBorderRadius().getPixel().topLeft());
		assertEquals(ThemeManager.get().color("primary"), button.getPropertyColor());
		ThemeManager.set(Theme.parse("{ \"extends\": \"dark\", \"palette\": { \"primary\": \"#7C3AED\" } }"));
		assertEquals(new DimensionInsets(10, 24, 10, 24), button.getPropertyPadding());
		assertEquals(new Color(0x7C, 0x3A, 0xED, 0xFF), button.getPropertyColor());
		assertEquals(ThemeManager.get().color("success"),
				ThemeManager.style("cta").color("background", StyleState.HOVER));
		ThemeManager.removeStyle("cta");
		// Gone: the name now resolves to nothing, its parent is not implied.
		assertEquals(Color.NONE, button.getPropertyColor());
	}

	@Test
	void labelsTakeTheTextColorOfTheirButton() {
		final Button button = Button.createLabelButton("ok");
		final Label label = (Label) button.getSubWidget();
		assertEquals(ThemeManager.get().color("text"), label.getPropertyTextColor());
		button.setPropertyVariant(ButtonVariant.PRIMARY);
		assertEquals(ThemeManager.get().color("onPrimary"), label.getPropertyTextColor());
		button.setPropertyDisabled(true);
		assertTrue(label.isDisabled());
		// the disabled text of its variant (a dimmed text on a dimmed primary)
		assertEquals(ThemeManager.style("Button.primary").color("text-color", StyleState.DISABLED),
				label.getPropertyTextColor());
		label.setPropertyTextColor(Color.ORANGE);
		assertEquals(Color.ORANGE, label.getPropertyTextColor());
	}

	@Test
	void disabledWidgetsAreDrawnDisabled() {
		final Button button = new Button();
		assertFalse(button.isDisabled());
		button.setPropertyDisabled(true);
		assertTrue((button.getStyleState() & StyleState.DISABLED) != 0);
		assertEquals(ThemeManager.get().color("disabled"), button.getPropertyColor());
	}

	@Test
	void aSwitchIsSignaledAndChangesTheGeneration() {
		final List<String> seen = new ArrayList<>();
		final Connection connection = ThemeManager.signalThemeChanged.connect(theme -> seen.add(theme.getName()));
		final long before = ThemeManager.generation();
		ThemeManager.set(Theme.DARK);
		assertNotEquals(before, ThemeManager.generation());
		assertEquals(List.of("dark"), seen);
		connection.close();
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
			for (final String name : new String[] { "Windows", "Label", "Button", "Button.icon", "Button.primary",
					"Button.secondary", "Button.flat", "Button.danger", "Entry", "Select", "Select.arrow",
					"SelectPopup.frame", "SelectPopup.item", "Tick", "RadioIndicator", "Slider", "ProgressBar", "ColorPicker",
					"ColorPicker.preview", "FieldSet", "FieldSet.title", "ScrollView", "WidgetScrolled", "WidgetList",
					"ListFileSystem", "TreeView", "TreeFileSystem", "SplitPane", "Dialog", "Dialog.frame", "Dialog.header",
					"Dialog.title", "Dialog.content", "Dialog.footer", "Dialog.close", "Popover.frame", "MenuBar", "MenuBar.button",
					"MenuPopup.frame", "MenuItem", "MenuSeparator", "ShortcutBadge", "NumberInput.entry",
					"NumberInput.down", "NumberInput.up", "Toast", "Toast.info", "Toast.warning", "Toast.error",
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
		button.setPropertyStyle("MenuBar.button");
		assertEquals(0.0f, button.getPropertyColor().a());
		// the item of an open menu: a neutral pill, as under the mouse
		button.setPropertyChecked(true);
		assertEquals(ThemeManager.get().color("hover"), button.getPropertyColor());
		// "Dialog.content" does not take the overlay of "Dialog".
		final Box content = new Box();
		content.setPropertyStyle("Dialog.content");
		assertEquals(ThemeManager.get().color("surface"), content.getPropertyColor());
	}
}
