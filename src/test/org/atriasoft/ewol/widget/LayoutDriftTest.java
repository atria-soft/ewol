/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.meta.Popover;
import org.atriasoft.ewol.widget.meta.TooltipManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Many frames of random changes in random trees, each laid out by {@link LayoutPass} from what the frame before left, and
 * never whole: an error that a layout of the window would hide stays, and grows. The reference is a second window with the
 * same tree and the same changes, laid out whole at each frame.
 *
 * <p>{@code -Dewol.layout.drift.trees=N}, {@code .frames=N} and {@code .seed=N} (the first tree) play more of it, or one
 * tree again.
 */
class LayoutDriftTest {
	private static final int TREES = Integer.getInteger("ewol.layout.drift.trees", 100);
	private static final int FRAMES = Integer.getInteger("ewol.layout.drift.frames", 60);
	private static final int SEED = Integer.getInteger("ewol.layout.drift.seed", 1);

	/**
	 * All begin and end with an "n": a text measured again starts from the kerning of the last character before it, which
	 * would make the two windows differ by a pixel.
	 */
	private static final String[] WORDS = { "noon", "nation", "no man is an iron", "nylon", "neon", "notion of an unknown nation",
			"newton", "nan", "napkin" };

	/** A container that measures a widget another one holds, as a panel does to be as wide as the one beside it. */
	private static final class Beside extends SingleContainer {
		private static boolean measuring = false;
		private final Widget other;

		Beside(final Widget other, final Widget content) {
			this.other = other;
			setContent(content);
		}

		@Override
		protected void measure() {
			// two of them may measure each other, and one may be put in what it measures
			boolean apart = !Beside.measuring;
			for (Widget it = this; it != null; it = it.getParentWidget()) {
				apart &= it != this.other;
			}
			if (apart) {
				Beside.measuring = true;
				try {
					measureChild(this.other);
				} finally {
					Beside.measuring = false;
				}
			}
			super.measure();
		}
	}

	/** A tree, and what is changed in it: two of them given the same random numbers stay the same. */
	private static final class Tree {
		/** All the widgets made, in the window or taken out of it. */
		private final List<Widget> nodes = new ArrayList<>();
		private final List<Widget> out = new ArrayList<>();
		private final List<String> told = new ArrayList<>();
		private Popup popup = null;
		private FloatingPanel panel = null;
		private Popover popover = null;

		private static String text(final Random random) {
			final StringBuilder out = new StringBuilder(WORDS[random.nextInt(WORDS.length)]);
			for (int iii = random.nextInt(4); iii > 0; iii--) {
				out.append(' ').append(WORDS[random.nextInt(WORDS.length)]);
			}
			return out.toString();
		}

		private static List<String> texts(final Random random, final int most) {
			final List<String> out = new ArrayList<>();
			for (int iii = random.nextInt(most + 1); iii > 0; iii--) {
				out.add(text(random));
			}
			return out;
		}

		private Widget leaf(final Random random) {
			return switch (random.nextInt(9)) {
				case 0 -> Button.create(text(random));
				case 1 -> TextField.create();
				case 2 -> CheckBox.create(text(random));
				case 3 -> Badge.create(text(random));
				case 4 -> ProgressBar.create();
				case 5 -> Switch.create(text(random));
				default -> Label.create(text(random));
			};
		}

		private Widget linear(final Random random, final int depth) {
			final LinearLayout out = random.nextBoolean() ? new Row() : new Column();
			for (int iii = random.nextInt(4); iii >= 0; iii--) {
				out.add(build(random, depth - 1));
			}
			return out;
		}

