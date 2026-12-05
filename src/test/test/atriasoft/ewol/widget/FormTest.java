package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;


import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.Color;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.CheckMark;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Form;
import org.atriasoft.ewol.widget.Grid;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.MultiContainer;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.RadioButton;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.RadioMark;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.SingleContainer;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import org.atriasoft.ewol.internal.WidgetInternals;

/** {@code Form}: rows of a label and its field, the fields filling their column, a widget alone at its size. */
class FormTest {
	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	/** A widget of a fixed natural size. */
	private static Spacer box(final float width, final float height) {
		return Spacer.create().minSize(width, height);
	}

	/** The label widget of a row, for its place: the form gives its text only, the label stays inside it. */
	private static Widget label(final Form form, final int row) {
		return ((Grid) TestAccess.treeChildren(form).get(0)).getAt(2 * row, 0);
	}

	private static void layout(final Widget form, final float width, final float height) {
		WidgetInternals.measure(form);
		WidgetInternals.setOrigin(form, Vector2f.ZERO);
		WidgetInternals.setSize(form, new Vector2f(width, height));
		WidgetInternals.onLayout(form);
	}

	@Test
	void aRowIsALabelAndItsField() {
		final Spacer name = box(100, 30);
		final Spacer admin = box(20, 20);
		final Form form = Form.create().row("Name", name).row(admin);
		assertEquals(2, form.getRowCount());
		assertEquals("Name", form.getLabelText(0));
		assertSame(name, form.getField(0));
		assertSame(admin, form.getField(1), "a widget alone is in the column of the fields");
		assertEquals(null, form.getLabelText(1));
		assertEquals(null, form.getLabelText(2), "past the rows");
	}

	@Test
	void theFieldsFillTheirColumnAndAWidgetAloneKeepsItsSize() {
		final Spacer name = box(100, 30);
		final Spacer mail = box(60, 30);
		final Spacer admin = box(20, 20);
		final Form form = Form.create().row("Name", name).row("A longer label", mail).row(admin);
		layout(form, 600, 200);
		final Widget shortLabel = label(form, 0);
		final Widget longLabel = label(form, 1);
		// the labels: a column as wide as the widest, 12 px before the fields
		final float fieldsLeft = longLabel.getSize().x() + Form.COLUMN_GAP;
		assertEquals(0.0f, shortLabel.getOrigin().x());
		assertEquals(fieldsLeft, name.getOrigin().x(), 1.0f);
		assertEquals(fieldsLeft, mail.getOrigin().x(), 1.0f);
		// the fields take the rest of the width, at their own height
		assertEquals(600.0f - fieldsLeft, name.getSize().x(), 1.0f);
		assertEquals(600.0f - fieldsLeft, mail.getSize().x(), 1.0f);
		assertEquals(30.0f, name.getSize().y());
		// a widget alone: its natural size, under the fields
		assertEquals(new Vector2f(20, 20), admin.getSize());
		assertEquals(fieldsLeft, admin.getOrigin().x(), 1.0f);
		// 8 px between the rows (the y axis goes up)
		assertEquals(Form.ROW_GAP, name.getOrigin().y() - (mail.getOrigin().y() + mail.getSize().y()), 0.5f);
	}

	@Test
	void aFormIsMadeOfRowsOnlyAndIsNoGrid() {
		assertFalse(Grid.class.isAssignableFrom(Form.class), "a compound widget is built by composition");
		assertFalse(MultiContainer.class.isAssignableFrom(Form.class));
		// no setContent / content either: a form is a compound widget (CompoundContentTest)
		assertFalse(SingleContainer.class.isAssignableFrom(Form.class));
		final Form form = Form.create();
		final IllegalArgumentException label = assertThrows(IllegalArgumentException.class,
				() -> form.row(null, new Spacer()));
		assertTrue(label.getMessage().contains("row(widget)"), label.getMessage());
		assertThrows(IllegalArgumentException.class, () -> form.row("Name", null));
		assertThrows(IllegalArgumentException.class, () -> form.row((Widget) null));
		assertEquals(0, form.getRowCount(), "a refused row adds nothing");
		assertEquals(0, TestAccess.treeChildren(form).get(0).getChildren().size(), "and the form is still empty inside");
	}

	@Test
	void theLabelOfATallFieldSitsAtTheTopOfItsRowAndTheOthersAreCentered() {
		final Spacer tall = box(200, 120);
		final Spacer line = box(200, 40);
		final Form form = Form.create().row("Notes", tall).row("Name", line);
		layout(form, 600, 300);
		final Widget notes = label(form, 0);
		final Widget name = label(form, 1);
		// the row of the tall field is as high as the field; the label is at its top
		assertEquals(tall.getOrigin().y() + tall.getSize().y(), notes.getOrigin().y() + notes.getSize().y(), 0.5f);
		// the row of the line is as high as the field; the label is centered against it, as before
		final float labelMiddle = name.getOrigin().y() + name.getSize().y() / 2.0f;
		final float fieldMiddle = line.getOrigin().y() + line.getSize().y() / 2.0f;
		assertEquals(fieldMiddle, labelMiddle, 1.0f);
	}

