package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Composer;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.ProgressBar;
import org.atriasoft.ewol.widget.RadioButton;
import org.atriasoft.ewol.widget.Section;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/** The JavaBean accessors of the widgets (getX / setX / isX), and the booleans that turned positive. */
class WidgetAccessorsTest {

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@Test
	void visibleIsTheOppositeOfHidden() {
		final Label label = Label.create("x");
		assertTrue(label.isVisible(), "a new widget is visible");
		label.setVisible(false);
		assertFalse(label.isVisible());
		label.setVisible(true);
		assertTrue(label.isVisible());
		assertFalse(label.visible(false).isVisible(), "the fluent visible(false) hides");
		assertTrue(label.visible(true).isVisible(), "the fluent visible(true) shows");
	}

	@Test
	void visibleAttributeOfTheXml() {
		final Widget shown = Composer.composerGenerateString("<Composer><Label visible=\"true\">a</Label></Composer>");
		assertNotNull(shown);
		assertTrue(shown.isVisible());
		final Widget hidden = Composer.composerGenerateString("<Composer><Label visible=\"false\">a</Label></Composer>");
		assertNotNull(hidden);
		assertFalse(hidden.isVisible(), "visible=\"false\" hides the widget");
	}

	@Test
	void focusableAndDisabled() {
		final Button button = Button.create("OK");
		assertTrue(button.isFocusable());
		button.setFocusable(false);
		assertFalse(button.isFocusable());
		assertFalse(button.isSelfDisabled());
		button.setDisabled(true);
		assertTrue(button.isDisabled());
		assertTrue(button.isSelfDisabled());
	}

	@Test
	void textAccessors() {
		final Label label = Label.create("one");
		assertEquals("one", label.getText());
		label.setText("two");
		assertEquals("two", label.getText());
		final TextField field = TextField.create().text("abc").placeholder("Name").maxLength(5);
		assertEquals("abc", field.getText());
		assertEquals("Name", field.getPlaceholder());
		assertEquals(5, field.getMaxLength());
		field.setPlaceholder("Other");
		assertEquals("Other", field.getPlaceholder());
		final CheckBox box = CheckBox.create("Admin");
		assertEquals("Admin", box.getText());
		box.text("Root");
		assertEquals("Root", box.getText());
	}

	@Test
	void checkedAccessors() {
		final CheckBox box = CheckBox.create("a");
		assertFalse(box.isChecked());
		box.setChecked(true);
		assertTrue(box.isChecked());
		final RadioButton radio = RadioButton.create("r").checked(true);
		assertTrue(radio.isChecked());
		final Section section = Section.create("s").checkable(true);
		assertTrue(section.isChecked());
		section.setChecked(false);
		assertFalse(section.isChecked());
		final Button button = Button.create("b").checked(true);
		assertTrue(button.isChecked());
	}

	@Test
	void numbersAndProgress() {
		final NumberField number = NumberField.create().decimals(2).range(0, 10_000).value(150);
		assertEquals(2, number.getDecimals());
		assertEquals(150, number.getValue());
		assertEquals(10_000, number.getMax());
		final ProgressBar bar = ProgressBar.create().progress(0.25f);
		assertEquals(0.25f, bar.getProgress(), 0.0001f);
		bar.setProgress(2.0f);
		assertEquals(1.0f, bar.getProgress(), 0.0001f, "the progress is clamped to 1");
	}
}