		private Widget container(final Random random, final int depth) {
			switch (random.nextInt(14)) {
				case 0:
					final TabView tabs = TabView.create();
					for (int iii = random.nextInt(3); iii >= 0; iii--) {
						tabs.addTab(text(random), build(random, depth - 1));
					}
					return tabs;
				case 1:
					final Toolbar bar = Toolbar.create();
					for (int iii = 0; iii < 4; iii++) {
						bar.widget("item" + iii, build(random, 0));
					}
					return bar;
				case 2:
					final Table<String> table = Table.create();
					table.addColumn(TableColumn.of(text(random), (final String row) -> row));
					table.addColumn(TableColumn.of(text(random), (final String row) -> row + " noon"));
					table.setRows(texts(random, 6));
					return table;
				case 3:
					final Accordion accordion = Accordion.create();
					accordion.setMultiple(random.nextBoolean());
					for (int iii = random.nextInt(3); iii >= 0; iii--) {
						accordion.addSection(text(random), build(random, depth - 1));
					}
					return accordion;
				case 4:
					final Form form = Form.create();
					for (int iii = random.nextInt(3); iii >= 0; iii--) {
						form.row(text(random), TextField.create());
					}
					form.row(build(random, depth - 1));
					return form;
				case 5:
					return ScrollView.create().content(build(random, depth - 1));
				case 6:
					return SplitPane.create().first(build(random, depth - 1)).second(build(random, depth - 1));
				case 7:
					final Grid grid = Grid.create();
					for (int iii = random.nextInt(3); iii >= 0; iii--) {
						grid.addRow(build(random, depth - 1), build(random, 0));
					}
					return grid;
				case 8:
					return new Box().content(build(random, depth - 1));
				case 9:
					return Stack.create().add(build(random, depth - 1), build(random, depth - 1));
				case 10:
					// built before it: not one that holds it
					final Widget other = this.nodes.isEmpty() ? leaf(random) : this.nodes.get(random.nextInt(this.nodes.size()));
					return new Beside(other, build(random, depth - 1));
				default:
					return linear(random, depth);
			}
		}

		private Widget build(final Random random, final int depth) {
			final Widget out = depth <= 0 ? leaf(random) : container(random, depth);
			this.nodes.add(out);
			return out;
		}

		private void tell(final Widget widget, final String what) {
			this.told.add(widget.getClass().getSimpleName() + "(" + this.nodes.indexOf(widget) + ") " + what);
		}

		/** Change what every widget has. */
		private void shape(final Widget widget, final Random random) {
			final float size = 10.0f + random.nextInt(200);
			switch (random.nextInt(11)) {
				case 0, 1, 2 -> {
					widget.setVisible(!widget.isVisible());
					tell(widget, "visible " + widget.isVisible());
				}
				case 3 -> {
					widget.setGrow(random.nextInt(3));
					tell(widget, "grow " + widget.getGrow());
				}
				case 4 -> {
					widget.setStretch(!widget.isStretch());
					tell(widget, "stretch " + widget.isStretch());
				}
				case 5 -> {
					widget.setAlign(random.nextInt(3) == 0 ? null : Alignment.values()[random.nextInt(Alignment.values().length)]);
					tell(widget, "align " + widget.getAlign());
				}
				case 6 -> {
					widget.minSize(size, size / 2.0f);
					tell(widget, "min " + size);
				}
				case 7 -> {
					widget.maxSize(size, size);
					tell(widget, "max " + size);
				}
				case 8 -> {
					widget.clearMinSize();
					widget.clearMaxSize();
					tell(widget, "no min, no max");
				}
				case 9 -> {
					widget.setWidthPercent(random.nextInt(3) * 40.0f);
					tell(widget, "percent " + widget.getWidthPercent());
				}
				default -> {
					widget.setWidth(random.nextBoolean() ? size : 0.0f);
					tell(widget, "width " + size);
				}
			}
		}

		/** Change what a kind of widget has of its own. */
		private void own(final Widget widget, final Random random) {
			final String text = text(random);
			final int index = random.nextInt(4);
			switch (widget) {
				case final Label label -> label.setText(text);
				case final Button button -> button.setText(text);
				case final Badge badge -> badge.setText(text);
				case final CheckBox box -> box.setText(text);
				case final TextField field -> field.setText(text);
				case final TabView tabs -> {
					if (index == 0) {
						tabs.addTab(text, build(random, 1));
					} else if (index == 1) {
						tabs.setTabText(random.nextInt(tabs.getTabCount()), text);
					} else {
						tabs.setSelectedIndex(random.nextInt(tabs.getTabCount()));
					}
				}
				case final Toolbar bar -> {
					if (index == 0) {
						bar.setVertical(!bar.isVertical());
					} else {
						bar.setItemVisible("item" + index, !bar.isItemVisible("item" + index));
					}
				}
				case final Table<?> table -> rowsOf(table).setRows(texts(random, 6));
				case final Accordion accordion -> {
					if (index == 0) {
						accordion.addSection(text, build(random, 1));
					} else {
						final int section = random.nextInt(accordion.getSectionCount());
						accordion.setOpen(section, !accordion.isOpen(section));
					}
				}
				case final Form form -> form.error(form.getField(0), index == 0 ? null : text);
				case final ScrollView view -> view.setScrollOffset(new Vector2f(random.nextInt(50), random.nextInt(50)));
				case final SplitPane pane -> pane.setSplitPosition(0.1f + 0.8f * random.nextFloat());
				case final LinearLayout line -> lineChange(line, index, random);
				case final Grid grid -> grid.addRow(build(random, 0), build(random, 1));
				case final Box box -> box.padding(random.nextInt(20));
				default -> {
					return;
				}
			}
			tell(widget, "own " + index + " " + text);
		}

