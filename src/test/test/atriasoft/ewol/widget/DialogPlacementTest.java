package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.etk.Insets;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Popup;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.TestAccess.Rectangle2f;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The placement of a modal: an anchor, a margin to the window edges, a size in percent of the window, kept when the
 * window or the content changes size. The default stays centered.
 */
class DialogPlacementTest {
	private static final float EPS = 1.01f;
	private float scale;

	@BeforeEach
	void setUp() {
		HeadlessUi.start();
		ThemeManager.reset();
		this.scale = Ewol.getUiScale();
	}

	@AfterEach
	void tearDown() {
		ThemeManager.reset();
	}

	private static Window window() {
		return Window.create("Placement").size(800, 600).content(Label.create("Under the modal"));
	}

	private static void assertNear(final float expected, final float actual, final String what) {
		assertTrue(Math.abs(expected - actual) <= EPS, what + ": expected " + expected + " but was " + actual);
	}

	private Rectangle2f show(final Dialog dialog) {
		dialog.show();
		return TestAccess.frameOf(dialog);
	}

	@Test
	void theDefaultIsCenteredWithItsNaturalSize() {
		final HeadlessUi ui = HeadlessUi.show(window());
		final Dialog dialog = Dialog.create().title("Centered").content(Label.create("Hello"));
		show(dialog);
		ui.frame();
		final Rectangle2f frame = TestAccess.frameOf(dialog);
		final float w = 800 * this.scale;
		final float h = 600 * this.scale;
		assertNear(frame.left(), w - frame.right(), "the same room left and right");
		assertNear(frame.bottom(), h - frame.top(), "the same room below and above");
		assertTrue(frame.size().x() < w / 2, "the natural size, not the window: " + frame.size());
	}

	@Test
	void bottomRightWithAMarginHoldsOnResize() {
		final HeadlessUi ui = HeadlessUi.show(window());
		final Dialog dialog = Dialog.create().title("Corner").content(Label.create("Hello"))
				.placement(Alignment.BOTTOM_RIGHT).windowMargin(20);
		show(dialog);
		ui.frame();
		final float margin = 20 * this.scale;
		Rectangle2f frame = TestAccess.frameOf(dialog);
		assertNear(800 * this.scale - margin, frame.right(), "20 px from the right edge");
		assertNear(margin, frame.bottom(), "20 px from the bottom edge");
		final float widthBefore = frame.size().x();
		ui.resize(1000, 700);
		frame = TestAccess.frameOf(dialog);
		assertNear(1000 * this.scale - margin, frame.right(), "still 20 px from the right edge after the resize");
		assertNear(margin, frame.bottom(), "still 20 px from the bottom edge after the resize");
		assertEquals(widthBefore, frame.size().x(), EPS, "the natural size does not change");
		ui.resize(800, 600);
	}

	@Test
	void everyAnchorTouchesItsEdges() {
		final HeadlessUi ui = HeadlessUi.show(window());
		final float margin = 20 * this.scale;
		final float w = 800 * this.scale;
		final float h = 600 * this.scale;
		for (final Alignment anchor : Alignment.values()) {
			final Dialog dialog = Dialog.create().content(Label.create("Hello")).placement(anchor).windowMargin(20);
			show(dialog);
			ui.frame();
			final Rectangle2f frame = TestAccess.frameOf(dialog);
			final String name = anchor.name();
			if (name.contains("LEFT")) {
				assertNear(margin, frame.left(), name + " left");
			}
			if (name.contains("RIGHT")) {
				assertNear(w - margin, frame.right(), name + " right");
			}
			if (name.startsWith("TOP")) {
				assertNear(h - margin, frame.top(), name + " top");
			}
			if (name.startsWith("BOTTOM")) {
				assertNear(margin, frame.bottom(), name + " bottom");
			}
			dialog.close();
			ui.frame();
		}
	}

	@Test
	void percentOfTheWindowIsCutToTheRoomTheMarginLeaves() {
		final HeadlessUi ui = HeadlessUi.show(window());
		final Dialog dialog = Dialog.create().title("Big").content(Label.create("Hello"))
				.placement(Alignment.BOTTOM_RIGHT).windowMargin(20).sizePercent(97, 80);
		show(dialog);
		ui.frame();
		final float margin = 20 * this.scale;
		Rectangle2f frame = TestAccess.frameOf(dialog);
		// 97 % of 800 is 776, the room is 760: the margin wins
		assertNear(800 * this.scale - 2 * margin, frame.size().x(), "the width is the room");
		assertNear(0.8f * 600 * this.scale, frame.size().y(), "80 % of the height");
		assertNear(800 * this.scale - margin, frame.right(), "right margin");
		assertNear(margin, frame.bottom(), "bottom margin");
		ui.resize(1200, 500);
		frame = TestAccess.frameOf(dialog);
		assertNear(1200 * this.scale - 2 * margin, frame.size().x(), "the width follows the window");
		assertNear(0.8f * 500 * this.scale, frame.size().y(), "the height follows the window");
		assertNear(1200 * this.scale - margin, frame.right(), "right margin after the resize");
		assertNear(margin, frame.bottom(), "bottom margin after the resize");
		ui.resize(800, 600);
	}

