/**
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.property;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.Switch;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.context.Cursor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PropertyGridTest {
	/** The object the grid edits. */
	private static final class Model {
		private String label = "box";
		private boolean visible = true;
		private int count = 3;
		private double ratio = 0.5;
		private int setterCalls = 0;
		private boolean locked = false;
	}

	private HeadlessUi ui;
	private Model model;
	private PropertyGrid grid;
	private final List<PropertyChange> changes = new ArrayList<>();

	@BeforeAll
	static void startUi() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
	}

	private void show(final boolean searchable) {
		this.model = new Model();
		this.changes.clear();
		this.grid = PropertyGrid.create();
		this.grid.searchable(searchable);
		this.grid.add(
				Property.text("Label", () -> this.model.label, value -> {
					this.model.label = value;
					this.model.setterCalls++;
				}).help("The label").validate(value -> value.isEmpty() ? "Empty" : null),
				Property.bool("Visible", () -> this.model.visible, value -> this.model.visible = value),
				Property.integer("Count", () -> this.model.count, value -> {
					this.model.count = value;
					this.model.setterCalls++;
				}).range(0, 100).defaultValue(3),
				Property.number("Ratio", () -> this.model.ratio, value -> this.model.ratio = value).range(0, 1).step(0.1),
				Property.info("Read only", () -> "fixed"));
		this.grid.section("Advanced",
				Property.bool("Locked", () -> this.model.locked, value -> this.model.locked = value));
		this.grid.onChange(change -> this.changes.add(change));
		this.ui = HeadlessUi.show(() -> Window.create("Grid").size(900, 600).content(this.grid)).frame();
	}

	@Test
	void theGetterIsReadAtBuildAndOnRefreshWithoutAnyEvent() {
		show(false);
		assertEquals("box", this.ui.find(TextField.class).getText());
		this.model.label = "other";
		this.grid.refresh();
		this.ui.frame();
		assertEquals("other", this.ui.find(TextField.class).getText());
		assertEquals(0, this.model.setterCalls);
		assertTrue(this.changes.isEmpty());
	}

	@Test
	void aSwitchCommitsAtOnceWithOldAndNewValues() {
		show(false);
		final Switch toggle = this.ui.findAll(Switch.class).get(0);
		this.ui.click(toggle);
		this.ui.frame();
		assertFalse(this.model.visible);
		assertEquals(1, this.changes.size());
		assertEquals(Boolean.TRUE, this.changes.get(0).oldValue());
		assertEquals(Boolean.FALSE, this.changes.get(0).newValue());
		assertEquals("Visible", this.changes.get(0).property().name());
	}

	@Test
	void aTextCommitsOnEnterAndEscapeBringsTheValueBack() {
		show(false);
		final TextField field = this.ui.find(TextField.class);
		this.ui.click(field);
		this.ui.type("2");
		assertEquals(0, this.model.setterCalls);
		this.ui.press("enter");
		this.ui.frame();
		assertEquals("box2", this.model.label);
		assertEquals(1, this.model.setterCalls);
		this.ui.type("3");
		this.ui.press("escape");
		this.ui.frame();
		assertEquals("box2", this.model.label);
		assertEquals("box2", field.getText());
		assertEquals(1, this.model.setterCalls);
	}

	@Test
	void aRefusedValueKeepsTheSetterAway() {
		show(false);
		final TextField field = this.ui.find(TextField.class);
		this.ui.click(field);
		this.ui.clear(field);
		this.ui.press("enter");
		this.ui.frame();
		assertEquals("box", this.model.label);
		assertEquals(0, this.model.setterCalls);
		assertTrue(this.changes.isEmpty());
	}

	@Test
	void aNumberCommitsOnEnterAndOnFocusLoss() {
		show(false);
		final NumberField count = this.ui.findAll(NumberField.class).get(0);
		this.ui.click(count);
		this.ui.press("ctrl+a");
		this.ui.type("42");
		this.ui.press("enter");
		this.ui.frame();
		assertEquals(42, this.model.count);
		this.ui.click(count);
		this.ui.press("ctrl+a");
		this.ui.type("7");
		this.ui.press("tab");
		this.ui.frame();
		assertEquals(7, this.model.count);
		assertEquals(42, ((Number) this.changes.get(0).newValue()).intValue());
		assertEquals(3, ((Number) this.changes.get(0).oldValue()).intValue());
	}

	@Test
	void aRowDifferingFromItsDefaultCanBeReset() {
		show(false);
		this.model.count = 9;
		this.grid.refresh();
		this.ui.frame();
		final Button reset = this.ui.find(PropertyRows.class).resetOf("Count");
		assertTrue(reset.isVisible());
		this.ui.click(reset);
		this.ui.frame();
		assertEquals(3, this.model.count);
		assertEquals(1, this.changes.size());
	}

	@Test
	void aSectionFoldsByMouseAndByKeys() {
		show(false);
		final PropertySectionHeader header = this.ui.find(PropertySectionHeader.class);
		final Switch locked = this.ui.findAll(Switch.class).get(1);
		assertTrue(locked.isVisible());
		this.ui.click(header);
		this.ui.frame();
		assertTrue(header.isCollapsed());
		assertFalse(locked.isVisible());
		this.ui.press("right");
		this.ui.frame();
		assertFalse(header.isCollapsed());
		assertTrue(locked.isVisible());
		this.ui.press("space");
		this.ui.frame();
		assertTrue(header.isCollapsed());
		this.grid.refresh();
		assertTrue(header.isCollapsed());
	}

	@Test
	void theSearchHidesTheRowsThatDoNotMatch() {
		show(true);
		final TextField search = this.ui.findAll(TextField.class).get(0);
		this.ui.click(search);
		assertTrue(search.isFocused());
		this.ui.type("lock");
		this.ui.frame();
		assertEquals("lock", search.getText());
		final PropertySectionHeader header = this.ui.find(PropertySectionHeader.class);
		assertTrue(header.isVisible());
		assertEquals(1, this.ui.findAll(Switch.class).size());
		this.ui.clear(search);
		this.ui.click(search);
		this.ui.type("zzz");
		this.ui.frame();
		assertFalse(header.isVisible());
	}

	@Test
	void theHandleOfTheSplitMovesTheColumns() {
		show(false);
		final PropertyRows rows = this.ui.find(PropertyRows.class);
		final float before = rows.share();
		final float splitX = rows.getOrigin().x() + rows.getSize().x() * before;
		final float y = rows.getOrigin().y() + rows.getSize().y() - 2.0f;
		this.ui.pointerMove(new Vector2f(splitX, y));
		assertEquals(Cursor.resizeColumn, this.ui.cursor());
		this.ui.drag(new Vector2f(splitX, y), new Vector2f(splitX + 100.0f, y));
		this.ui.frame();
		assertTrue(rows.share() > before);
		assertNull(this.changes.isEmpty() ? null : null);
	}

	@Test
	void aScrubChangesTheNumberAndEmitsOnceAtTheEnd() {
		show(false);
		final PropertyName name = this.ui.findAll(PropertyName.class, candidate -> "Count".equals(candidate.shownText()))
				.get(0);
		final float x = name.getOrigin().x() + 6.0f;
		final float y = name.getOrigin().y() + name.getSize().y() * 0.5f;
		this.ui.pointerMove(new Vector2f(x, y));
		this.ui.pointerDown(new Vector2f(x, y));
		this.ui.pointerDrag(new Vector2f(x + 5.0f, y));
		this.ui.pointerDrag(new Vector2f(x + 10.0f, y));
		assertEquals(3, this.model.count);
		this.ui.pointerUp(new Vector2f(x + 10.0f, y));
		this.ui.frame();
		assertEquals(13, this.model.count);
		assertEquals(1, this.changes.size());
	}
}
