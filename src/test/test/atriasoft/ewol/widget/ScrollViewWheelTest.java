package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.Section;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The wheel scrolls a scroll view one step per notch, down to the end and back up, however long it turns at the end.
 */
class ScrollViewWheelTest {
	/** The wheel as gale names it: 4 a notch down (later content), 5 a notch up. */
	private static final int NOTCH_DOWN = 4;
	private static final int NOTCH_UP = 5;

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	/** Sections of rows of framed tiles, as a page of the Showcase; the sections are added to the list given. */
	private static Widget page(final List<Widget> sections) {
		for (int iii = 0; iii < 8; iii++) {
			final List<Widget> tiles = new ArrayList<>();
			for (int jjj = 0; jjj < 5; jjj++) {
				final Box tile = new Box().content(new Label("tile " + iii + "." + jjj));
				tile.borderWidth(1);
				tile.cornerRadius(8);
				tile.minSize(96, 64);
				tiles.add(tile);
			}
			final Section section = Section.create("Section " + iii);
			section.add(Row.of(tiles.toArray(new Widget[0])).gap(8));
			sections.add(section);
		}
		return Column.of(sections.toArray(new Widget[0])).gap(24);
	}

	/** A notch of the wheel at a point, as gale gives it: a press and a release of the input. */
	private static void notch(final HeadlessUi ui, final int input, final Vector2f point) {
		Ewol.getContext().onPointer(new KeySpecial(), KeyType.mouse, input, point, KeyStatus.down);
		Ewol.getContext().onPointer(new KeySpecial(), KeyType.mouse, input, point, KeyStatus.up);
		ui.frame();
	}

	@Test
	void theWheelScrollsBackUpAfterTurningAtTheEnd() {
		final Widget page = page(new ArrayList<>());
		final ScrollView scroll = ScrollView.create().content(page);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Wheel").size(600, 400).content(scroll));
		ui.frame();
		assertTrue(page.getSize().y() > scroll.getSize().y() + 200, "the page is taller than the view");
		final Vector2f point = new Vector2f(scroll.getOrigin().x() + 200,
				scroll.getOrigin().y() + scroll.getSize().y() * 0.5f);
		// down to the end, and on: the wheel keeps turning there
		float before = scroll.getScrollOffset().y();
		for (int iii = 0; iii < 60; iii++) {
			notch(ui, NOTCH_DOWN, point);
			final float after = scroll.getScrollOffset().y();
			assertTrue(after >= before, "a notch down never scrolls up");
			before = after;
		}
		assertTrue(page.getOrigin().y() >= scroll.getOrigin().y() - 1.0f, "the bottom of the page is in the view");
		// a pause (a new gesture), then back up: each notch scrolls
		Ewol.getContext().resetIOEvent();
		for (int iii = 0; iii < 3; iii++) {
			notch(ui, NOTCH_UP, point);
			final float after = scroll.getScrollOffset().y();
			assertTrue(after < before, "notch up " + iii + " at the offset " + before + " did not scroll");
			before = after;
		}
	}

	/**
	 * A notch over a blank of the content (the gap between two sections, where no widget is) still scrolls the view:
	 * the view is under the pointer.
	 */
	@Test
	void aNotchOverAGapOfTheContentScrolls() {
		final List<Widget> sections = new ArrayList<>();
		final ScrollView scroll = ScrollView.create().content(page(sections));
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Wheel").size(600, 400).content(scroll));
		ui.frame();
		// the gap under the first section (y goes up): between the top of the second and the bottom of the first
		final Widget first = sections.get(0);
		final Widget second = sections.get(1);
		final float gapLow = second.getOrigin().y() + second.getSize().y();
		final float gapHigh = first.getOrigin().y();
		assertTrue(gapHigh - gapLow > 4.0f, "a gap between the sections: " + gapLow + " to " + gapHigh);
		final Vector2f point = new Vector2f(scroll.getOrigin().x() + 200, (gapLow + gapHigh) * 0.5f);
		Ewol.getContext().resetIOEvent();
		notch(ui, NOTCH_DOWN, point);
		final float down = scroll.getScrollOffset().y();
		assertTrue(down > 0.0f, "a notch down over the gap scrolls");
		Ewol.getContext().resetIOEvent();
		notch(ui, NOTCH_UP, point);
		assertTrue(scroll.getScrollOffset().y() < down, "a notch up over the gap scrolls back");
	}
}
