/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeKeys;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Hover is followed by the base widget for every widget, and a class of the application takes the style named after
 * it: a widget of its own shows the hover color of its theme with no input code.
 */
class HoverTest {
	/** A widget of the application: no input code, a color of its theme. */
	static final class Tile extends Widget {
		static {
			ThemeKeys.declare("Tile", "tile-color", ThemeKeys.Type.COLOR);
		}

		Tile() {
			setMinWidth(40);
			setMinHeight(40);
		}

		Color getTileColor() {
			return getStyle().color("tile-color", getStyleState(), Color.GRAY);
		}
	}

	/** A class of the application named like a widget of ewol. */
	static final class Toast extends Box {}

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		ThemeManager.removeStyle("Tile");
		ThemeManager.set("light");
	}

	private static void defineTileStyle() {
		ThemeManager.defineStyle("Tile", StyleDefinition.create().set("tile-color", Color.BLUE)
				.set(StyleState.HOVER, "tile-color", Color.RED));
	}

	/** The pointer moved to a point of the window, without button. */
	private static void moveTo(final HeadlessUi ui, final Vector2f point) {
		pointer(ui, 0, point, KeyStatus.move);
	}

	/** The mouse: a button (1 the left one, 0 none) goes down, up, or moves to a point of the window. */
	private static void pointer(final HeadlessUi ui, final int button, final Vector2f point, final KeyStatus status) {
		Ewol.getContext().onPointer(new KeySpecial(), KeyType.mouse, button, point, status);
		ui.frame();
	}

	@Test
	void aWidgetOfItsOwnIsHoveredWithNoInputCode() {
		defineTileStyle();
		final Tile tile = new Tile();
		final Label other = Label.create("Other");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Hover").size(300, 200)
				.content(Column.of(tile, other)));
		assertEquals("Tile", tile.getStyle().getName());
		assertEquals(Color.BLUE, tile.getTileColor());
		ui.hover(tile);
		assertTrue(tile.isHovered());
		assertTrue((tile.getStyleState() & StyleState.HOVER) != 0);
		assertEquals(Color.RED, tile.getTileColor());
		ui.hover(other);
		assertFalse(tile.isHovered());
		assertEquals(Color.BLUE, tile.getTileColor());
	}

	@Test
	void aResetOfThePointerEndsHover() {
		final List<String> seen = new ArrayList<>();
		final Button button = Button.create("Hovered");
		button.onHoverEnter(() -> seen.add("enter")).onHoverLeave(() -> seen.add("leave"));
		final Button other = Button.create("Other");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Reset").size(300, 200)
				.content(Column.of(button, other)));
		ui.hover(button);
		assertTrue(button.isHovered());
		// the click resets the pointer state: the button under the pointer before does not keep its hover
		ui.click(other);
		assertFalse(button.isHovered());
		assertFalse(other.isHovered());
		assertEquals(List.of("enter", "leave"), seen);
	}

	@Test
	void aButtonIsHoveredOverItsLabelAndItsPaddingWithoutFlicker() {
		final List<String> seen = new ArrayList<>();
		final Button button = Button.create("A rather long text");
		button.onHoverEnter(() -> seen.add("enter")).onHoverLeave(() -> seen.add("leave"));
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Padding").size(400, 200)
				.content(Column.of(button)));
		ui.hover(button);
		final Widget label = button.getContent();
		assertTrue(button.isHovered());
		assertTrue(label.isHovered());
		// into the padding at the left of the label: the move leaves the label, the button stays hovered
		final Vector2f inPadding = new Vector2f(label.getOrigin().x() - 2, label.getOrigin().y() + label.getSize().y() * 0.5f);
		moveTo(ui, inPadding);
		assertTrue(button.isHovered());
		assertFalse(label.isHovered());
		ui.hover(button);
		assertTrue(label.isHovered());
		assertEquals(List.of("enter"), seen);
		// out of the window: nothing is hovered
		moveTo(ui, new Vector2f(-10, -10));
		assertFalse(button.isHovered());
		assertEquals(List.of("enter", "leave"), seen);
	}

	@Test
	void aPopupOpenedOnHoverLeavesNothingHovered() {
		final List<String> seen = new ArrayList<>();
		final Button button = Button.create("Opens");
		// the listener runs while hover is given out: the popup resets the pointer state in the middle of it
		button.onHoverEnter(() -> {
			seen.add("enter");
			button.getWindow().showPopup(Label.create("Popup"));
		}).onHoverLeave(() -> seen.add("leave"));
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Popup").size(300, 200)
				.content(Column.of(button)));
		ui.hover(button);
		final Widget label = button.getContent();
		assertFalse(button.isHovered());
		assertFalse(label.isHovered(), "the label inside, told after the button, is not left hovered");
		assertEquals(List.of("enter", "leave"), seen);
	}

	@Test
	void hoverFollowsThePointerWhileAButtonIsHeld() {
		final List<String> seen = new ArrayList<>();
		final List<String> clicks = new ArrayList<>();
		final Button button = Button.create("Dragged", () -> clicks.add("click"));
		button.onHoverEnter(() -> seen.add("enter")).onHoverLeave(() -> seen.add("leave"));
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Drag").size(300, 200)
				.content(Column.of(button)));
		ui.hover(button);
		final Vector2f center = button.getOrigin().add(button.getSize().multiply(0.5f));
		final Vector2f away = new Vector2f(button.getOrigin().x() + button.getSize().x() + 40, button.getOrigin().y() - 40);
		pointer(ui, 1, center, KeyStatus.down);
		assertTrue(button.isHovered());
		// the move of a held button goes to the button pressed; hover follows the pointer all the same
		pointer(ui, 1, away, KeyStatus.move);
		assertFalse(button.isHovered(), "dragged off the button: no longer hovered");
		assertEquals(List.of("enter", "leave"), seen);
		pointer(ui, 1, center, KeyStatus.move);
		assertTrue(button.isHovered(), "back over it, the button held: hovered again");
		pointer(ui, 1, away, KeyStatus.move);
		pointer(ui, 1, away, KeyStatus.up);
		assertFalse(button.isHovered());
		assertEquals(List.of("enter", "leave", "enter", "leave"), seen);
		assertEquals(List.of(), clicks, "released away from the button: no click");
	}

	@Test
	void hoverEnterAndLeaveComeInPairsWhenTheButtonIsDisabledWhileHovered() {
		final List<String> seen = new ArrayList<>();
		final Button button = Button.create("Pair");
		button.onHoverEnter(() -> seen.add("enter")).onHoverLeave(() -> seen.add("leave"));
		final Button other = Button.create("Other");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Pairs").size(300, 200)
				.content(Column.of(button, other)));
		// enabled when the pointer enters, disabled when it leaves: the leave is told all the same
		ui.hover(button);
		button.setDisabled(true);
		ui.hover(other);
		assertEquals(List.of("enter", "leave"), seen);
		// disabled when the pointer enters, enabled when it leaves: no enter, so no leave
		seen.clear();
		moveTo(ui, button.getOrigin().add(button.getSize().multiply(0.5f)));
		assertTrue(button.isHovered());
		button.setDisabled(false);
		ui.hover(other);
		assertEquals(List.of(), seen);
	}

	@Test
	void aWidgetHiddenOrTakenOutWhileHoveredLosesItsHover() {
		final List<String> seen = new ArrayList<>();
		final Button hidden = Button.create("Hidden");
		hidden.onHoverEnter(() -> seen.add("enter")).onHoverLeave(() -> seen.add("leave"));
		final Button removed = Button.create("Removed");
		final Column column = Column.of(hidden, removed);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Tree").size(300, 200).content(column));
		ui.hover(hidden);
		hidden.setVisible(false);
		assertFalse(hidden.isHovered(), "hidden: no longer hovered, before any move");
		assertEquals(List.of("enter", "leave"), seen);
		ui.hover(removed);
		final Widget label = removed.getContent();
		assertTrue(label.isHovered());
		column.remove(removed);
		assertFalse(removed.isHovered(), "taken out: no longer hovered");
		assertFalse(label.isHovered(), "a widget inside it neither");
		assertTrue(column.isHovered(), "the column the pointer is over keeps its hover");
	}

	@Test
	void aDisabledWidgetIsNotShownHovered() {
		final Button button = Button.create("Disabled");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Disabled").size(300, 200)
				.content(Column.of(button)));
		ui.hover(button);
		button.setDisabled(true);
		assertTrue(button.isHovered());
		assertEquals(0, button.getStyleState() & StyleState.HOVER);
	}

	@Test
	void aClassOfTheApplicationTakesTheStyleNamedAfterIt() {
		final Tile tile = new Tile();
		// no style "Tile": the style of its first ewol class
		assertEquals("Widget", tile.getStyle().getName());
		defineTileStyle();
		assertEquals("Tile", tile.getStyle().getName());
		// a name chosen wins
		tile.setStyleName("Button");
		assertEquals("Button", tile.getStyle().getName());
		// a class named like a widget of ewol does not take its style
		assertEquals("Box", new Toast().getStyle().getName());
	}

	@Test
	void theEffectiveFontSizeIsTheOneDrawn() {
		final Label label = Label.create("Size");
		assertEquals(0.0f, label.getFontSize());
		assertTrue(label.getEffectiveFontSize() > 0.0f);
		label.setFontSize(23.0f);
		assertEquals(23.0f, label.getEffectiveFontSize());
	}
}
