package test.atriasoft.ewol.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.etk.BorderRadius;
import org.atriasoft.ewol.compositing.BoxShape;
import org.atriasoft.ewol.compositing.BoxShape.Corner;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Theme;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import test.atriasoft.ewol.EwolTestContext;

/** A theme gives a box a shape: the kind of its corners, a preset, a polygon or an SVG path; a bad one is logged. */
class ThemeShapeTest {
	private final ListAppender<ILoggingEvent> appender = new ListAppender<>();
	private Logger logger;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void attach() {
		this.logger = (Logger) LoggerFactory.getLogger(Theme.class);
		this.appender.start();
		this.logger.addAppender(this.appender);
	}

	@AfterEach
	void detach() {
		this.logger.detachAppender(this.appender);
		this.appender.stop();
	}

	/** The value of a key of a style whose JSON value is given as is. */
	private static Object value(final String key, final String json) {
		return Theme.parse("""
				{ "palette": { "red": "#FF0000" }, "styles": { "S": { "%s": %s } } }
				""".formatted(key, json)).style("S").get(key, StyleState.NORMAL);
	}

	private boolean logged(final String part) {
		return this.appender.list.stream()
				.anyMatch(event -> event.getLevel() == Level.ERROR && event.getFormattedMessage().contains(part));
	}

	@Test
	void oneCornerKindForTheFourCorners() {
		final BoxShape shape = (BoxShape) value(Theme.CORNER_SHAPE_KEY, "\"bevel\"");
		assertTrue(shape.isCornerShape());
		for (int iii = 0; iii < 4; iii++) {
			assertEquals(Corner.BEVEL, shape.corner(iii));
		}
		assertFalse(shape.isPlain());
	}

	@Test
	void fourCornerKindsInTheOrderOfCss() {
		// top left, top right, bottom right, bottom left
		final BoxShape text = (BoxShape) value(Theme.CORNER_SHAPE_KEY, "\"bevel round notch scoop\"");
		assertEquals(Corner.BEVEL, text.corner(0));
		assertEquals(Corner.ROUND, text.corner(1));
		assertEquals(Corner.NOTCH, text.corner(2));
		assertEquals(Corner.SCOOP, text.corner(3));
		final BoxShape list = (BoxShape) value(Theme.CORNER_SHAPE_KEY, "[\"squircle\", \"square\", \"squircle\", \"square\"]");
		assertEquals(Corner.SQUIRCLE, list.corner(0));
		assertEquals(Corner.SQUARE, list.corner(1));
		// round everywhere is the plain rounded rectangle
		assertTrue(((BoxShape) value(Theme.CORNER_SHAPE_KEY, "\"round\"")).isPlain());
	}

	@Test
	void presetsPolygonsAndPaths() {
		assertEquals("hexagon", value(Theme.SHAPE_KEY, "\"hexagon\"").toString());
		assertEquals("arrow-right", value(Theme.SHAPE_KEY, "\"arrow-right\"").toString());
		assertSame(BoxShape.NONE, value(Theme.SHAPE_KEY, "\"none\""));
		final BoxShape polygon = (BoxShape) value(Theme.SHAPE_KEY,
				"\"polygon(0% 0%, calc(100% - 8px) 0%, 100% 50%, calc(100% - 8px) 100%, 0% 100%)\"");
		assertEquals(5, polygon.outline(0, 0, 100, 40, BorderRadius.ZERO, 1.0f).length / 2);
		final BoxShape path = (BoxShape) value(Theme.SHAPE_KEY, "\"path('M 0 0 L 10 0 L 5 8 Z')\"");
		final float[] outline = path.outline(0, 0, 100, 40, BorderRadius.ZERO, 1.0f);
		assertEquals(3, outline.length / 2);
		// stretched to the box, y going down in the path: its point is at the bottom middle
		assertTrue(BoxShape.contains(outline, 50, 30));
		assertFalse(BoxShape.contains(outline, 5, 2));
		assertTrue(this.appender.list.isEmpty(), "nothing logged: " + this.appender.list);
	}

	@Test
	void aBrokenShapeIsDroppedAndLogged() {
		assertNull(value(Theme.SHAPE_KEY, "\"heptagon\""));
		assertTrue(logged("unknown shape 'heptagon'"));
		assertNull(value(Theme.SHAPE_KEY, "\"polygon(0% 0%, 100%)\""));
		assertNull(value(Theme.SHAPE_KEY, "\"polygon(0% 0%, 100% 0%)\""));
		assertNull(value(Theme.SHAPE_KEY, "\"polygon(0% 0%, 100% 0%, 50% big)\""));
		assertNull(value(Theme.SHAPE_KEY, "\"path('M 0 0 Q')\""));
		assertNull(value(Theme.SHAPE_KEY, "12"));
		assertTrue(logged("a shape is a text"));
		assertNull(value(Theme.CORNER_SHAPE_KEY, "\"bevel round\""));
		assertNull(value(Theme.CORNER_SHAPE_KEY, "\"sharp\""));
		assertTrue(logged("unknown corner kind"));
		// each error names the theme's style and key
		assertEquals(8, this.appender.list.stream().filter(event -> event.getLevel() == Level.ERROR).count());
		assertTrue(this.appender.list.stream().allMatch(event -> event.getFormattedMessage().contains("S '")),
				this.appender.list.toString());
	}

	@Test
	void aPolygonWhoseEdgesCrossIsDropped() {
		// a bow tie: the edge from the first point crosses the edge from the third
		assertNull(value(Theme.SHAPE_KEY, "\"polygon(0% 0%, 100% 100%, 100% 0%, 0% 100%)\""));
		assertTrue(logged("must not cross"), this.appender.list.toString());
		// touching at a corner is not crossing: an arrow whose tail ends where it starts
		assertTrue(value(Theme.SHAPE_KEY, "\"polygon(0% 0%, calc(100% - 20px) 0%, 100% 50%, calc(100% - 20px) 100%, "
				+ "0% 100%, 20px 50%)\"") instanceof BoxShape);
	}

	@Test
	void aLineAfterACloseStartsWhereTheClosedPartStarted() {
		// the second part is (0 0) (0 20) (-10 10), twice the area of the first one: it is the one kept
		final BoxShape path = BoxShape.path("M 0 0 L 10 0 L 10 10 Z L 0 20 L -10 10 Z");
		final float[] outline = path.outline(0, 0, 100, 40, BorderRadius.ZERO, 1.0f);
		assertEquals(3, outline.length / 2);
		// stretched to the box, y down: (0 0) top right, (0 20) bottom right, (-10 10) middle left
		assertTrue(BoxShape.contains(outline, 10, 20));
		assertFalse(BoxShape.contains(outline, 5, 38));
	}

	@Test
	void theJavaApiThrowsWithTheReason() {
		final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
				() -> BoxShape.parseCorners("bevel bevel bevel"));
		assertTrue(error.getMessage().contains("one or four"), error.getMessage());
		assertThrows(IllegalArgumentException.class, () -> BoxShape.corners(Corner.BEVEL, Corner.ROUND));
	}
}
