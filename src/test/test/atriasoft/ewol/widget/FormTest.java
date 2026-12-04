package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.Form;
import org.atriasoft.ewol.widget.Grid;
import org.atriasoft.ewol.widget.MultiContainer;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.Widget;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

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
		return ((Grid) form.getChildWidgets().get(0)).getAt(row, 0);
	}

	private static void layout(final Form form, final float width, final float height) {
		form.calculateMinMaxSize();
		form.setOrigin(Vector2f.ZERO);
		form.setSize(new Vector2f(width, height));
		form.onChangeSize();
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
		final Form form = Form.create();
		final Widget other = new Spacer();
		final Map<String, Runnable> calls = new LinkedHashMap<>();
		calls.put("setSubWidget", () -> form.setSubWidget(other));
		calls.put("child", () -> form.child(other));
		calls.put("subWidgetRemove", form::subWidgetRemove);
		calls.put("subWidgetReplace", () -> form.subWidgetReplace(other, other));
		calls.put("subWidgetUnLink", form::subWidgetUnLink);
		for (final Map.Entry<String, Runnable> call : calls.entrySet()) {
			final IllegalStateException refused = assertThrows(IllegalStateException.class, () -> call.getValue().run(),
					call.getKey());
			assertTrue(refused.getMessage().contains("row(\"Label\", field)"), refused.getMessage());
		}
		final IllegalArgumentException label = assertThrows(IllegalArgumentException.class,
				() -> form.row(null, new Spacer()));
		assertTrue(label.getMessage().contains("row(widget)"), label.getMessage());
		assertThrows(IllegalArgumentException.class, () -> form.row("Name", null));
		assertThrows(IllegalArgumentException.class, () -> form.row((Widget) null));
		assertEquals(0, form.getRowCount(), "a refused row adds nothing");
		assertEquals(0, form.getChildWidgets().get(0).getChildWidgets().size(), "and the form is still empty inside");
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
		assertTrue(form.fillsSlot());
	}
}
