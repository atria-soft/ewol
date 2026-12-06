package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * The focus events of a widget, through the widget manager: FOCUS when the focus comes into the widget or one under it,
 * BLUR when it goes out, nothing for a move between the widgets under it.
 */
class FocusEventsTest {
	private final List<String> events = new ArrayList<>();
	private Window windows;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void setUp() {
		this.windows = new Window();
		EwolTestContext.setCurrentWindow(this.windows);
		Ewol.getContext().getWidgetManager().focusClear();
		this.events.clear();
	}

	@AfterEach
	void tearDown() {
		Ewol.getContext().getWidgetManager().focusClear();
	}

	private <W extends Widget> W watched(final W widget, final String name) {
		widget.onFocus(() -> this.events.add("focus " + name));
		widget.onBlur(() -> this.events.add("blur " + name));
		return widget;
	}

	@Test
	void aMoveOfTheFocusBlursTheOldWidgetThenFocusesTheNewOne() {
		final TextField first = watched(TextField.create(), "A");
		final TextField second = watched(TextField.create(), "B");
		this.windows.setContent(Column.of(first, second));
		first.requestFocus();
		assertEquals(List.of("focus A"), this.events);
		this.events.clear();
		second.requestFocus();
		assertEquals(List.of("blur A", "focus B"), this.events);
		this.events.clear();
		Ewol.getContext().getWidgetManager().focusClear();
		assertEquals(List.of("blur B"), this.events);
	}

	@Test
	void aWidgetDisabledWithTheFocusTakesItBackOnceEnabled() {
		final TextField first = TextField.create();
		final TextField second = TextField.create();
		this.windows.setContent(Column.of(first, second));
		first.requestFocus();
		first.setDisabled(true);
		assertFalse(first.isFocused(), "disabled: it lets the focus go");
		first.setDisabled(false);
		first.requestFocus();
		assertTrue(first.isFocused(), "asked again, it has it");
		second.requestFocus();
		assertFalse(first.isFocused());
		assertTrue(second.isFocused());
	}

	@Test
	void aContainerHoldingBothGetsNothingOnAMoveInsideIt() {
		final TextField first = TextField.create();
		final TextField second = TextField.create();
		final Column column = watched(Column.of(first, second), "column");
		this.windows.setContent(column);
		first.requestFocus();
		assertEquals(List.of("focus column"), this.events);
		this.events.clear();
		second.requestFocus();
		assertEquals(List.of(), this.events, "the focus stays in the column");
		Ewol.getContext().getWidgetManager().focusClear();
		assertEquals(List.of("blur column"), this.events);
	}

	@Test
	void aNumberFieldGetsTheFocusOfItsEntryAndLosesItWithIt() {
		final NumberField number = watched(NumberField.create(), "number");
		final TextField other = watched(TextField.create(), "other");
		this.windows.setContent(Column.of(number, other));
		number.requestFocus();
		assertEquals(List.of("focus number"), this.events, "keepFocus on the field gives it to its entry");
		this.events.clear();
		other.requestFocus();
		assertEquals(List.of("blur number", "focus other"), this.events);
	}

	@Test
	void aListenerThatTakesTheFocusBackLeavesEveryWidgetToldWhereTheFocusIs() {
		final TextField first = watched(TextField.create(), "A");
		final TextField second = watched(TextField.create(), "B");
		final Column column = watched(Column.of(first, second), "C");
		this.windows.setContent(column);
		first.requestFocus();
		final boolean[] takeItBack = { true };
		first.onBlur(() -> {
			if (takeItBack[0]) {
				takeItBack[0] = false;
				first.requestFocus();
			}
		});
		this.events.clear();
		second.requestFocus();
		// B never had the focus: it hears nothing, and C did not lose it
		assertEquals(List.of("blur A", "focus A"), this.events);
		assertSame(first, Ewol.getContext().getFocusedWidget());
		this.events.clear();
		second.requestFocus();
		assertEquals(List.of("blur A", "focus B"), this.events);
	}

	@Test
	void aDestroyedWidgetTakesTheFocusInItAway() {
		final TextField first = watched(TextField.create(), "A");
		final Column column = watched(Column.of(first), "column");
		final TextField other = watched(TextField.create(), "other");
		this.windows.setContent(Column.of(column, other));
		first.requestFocus();
		this.events.clear();
		column.dispose();
		// the focus was in the column: it goes with it (A and the column hear it, nearest first), nobody has it
		assertEquals(List.of("blur A", "blur column"), this.events);
		assertNull(Ewol.getContext().getFocusedWidget());
		assertFalse(first.isFocused());
		this.events.clear();
		other.requestFocus();
		assertEquals(List.of("focus other"), this.events);
	}

	@Test
	void aDestroyedWidgetOutsideTheFocusLeavesIt() {
		final TextField first = watched(TextField.create(), "A");
		final TextField other = watched(TextField.create(), "other");
		final Column column = watched(Column.of(other), "column");
		this.windows.setContent(Column.of(first, column));
		first.requestFocus();
		this.events.clear();
		column.dispose();
		assertEquals(List.of(), this.events);
		assertSame(first, Ewol.getContext().getFocusedWidget());
	}
}
