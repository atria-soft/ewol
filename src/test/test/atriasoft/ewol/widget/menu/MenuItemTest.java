package test.atriasoft.ewol.widget.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicBoolean;

import org.atriasoft.ewol.widget.menu.MenuItem;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import test.atriasoft.ewol.UserInput;

class MenuItemTest {

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@Test
	void testFactoryCreate() {
		final MenuItem item = MenuItem.create("Copy");
		assertNotNull(item);
		assertEquals("Copy", item.getText());
	}

	@Test
	void testDefaultEnabled() {
		final MenuItem item = MenuItem.create("Test");
		assertFalse(item.isDisabled(), "item should be enabled by default");
	}

	@Test
	void testDisable() {
		final MenuItem item = MenuItem.create("Test");
		final MenuItem result = item.disabled(true);
		assertEquals(item, result, "fluent disabled() should return same instance");
		assertTrue(item.isDisabled());
	}

	@Test
	void testReEnable() {
		final MenuItem item = MenuItem.create("Test");
		item.disabled(true);
		assertTrue(item.isDisabled());
		item.disabled(false);
		assertFalse(item.isDisabled());
	}

	@Test
	void testDefaultHovered() {
		final MenuItem item = MenuItem.create("Test");
		assertFalse(item.isHovered(), "item should not be hovered by default");
	}

	@Test
	void testSetHovered() {
		final MenuItem item = MenuItem.create("Test");
		item.setHovered(true);
		assertTrue(item.isHovered());
		item.setHovered(false);
		assertFalse(item.isHovered());
	}

	@Test
	void aClickRunsTheClickListeners() {
		final MenuItem item = MenuItem.create("Test");
		final AtomicBoolean called = new AtomicBoolean(false);
		item.onClick(() -> called.set(true));
		UserInput.click(item);
		assertTrue(called.get(), "onClick callback should be invoked on a click");
	}

	@Test
	void aDisabledItemIsNotClicked() {
		final MenuItem item = MenuItem.create("Test").disabled(true);
		final AtomicBoolean called = new AtomicBoolean(false);
		item.onClick(() -> called.set(true));
		UserInput.click(item);
		assertFalse(called.get(), "a disabled item takes no click");
	}

	@Test
	void testFluentChaining() {
		final MenuItem item = MenuItem.create("Save")
				.shortcut("ctrl+s")
				.disabled(false)
				.onClick(() -> {});
		assertNotNull(item);
		assertEquals("Save", item.getText());
		assertFalse(item.isDisabled());
	}
}
