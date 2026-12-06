/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.compositing.CompositingDrawing;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.AbstractBox;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Carousel;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.CheckMark;
import org.atriasoft.ewol.widget.Chip;
import org.atriasoft.ewol.widget.ColorPicker;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.FocusCause;
import org.atriasoft.ewol.widget.KeyField;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.RadioMark;
import org.atriasoft.ewol.widget.Rating;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.ScrollableWidget;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.Switch;
import org.atriasoft.ewol.widget.SwitchMark;
import org.atriasoft.ewol.widget.TabView;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.TreeNode;
import org.atriasoft.ewol.widget.TreeView;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.backend3d.FacadeMode;
import org.atriasoft.gale.render.RenderApi;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.SoftwareRaster;

/**
 * Every focusable widget draws its focus ring when the keyboard gives it the focus, through one of the shared
 * mechanisms of the theme: the outline of a box around its frame (a button, a box, a radio, a switch, a chip, the
 * stars, a color button, a carousel, a tab), the halo of an input, the ring around the cursor of a slider, the ring
 * on the frame of a scrolled view (a tree). The ring is on a layer of its own, drawn after the whole layer of the
 * window: the parents keep their clip to their size, no sibling covers the ring, and a scrolling view still cuts it.
 */
class FocusRingDrawTest {
	private static RenderApi previousApi;

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
		// the window is drawn by some tests: no OpenGL under the tests, the facade calls nothing
		previousApi = FacadeMode.set(RenderApi.NONE);
	}

	@AfterAll
	static void tearDownClass() {
		FacadeMode.set(previousApi);
	}

	private static <W extends Widget> W inside(final Widget root, final Class<W> type) {
		if (type.isInstance(root)) {
			return type.cast(root);
		}
		for (final Widget child : TestAccess.treeChildren(root)) {
			final W found = inside(child, type);
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	/** The ring layer of a widget, after a frame: null when it never showed a ring. */
	private static SoftwareRaster ringOf(final HeadlessUi ui, final Widget widget) {
		ui.frame();
		try {
			final Field field = Widget.class.getDeclaredField("focusRingLayer");
			field.setAccessible(true);
			final CompositingDrawing layer = (CompositingDrawing) field.get(widget);
			return layer == null ? null : new SoftwareRaster(layer);
		} catch (final ReflectiveOperationException ex) {
			throw new IllegalStateException(ex);
		}
	}

	/** The widget without the focus, then with the focus of the keyboard: its ring layer draws the ring. */
	private static SoftwareRaster checkDrawsTheRing(final HeadlessUi ui, final Button away, final Widget widget) {
		away.requestFocus(FocusCause.KEYBOARD);
		final SoftwareRaster without = ringOf(ui, widget);
		assertTrue(without == null || without.size() == 0, widget.getClass().getSimpleName() + ": no ring without the focus");
		widget.requestFocus(FocusCause.KEYBOARD);
		assertTrue(widget.isFocused(), widget.getClass().getSimpleName() + " takes the focus");
		// a window draws again only the widgets that ask: the focus asks for each of them
		assertTrue(widget.isRedrawNeeded(), widget.getClass().getSimpleName() + " draws again with the focus");
		assertTrue((widget.getStyleState() & StyleState.FOCUSED) != 0, widget.getClass().getSimpleName() + " shows it");
		final SoftwareRaster with = ringOf(ui, widget);
		assertNotNull(with, widget.getClass().getSimpleName() + " has a ring layer");
		assertTrue(with.size() > 0, widget.getClass().getSimpleName() + " draws its focus ring");
		return with;
	}

	/** A box: its outline lies outside its frame, in the focus color; its parents' clip stays their size. */
	private static void checkBoxRing(final HeadlessUi ui, final Button away, final AbstractBox box) {
		final SoftwareRaster with = checkDrawsTheRing(ui, away, box);
		final Color focus = box.getStyle().color("outline-color", box.getStyleState(), Color.NONE);
		final float offset = box.getStyle().number("outline-offset", box.getStyleState(), 0.0f);
		final float width = box.getStyle().number("outline-width", box.getStyleState(), 0.0f);
		final Insets margin = box.getMarginPx();
		// the middle of the band, on the left side, halfway up
		final float x = margin.left() - offset + width * 0.5f;
		final float y = box.getSize().y() * 0.5f;
		assertEquals(focus, with.colorAt(x, y), box.getClass().getSimpleName() + ": the ring left of the frame");
		// the ring takes no room: the clip of the box and of each parent is its size, focused or not
		final DrawProperty screen = new DrawProperty(new Vector2i(4000, 4000), new Vector2i(-100, -100), new Vector2i(4000, 4000));
		assertEquals((int) box.getOrigin().x(), TestAccess.clipOf(box, screen).origin().x(),
				box.getClass().getSimpleName() + ": its clip is its size");
		for (Widget parent = TestAccess.parentOf(box); parent != null && !(parent instanceof Window); parent = TestAccess.parentOf(parent)) {
			assertEquals((int) parent.getOrigin().x(), TestAccess.clipOf(parent, screen).origin().x(),
					parent.getClass().getSimpleName() + " keeps its clip while " + box.getClass().getSimpleName() + " has the focus");
		}
		// the ring is drawn in a clip that has room for it, after the whole tree
		final float outside = offset - margin.left();
		if (outside > 0.0f) {
			final DrawProperty ringClip = drawTree(ui);
			assertNotNull(ringClip, box.getClass().getSimpleName() + ": its ring waits for the end of the layer");
			// (cut by the window at its edge)
			assertTrue(ringClip.origin().x() <= Math.max(0.0f, box.getOrigin().x() - outside + 1.0f),
					box.getClass().getSimpleName() + ": the clip of the ring has room for it " + ringClip + " " + box.getOrigin());
		}
	}

	/**
	 * Draw the tree of the window (not the window): the ring noted, not drawn yet.
	 * @return the clip of the ring that waits, null for none
	 */
	private static DrawProperty drawTree(final HeadlessUi ui) {
		final Window window = ui.getWindow();
		final Vector2i all = new Vector2i((int) window.getSize().x(), (int) window.getSize().y());
		WidgetInternals.systemDraw(window.getContent(), new DrawProperty(all, Vector2i.ZERO, all));
		final DrawProperty clip = TestAccess.pendingFocusRingClip();
		// the window draws it over its layer, and forgets it
		WidgetInternals.drawPendingFocusRing();
		return clip;
	}

	@Test
	void theBoxesDrawTheirOutlineOutsideTheFrame() {
		final Button away = Button.create("Away", () -> {});
		final Button button = Button.create("Save", () -> {});
		final Button primary = Button.primary("Send");
		final CheckBox check = CheckBox.create("Admin");
		final RadioGroup<String> radios = RadioGroup.<String>vertical().add("a", "A").add("b", "B");
		final Switch toggle = Switch.create("Wifi");
		final Chip chip = Chip.create("Java").selectable(true);
		final Rating rating = Rating.create();
		final ColorPicker picker = ColorPicker.create(Color.RED);
		final Carousel carousel = Carousel.create().slide(Label.create("One")).slide(Label.create("Two"));
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Ring").size(600, 700)
				.content(Column.of(away, Row.of(button, primary), check, radios, toggle, chip, rating, picker, carousel)));
		checkBoxRing(ui, away, button);
		checkBoxRing(ui, away, primary);
		checkBoxRing(ui, away, inside(check, CheckMark.class));
		checkBoxRing(ui, away, inside(radios, RadioMark.class));
		checkBoxRing(ui, away, inside(toggle, SwitchMark.class));
		checkBoxRing(ui, away, chip);
		checkBoxRing(ui, away, rating);
		checkBoxRing(ui, away, picker);
		checkBoxRing(ui, away, carousel);
	}

	@Test
	void theRingOfATouchingButtonIsDrawnOverItsNeighbours() {
		final Button away = Button.create("Away", () -> {});
		final Button first = Button.create("Day", () -> {});
		final Button second = Button.create("Week", () -> {});
		final Button third = Button.create("Month", () -> {});
		// a segmented row: the buttons touch, no margin between them
		for (final Button button : new Button[] { first, second, third }) {
			button.margin(0.0f);
		}
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Ring").size(600, 300)
				.content(Column.of(away, Row.of(first, second, third))));
		checkDrawsTheRing(ui, away, second);
		assertEquals(first.getOrigin().x() + first.getSize().x(), second.getOrigin().x(), 0.5f, "the buttons touch");
		// the ring of the middle button lies over its neighbours, in the main layer: it waits for the end of the
		// tree, after the last neighbour drawn, and its clip reaches over the first one
		final DrawProperty ringClip = drawTree(ui);
		assertNotNull(ringClip, "the ring waits for the end of the layer");
		assertTrue(ringClip.origin().x() < second.getOrigin().x(), "the clip of the ring reaches over the neighbour");
		assertNull(TestAccess.pendingFocusRingClip(), "drawn once, forgotten");
		// the main layer of the buttons has no ring in it: a sibling drawn after cannot cover it
		final SoftwareRaster main = SoftwareRaster.of(second, AbstractBox.class, "vectorialDraw");
		final Color focus = second.getStyle().color("outline-color", second.getStyleState(), Color.NONE);
		assertFalse(focus.equals(main.colorAt(-1.0f, second.getSize().y() * 0.5f)), "the ring is not on the main layer");
	}

	@Test
	void aScrollingViewCutsTheRing() {
		final DrawProperty window = new DrawProperty(new Vector2i(400, 300), Vector2i.ZERO, new Vector2i(400, 300));
		// a row holds its children tight: their clip is cut, their ring is not
		final DrawProperty row = window.withLimitKeepingRing(new Vector2f(10, 10), new Vector2f(100, 20));
		assertEquals(new Vector2i(10, 10), row.origin());
		assertEquals(Vector2i.ZERO, row.ringOrigin());
		assertEquals(new Vector2i(400, 300), row.ringSize());
		// a scrolling view cuts both
		final DrawProperty view = row.withLimit(new Vector2f(20, 5), new Vector2f(50, 50));
		assertEquals(new Vector2i(20, 10), view.origin());
		assertEquals(new Vector2i(20, 5), view.ringOrigin());
		assertEquals(new Vector2i(50, 50), view.ringSize());
	}

	@Test
	void aClickGivesTheFocusWithoutTheRing() {
		final Chip chip = Chip.create("Java").selectable(true);
		final Rating rating = Rating.create();
		final Carousel carousel = Carousel.create().slide(Label.create("One")).slide(Label.create("Two")).wrap(true);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Ring").size(600, 500)
				.content(Column.of(chip, rating, carousel)));
		for (final Widget widget : new Widget[] { chip, rating, carousel }) {
			// the carousel takes the focus from a click on its arrows
			ui.click(widget == carousel ? inside(carousel, Button.class) : widget);
			final SoftwareRaster ring = ringOf(ui, widget);
			assertTrue(widget.isFocused(), widget.getClass().getSimpleName() + " takes the focus on a click");
			assertTrue((widget.getStyleState() & StyleState.FOCUSED) == 0,
					widget.getClass().getSimpleName() + " shows no ring after a click");
			assertTrue(ring == null || ring.size() == 0, widget.getClass().getSimpleName() + " draws no ring after a click");
			widget.requestFocus(FocusCause.KEYBOARD);
			assertTrue((widget.getStyleState() & StyleState.FOCUSED) != 0,
					widget.getClass().getSimpleName() + " shows it from the keyboard");
		}
	}

	@Test
	void theTabsTheInputsTheSliderAndTheTreeDrawTheirFocus() {
		final Button away = Button.create("Away", () -> {});
		final TabView tabs = TabView.create().tab("One", Label.create("1")).tab("Two", Label.create("2"));
		final TextField field = TextField.create();
		final Select<String> select = Select.create("One", "Two");
		final KeyField key = KeyField.create();
		final Slider slider = Slider.create();
		final TreeView<String> tree = TreeView.create(new TreeNode<>("root", "Root"));
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Ring").size(600, 700)
				.content(Column.of(away, tabs, field, select, key, slider, tree)));
		// a tab: the outline on its frame (the tabs touch each other)
		checkDrawsTheRing(ui, away, ui.button("One"));
		// the inputs: their halo
		checkDrawsTheRing(ui, away, field);
		checkDrawsTheRing(ui, away, select);
		checkDrawsTheRing(ui, away, key);
		// the slider: a ring around its cursor
		checkDrawsTheRing(ui, away, slider);
		// a tree: a ring on the frame of its view
		checkDrawsTheRing(ui, away, tree);
	}

	/** A view drawn with the projection of a game. */
	private static final class GameView extends ScrollableWidget {
		GameView(final ScrollMode mode) {
			scrollingMode(mode);
			setFocusable(true);
			// the style of a tree, which shows the ring of the theme on its frame
			setStyleName("TreeView");
			minSize(100, 100);
		}
	}

	@Test
	void aGameViewDrawsNoRing() {
		final Button away = Button.create("Away", () -> {});
		final GameView normal = new GameView(ScrollableWidget.ScrollMode.NORMAL);
		final GameView game = new GameView(ScrollableWidget.ScrollMode.GAME);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Ring").size(400, 400).content(Column.of(away, normal, game)));
		// the same view in the normal mode shows the ring of the theme
		checkDrawsTheRing(ui, away, normal);
		// in the game mode, the projection is its own: no ring
		game.requestFocus(FocusCause.KEYBOARD);
		final SoftwareRaster ring = ringOf(ui, game);
		assertTrue(game.isFocused());
		assertTrue(ring == null || ring.size() == 0, "a view of a game draws no ring");
	}
}
