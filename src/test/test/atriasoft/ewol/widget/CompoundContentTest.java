package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Modifier;
import java.util.List;

import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.ColorPicker;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.RadioButton;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.Section;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.Widget;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * A compound widget (made of widgets of its own) keeps its parts: the children calls that would break them throw,
 * the one that has a place for the user's widget (the content of a radio) puts it there, and a select shows its
 * selection in the widget its author gives.
 */
class CompoundContentTest {

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	/** A select that shows its selection in a widget of its own (here a label that counts its updates). */
	private static final class CountedSelect extends Select<String> {
		private final Label shown;
		int updates = 0;

		CountedSelect() {
			final Label label = new Label("");
			this.shown = label;
			setDisplay(label);
		}

		@Override
		protected void updateDisplay() {
			// the constructor of the select calls it before this one has its label
			if (this.shown == null) {
				return;
			}
			this.updates++;
			final int index = getSelectedIndex();
			this.shown.setText(index >= 0 ? "> " + getItem(index) : "-");
		}

		Label shown() {
			return this.shown;
		}
	}

	@Test
	void aSelectShowsItsSelectionInTheWidgetItsAuthorGives() {
		final CountedSelect select = new CountedSelect();
		assertEquals("-", select.shown().getText());
		select.items("a", "b", "c").selectedIndex(2);
		assertEquals("> c", select.shown().getText());
		assertTrue(select.updates >= 2);
		// it took the place of the label of the select, before the arrow
		final List<Widget> row = select.getContent().getChildren();
		assertSame(select.shown(), row.get(0));
		assertEquals(2, row.size());
	}

	@Test
	void aSelectRefusesANullDisplay() {
		assertThrows(IllegalArgumentException.class, () -> new Select<String>() {
			{
				setDisplay(null);
			}
		});
	}

	@Test
	void theCompoundsWithoutAPlaceForAWidgetRefuseOne() {
		final Widget other = new Spacer();
		final Select<String> select = Select.create("a");
		final Widget row = select.getContent();
		assertThrows(IllegalStateException.class, () -> select.content(other));
		assertSame(row, select.getContent());
		assertThrows(IllegalStateException.class, () -> new ColorPicker().content(other));
		assertThrows(IllegalStateException.class, () -> CheckBox.create("ok").content(other));
		assertThrows(IllegalStateException.class, () -> Section.create("Audio").content(other));
	}

	@Test
	void aNumberFieldKeepsItsEntryAndItsButtons() {
		final NumberField field = new NumberField();
		final int parts = field.getChildren().size();
		final Widget other = new Spacer();
		assertThrows(IllegalStateException.class, () -> field.add(other));
		assertThrows(IllegalStateException.class, () -> field.insert(0, other));
		assertThrows(IllegalStateException.class, () -> field.remove(field.getChildren().get(0)));
		assertThrows(IllegalStateException.class, () -> field.replace(field.getChildren().get(0), other));
		assertThrows(IllegalStateException.class, () -> field.setChildren(List.of(other)));
		assertThrows(IllegalStateException.class, field::clear);
		assertEquals(parts, field.getChildren().size());
	}

	@Test
	void theContentOfARadioGoesNextToItsMark() {
		final RadioButton radio = RadioButton.create("first");
		final Label second = new Label("second");
		radio.content(second);
		assertSame(second, radio.getContent());
		assertEquals("second", radio.getText());
		// the mark stays, the first label left
		final List<Widget> row = radio.getChildren().get(0).getChildren();
		assertEquals(2, row.size());
		assertSame(radio.getIndicator(), row.get(0));
		assertSame(second, row.get(1));
		assertThrows(IllegalArgumentException.class, () -> radio.setContent(null));
		radio.clearContent();
		assertNull(radio.getContent());
		assertEquals(1, radio.getChildren().get(0).getChildren().size());
	}

	@Test
	void theCompoundWidgetsAreFinal() {
		for (final Class<?> type : List.of(Button.class, CheckBox.class, RadioButton.class, RadioGroup.class, Section.class)) {
			assertTrue(Modifier.isFinal(type.getModifiers()), type.getSimpleName() + " is final");
		}
	}
}