		@SuppressWarnings("unchecked")
		private static Table<String> rowsOf(final Table<?> table) {
			return (Table<String>) table;
		}

		private void lineChange(final LinearLayout line, final int index, final Random random) {
			if (index == 0) {
				line.setGap(random.nextInt(20));
				line.setPadding(random.nextInt(20));
			} else if (index == 1 && !line.getChildren().isEmpty()) {
				final Widget child = line.getChildren().get(random.nextInt(line.getChildren().size()));
				line.remove(child);
				this.out.add(child);
			} else if (index == 2 && !this.out.isEmpty()) {
				final Widget back = this.out.get(random.nextInt(this.out.size()));
				for (Widget up = line; up != null; up = up.getParentWidget()) {
					if (up == back) {
						return;
					}
				}
				this.out.remove(back);
				line.add(back);
			} else if (this.nodes.size() < 300) {
				line.add(build(random, random.nextInt(3)));
			}
		}

		void change(final Random random) {
			this.told.clear();
			for (int iii = random.nextInt(4); iii >= 0; iii--) {
				final Widget widget = this.nodes.get(random.nextInt(this.nodes.size()));
				if (random.nextInt(3) == 0) {
					shape(widget, random);
				} else {
					own(widget, random);
				}
			}
			if (this.panel != null && random.nextInt(20) == 0) {
				this.panel.setBounds(random.nextInt(200), random.nextInt(200), 300.0f, 200.0f);
			}
		}

		/** What lies over the content is there from the first frame: a window is laid out whole when it takes one. */
		void overlays(final Random random, final Window window) {
			if (random.nextInt(3) == 0) {
				this.panel = FloatingPanel.create(text(random)).content(build(random, 2));
				this.panel.show(window);
			}
			if (random.nextInt(3) == 0) {
				this.popup = new Popup();
				this.popup.setContent(build(random, 2));
				window.showPopup(this.popup);
			}
			if (random.nextInt(3) == 0) {
				this.popover = Popover.create().content(build(random, 2)).anchor(new Vector2f(300.0f, 300.0f))
						.closeOnOutsideClick(false);
				this.popover.show(window);
			}
		}

		List<Widget> tops(final Widget content) {
			final List<Widget> out = new ArrayList<>();
			out.add(content);
			for (final Widget it : new Widget[] { this.panel, this.popup, this.popover }) {
				if (it != null) {
					out.add(it);
				}
			}
			return out;
		}
	}

	@BeforeAll
	static void start() {
		assumeFalse(Boolean.getBoolean("ewol.layout.check"), "the check lays the whole window out at each frame");
		HeadlessUi.start();
	}

	@AfterEach
	void end() {
		HeadlessUi.reset();
	}

	/** Add to a list what differs in two trees. */
	private static void compare(final Widget local, final Widget whole, final String path, final List<String> out) {
		final String name = path + "/" + local.getClass().getSimpleName();
		if (local.getClass() != whole.getClass() || local.isVisible() != whole.isVisible()) {
			out.add(name + " is not the same widget in the two windows: " + whole.getClass().getSimpleName() + ", visible "
					+ local.isVisible() + " and " + whole.isVisible());
			return;
		}
		if (!local.isVisible()) {
			return;
		}
		if (!isNear(local.getSize(), whole.getSize()) || !isNear(local.getOrigin(), whole.getOrigin())
				|| !isNear(local.getMeasuredMinSize(), whole.getMeasuredMinSize())) {
			out.add(name + ": " + local.getSize() + " at " + local.getOrigin() + ", least " + local.getMeasuredMinSize()
					+ ", and laid out whole " + whole.getSize() + " at " + whole.getOrigin() + ", least " + whole.getMeasuredMinSize());
		}
		final List<Widget> ours = local.treeChildren();
		final List<Widget> theirs = whole.treeChildren();
		if (ours.size() != theirs.size()) {
			out.add(name + " holds " + ours.size() + " widgets, and laid out whole " + theirs.size());
			return;
		}
		for (int iii = 0; iii < ours.size(); iii++) {
			if (ours.get(iii) != null && theirs.get(iii) != null) {
				compare(ours.get(iii), theirs.get(iii), name + "[" + iii + "]", out);
			}
		}
	}

	private static boolean isNear(final Vector2f one, final Vector2f other) {
		return Math.abs(one.x() - other.x()) < 0.1f && Math.abs(one.y() - other.y()) < 0.1f;
	}

