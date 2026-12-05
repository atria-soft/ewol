package test.atriasoft.ewol.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.compositing.Gradient;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/** A theme writes a gradient as CSS does, and its states change each stop. */
class ThemeGradientTest {
	private static final float EPSILON = 0.001f;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	private static Style style(final String background) {
		return Theme.parse("""
				{ "palette": { "red": "#FF0000", "blue": "#0000FF" }, "styles": { "S": { "background": "%s" } } }
				""".formatted(background)).style("S");
	}

	private static Gradient gradient(final String background) {
		return style(background).gradient("background", StyleState.NORMAL);
	}

	@Test
	void aLinearGradientGoesDownByDefault() {
		final Gradient gradient = gradient("linear-gradient(@red, @blue)");
		assertNotNull(gradient);
		assertEquals(Gradient.Kind.LINEAR, gradient.getKind());
		assertEquals(180.0f, gradient.getAngle(), EPSILON);
		assertEquals(List.of(0.0f, 1.0f), gradient.getStops().stream().map(Gradient.Stop::position).toList());
		// y goes up: the top of the box (y1) is the start, red
		assertEquals(1.0f, gradient.colorAt(5, 10, 0, 0, 10, 10).r(), EPSILON);
		assertEquals(1.0f, gradient.colorAt(5, 0, 0, 0, 10, 10).b(), EPSILON);
	}

	@Test
	void anglesAndSides() {
		assertEquals(90.0f, gradient("linear-gradient(to right, @red, @blue)").getAngle(), EPSILON);
		assertEquals(135.0f, gradient("linear-gradient(to bottom right, @red, @blue)").getAngle(), EPSILON);
		assertEquals(45.0f, gradient("linear-gradient(45deg, @red, @blue)").getAngle(), EPSILON);
		assertEquals(90.0f, gradient("linear-gradient(0.25turn, @red, @blue)").getAngle(), EPSILON);
		// to right: the left is red, the right is blue
		final Gradient right = gradient("linear-gradient(to right, @red, @blue)");
		assertEquals(1.0f, right.colorAt(0, 5, 0, 0, 20, 10).r(), EPSILON);
		assertEquals(1.0f, right.colorAt(20, 5, 0, 0, 20, 10).b(), EPSILON);
	}

	@Test
	void stopsWithoutPositionAreSpreadBetweenTheirNeighbours() {
		final Gradient gradient = gradient("linear-gradient(red, white 20%, mix(@red, @blue, 0.5), blue)");
		assertEquals(List.of(0.0f, 0.2f, 0.6f, 1.0f),
				gradient.getStops().stream().map(Gradient.Stop::position).toList());
		// a function of the theme with spaces stays a color: its position is not taken from it
		assertEquals(0.5f, gradient.getStops().get(2).color().r(), 0.01f);
	}

	@Test
	void aRadialGradientGrowsFromTheCenter() {
		final Gradient gradient = gradient("radial-gradient(circle, @red, @blue)");
		assertEquals(Gradient.Kind.RADIAL, gradient.getKind());
		assertEquals(true, gradient.isCircle());
		assertEquals(1.0f, gradient.colorAt(10, 5, 0, 0, 20, 10).r(), EPSILON);
		// the farthest corner is the end
		assertEquals(1.0f, gradient.colorAt(20, 10, 0, 0, 20, 10).b(), EPSILON);
		// an ellipse of the proportions of the box: the middle of a side is as far along as across
		final Gradient ellipse = gradient("radial-gradient(@red, @blue)");
		assertEquals(ellipse.positionAt(20, 5, 0, 0, 20, 10), ellipse.positionAt(10, 10, 0, 0, 20, 10), EPSILON);
	}

	@Test
	void theColorOfAGradientIsItsMiddle() {
		final Style style = style("linear-gradient(@red, @blue)");
		final Color middle = style.color("background", StyleState.NORMAL);
		assertEquals(0.5f, middle.r(), 0.01f);
		assertEquals(0.5f, middle.b(), 0.01f);
		assertNull(style("@red").gradient("background", StyleState.NORMAL));
	}

	@Test
	void theStatesOfAThemeChangeEachStop() {
		final Style style = Theme.parse("""
				{ "palette": { "red": "#FF0000", "blue": "#0000FF" },
				  "styles": { "S": { "background": "linear-gradient(@red, @blue)",
				                     "states": { "hover": { "background": "mix(@base, #FFFFFF, 0.5)" },
				                                 "disabled": { "background": "alpha(@base, 0.5)" } } } } }
				""").style("S");
		final Gradient hover = style.gradient("background", StyleState.HOVER);
		assertNotNull(hover);
		assertEquals(1.0f, hover.getStops().get(0).color().r(), EPSILON);
		assertEquals(0.5f, hover.getStops().get(0).color().g(), 0.01f);
		final Gradient disabled = style.gradient("background", StyleState.DISABLED);
		assertEquals(0.5f, disabled.getStops().get(1).color().a(), EPSILON);
	}