	@Test
	void withOnlyWidgetsAloneNothingIsLeftEmptyAtTheLeft() {
		final Spacer first = box(50, 20);
		final Spacer second = box(70, 20);
		final Form alone = Form.create().row(first).row(second);
		layout(alone, 400, 100);
		assertEquals(0.0f, first.getOrigin().x(), 0.5f, "no gap before the column of the fields");
		assertEquals(0.0f, second.getOrigin().x(), 0.5f);
		// a labelled row brings the labels' column and its gap
		final Spacer field = box(100, 30);
		final Spacer button = box(40, 20);
		final Form mixed = Form.create().row(button).row("Name", field);
		layout(mixed, 400, 100);
		assertEquals(label(mixed, 1).getSize().x() + Form.COLUMN_GAP, button.getOrigin().x(), 1.0f);
		assertEquals(button.getOrigin().x(), field.getOrigin().x(), 0.5f);
	}

	@Test
	void theGapsTheColumnWidthAndThePaddingAreTheOnesAsked() {
		final Spacer name = box(100, 30);
		final Spacer mail = box(100, 30);
		final Form form = Form.create().row("Name", name).row("Mail", mail).gap(20, 5).columnWidth(0, 90).padding(10);
		layout(form, 600, 200);
		assertEquals(10.0f + 90.0f + 20.0f, name.getOrigin().x(), 1.0f);
		assertEquals(5.0f, name.getOrigin().y() - (mail.getOrigin().y() + mail.getSize().y()), 0.5f);
		assertEquals(10.0f, label(form, 0).getOrigin().x(), 0.5f);
		// stretches across its slot as a layout does, grows when told to
		assertTrue(TestAccess.fillsSlot(form));
	}

	/** The vertical distance between the bottom of a widget and the top of the one under it. */
	private static float gapBetween(final Widget above, final Widget below) {
		return above.getOrigin().y() - (below.getOrigin().y() + below.getSize().y());
	}

	@Test
	void rowsWithoutErrorAreEvenlySpaced() {
		final Spacer name = box(100, 30);
		final Spacer mail = box(100, 30);
		final Spacer phone = box(100, 30);
		final Form form = Form.create().row("Name", name).row("E-mail", mail).row("Phone", phone);
		layout(form, 600, 300);
		assertEquals(Form.ROW_GAP, gapBetween(name, mail), 0.5f);
		assertEquals(Form.ROW_GAP, gapBetween(mail, phone), 0.5f);
		assertEquals(3 * 30 + 2 * Form.ROW_GAP, form.getMeasuredMinSize().y(), 0.5f);
	}

	@Test
	void aRowGrowsWithItsErrorAndShrinksBackWhenTheErrorGoes() {
		final Spacer name = box(100, 30);
		final Spacer mail = box(100, 30);
		final Form form = Form.create().row("Name", name).row("E-mail", mail);
		layout(form, 600, 300);
		final float before = form.getMeasuredMinSize().y();
		form.error(name, "The name is required");
		layout(form, 600, 300);
		final Label error = (Label) ((Grid) TestAccess.treeChildren(form).get(0)).getAt(1, 1);
		assertTrue(error.isVisible());
		assertEquals("The name is required", error.getText());
		assertTrue(form.getMeasuredMinSize().y() > before + 10.0f, "the row is higher by the message");
		// the message is under its field, close to it, and the next row follows it by the usual gap
		assertEquals(Form.ERROR_GAP, gapBetween(name, error), 0.5f);
		assertEquals(Form.ROW_GAP, gapBetween(error, mail), 0.5f);
		form.error(name, null);
		layout(form, 600, 300);
		assertEquals(before, form.getMeasuredMinSize().y(), 0.5f);
		assertEquals(Form.ROW_GAP, gapBetween(name, mail), 0.5f);
		form.error(name, "");
		assertFalse(error.isVisible());
	}

	private static final String LONG_MESSAGE = "The name is required, give the first and the last name of the person "
			+ "and no more than that";

	@Test
	void aLongErrorMessageWrapsOnTheWidthOfItsFieldAndAddsNoWidthToTheForm() {
		final TextField name = TextField.create();
		final Form form = Form.create().row("Name", name);
		layout(form, 400, 300);
		final float natural = form.getMeasuredMinSize().x();
		form.error(name, "Short");
		layout(form, 400, 300);
		final Label message = (Label) ((Grid) TestAccess.treeChildren(form).get(0)).getAt(1, 1);
		final float oneLine = message.getSize().y();
		form.error(name, LONG_MESSAGE);
		layout(form, 400, 300);
		assertTrue(LONG_MESSAGE.length() >= 70);
		assertEquals(natural, form.getMeasuredMinSize().x(), 0.5f, "the message is no part of the natural width");
		assertTrue(form.getMeasuredMinSize().x() <= 400, "the form fits its window: " + form.getMeasuredMinSize());
		assertTrue(message.getSize().x() <= name.getSize().x() + 1.0f, "the message is no wider than its field: "
				+ message.getSize() + " / " + name.getSize());
		assertEquals(name.getOrigin().x(), message.getOrigin().x(), 0.5f, "under its field");
		assertTrue(message.getSize().y() > 1.5f * oneLine, "it wraps on several lines: " + message.getSize().y() + " / "
				+ oneLine);
		assertTrue(message.getOrigin().y() >= form.getOrigin().y() - 0.5f, "inside the form: the form is as high as it needs");
	}

