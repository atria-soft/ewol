package test.atriasoft.ewol.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.DimensionInsets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.context.EwolApplication;
import org.atriasoft.ewol.context.EwolContext;
import org.atriasoft.ewol.theme.Contrast;
import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * The theme seen from the widgets: readable text on the backgrounds the
 * application sets, the compact icon button, the choice of a style by class,
 * and what a theme switch does to a context and to the widgets.
 */
class ThemeWidgetsTest {
	/** eMapFactory's toolbar buttons: 0.2 grey, and its selected one. */
	private static final Color TOOLBAR_GREY = new Color(0.2f, 0.2f, 0.2f, 1.0f);
	private static final Color LIGHT_GREY = new Color(0.95f, 0.95f, 0.95f, 1.0f);

	/** An application class named like a widget of ewol: it must not take that widget's style. */
	private static final class Select extends Box {}

	/** Shows when a widget takes the new theme. */
	private static final class Probe extends Widget {
		int themeChanges = 0;

		boolean pollRedraw() {
			return needRedraw();
		}

		@Override
		protected void onThemeChange() {
			this.themeChanges++;
		}
	}

	private static final class TestWindow extends Window {}

	private static final class NoApplication implements EwolApplication {
		@Override
		public void onCreate(final EwolContext context) {}

		@Override
		public void onDestroy(final EwolContext context) {}

		@Override
		public void onPause(final EwolContext context) {}

		@Override
		public void onResume(final EwolContext context) {}

		@Override
		public void onStart(final EwolContext context) {}

		@Override
		public void onStop(final EwolContext context) {}
	}

	/** A context that counts the theme changes it receives. */
	private static final class CountingContext extends EwolContext {
		int themeChanges = 0;

		CountingContext() {
			super(new NoApplication());
		}

		@Override
		protected void onThemeChanged(final Theme theme) {
			this.themeChanges++;
			super.onThemeChanged(theme);
		}
	}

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

	private static Icon icon24() {
		final Icon icon = new Icon();
		icon.setPropertyIconSize(new Dimension2f(new Vector2f(24, 24)));
		return icon;
	}

	@Test
	void contrastRatiosAreTheOnesOfWcag() {
		assertEquals(21.0f, Contrast.ratio(Color.BLACK, Color.WHITE), 0.01f);
		assertEquals(1.0f, Contrast.ratio(TOOLBAR_GREY, TOOLBAR_GREY), 0.001f);
		// #767676 is the lightest grey that reaches AA on white.
		assertEquals(4.54f, Contrast.ratio(new Color(0x76, 0x76, 0x76, 0xFF), Color.WHITE), 0.01f);
		assertEquals(Color.BLACK, Contrast.readableOn(Color.BLACK, Color.WHITE));
		assertEquals(Color.WHITE, Contrast.readableOn(Color.BLACK, TOOLBAR_GREY));
		assertEquals(Contrast.NEAR_BLACK, Contrast.readableOn(Color.WHITE, LIGHT_GREY));
	}

	@Test
	void anIconOnABackgroundTheApplicationSetStaysReadable() {
		// eMapFactory's toolbar: a button painted by the application, an icon without fill.
		final Button button = Button.create();
		final Icon icon = icon24();
		button.setSubWidget(icon);
		assertEquals(ThemeManager.get().color("text"), icon.getPropertyFillColor());
		button.setPropertyColor(TOOLBAR_GREY);
		// The light theme's text is dark: not readable on dark grey.
		assertEquals(Color.WHITE, icon.getPropertyFillColor());
		ThemeManager.set(Theme.DARK);
		// The dark theme's text is light: kept.
		assertEquals(ThemeManager.get().color("text"), icon.getPropertyFillColor());
		button.setPropertyColor(LIGHT_GREY);
		assertEquals(Contrast.NEAR_BLACK, icon.getPropertyFillColor());
		// Back to the theme's background: the theme's text.
		button.setPropertyColor(null);
		assertEquals(ThemeManager.get().color("text"), icon.getPropertyFillColor());
	}

	@Test
	void aTextColorTheApplicationSetIsKept() {
		final Button button = Button.createLabelButton("ok");
		final Label label = (Label) button.getSubWidget();
		button.setPropertyColor(TOOLBAR_GREY);
		assertEquals(Color.WHITE, label.getPropertyTextColor());
		label.setPropertyTextColor(Color.ORANGE);
		assertEquals(Color.ORANGE, label.getPropertyTextColor());
		final Icon icon = icon24();
		icon.setPropertyFillColor(Color.BLACK);
		button.setSubWidget(icon);
		assertEquals(Color.BLACK, icon.getPropertyFillColor());
	}

	@Test
	void aDisabledParentGivesItsStateToTheWalk() {
		// The label's button is enabled, the box around it is not: the button's disabled text.
		final Box outer = new Box();
		final Button button = Button.createLabelButton("ok");
		outer.setSubWidget(button);
		final Label label = (Label) button.getSubWidget();
		assertEquals(ThemeManager.get().color("text"), label.getPropertyTextColor());
		outer.setPropertyDisabled(true);
		assertEquals(ThemeManager.style("Button").color("text-color", StyleState.DISABLED),
				label.getPropertyTextColor());
		// The same state as the widget's own one.
		assertEquals(StyleState.DISABLED, button.getStyleState());
	}

