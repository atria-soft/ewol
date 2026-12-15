/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.context.EwolContext;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.CursorNames;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.TextArea;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.context.Cursor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The mouse cursor the window shows: the one of the deepest widget under the pointer that has one (the code's, else the
 * {@code mouse-cursor} of its style), kept for the widget that holds the button during a drag, the arrow elsewhere.
 */
class CursorTest {
	private final Button button = Button.create("Button");
	private final TextField field = TextField.create();
	private final Slider slider = Slider.create();
	private final CheckBox check = CheckBox.create("Check");
	private final Label label = Label.create("plain");
	private HeadlessUi ui;

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		ThemeManager.set("light");
	}

	private void show() {
		this.ui = HeadlessUi.show(Window.create("cursors")
				.content(Column.of(this.button, this.field, this.slider, this.check, this.label).gap(20)).size(400, 400));
	}

	private static Vector2f center(final Widget widget) {
		return new Vector2f(widget.getOrigin().x() + widget.getSize().x() * 0.5f,
				widget.getOrigin().y() + widget.getSize().y() * 0.5f);
	}

	@Test
	void theThemeGivesTheCursorOfEachBuiltInWidget() {
		show();
		this.ui.pointerMove(new Vector2f(395, 395));
		assertEquals(Cursor.arrow, this.ui.cursor(), "nothing under the pointer");
		this.ui.pointerMove(center(this.button));
		assertEquals(Cursor.pointer, this.ui.cursor(), "a button is a hand");
		this.ui.pointerMove(center(this.field));
		assertEquals(Cursor.text, this.ui.cursor(), "a text field is an I-beam");
		this.ui.pointerMove(center(this.slider));
		assertEquals(Cursor.pointer, this.ui.cursor(), "a slider is a hand");
		this.ui.pointerMove(center(this.check));
		assertEquals(Cursor.pointer, this.ui.cursor(), "the label of a check box is part of the check box");
		this.ui.pointerMove(center(this.label));
		assertEquals(Cursor.arrow, this.ui.cursor(), "a plain label has none");
	}

	@Test
	void aTextAreaIsAnIBeam() {
		final TextArea area = TextArea.create();
		this.ui = HeadlessUi.show(Window.create("area").content(Column.of(area)).size(400, 300));
		this.ui.pointerMove(center(area));
		assertEquals(Cursor.text, this.ui.cursor());
	}

	@Test
	void theScrollbarOfATextAreaIsAnArrow() {
		final TextArea area = TextArea.create().readOnly(true).wrap(false)
				.text("line\n".repeat(80) + "a very long line ".repeat(30));
		this.ui = HeadlessUi.show(Window.create("area").content(Column.of(area)).size(400, 300));
		final float midY = area.getOrigin().y() + area.getSize().y() * 0.5f;
		this.ui.pointerMove(new Vector2f(area.getOrigin().x() + 60, midY));
		assertEquals(Cursor.text, this.ui.cursor(), "on the text");
		this.ui.pointerMove(new Vector2f(area.getOrigin().x() + area.getSize().x() - 3, midY));
		assertEquals(Cursor.arrow, this.ui.cursor(), "on the vertical bar");
		this.ui.pointerMove(new Vector2f(area.getOrigin().x() + 60, area.getOrigin().y() + 3));
		assertEquals(Cursor.arrow, this.ui.cursor(), "on the horizontal bar");
	}

	@Test
	void theDarkThemeAndTheLightOneGiveTheSameCursors() {
		ThemeManager.set("dark");
		show();
		this.ui.pointerMove(center(this.button));
		assertEquals(Cursor.pointer, this.ui.cursor());
		this.ui.pointerMove(center(this.field));
		assertEquals(Cursor.text, this.ui.cursor());
	}

	@Test
	void theCursorFollowsTheEnterAndTheLeave() {
		show();
		this.ui.pointerMove(center(this.button));
		assertEquals(Cursor.pointer, this.ui.cursor());
		this.ui.pointerMove(new Vector2f(390, 395));
		assertEquals(Cursor.arrow, this.ui.cursor(), "the pointer left the button");
		this.ui.pointerMove(center(this.button));
		assertEquals(Cursor.pointer, this.ui.cursor());
	}

	@Test
	void theCursorOfTheCodeWinsOverTheStyle() {
		this.button.cursor(Cursor.move);
		this.label.cursor(Cursor.help);
		show();
		assertEquals(Cursor.move, this.button.getCursor());
		this.ui.pointerMove(center(this.button));
		assertEquals(Cursor.move, this.ui.cursor());
		this.ui.pointerMove(center(this.label));
		assertEquals(Cursor.help, this.ui.cursor());
	}

	@Test
	void settingTheCursorUnderThePointerChangesItAtOnce() {
		show();
		this.ui.pointerMove(center(this.label));
		assertEquals(Cursor.arrow, this.ui.cursor());
		this.label.setCursor(Cursor.crossHair);
		assertEquals(Cursor.crossHair, this.ui.cursor(), "no move of the pointer needed");
		this.label.setCursor(null);
		assertEquals(Cursor.arrow, this.ui.cursor(), "null gives it back to the style");
		assertNull(this.label.getCursor());
	}

	@Test
	void aDisabledWidgetShowsTheArrow() {
		show();
		this.ui.pointerMove(center(this.button));
		assertEquals(Cursor.pointer, this.ui.cursor());
		this.button.setDisabled(true);
		assertEquals(Cursor.arrow, this.ui.cursor(), "disabled under the pointer: at once");
		this.button.cursor(Cursor.move);
		assertEquals(Cursor.arrow, this.ui.cursor(), "the code's cursor does not make a disabled widget live");
		this.button.setDisabled(false);
		assertEquals(Cursor.move, this.ui.cursor());
	}

	@Test
	void aDragKeepsTheCursorOfTheWidgetThatHoldsTheButton() {
		show();
		final Vector2f start = center(this.button);
		this.ui.pointerMove(start);
		this.ui.pointerDown(start);
		assertEquals(Cursor.pointer, this.ui.cursor());
		// over a text field, the button still holds the pointer
		this.ui.pointerDrag(center(this.field));
		assertEquals(Cursor.pointer, this.ui.cursor(), "the button is held: its cursor stays");
		this.ui.pointerDrag(new Vector2f(390, 395));
		assertEquals(Cursor.pointer, this.ui.cursor());
		this.ui.pointerUp(center(this.field));
		assertEquals(Cursor.text, this.ui.cursor(), "the button is released over the field");
	}

	@Test
	void aReleaseAfterTheInputsWereResetDoesNotThrow() {
		show();
		final Vector2f where = center(this.button);
		this.ui.pointerMove(where);
		this.ui.pointerDown(where);
		// a pop-up opened on the press resets the inputs: the release finds nobody who took the press
		EwolContext.getContext().resetIOEvent();
		this.ui.pointerUp(where);
		this.ui.pointerMove(center(this.field));
		assertEquals(Cursor.text, this.ui.cursor(), "the cursor follows the pointer again");
	}

	@Test
	void theKnobHeldIsAClosedHand() {
		show();
		final Vector2f where = center(this.slider);
		this.ui.pointerMove(where);
		assertEquals(Cursor.pointer, this.ui.cursor());
		this.ui.pointerDown(where);
		assertEquals(Cursor.grabbing, this.ui.cursor(), "the pressed state of the slider's style");
		this.ui.pointerUp(where);
		assertEquals(Cursor.pointer, this.ui.cursor());
	}

	@Test
	void everyWordOfTheStyleIsACursor() {
		for (final String name : CursorNames.names()) {
			assertNotNull(CursorNames.parse(name), name);
			assertSame(CursorNames.parse(name), CursorNames.parse(name.toUpperCase()), "any case: " + name);
		}
		assertNull(CursorNames.parse("sparkles"));
		assertNull(CursorNames.parse(""));
		assertNull(CursorNames.parse(null));
	}
}
