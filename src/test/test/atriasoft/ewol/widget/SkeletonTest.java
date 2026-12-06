/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicLong;

import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Skeleton;
import org.atriasoft.ewol.widget.SkeletonLoader;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The skeleton: grey shapes whose shimmer runs only while shown and animated; the swap with the content. */
class SkeletonTest {
	private static final long MILLI = 1_000_000L;

	private final AtomicLong clock = new AtomicLong(0);

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		ThemeManager.setAnimations(false);
		ThemeManager.setAnimationClock(null);
		HeadlessUi.reset();
		ETranslate.setLanguage(null);
	}

	private HeadlessUi showAnimated(final Widget widget) {
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Skeleton").size(400, 300)
				.content(Column.of(widget, Button.create("Other"))));
		ThemeManager.setAnimations(true);
		ThemeManager.setAnimationClock(this.clock::get);
		ui.frame();
		ui.frame();
		return ui;
	}

	private void advance(final HeadlessUi ui, final long millis) {
		this.clock.addAndGet(millis * MILLI);
		ui.frame();
		ui.frame();
	}

	@Test
	void linesHaveAShorterLastLine() {
		final Skeleton text = Skeleton.lines(3);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Skeleton").size(400, 300)
				.content(Column.of(text, Button.create("Other"))));
		assertEquals(3, text.getLineCount());
		assertTrue(text.getSize().x() > 300, "lines fill the width");
		assertTrue(text.getSize().y() > 3 * 14, "three lines and the gaps");
		final Skeleton one = Skeleton.lines(1);
		assertEquals(1, one.getLineCount());
		assertThrows(IllegalArgumentException.class, () -> Skeleton.lines(0));
		ui.checkLayout();
	}

	@Test
	void aCircleAndABlockHaveTheSizeAskedFor() {
		final Skeleton circle = Skeleton.circle(48);
		final Skeleton block = Skeleton.block(200, 120);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Skeleton").size(400, 400)
				.content(Column.of(circle, block)));
		assertEquals(48, circle.getSize().x(), 1.0f);
		assertEquals(48, circle.getSize().y(), 1.0f);
		assertEquals(200, block.getSize().x(), 1.0f);
		assertEquals(120, block.getSize().y(), 1.0f);
		assertEquals(0, circle.getLineCount());
		ui.checkLayout();
	}

	@Test
	void theShimmerRunsWhileShownAndAnimated() {
		final Skeleton skeleton = Skeleton.lines(2);
		final HeadlessUi ui = showAnimated(skeleton);
		advance(ui, 100);
		assertTrue(skeleton.isShimmering());
		final float first = skeleton.getPhase();
		assertTrue(first >= 0.0f);
		advance(ui, 300);
		assertNotEquals(first, skeleton.getPhase(), "the band moved with the clock");
	}

	@Test
	void aHiddenSkeletonHasNoTimerAndRestartsWhenShown() {
		final Skeleton skeleton = Skeleton.circle(40);
		final HeadlessUi ui = showAnimated(skeleton);
		advance(ui, 100);
		assertTrue(skeleton.isShimmering());
		skeleton.setVisible(false);
		ui.frame();
		assertFalse(skeleton.isShimmering(), "the timer stops with the skeleton hidden");
		advance(ui, 300);
		assertFalse(skeleton.isShimmering());
		skeleton.setVisible(true);
		advance(ui, 50);
		assertTrue(skeleton.isShimmering());
	}

	@Test
	void aDisposedSkeletonHasNoTimerLeft() {
		final Skeleton skeleton = Skeleton.block(100, 20);
		final HeadlessUi ui = showAnimated(skeleton);
		advance(ui, 100);
		assertTrue(skeleton.isShimmering());
		skeleton.dispose();
		assertFalse(skeleton.isShimmering());
		advance(ui, 300);
		assertFalse(skeleton.isShimmering());
	}

	@Test
	void withTheAnimationsOffThereIsNoTimerAndPlainGrey() {
		final Skeleton skeleton = Skeleton.lines(3);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Skeleton").size(400, 300).content(skeleton));
		ui.frame();
		assertFalse(skeleton.isShimmering());
		assertTrue(skeleton.getPhase() < 0.0f, "no band");
	}

	@Test
	void theTimerStopsWhenTheAnimationsAreTurnedOffAndComesBack() {
		final Skeleton skeleton = Skeleton.lines(2);
		final HeadlessUi ui = showAnimated(skeleton);
		advance(ui, 100);
		assertTrue(skeleton.isShimmering());
		ThemeManager.setAnimations(false);
		ui.frame();
		ui.frame();
		assertFalse(skeleton.isShimmering());
		assertTrue(skeleton.getPhase() < 0.0f);
		ThemeManager.setAnimations(true);
		advance(ui, 100);
		assertTrue(skeleton.isShimmering());
	}

	@Test
	void aSkeletonNeverTakesTheFocus() {
		final Skeleton skeleton = Skeleton.lines(2);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Skeleton").size(400, 300)
				.content(Column.of(skeleton, Button.create("Other"))));
		assertFalse(skeleton.isFocusable());
		assertFalse(skeleton.isTabStop());
		final Button other = ui.button("Other");
		other.requestFocus();
		ui.frame();
		ui.press("tab");
		assertFalse(skeleton.isFocused(), "Tab passes over it");
		ui.press("shift+tab");
		assertFalse(skeleton.isFocused());
	}

	@Test
	void theLoaderSwapsThePlaceholderForTheContent() {
		final Skeleton placeholder = Skeleton.lines(3);
		final SkeletonLoader loader = SkeletonLoader.of(placeholder);
		final Label content = Label.create("Loaded");
		final HeadlessUi ui = showAnimated(loader);
		advance(ui, 100);
		assertFalse(loader.isReady());
		assertTrue(placeholder.isVisible());
		assertTrue(placeholder.isShimmering());
		loader.ready(content);
		ui.frame();
		ui.frame();
		assertTrue(loader.isReady());
		assertFalse(placeholder.isVisible());
		assertFalse(placeholder.isShimmering(), "the hidden placeholder stops its timer");
		assertTrue(content.isVisible());
		loader.loading();
		advance(ui, 50);
		assertTrue(placeholder.isVisible());
		assertFalse(content.isVisible());
		assertTrue(placeholder.isShimmering());
		assertThrows(IllegalArgumentException.class, () -> loader.ready(null));
		assertThrows(IllegalArgumentException.class, () -> SkeletonLoader.of(null));
		ui.checkLayout();
	}

	@Test
	void aSkeletonInAHiddenPlaceholderLayoutStopsItsTimer() {
		final Skeleton inner = Skeleton.lines(2);
		final Column layout = Column.of(inner, Label.create("Caption"));
		final SkeletonLoader loader = SkeletonLoader.of(layout);
		final HeadlessUi ui = showAnimated(loader);
		advance(ui, 100);
		assertTrue(inner.isShimmering());
		loader.ready(Label.create("Loaded"));
		ui.frame();
		ui.frame();
		assertFalse(inner.isShimmering(), "the parent is hidden: nothing to animate");
		loader.loading();
		advance(ui, 50);
		assertTrue(inner.isShimmering());
	}

	@Test
	void theLoaderLeavesAContentTheApplicationHidAsItWas() {
		final Label content = Label.create("Loaded");
		final SkeletonLoader loader = SkeletonLoader.of(Skeleton.lines(2));
		final HeadlessUi ui = showAnimated(loader);
		loader.ready(content);
		content.setVisible(false);
		loader.setReady(false);
		ui.frame();
		loader.setReady(true);
		ui.frame();
		assertFalse(content.isVisible(), "the application's choice is kept");
		content.setVisible(true);
		loader.setReady(false);
		loader.setReady(true);
		assertTrue(content.isVisible());
	}
}
