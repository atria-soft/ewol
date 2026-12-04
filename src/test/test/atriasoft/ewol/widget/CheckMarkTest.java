package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.widget.CheckMark;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import test.atriasoft.ewol.UserInput;

class CheckMarkTest {

	private CheckMark tick;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void setUp() {
		this.tick = new CheckMark();
	}

	@Test
	void testDefaultState() {
		assertFalse(this.tick.isChecked(), "CheckMark should be unchecked by default");
		assertFalse(this.tick.isPressed(), "CheckMark should not be pressed by default");
	}

	@Test
	void testSetValue() {
		this.tick.setChecked(true);
		assertTrue(this.tick.isChecked(), "CheckMark should be checked after setting value to true");

		this.tick.setChecked(false);
		assertFalse(this.tick.isChecked(), "CheckMark should be unchecked after setting value to false");
	}

	@Test
	void testToggle() {
		assertFalse(this.tick.isChecked(), "Initial state should be unchecked");

		this.tick.toggle();
		assertTrue(this.tick.isChecked(), "After toggle, should be checked");

		this.tick.toggle();
		assertFalse(this.tick.isChecked(), "After second toggle, should be unchecked");
	}

	@Test
	void onlyTheUserEmitsChange() {
		final List<Boolean> seen = new ArrayList<>();
		this.tick.onChange(seen::add);
		this.tick.setChecked(true);
		this.tick.toggle();
		assertTrue(seen.isEmpty(), "setChecked and toggle never emit");
		UserInput.click(this.tick);
		assertEquals(List.of(true), seen, "a click toggles the mark and tells it");
	}

	@Test
	void testIsChecked() {
		this.tick.setChecked(true);
		assertTrue(this.tick.isChecked(), "isChecked should return true");

		this.tick.setChecked(false);
		assertFalse(this.tick.isChecked(), "isChecked should return false");
	}
}