	@Test
	void percentWithoutMarginIsThePartOfTheWindow() {
		final HeadlessUi ui = HeadlessUi.show(window());
		final Dialog dialog = Dialog.create().content(Label.create("Hello")).sizePercent(50, 50);
		show(dialog);
		ui.frame();
		final Rectangle2f frame = TestAccess.frameOf(dialog);
		assertNear(400 * this.scale, frame.size().x(), "half the width");
		assertNear(300 * this.scale, frame.size().y(), "half the height");
		assertNear(200 * this.scale, frame.left(), "centered");
	}

	@Test
	void aHugeMarginNeverSqueezesTheFrameToNothing() {
		final HeadlessUi ui = HeadlessUi.show(window());
		final Dialog dialog = Dialog.create().title("Squeezed").content(Label.create("Hello"))
				.placement(Alignment.BOTTOM_RIGHT).windowMargin(450).sizePercent(50, 50);
		show(dialog);
		ui.frame();
		// the margins (900 and 900) leave no room on a 800 x 600 window: the frame keeps the size of its content
		Rectangle2f frame = TestAccess.frameOf(dialog);
		assertTrue(frame.size().x() > 50 * this.scale, "the frame is not squeezed: " + frame.size());
		assertTrue(frame.size().y() > 50 * this.scale, "the frame is not squeezed: " + frame.size());
		assertTrue(frame.left() >= -EPS && frame.right() <= 800 * this.scale + EPS, "inside the window: " + frame);
		assertTrue(frame.bottom() >= -EPS && frame.top() <= 600 * this.scale + EPS, "inside the window: " + frame);
		// the margin gave way: it shrank to what the frame leaves of the window
		assertTrue(frame.left() < 450 * this.scale, "the margin to the left edge shrank: " + frame);
		assertTrue(frame.bottom() < 450 * this.scale, "the margin to the bottom edge shrank: " + frame);
		ui.resize(800, 600);
	}

	@Test
	void minAndMaxSizeInPixelsBoundThePercent() {
		final HeadlessUi ui = HeadlessUi.show(window());
		final Dialog dialog = Dialog.create().content(Label.create("Hello")).sizePercent(50, 50)
				.minWidth(500).maxHeight(200);
		show(dialog);
		ui.frame();
		Rectangle2f frame = TestAccess.frameOf(dialog);
		assertNear(500 * this.scale, frame.size().x(), "the minimum width beats 50 % of 800 ... no: 400 < 500");
		assertNear(200 * this.scale, frame.size().y(), "the maximum height caps 300");
		ui.resize(2000, 1000);
		frame = TestAccess.frameOf(dialog);
		assertNear(1000 * this.scale, frame.size().x(), "50 % of 2000 is above the minimum");
		assertNear(200 * this.scale, frame.size().y(), "the maximum height still caps 500");
		ui.resize(800, 600);
	}

	@Test
	void theFrameFollowsAContentThatChangesSize() {
		final HeadlessUi ui = HeadlessUi.show(window());
		final Label label = Label.create("Hello");
		final Dialog dialog = Dialog.create().content(label).placement(Alignment.BOTTOM_RIGHT).windowMargin(20);
		show(dialog);
		ui.frame();
		final float before = TestAccess.frameOf(dialog).size().x();
		label.setText("A much longer text than before, to make the frame wider than it was");
		ui.frame();
		final Rectangle2f frame = TestAccess.frameOf(dialog);
		assertTrue(frame.size().x() > before, "the frame grew with its content");
		assertNear(800 * this.scale - 20 * this.scale, frame.right(), "it stays against the right margin");
	}

	@Test
	void aPlainPopupIsPlacedToo() {
		final HeadlessUi ui = HeadlessUi.show(window());
		final Popup popup = Popup.create().content(Label.create("Hello")).placement(Alignment.TOP_LEFT)
				.windowMargin(10, 30);
		popup.show();
		ui.frame();
		Rectangle2f frame = TestAccess.frameOf(popup);
		assertNear(30 * this.scale, frame.left(), "30 px from the left");
		assertNear(600 * this.scale - 10 * this.scale, frame.top(), "10 px from the top");
		ui.resize(900, 650);
		frame = TestAccess.frameOf(popup);
		assertNear(30 * this.scale, frame.left(), "30 px from the left after the resize");
		assertNear(650 * this.scale - 10 * this.scale, frame.top(), "10 px from the top after the resize");
		ui.resize(800, 600);
	}

	@Test
	void theStyleGivesThePlacementAndTheMargin() {
		ThemeManager.defineStyle("Dialog", StyleDefinition.create().set("placement", "bottom-right")
				.set("window-margin", 16));
		final HeadlessUi ui = HeadlessUi.show(window());
		final Dialog dialog = Dialog.create().content(Label.create("Hello"));
		show(dialog);
		ui.frame();
		assertEquals(Alignment.BOTTOM_RIGHT, dialog.getPlacement());
		assertEquals(new Insets(16, 16, 16, 16), dialog.getWindowMargin());
		final Rectangle2f frame = TestAccess.frameOf(dialog);
		assertNear(800 * this.scale - 16 * this.scale, frame.right(), "the style margin on the right");
		assertNear(16 * this.scale, frame.bottom(), "the style margin at the bottom");
		// the code wins over the style
		dialog.placement(Alignment.TOP_LEFT).windowMargin(4);
		ui.frame();
		assertEquals(Alignment.TOP_LEFT, dialog.getPlacement());
		assertEquals(new Insets(4, 4, 4, 4), dialog.getWindowMargin());
	}
}