	@Test
	void aBrokenGradientIsDroppedNotThrown() {
		assertNull(style("linear-gradient(@red)").get("background", StyleState.NORMAL));
		assertNull(style("linear-gradient(to nowhere, @red, @blue)").get("background", StyleState.NORMAL));
		assertNull(style("radial-gradient(@red, @missing)").get("background", StyleState.NORMAL));
	}

	@Test
	void aCornerFollowsTheProportionsOfTheBox() {
		for (final String corner : new String[] { "top left", "left top", "top right", "bottom right", "bottom left" }) {
			assertNotNull(gradient("linear-gradient(to " + corner + ", @red, @blue)"), corner);
		}
		final Gradient gradient = gradient("linear-gradient(to top right, @red, @blue)");
		assertEquals(true, gradient.isToCorner());
		// a wide box: the two other corners stand on the middle line, the corners of the direction at the ends
		assertEquals(0.5f, gradient.positionAt(0, 40, 0, 0, 200, 40), EPSILON);
		assertEquals(0.5f, gradient.positionAt(200, 0, 0, 0, 200, 40), EPSILON);
		assertEquals(1.0f, gradient.positionAt(200, 40, 0, 0, 200, 40), EPSILON);
		assertEquals(0.0f, gradient.positionAt(0, 0, 0, 0, 200, 40), EPSILON);
		assertNull(style("linear-gradient(to top bottom, @red, @blue)").get("background", StyleState.NORMAL));
		assertNull(style("linear-gradient(to left right top, @red, @blue)").get("background", StyleState.NORMAL));
	}

	@Test
	void aMalformedAngleIsAColorNotACrash() {
		// not an angle: taken as the first color, which is not one
		assertNull(style("linear-gradient(.deg, @red, @blue)").get("background", StyleState.NORMAL));
		assertNull(style("linear-gradient(1.2.3deg, @red, @blue)").get("background", StyleState.NORMAL));
		assertEquals(90.0f, gradient("linear-gradient(.25turn, @red, @blue)").getAngle(), EPSILON);
	}

	@Test
	void stopsGivenBackwardsStandOnThePreviousOne() {
		final Gradient gradient = Gradient.linear(90, List.of(new Gradient.Stop(Color.RED, 0.8f),
				new Gradient.Stop(Color.BLUE, 0.2f), new Gradient.Stop(Color.GREEN, 1.0f)));
		assertEquals(List.of(0.8f, 0.8f, 1.0f), gradient.getStops().stream().map(Gradient.Stop::position).toList());
	}

	@Test
	void codeGivesAStyleItsGradient() {
		final Gradient given = Gradient.radial(Color.RED, Color.BLUE);
		ThemeManager.defineStyle("ThemeGradientTest.code", StyleDefinition.create().set("background", given));
		assertEquals(given, ThemeManager.style("ThemeGradientTest.code").gradient("background", StyleState.NORMAL));
	}

	@Test
	void aTransparentStopTakesTheColorOfItsNeighbours() {
		final Color white = new Color(1.0f, 1.0f, 1.0f, 1.0f);
		final Gradient gradient = Gradient.linear(90, white, Color.NONE);
		// drawn: the transparent end is white with no alpha, so the straight mix of the GPU does not darken
		assertEquals(List.of(white, white.withA(0.0f)),
				gradient.getPaintStops().stream().map(Gradient.Stop::color).toList());
		// between two colors: two stops at its place
		final Gradient middle = Gradient.linear(90, Color.RED, Color.NONE, Color.BLUE);
		assertEquals(4, middle.getPaintStops().size());
		assertEquals(1.0f, middle.colorAt(0.4f).r(), EPSILON);
		assertEquals(1.0f, middle.colorAt(0.6f).b(), EPSILON);
	}

	@Test
	void stopsOfDifferentAlphasAreMixedPremultiplied() {
		final Gradient gradient = Gradient.linear(90, Color.RED, Color.BLUE.withA(0.2f));
		assertEquals(false, gradient.isLinearOnly());
		// CSS: at the middle the alpha is 0.6 and the red weighs five times the blue
		final Color middle = gradient.colorAt(0.5f);
		assertEquals(0.6f, middle.a(), EPSILON);
		assertEquals(0.5f / 0.6f, middle.r(), EPSILON);
	}

	@Test
	void transparentStopsDoNotDarkenTheirNeighbours() {
		final Gradient gradient = Gradient.linear(90, new Color(1.0f, 1.0f, 1.0f, 1.0f), Color.NONE);
		final Color half = gradient.colorAt(0.5f);
		assertEquals(1.0f, half.r(), EPSILON);
		assertEquals(0.5f, half.a(), EPSILON);
	}
}
