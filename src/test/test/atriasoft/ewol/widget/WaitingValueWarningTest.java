package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Widget;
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
import org.atriasoft.ewol.internal.WidgetInternals;

/**
 * A value (or an index) given to a {@code Select} or a {@code RadioGroup} that still has no item at the first
 * drawing is logged once in debug: a typo in {@code value(x)} otherwise shows the placeholder without a word.
 */
class WaitingValueWarningTest {
	private final ListAppender<ILoggingEvent> appender = new ListAppender<>();
	private Logger selectLogger;
	private Logger radioLogger;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void attach() {
		this.selectLogger = (Logger) LoggerFactory.getLogger(Select.class);
		this.radioLogger = (Logger) LoggerFactory.getLogger(RadioGroup.class);
		this.appender.start();
		this.selectLogger.addAppender(this.appender);
		this.radioLogger.addAppender(this.appender);
		this.selectLogger.setLevel(Level.WARN);
		this.radioLogger.setLevel(Level.WARN);
	}

	@AfterEach
	void detach() {
		this.selectLogger.detachAppender(this.appender);
		this.radioLogger.detachAppender(this.appender);
		this.appender.stop();
	}

	/** Draws a widget as the window does, at a size. */
	private static void draw(final Widget widget) {
		WidgetInternals.measure(widget);
		WidgetInternals.setOrigin(widget, Vector2f.ZERO);
		WidgetInternals.setSize(widget, new Vector2f(200, 40));
		WidgetInternals.onLayout(widget);
		WidgetInternals.systemDraw(widget, new DrawProperty());
	}

	private List<String> warnings() {
		return this.appender.list.stream().filter(event -> event.getLevel() == Level.WARN)
				.map(ILoggingEvent::getFormattedMessage).toList();
	}

	@Test
	void aSelectValueWithoutItemIsLoggedOnceAtTheFirstDrawing() {
		final Select<String> select = Select.create("Basel", "Bern").value("Berlin");
		assertEquals(List.of(), warnings(), "nothing before the drawing");
		draw(select);
		assertEquals(1, warnings().size(), warnings().toString());
		assertTrue(warnings().get(0).contains("value(Berlin)"), warnings().get(0));
		assertTrue(warnings().get(0).contains("Basel"), "the items are named: " + warnings().get(0));
		draw(select);
		assertEquals(1, warnings().size(), "once");
	}

	@Test
	void aSelectIndexWithoutItemIsLoggedAndAValueThatIsThereIsNot() {
		draw(Select.create("Basel", "Bern").selectedIndex(5));
		assertEquals(1, warnings().size(), warnings().toString());
		assertTrue(warnings().get(0).contains("selectedIndex(5)"), warnings().get(0));
		draw(Select.create("Basel", "Bern").value("Bern"));
		draw(Select.<String>create());
		assertEquals(1, warnings().size(), "a value that is there, or none, says nothing");
	}

	@Test
	void aRadioGroupValueWithoutRadioIsLoggedOnceAtTheFirstDrawing() {
		final RadioGroup<String> group = RadioGroup.<String>vertical().add("a").add("b").value("c");
		assertEquals(List.of(), warnings());
		draw(group);
		assertEquals(1, warnings().size(), warnings().toString());
		assertTrue(warnings().get(0).contains("value(c)"), warnings().get(0));
		draw(group);
		assertEquals(1, warnings().size(), "once");
		draw(RadioGroup.<String>vertical().add("a").value("a"));
		assertEquals(1, warnings().size());
	}

	@Test
	void aValueThatArrivesBeforeTheFirstDrawingIsFine() {
		draw(Select.<String>create().value("b").add("a").add("b"));
		draw(RadioGroup.<String>vertical().value("b").add("a").add("b"));
		assertEquals(List.of(), warnings());
	}
}
