/**
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.property;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.context.EwolContext;
import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.Switch;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PropertyGridTest {
	private enum Kind { A, B }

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
		assertEquals(2, this.ui.findAll(Switch.class).size());
		this.ui.click(search);
		assertTrue(search.isFocused());
		this.ui.type("lock");
		this.ui.frame();
		assertEquals("lock", search.getText());
		final PropertySectionHeader header = this.ui.find(PropertySectionHeader.class);
		assertTrue(header.isVisible());
		final List<Switch> switches = this.ui.findAll(Switch.class);
		assertEquals(1, switches.size());
		final Switch locked = switches.get(0);
		this.ui.click(locked);
		this.ui.frame();
		assertTrue(this.model.locked);
		assertEquals("Locked", this.changes.get(0).property().name());
		this.ui.clear(search);
		this.ui.click(search);
		this.ui.type("zzz");
		this.ui.frame();
		assertFalse(header.isVisible());
		assertEquals(0, this.ui.findAll(Switch.class).size());
		assertEquals(1, this.ui.findAll(Label.class, label -> ETranslate.tr("ewol.property.empty").equals(label.getDisplayedText()))
				.size());
	}

	/** A grid of a few rows of one kind that the tests of the disabled and read only rows share. */
	private void showRows(final Property<?>... properties) {
		this.model = new Model();
		this.changes.clear();
		this.grid = PropertyGrid.create();
		this.grid.add(properties);
		this.grid.onChange(change -> this.changes.add(change));
		this.ui = HeadlessUi.show(() -> Window.create("Grid").size(900, 600).content(this.grid)).frame();
	}

	private PropertyName nameOf(final String text) {
		return this.ui.findAll(PropertyName.class, candidate -> text.equals(candidate.shownText())).get(0);
	}

	private Vector2f centerOf(final PropertyName name) {
		return new Vector2f(name.getOrigin().x() + 6.0f, name.getOrigin().y() + name.getSize().y() * 0.5f);
	}

	/** Press on a name and move the pointer by 5 pixels. */
	private Vector2f startScrub(final PropertyName name) {
		final Vector2f point = centerOf(name);
		this.ui.pointerMove(point);
		this.ui.pointerDown(point);
		this.ui.pointerDrag(new Vector2f(point.x() + 5.0f, point.y()));
		return point;
	}

	private void moveWith(final KeySpecial special, final Vector2f point) {
		EwolContext.getContext().onPointer(special, KeyType.mouse, 1, point, KeyStatus.move);
		this.ui.frame();
	}

	@Test
	void aScrubOnADisabledOrReadOnlyRowChangesNothing() {
		final boolean[] enabled = { false };
		showRows(Property.integer("Count", () -> this.model.count, value -> {
			this.model.count = value;
			this.model.setterCalls++;
		}).range(0, 100).enabled(() -> enabled[0]), Property.number("Fixed", () -> 2.0, null).range(0, 10));
		for (final String row : new String[] { "Count", "Fixed" }) {
			final PropertyName name = nameOf(row);
			this.ui.pointerMove(centerOf(name));
			assertTrue(this.ui.cursor() != Cursor.resizeColumn);
			final Vector2f point = startScrub(name);
			this.ui.pointerUp(new Vector2f(point.x() + 5.0f, point.y()));
			assertEquals(3, this.model.count);
			assertEquals(0, this.model.setterCalls);
			assertTrue(this.changes.isEmpty());
		}
		assertEquals(2.0, this.ui.findAll(NumberField.class).get(1).getValue());
		// the same row enabled again scrubs
		enabled[0] = true;
		this.grid.refresh();
		this.ui.frame();
		final PropertyName name = nameOf("Count");
		this.ui.pointerMove(centerOf(name));
		assertEquals(Cursor.resizeColumn, this.ui.cursor());
		final Vector2f point = startScrub(name);
		this.ui.pointerUp(new Vector2f(point.x() + 5.0f, point.y()));
		assertEquals(8, this.model.count);
		assertEquals(1, this.changes.size());
	}

	@Test
	void aDisabledRowGivesNothingToTheSetterEvenWhenCommitIsAsked() {
		final boolean[] enabled = { false };
		final Property<Integer> count = Property.integer("Count", () -> this.model.count, value -> {
			this.model.count = value;
			this.model.setterCalls++;
		}).enabled(() -> enabled[0]);
		showRows(count, Property.info("Read only", () -> "fixed"));
		final PropertyRows rows = this.ui.find(PropertyRows.class);
		assertFalse(rows.commit(count, 50));
		assertEquals(3, this.model.count);
		assertEquals(0, this.model.setterCalls);
		assertTrue(this.changes.isEmpty());
		enabled[0] = true;
		assertTrue(rows.commit(count, 50));
		assertEquals(50, this.model.count);
		assertEquals(1, this.changes.size());
	}

	@Test
	void escapeDuringAScrubBringsTheValueBackAndTellsNobody() {
		show(false);
		final PropertyName name = nameOf("Count");
		final Vector2f point = startScrub(name);
		this.ui.pointerDrag(new Vector2f(point.x() + 10.0f, point.y()));
		assertEquals(13, this.ui.findAll(NumberField.class).get(0).getValue());
		this.ui.press("escape");
		this.ui.frame();
		assertEquals(3, this.ui.findAll(NumberField.class).get(0).getValue());
		this.ui.pointerUp(new Vector2f(point.x() + 10.0f, point.y()));
		this.ui.frame();
		assertEquals(3, this.model.count);
		assertEquals(0, this.model.setterCalls);
		assertTrue(this.changes.isEmpty());
	}

	@Test
	void shiftSlowsAndCtrlSpeedsTheScrub() {
		show(false);
		final PropertyName name = nameOf("Count");
		final Vector2f point = centerOf(name);
		this.ui.pointerMove(point);
		this.ui.pointerDown(point);
		final KeySpecial shift = new KeySpecial();
		shift.setShiftLeft(true);
		moveWith(shift, new Vector2f(point.x() + 20.0f, point.y()));
		assertEquals(5, this.ui.findAll(NumberField.class).get(0).getValue());
		final KeySpecial ctrl = new KeySpecial();
		ctrl.setCtrlLeft(true);
		moveWith(ctrl, new Vector2f(point.x() + 23.0f, point.y()));
		assertEquals(35, this.ui.findAll(NumberField.class).get(0).getValue());
		this.ui.pointerUp(new Vector2f(point.x() + 23.0f, point.y()));
		assertEquals(35, this.model.count);
		assertEquals(1, this.changes.size());
	}

	@Test
	void anAbortedPressEndsTheScrubWithoutAValue() {
		show(false);
		final PropertyName name = nameOf("Count");
		final Vector2f point = startScrub(name);
		assertEquals(8, this.ui.findAll(NumberField.class).get(0).getValue());
		EwolContext.getContext().transferInput(name, this.ui.find(PropertyRows.class));
		this.ui.frame();
		assertEquals(3, this.ui.findAll(NumberField.class).get(0).getValue());
		this.ui.pointerUp(new Vector2f(point.x() + 5.0f, point.y()));
		assertEquals(3, this.model.count);
		assertEquals(0, this.model.setterCalls);
		assertTrue(this.changes.isEmpty());
	}

	@Test
	void theSplitFollowsTheThemeUntilTheUserDragsIt() {
		show(false);
		final PropertyRows rows = this.ui.find(PropertyRows.class);
		final float themed = rows.share();
		assertEquals(0.4f, themed, 0.001f);
		try {
			ThemeManager.defineStyle("PropertyGrid", StyleDefinition.create().set("name-share", 70.0f));
			this.ui.frame();
			assertEquals(0.7f, rows.share(), 0.001f, "the share read from the theme follows a theme change");
			final float splitX = rows.getOrigin().x() + rows.getSize().x() * rows.share();
			final float y = rows.getOrigin().y() + rows.getSize().y() - 2.0f;
			this.ui.pointerMove(new Vector2f(splitX, y));
			this.ui.pointerDown(new Vector2f(splitX, y));
			this.ui.pointerDrag(new Vector2f(splitX - 60.0f, y));
			this.ui.pointerUp(new Vector2f(splitX - 60.0f, y));
			final float dragged = rows.share();
			assertTrue(dragged < 0.7f, "the drag moved the split: " + dragged);
			ThemeManager.defineStyle("PropertyGrid", StyleDefinition.create().set("name-share", 30.0f));
			this.ui.frame();
			assertEquals(dragged, rows.share(), 0.001f, "a share set by a drag stays");
		} finally {
			ThemeManager.set(Theme.LIGHT);
		}
	}

	@Test
	void undoGivesTheOldValueToTheSetterWithoutAnyEvent() {
		show(false);
		this.ui.click(this.ui.findAll(Switch.class).get(0));
		this.ui.frame();
		assertFalse(this.model.visible);
		assertEquals(1, this.changes.size());
		this.changes.get(0).undo();
		assertTrue(this.model.visible, "the setter got the old value");
		assertEquals(1, this.changes.size(), "undo emits no change");
		this.grid.refresh();
		this.ui.frame();
		assertTrue(this.ui.findAll(Switch.class).get(0).isChecked(), "the grid shows it after a refresh");
		assertEquals(1, this.changes.size());
	}

	@Test
	void theCommonCallsKeepTheTypeOfTheRowInAnyOrder() {
		final Property.Numeric<Double> before = Property.number("A", () -> 1.0, value -> { }).defaultValue(1.0).range(0, 10)
				.help("h").enabled(() -> true).visible(() -> true).validate(value -> null).step(0.5);
		final Property.Numeric<Double> after = Property.number("A", () -> 1.0, value -> { }).range(0, 10).step(0.5)
				.defaultValue(1.0).help("h").enabled(() -> true).visible(() -> true).validate(value -> null);
		final Property.SliderRow slider = Property.slider("S", () -> 0.5, value -> { }).help("h").defaultValue(0.5).range(0, 1);
		final Property.Choice<String> choice = Property.choice("C", () -> "a", value -> { }, List.of("a", "b")).help("h")
				.label(String::toUpperCase).defaultValue("a");
		final Property.ColorRow color = Property.color("K", () -> Color.RED, value -> { }).defaultValue(Color.RED).alpha(true);
		final Property.VectorRow<Vector3f> vector = Property.vector3("V", () -> new Vector3f(1, 2, 3), value -> { })
				.help("h").step(0.1).decimals(1);
		final Property.AngleRow angle = Property.angle("R", () -> 0.0, value -> { }).visible(() -> true).range(0, 90);
		assertEquals("h", before.help());
		assertEquals("h", after.help());
		assertEquals("h", slider.help());
		assertEquals("h", choice.help());
		assertEquals("h", vector.help());
		assertEquals("R", angle.name());
		assertEquals("K", color.name());
	}

	@Test
	void aNullArgumentIsRefusedWithAMessage() {
		assertThrows(NullPointerException.class, () -> Property.text(null, () -> "", value -> { }));
		assertThrows(NullPointerException.class, () -> Property.text("T", null, value -> { }));
		assertThrows(NullPointerException.class, () -> Property.number("N", null, value -> { }));
		assertThrows(NullPointerException.class, () -> Property.choice("C", () -> "a", value -> { }, null));
		assertThrows(NullPointerException.class, () -> Property.choice("C", (Class<Kind>) null, () -> Kind.A, value -> { }));
		assertThrows(NullPointerException.class, () -> Property.action("A", "Go", null));
		assertThrows(NullPointerException.class, () -> Property.custom("W", null));
		final Property<String> text = Property.text("T", () -> "", value -> { });
		assertThrows(NullPointerException.class, () -> text.validate(null));
		assertThrows(NullPointerException.class, () -> text.enabled(null));
		assertThrows(NullPointerException.class, () -> text.visible(null));
		assertThrows(NullPointerException.class, () -> text.defaultValue(null));
		assertThrows(NullPointerException.class, () -> text.help(null));
		final NullPointerException failure = assertThrows(NullPointerException.class, () -> Property.bool("B", null, null));
		assertTrue(failure.getMessage().contains("getter"), failure.getMessage());
	}

	@Test
	void theSearchPlaceholderAndTheEmptyTextAreTranslatedKeys() {
		show(true);
		assertEquals("_T{ewol.property.search}", this.ui.find(TextField.class, field -> field.getPlaceholder() != null
				&& field.getPlaceholder().startsWith("_T{")).getPlaceholder());
	}

	@Test
	void anAbortedPressEndsTheSplitDragAndTheNextClickReachesAnEditor() {
		show(false);
		final PropertyRows rows = this.ui.find(PropertyRows.class);
		final float splitX = rows.getOrigin().x() + rows.getSize().x() * rows.share();
		final float y = rows.getOrigin().y() + rows.getSize().y() - 2.0f;
		this.ui.pointerMove(new Vector2f(splitX, y));
		this.ui.pointerDown(new Vector2f(splitX, y));
		this.ui.pointerDrag(new Vector2f(splitX + 40.0f, y));
		final float moved = rows.share();
		EwolContext.getContext().transferInput(rows, nameOf("Count"));
		this.ui.frame();
		this.ui.pointerUp(new Vector2f(splitX + 40.0f, y));
		this.ui.pointerMove(new Vector2f(splitX + 80.0f, y));
		this.ui.pointerDrag(new Vector2f(splitX + 120.0f, y));
		assertEquals(moved, rows.share());
		final TextField field = this.ui.find(TextField.class);
		this.ui.click(field);
		assertTrue(field.isFocused());
		assertTrue(this.changes.isEmpty());
	}

	@Test
	void refreshNeverGivesADraftToTheSetterWhenARowGetsDisabled() {
		final boolean[] enabled = { true };
		showRows(Property.integer("Count", () -> this.model.count, value -> {
			this.model.count = value;
			this.model.setterCalls++;
		}).range(0, 100).enabled(() -> enabled[0]), Property.bool("Visible", () -> this.model.visible, null));
		final NumberField count = this.ui.findAll(NumberField.class).get(0);
		this.ui.click(count);
		this.ui.press("ctrl+a");
		this.ui.type("42");
		enabled[0] = false;
		this.grid.refresh();
		this.ui.frame();
		this.ui.frame();
		assertEquals(0, this.model.setterCalls);
		assertEquals(3, this.model.count);
		assertTrue(this.changes.isEmpty());
		assertEquals(3, count.getValue());
	}

	@Test
	void aFieldThatLosesItsDisabledStateDropsItsDraftAfterAnotherRowCommits() {
		final boolean[] enabled = { true };
		final Property<Boolean> visible = Property.bool("Visible", () -> this.model.visible, value -> {
			this.model.visible = value;
			enabled[0] = false;
		});
		showRows(Property.integer("Count", () -> this.model.count, value -> {
			this.model.count = value;
			this.model.setterCalls++;
		}).range(0, 100).enabled(() -> enabled[0]), visible);
		final NumberField count = this.ui.findAll(NumberField.class).get(0);
		this.ui.click(count);
		this.ui.press("ctrl+a");
		this.ui.type("42");
		// another row is committed (by a shortcut, a script) and turns the row of the field off
		assertTrue(this.ui.find(PropertyRows.class).commit(visible, Boolean.FALSE));
		this.ui.frame();
		this.ui.frame();
		assertEquals(0, this.model.setterCalls);
		assertEquals(3, this.model.count);
		assertEquals(3, count.getValue());
		assertEquals(1, this.changes.size());
		assertEquals("Visible", this.changes.get(0).property().name());
	}

	@Test
	void theFocusLeavesAFieldWhoseSectionIsFolded() {
		this.model = new Model();
		this.changes.clear();
		this.grid = PropertyGrid.create();
		this.grid.section("Notes", Property.text("Note", () -> this.model.label, value -> {
			this.model.label = value;
			this.model.setterCalls++;
		}));
		this.grid.onChange(change -> this.changes.add(change));
		this.ui = HeadlessUi.show(() -> Window.create("Grid").size(900, 600).content(this.grid)).frame();
		final TextField field = this.ui.find(TextField.class);
		this.ui.click(field);
		this.ui.type("x");
		assertTrue(field.isFocused());
		this.grid.collapsed("Notes", true);
		this.ui.frame();
		assertFalse(field.isFocused());
		assertEquals(this.ui.find(PropertySectionHeader.class), this.ui.getFocusedWidget());
		this.ui.type("y");
		this.ui.frame();
		assertEquals("box", this.model.label);
		assertEquals(0, this.model.setterCalls);
		assertTrue(this.changes.isEmpty());
		this.grid.collapsed("Notes", false);
		this.ui.frame();
		assertEquals("box", this.ui.find(TextField.class).getText());
	}

	@Test
	void theFocusLeavesAFieldThatTheSearchFiltersOut() {
		show(true);
		final TextField field = this.ui.findAll(TextField.class).get(1);
		this.ui.click(field);
		this.ui.type("x");
		assertTrue(field.isFocused());
		this.ui.find(PropertyRows.class).setQuery("zzz");
		this.ui.frame();
		assertFalse(field.isFocused());
		assertTrue(this.ui.getFocusedWidget() == null);
		this.ui.type("y");
		this.ui.frame();
		assertEquals("box", this.model.label);
		assertEquals(0, this.model.setterCalls);
		assertTrue(this.changes.isEmpty());
	}

	@Test
	void theFocusLeavesAFieldWhoseVisibleSupplierTurnsFalse() {
		final boolean[] visible = { true };
		showRows(Property.text("Label", () -> this.model.label, value -> {
			this.model.label = value;
			this.model.setterCalls++;
		}).visible(() -> visible[0]));
		final TextField field = this.ui.find(TextField.class);
		this.ui.click(field);
		this.ui.type("x");
		visible[0] = false;
		this.grid.refresh();
		this.ui.frame();
		assertFalse(field.isFocused());
		this.ui.type("y");
		this.ui.frame();
		assertEquals(0, this.model.setterCalls);
		assertTrue(this.ui.findAll(TextField.class).isEmpty());
		visible[0] = true;
		this.grid.refresh();
		this.ui.frame();
		assertEquals("box", this.ui.find(TextField.class).getText());
	}

	@Test
	void theTabOrderIsTheDisplayOrder() {
		this.model = new Model();
		this.grid = PropertyGrid.create();
		this.grid.section("A", Property.bool("A1", () -> true, null));
		this.grid.section("B", Property.bool("B1", () -> true, null));
		this.grid.add(Property.bool("Loose", () -> true, null));
		this.grid.section("A", Property.bool("A2", () -> true, null));
		this.ui = HeadlessUi.show(() -> Window.create("Grid").size(900, 600).content(this.grid)).frame();
		final PropertyRows rows = this.ui.find(PropertyRows.class);
		final List<Widget> order = new ArrayList<>(rows.getChildren());
		final int loose = order.indexOf(nameOf("Loose"));
		final int headerA = order.indexOf(headerOf("A"));
		final int a1 = order.indexOf(nameOf("A1"));
		final int a2 = order.indexOf(nameOf("A2"));
		final int headerB = order.indexOf(headerOf("B"));
		final int b1 = order.indexOf(nameOf("B1"));
		assertTrue(loose >= 0 && loose < headerA);
		assertTrue(headerA < a1 && a1 < a2 && a2 < headerB && headerB < b1);
	}

	private PropertySectionHeader headerOf(final String title) {
		return this.ui.findAll(PropertySectionHeader.class, header -> title.equals(header.title())).get(0);
	}

	@Test
	void aColourThatDoesNotParseShowsAMessageAndKeepsTheSetterAway() {
		final int[] calls = { 0 };
		showRows(Property.color("Tint", () -> Color.BLUE, value -> calls[0]++));
		final TextField field = this.ui.find(TextField.class);
		this.ui.click(field);
		this.ui.clear(field);
		this.ui.type("nope");
		this.ui.press("enter");
		this.ui.frame();
		final String message = ETranslate.tr("ewol.property.invalidColor");
		assertFalse("ewol.property.invalidColor".equals(message));
		assertEquals(1, this.ui.findAll(Label.class, label -> message.equals(label.getDisplayedText())).size());
		assertEquals(0, calls[0]);
		assertTrue(this.changes.isEmpty());
	}

	@Test
	void theSuppliersShowHideAndDisableTheRows() {
		final boolean[] flags = { true, true };
		showRows(Property.text("Label", () -> this.model.label, value -> this.model.label = value)
				.visible(() -> flags[0]),
				Property.bool("Visible", () -> this.model.visible, value -> this.model.visible = value)
						.enabled(() -> flags[1]));
		assertEquals(1, this.ui.findAll(TextField.class).size());
		assertFalse(this.ui.find(Switch.class).isDisabled());
		flags[0] = false;
		flags[1] = false;
		this.grid.refresh();
		this.ui.frame();
		assertEquals(0, this.ui.findAll(TextField.class).size());
		assertTrue(this.ui.find(Switch.class).isDisabled());
	}

	@Test
	void aReadOnlyRowShowsItsValueAndAcceptsNoChange() {
		show(false);
		assertEquals(1, this.ui.findAll(Label.class, label -> "fixed".equals(label.getText())).size());
		final PropertyName name = nameOf("Read only");
		this.ui.pointerMove(centerOf(name));
		assertTrue(this.ui.cursor() != Cursor.resizeColumn);
		assertTrue(this.changes.isEmpty());
	}

	@Test
	void aModifiedRowIsMarkedAndItsResetButtonComesAndGoes() {
		show(false);
		final PropertyRows rows = this.ui.find(PropertyRows.class);
		assertFalse(rows.resetOf("Count").isVisible());
		assertFalse(nameOf("Count").isModified());
		this.model.count = 9;
		this.grid.refresh();
		this.ui.frame();
		assertTrue(rows.resetOf("Count").isVisible());
		assertTrue(nameOf("Count").isModified());
		this.ui.click(rows.resetOf("Count"));
		this.ui.frame();
		assertFalse(rows.resetOf("Count").isVisible());
		assertFalse(nameOf("Count").isModified());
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
		assertTrue(this.changes.isEmpty());
		assertEquals(0, this.model.setterCalls);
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
