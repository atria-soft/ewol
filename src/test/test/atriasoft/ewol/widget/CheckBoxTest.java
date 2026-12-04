package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.Widget;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import test.atriasoft.ewol.UserInput;
import org.atriasoft.ewol.internal.WidgetInternals;

class CheckBoxTest {

	private CheckBox checkBox;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void setUp() {
		this.checkBox = new CheckBox("Test Label");
	}

	@Test
	void testDefaultState() {
		assertFalse(this.checkBox.isChecked(), "CheckBox should be unchecked by default");
		assertEquals("Test Label", this.checkBox.getText(), "Label should match constructor argument");
	}

	@Test
	void testDefaultConstructor() {
		final CheckBox defaultCheckBox = new CheckBox();
		assertEquals("No Label", defaultCheckBox.getText(), "Default label should be 'No Label'");
	}

	@Test
	void testSetValue() {
		this.checkBox.setChecked(true);
		assertTrue(this.checkBox.isChecked(), "CheckBox should be checked after setting value to true");

		this.checkBox.setChecked(false);
		assertFalse(this.checkBox.isChecked(), "CheckBox should be unchecked after setting value to false");
	}

	@Test
	void testToggle() {
		assertFalse(this.checkBox.isChecked(), "Initial state should be unchecked");

		this.checkBox.toggle();
		assertTrue(this.checkBox.isChecked(), "After toggle, should be checked");

		this.checkBox.toggle();
		assertFalse(this.checkBox.isChecked(), "After second toggle, should be unchecked");
	}

	@Test
	void testSetLabel() {
		this.checkBox.setText("New Label");
		assertEquals("New Label", this.checkBox.getText(), "Label should be updated");
	}

	@Test
	void onlyTheUserEmitsChange() {
		final List<Boolean> seen = new ArrayList<>();
		this.checkBox.onChange(seen::add);
		this.checkBox.setChecked(true);
		this.checkBox.toggle();
		assertTrue(seen.isEmpty(), "setChecked and toggle never emit");
		// the click goes to the part of the box under the pointer: the mark, or its label
		WidgetInternals.measure(this.checkBox);
		WidgetInternals.setSize(this.checkBox, new Vector2f(200, 30));
		WidgetInternals.onLayout(this.checkBox);
		final Widget onMark = TestAccess.getWidgetAtPos(this.checkBox, new Vector2f(8, 15));
		assertNotNull(onMark);
		UserInput.click(onMark);
		assertEquals(List.of(true), seen, "a click toggles the box and tells it");
		UserInput.click(TestAccess.getWidgetAtPos(this.checkBox, new Vector2f(150, 15)));
		assertEquals(List.of(true, false), seen, "a click on its label too");
	}
}