	private static void compare(final List<Widget> local, final List<Widget> whole, final String when, final List<String> told) {
		final List<String> wrong = new ArrayList<>();
		for (int iii = 0; iii < local.size(); iii++) {
			compare(local.get(iii), whole.get(iii), "", wrong);
		}
		if (!wrong.isEmpty()) {
			fail(when + ", after " + told + ", " + wrong.size() + " widgets are not where a layout of the whole window puts them:\n  "
					+ String.join("\n  ", wrong.subList(0, Math.min(8, wrong.size()))));
		}
	}

	@Test
	void theLayoutOfWhatChangedNeverDriftsFromTheOneOfTheWholeWindow() {
		for (int seed = SEED; seed < SEED + TREES; seed++) {
			play(seed);
		}
	}

	/** The card of a widget that has the focus goes where a change pushes the widget. */
	@Test
	void aTooltipFollowsItsWidgetThroughEveryChange() {
		final Button owner = Button.create("n").tooltip("A tip");
		final Label above = Label.create("noon");
		final Label beside = Label.create("noon");
		final Column column = new Column();
		column.add(above, new Row().add(beside, owner));
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("tooltip").size(900.0f, 700.0f).content(column));
		ui.frame();
		owner.requestFocus(FocusCause.KEYBOARD);
		ui.frame();
		final TooltipManager tooltips = ui.getWindow().getTooltipManager();
		final Random random = new Random(1L);
		int moved = 0;
		for (int frame = 0; frame < 100; frame++) {
			final Vector2f before = owner.getOrigin();
			if (random.nextBoolean()) {
				above.setVisible(!above.isVisible());
			}
			beside.setText(Tree.text(random));
			column.setPadding(random.nextInt(20));
			ui.frame();
			assertTrue(tooltips.isShown(), "frame " + frame);
			moved += before.equals(owner.getOrigin()) ? 0 : 1;
			final Vector2f shown = tooltips.getFrameOrigin();
			ui.getWindow().layoutLayers();
			assertEquals(tooltips.getFrameOrigin(), shown, "frame " + frame);
		}
		assertTrue(moved > 50, "the widget moved " + moved + " times");
	}

	/**
	 * Lay a window out whole until nothing moves: a text that wraps knows its height once it has its width, and a floating
	 * panel that grows with it is one layout late. The layout of what changed takes these requests in the same frame.
	 */
	private static void settle(final Window window, final List<Widget> tops) {
		List<Vector2f> before = List.of();
		for (int iii = 0; iii < 10; iii++) {
			LayoutPass.whole(window);
			final List<Vector2f> places = new ArrayList<>();
			for (final Widget it : tops) {
				addPlaces(it, places);
			}
			if (places.equals(before)) {
				return;
			}
			before = places;
		}
		fail("the reference never settles");
	}

	private static void addPlaces(final Widget widget, final List<Vector2f> out) {
		if (!widget.isVisible()) {
			return;
		}
		out.add(widget.getSize());
		out.add(widget.getOrigin());
		out.add(widget.getMeasuredMinSize());
		for (final Widget it : widget.treeChildren()) {
			if (it != null) {
				addPlaces(it, out);
			}
		}
	}

	private static void play(final int seed) {
		final Tree local = new Tree();
		final Tree whole = new Tree();
		final Widget content = local.linear(new Random(seed), 4);
		final Widget reference = whole.linear(new Random(seed), 4);
		local.nodes.add(content);
		whole.nodes.add(reference);
		// larger than the window most of the time, which is no fault here
		final HeadlessUi ui = HeadlessUi.showUnchecked(Window.create("local").size(900.0f, 700.0f).content(content));
		final Window twin = Window.create("whole").size(900.0f, 700.0f).content(reference);
		WidgetInternals.setSize(twin, ui.getWindow().getSize());
		local.overlays(new Random(seed + 1_000_000L), ui.getWindow());
		whole.overlays(new Random(seed + 1_000_000L), twin);
		ui.frame();
		final List<Widget> ours = local.tops(content);
		final List<Widget> theirs = whole.tops(reference);
		settle(twin, theirs);
		compare(ours, theirs, "tree " + seed + ", first frame", List.of());
		for (int frame = 1; frame <= FRAMES; frame++) {
			final long random = seed * 100_000L + frame;
			local.change(new Random(random));
			whole.change(new Random(random));
			if (frame % 10 == 0) {
				ui.frame();
			} else {
				// the layout of a frame without its drawing, which takes most of the time
				LayoutPass.changed(ui.getWindow());
			}
			settle(twin, theirs);
			compare(ours, theirs, "tree " + seed + ", frame " + frame, local.told);
		}
	}
}