	@Test
	void theNearestBackgroundDecides() {
		// A primary button (a background of the theme) in a box the application painted.
		final Box painted = new Box();
		painted.setPropertyColor(LIGHT_GREY);
		final Button primary = Button.createLabelButton("ok").variant(ButtonVariant.PRIMARY);
		painted.setSubWidget(primary);
		assertEquals(ThemeManager.get().color("onPrimary"), ((Label) primary.getSubWidget()).getPropertyTextColor());
		// An entry draws its own background: its text stays the theme's.
		final Box dark = new Box();
		dark.setPropertyColor(TOOLBAR_GREY);
		final TextField entry = new TextField();
		dark.setSubWidget(entry);
		assertEquals(ThemeManager.style("TextField").color("text-color", StyleState.NORMAL), entry.getInheritedTextColor());
		// A label right on the painted box: readable on it.
		final Box other = new Box();
		other.setPropertyColor(TOOLBAR_GREY);
		final Label label = new Label();
		other.setSubWidget(label);
		assertEquals(Color.WHITE, label.getPropertyTextColor());
		// A transparent color is no background: the theme's text.
		other.setPropertyColor(Color.NONE);
		assertEquals(ThemeManager.get().color("text"), label.getPropertyTextColor());
	}

	@Test
	void aButtonHoldingOnlyAnIconIsCompact() {
		final DimensionInsets buttonPadding = ThemeManager.style("Button").insets("padding", StyleState.NORMAL, null);
		final DimensionInsets iconPadding = ThemeManager.style(Button.ICON_STYLE).insets("padding", StyleState.NORMAL,
				null);
		assertNotEquals(buttonPadding, iconPadding);
		final Button button = Button.create();
		assertEquals(buttonPadding, button.getPropertyPadding());
		button.setSubWidget(icon24());
		assertEquals(iconPadding, button.getPropertyPadding());
		// The style is picked, not set: the property stays free.
		assertNull(button.getPropertyStyle());
		// A 24 px icon and its border fit in eMapFactory's 30 x 30 buttons.
		button.calculateMinMaxSize();
		assertEquals(new Vector2f(30, 30), button.getCalculateMinSize());
		// The padding the application sets wins.
		button.setPropertyPadding(new DimensionInsets(5));
		assertEquals(new DimensionInsets(5), button.getPropertyPadding());
		button.setPropertyPadding(null);
		// With a variant: the variant's look, still compact (a flat toolbar button).
		button.setPropertyVariant(ButtonVariant.FLAT);
		assertEquals(iconPadding, button.getPropertyPadding());
		assertEquals(ThemeManager.style("Button.flat").color("background", StyleState.NORMAL),
				button.getPropertyColor());
		button.calculateMinMaxSize();
		assertEquals(new Vector2f(30, 30), button.getCalculateMinSize());
		// A style chosen that is not a variant decides its padding.
		button.setPropertyStyle("NumberField.up");
		assertEquals(ThemeManager.style("NumberField.up").insets("padding", StyleState.NORMAL, null),
				button.getPropertyPadding());
		button.setPropertyStyle(null);
		// Not an icon any more: the button's padding again.
		button.setSubWidget(new Label("ok"));
		assertEquals(buttonPadding, button.getPropertyPadding());
		// The dark theme has it as well.
		assertTrue(Theme.builtin(Theme.DARK).hasStyle(Button.ICON_STYLE));
	}

	@Test
	void onlyTheClassesOfEwolNameTheirStyle() {
		// The application class "Select" takes the style of Box, not the one of ewol's Select.
		final Select mine = new Select();
		assertEquals(Color.NONE, mine.getPropertyColor());
		assertEquals(DimensionInsets.ZERO, mine.getPropertyPadding());
		// An application chooses a style by its name.
		mine.setPropertyStyle("Select");
		assertEquals(ThemeManager.style("Select").color("background", StyleState.NORMAL), mine.getPropertyColor());
	}

	@Test
	void aWidgetIsRedrawnOnceAfterASwitch() {
		final Probe probe = new Probe();
		// First drawing.
		assertTrue(probe.pollRedraw());
		assertFalse(probe.pollRedraw());
		final int changes = probe.themeChanges;
		ThemeManager.set(Theme.DARK);
		assertTrue(probe.pollRedraw());
		assertEquals(changes + 1, probe.themeChanges);
		assertFalse(probe.pollRedraw());
		assertEquals(changes + 1, probe.themeChanges);
	}

	@Test
	void aSwitchToOtherMetricsLaysTheWindowOutAgain() {
		final Theme roomy = Theme.parse("""
				{ "name": "roomy", "extends": "light", "metrics": { "padding-x": 30, "padding-y": 20, "border-width": 3 } }
				""");
		final CountingContext context = new CountingContext();
		try {
			final Button button = new Button();
			final TestWindow windows = new TestWindow();
			windows.setSubWidget(button);
			context.setWindows(windows);
			final Vector2f before = button.getCalculateMinSize();
			assertEquals(new Vector2f(2 * 14 + 2 * 1, 2 * 4 + 2 * 1), before);
			ThemeManager.set(roomy);
			assertEquals(1, context.themeChanges);
			// What gale runs, serialized with the drawing, once the theme changed (posted by the context).
			context.forceRedrawAll();
			assertEquals(new Vector2f(2 * 30 + 2 * 3, 2 * 20 + 2 * 3), button.getCalculateMinSize());
		} finally {
			context.onDestroy(null);
		}
	}

	@Test
	void aDestroyedContextNoLongerReceivesThemeEvents() {
		final CountingContext context = new CountingContext();
		ThemeManager.set(Theme.DARK);
		assertEquals(1, context.themeChanges);
		context.onDestroy(null);
		ThemeManager.set(Theme.LIGHT);
		ThemeManager.defineStyle("Late", StyleDefinition.create());
		assertEquals(1, context.themeChanges);
	}
}
