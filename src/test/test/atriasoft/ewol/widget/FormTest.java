package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.Form;
import org.atriasoft.ewol.widget.Label;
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
		final Widget label = form.getAt(0, 0);
		assertInstanceOf(Label.class, label);
		assertEquals("Name", ((Label) label).getText());
		assertSame(name, form.getAt(0, 1));
		assertSame(admin, form.getAt(1, 1), "a widget alone is in the column of the fields");
		assertEquals(null, form.getAt(1, 0));
	}

	@Test
	void theFieldsFillTheirColumnAndAWidgetAloneKeepsItsSize() {
		final Spacer name = box(100, 30);
		final Spacer mail = box(60, 30);
		final Spacer admin = box(20, 20);
		final Form form = Form.create().row("Name", name).row("A longer label", mail).row(admin);
		layout(form, 600, 200);
		final Widget shortLabel = form.getAt(0, 0);
		final Widget longLabel = form.getAt(1, 0);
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
	void aFormIsMadeOfRowsOnly() {
		final Form form = Form.create();
		final IllegalStateException add = assertThrows(IllegalStateException.class,
				() -> form.add(new Spacer(), 0, 0));
		assertTrue(add.getMessage().contains("row(\"Label\", field)"), add.getMessage());
		assertThrows(IllegalStateException.class, () -> form.addRow(new Spacer(), new Spacer()));
		final IllegalArgumentException label = assertThrows(IllegalArgumentException.class,
				() -> form.row(null, new Spacer()));
		assertTrue(label.getMessage().contains("row(widget)"), label.getMessage());
		assertThrows(IllegalArgumentException.class, () -> form.row("Name", null));
		assertThrows(IllegalArgumentException.class, () -> form.row((Widget) null));
		assertEquals(0, form.getRowCount(), "a refused row adds nothing");
	}
}