	@Test
	void aTextFieldIsMarkedInvalidWithItsError() {
		final TextField name = TextField.create();
		final Spacer other = box(10, 10);
		final Form form = Form.create().row("Name", name).row("Other", other);
		form.error(name, "Give a name");
		assertTrue(name.isInvalid());
		form.error(name, null);
		assertFalse(name.isInvalid());
		assertThrows(IllegalArgumentException.class, () -> form.error(box(1, 1), "x"));
		assertThrows(IllegalArgumentException.class, () -> form.error(null, "x"));
	}

	/** The first widget of a type in the tree of a widget. */
	private static <W extends Widget> W inside(final Widget root, final Class<W> type) {
		if (type.isInstance(root)) {
			return type.cast(root);
		}
		for (final Widget child : TestAccess.treeChildren(root)) {
			final W found = inside(child, type);
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	@Test
	void everyKindOfFieldTakesTheDangerFrameWithItsError() {
		final TextField text = TextField.create();
		final NumberField number = NumberField.create();
		final Select<String> select = Select.create("Family", "Work");
		final CheckBox check = CheckBox.create("Administrator");
		final RadioGroup<String> radios = RadioGroup.<String>vertical().add("a", "A").add("b", "B");
		final Form form = Form.create().row("Text", text).row("Number", number).row("Select", select)
				.row("Radios", radios).row(check);
		form.error(text, "x").error(number, "x").error(select, "x").error(radios, "x").error(check, "x");
		assertTrue(text.isInvalid());
		assertTrue(number.isInvalid());
		assertTrue(select.isInvalid());
		assertTrue(check.isInvalid());
		assertTrue(radios.isInvalid());
		assertTrue((select.getStyleState() & StyleState.INVALID) != 0, "the frame of the select");
		assertTrue((inside(check, CheckMark.class).getStyleState() & StyleState.INVALID) != 0, "the box of the tick");
		for (final RadioButton radio : radios.getRadioButtons()) {
			assertTrue((inside(radio, RadioMark.class).getStyleState() & StyleState.INVALID) != 0, "the ring of a radio");
		}
		final Color danger = ThemeManager.color("danger", null);
		assertEquals(danger, ThemeManager.style("Select").color("border-color", StyleState.INVALID));
		assertEquals(danger, ThemeManager.style("CheckMark").color("border-color", StyleState.INVALID));
		assertEquals(danger, ThemeManager.style("RadioMark").color("ring-color", StyleState.INVALID));
		// a radio added later is marked too, and a field is valid again without its error
		radios.add("c", "C");
		assertTrue((inside(radios.getRadioButtons().get(2), RadioMark.class).getStyleState() & StyleState.INVALID) != 0);
		form.error(text, null).error(number, null).error(select, null).error(radios, null).error(check, null);
		assertFalse(text.isInvalid() || number.isInvalid() || select.isInvalid() || check.isInvalid() || radios.isInvalid());
		assertEquals(0, select.getStyleState() & StyleState.INVALID);
		for (final RadioButton radio : radios.getRadioButtons()) {
			assertEquals(0, inside(radio, RadioMark.class).getStyleState() & StyleState.INVALID);
		}
	}

	@Test
	void anErrorLabelHiddenByTheApplicationStaysHiddenWhateverItsText() {
		final Label error = Label.error("");
		assertFalse(error.isVisible(), "no text, no room");
		error.setText("Wrong");
		assertTrue(error.isVisible());
		error.setVisible(false);
		error.setText("Still wrong");
		assertFalse(error.isVisible(), "hidden by the application: a new text does not show it");
		error.visible(true);
		assertTrue(error.isVisible());
		error.setText("");
		assertFalse(error.isVisible());
		error.setText("Wrong again");
		assertTrue(error.isVisible());
	}

	@Test
	void anEmptyErrorLabelTakesNoRoomInAColumn() {
		final Spacer top = box(100, 30);
		final Spacer bottom = box(100, 30);
		final Label error = Label.error("");
		final Column column = Column.of(top, error, bottom).gap(8);
		layout(column, 300, 200);
		assertEquals(8.0f, gapBetween(top, bottom), 0.5f);
		error.setText("Wrong");
		layout(column, 300, 200);
		assertTrue(gapBetween(top, bottom) > 16.0f);
	}
}
