/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.compositing.CompositingDrawing;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.InputGroup;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.SoftwareRaster;

/** The input group: a field with prefix and suffix parts, one frame and one focus ring for the whole. */
class InputGroupTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
		ETranslate.setLanguage(null);
	}

	private static HeadlessUi show(final InputGroup group) {
		return HeadlessUi.show(() -> Window.create("Group").size(500, 200)
				.content(Column.of(group, Button.create("Other"))));
	}

	@Test
	void aPrefixAndASuffixSurroundTheField() {
		final TextField field = TextField.create();
		final InputGroup group = InputGroup.of(field).prefix("https://").suffix(".com");
		final HeadlessUi ui = show(group);
		final List<Widget> parts = group.getParts();
		assertEquals(3, parts.size());
		assertSame(field, parts.get(1));
		assertTrue(parts.get(0).getOrigin().x() < field.getOrigin().x());
		assertTrue(field.getOrigin().x() < parts.get(2).getOrigin().x());
		ui.checkLayout();
	}

	@Test
	void thePartsAreJoinedWithoutAGap() {
		final TextField field = TextField.create();
		final InputGroup group = InputGroup.of(field).prefix("$");
		final HeadlessUi ui = show(group);
		final Widget prefix = group.getParts().get(0);
		final float gap = field.getOrigin().x() - (prefix.getOrigin().x() + prefix.getSize().x());
		assertTrue(Math.abs(gap) <= 4.0f, "the margins of the frames are the only space: " + gap);
		assertEquals(prefix.getOrigin().y() + prefix.getSize().y() / 2, field.getOrigin().y() + field.getSize().y() / 2,
				2.0f, "centred on the same line");
		ui.checkLayout();
	}

	@Test
	void theRingMarksTheWholeGroupWhateverPartHasTheFocus() {
		final TextField field = TextField.create();
		final Button go = Button.create("Go");
		final InputGroup group = InputGroup.of(field, go).prefix("@");
		final HeadlessUi ui = show(group);
		assertFalse(group.isFocusInside());
		ui.click(field);
		assertTrue(field.isFocused());
		assertTrue(group.isFocusInside());
		go.requestFocus();
		ui.frame();
		assertTrue(group.isFocusInside(), "the button is a part of the group");
		ui.click(ui.find(Button.class, button -> "Other".equals(button.getText())));
		assertFalse(group.isFocusInside(), "the focus left the group");
		ui.checkLayout();
	}

	/** The ring layer of a widget after a frame: empty (or never made) when it draws no ring. */
	private static int ringSize(final HeadlessUi ui, final Widget widget) {
		ui.frame();
		try {
			final Field field = Widget.class.getDeclaredField("focusRingLayer");
			field.setAccessible(true);
			final CompositingDrawing layer = (CompositingDrawing) field.get(widget);
			return layer == null ? 0 : new SoftwareRaster(layer).size();
		} catch (final ReflectiveOperationException ex) {
			throw new IllegalStateException(ex);
		}
	}

	@Test
	void theGroupRingIsDrawnOnceThroughTheRingLayerWhenAChildHasTheFocus() {
		final TextField field = TextField.create();
		final InputGroup group = InputGroup.of(field).prefix("@");
		final HeadlessUi ui = show(group);
		assertEquals(0, ringSize(ui, group), "no ring without the focus");
		ui.click(field);
		assertTrue(ringSize(ui, group) > 0, "the group draws its ring on the ring layer");
		assertEquals(0, ringSize(ui, field), "the field draws none of its own");
		for (final Widget part : group.getParts()) {
			assertEquals(0, ringSize(ui, part), "no part draws a ring of its own");
		}
		assertTrue((group.getStyleState() & StyleState.FOCUSED) != 0);
		assertEquals(0, group.getStyleState() & StyleState.INVALID);
		ui.click(ui.find(Button.class, button -> "Other".equals(button.getText())));
		assertEquals(0, ringSize(ui, group), "the ring goes with the focus");
	}

	@Test
	void anInvalidChildGivesTheInvalidRing() {
		final TextField field = TextField.create();
		final InputGroup group = InputGroup.of(field).prefix("@");
		final HeadlessUi ui = show(group);
		assertEquals(0, ringSize(ui, group));
		field.setInvalid(true);
		assertTrue(ringSize(ui, group) > 0, "the invalid ring shows without the focus");
		assertEquals(0, ringSize(ui, field), "the field draws none of its own");
		assertTrue((group.getStyleState() & StyleState.INVALID) != 0);
		assertEquals(0, group.getStyleState() & StyleState.FOCUSED);
		ui.click(field);
		ui.frame();
		assertTrue((group.getStyleState() & (StyleState.INVALID | StyleState.FOCUSED)) == (StyleState.INVALID | StyleState.FOCUSED));
		field.setInvalid(false);
		ui.click(ui.find(Button.class, button -> "Other".equals(button.getText())));
		assertEquals(0, ringSize(ui, group), "valid and unfocused: no ring");
	}

	@Test
	void anIconAndAButtonAreParts() {
		final TextField field = TextField.create();
		final List<String> clicks = new ArrayList<>();
		final InputGroup group = InputGroup.of(Icon.create("search"), field, Button.create("Find", () -> clicks.add("find")));
		final HeadlessUi ui = show(group);
		assertEquals(3, group.getParts().size());
		ui.click(ui.find(Button.class, button -> "Find".equals(button.getText())));
		assertEquals(List.of("find"), clicks);
		ui.checkLayout();
	}

	@Test
	void itWorksWithANumberField() {
		final NumberField number = NumberField.create();
		final InputGroup group = InputGroup.of(number).prefix("kg");
		final HeadlessUi ui = show(group);
		assertFalse(group.isFocusInside());
		ui.click(number);
		assertTrue(group.isFocusInside());
		assertTrue(number.isEntryFocused());
		ui.checkLayout();
	}

	@Test
	void thePartsKeepTheirOwnEventsAndTheGroupIsNoTabStop() {
		final List<String> changes = new ArrayList<>();
		final TextField field = TextField.create().onChange(changes::add);
		final InputGroup group = InputGroup.of(field).prefix("#");
		final Button before = Button.create("Before");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Group").size(500, 200)
				.content(Column.of(before, group)));
		assertFalse(group.isTabStop());
		before.requestFocus();
		ui.frame();
		ui.press("tab");
		assertSame(field, ui.getFocusedWidget());
		ui.type("ab");
		assertEquals(List.of("a", "ab"), changes);
		assertThrows(IllegalArgumentException.class, () -> group.add(null));
	}

	@Test
	void theAddonTextsCanBeTranslated() {
		final InputGroup group = InputGroup.of(TextField.create()).prefix("_T{ewol.common.cancel}");
		final HeadlessUi ui = show(group);
		assertNotNull(ui.find(Label.class, label -> "Cancel".equals(label.getDisplayedText())));
		ETranslate.setLanguage("FR");
		ui.frame();
		assertNotNull(ui.find(Label.class, label -> "Annuler".equals(label.getDisplayedText())));
	}

	@Test
	void aDividerBetweenTwoFieldsIsDrawnByOnlyOneOfThem() {
		final TextField left = TextField.create();
		final TextField right = TextField.create();
		final InputGroup group = InputGroup.of(left, right);
		final HeadlessUi ui = show(group);
		final boolean leftKeeps = left.getBorderWidthPx().right() > 0.0f;
		final boolean rightKeeps = right.getBorderWidthPx().left() > 0.0f;
		assertTrue(leftKeeps ^ rightKeeps, "one border on the shared side, not two or none");
		assertTrue(left.getBorderWidthPx().left() > 0.0f, "the outer sides keep theirs");
		assertTrue(right.getBorderWidthPx().right() > 0.0f);
		ui.checkLayout();
	}
}
