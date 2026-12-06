/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.DragPayload;
import org.atriasoft.ewol.widget.DragSource;
import org.atriasoft.ewol.widget.DropTarget;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ListView;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.TreeNode;
import org.atriasoft.ewol.widget.TreeView;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Drag and drop in the application: the threshold, the targets entered and left, the kinds taken and refused (states
 * and cursor), the drop, Escape, the lists and the tree, the auto-scroll, and the files and texts of other programs.
 */
class DragAndDropTest {
	private static final String KIND = "test/card";
	private boolean animations;

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@BeforeEach
	void setUp() {
		this.animations = ThemeManager.isAnimations();
		ThemeManager.setAnimations(false);
	}

	@AfterEach
	void tearDown() {
		ThemeManager.setAnimations(this.animations);
		HeadlessUi.reset();
	}

	private static Vector2f center(final Widget widget) {
		final Vector2f origin = widget.getOrigin();
		final Vector2f size = widget.getSize();
		return new Vector2f(origin.x() + size.x() * 0.5f, origin.y() + size.y() * 0.5f);
	}

	private static Vector2f offset(final Vector2f point, final float dx, final float dy) {
		return new Vector2f(point.x() + dx, point.y() + dy);
	}

	private static boolean has(final Widget widget, final int state) {
		return (widget.getStyleState() & state) != 0;
	}

	/** A card dragged, a target that takes it, one that refuses it, and room for nothing. */
	private static final class Board {
		final Label card = Label.create("Card");
		final Label takes = Label.create("Takes cards");
		final Label refuses = Label.create("Takes files only");
		final Label nothing = Label.create("Nothing");
		final List<String> events = new ArrayList<>();
		final List<DragSource.End> ends = new ArrayList<>();
		final List<DropTarget.Drop> drops = new ArrayList<>();
		final HeadlessUi ui;

		Board() {
			DragSource.of(this.card, DragPayload.of(KIND, "the card", "Card")).label("Card")
					.onDragStart(payload -> this.events.add("start " + payload.value()))
					.onDragEnd(end -> {
						this.events.add("end " + end.dropped());
						this.ends.add(end);
					});
			DropTarget.of(this.takes, KIND).onDragEnter(payload -> this.events.add("enter takes"))
					.onDragLeave(payload -> this.events.add("leave takes")).onDrop(drop -> {
						this.events.add("drop takes");
						this.drops.add(drop);
					});
			DropTarget.of(this.refuses, DragPayload.FILES).onDragEnter(payload -> this.events.add("enter refuses"))
					.onDragLeave(payload -> this.events.add("leave refuses"))
					.onDrop(drop -> this.events.add("drop refuses"));
			this.ui = HeadlessUi.show(() -> Window.create("Drag").size(600, 300)
					.content(Column.of(this.card, Row.of(this.takes, this.refuses), this.nothing)));
		}
	}

	@Test
	void theDragStartsPastTheThreshold() {
		final Board board = new Board();
		final Vector2f from = center(board.card);
		board.ui.pointerMove(from).pointerDown(from).pointerDrag(offset(from, 2, 0));
		assertFalse(board.ui.isDragging(), "2 pixels are under the threshold of the theme (4)");
		assertTrue(board.events.isEmpty());
		board.ui.pointerDrag(offset(from, 12, 0));
		assertTrue(board.ui.isDragging());
		assertEquals(List.of("start the card"), board.events);
		assertSame(Cursor.grabbing, board.ui.cursor());
		board.ui.pointerUp(center(board.nothing));
		assertFalse(board.ui.isDragging());
		assertEquals(List.of("start the card", "end false"), board.events);
		assertNull(board.ends.get(0).target());
	}

	@Test
	void aClickIsNoDrag() {
		final Board board = new Board();
		board.ui.click(board.card);
		assertFalse(board.ui.isDragging());
		assertTrue(board.events.isEmpty());
	}

	@Test
	void theTargetsAreEnteredAndLeftAndShowWhetherTheyTake() {
		final Board board = new Board();
		final Vector2f from = center(board.card);
		board.ui.pointerMove(from).pointerDown(from).pointerDrag(offset(from, 12, 0));
		board.ui.pointerDrag(center(board.takes));
		assertTrue(has(board.takes, StyleState.DROP_OK));
		assertSame(Cursor.grabbing, board.ui.cursor());
		board.ui.pointerDrag(center(board.refuses));
		assertFalse(has(board.takes, StyleState.DROP_OK), "the state goes with the pointer");
		assertTrue(has(board.refuses, StyleState.DROP_REFUSED));
		assertSame(Cursor.notAllowed, board.ui.cursor());
		board.ui.pointerUp(center(board.refuses));
		assertFalse(has(board.refuses, StyleState.DROP_REFUSED));
		assertEquals(List.of("start the card", "enter takes", "leave takes", "enter refuses", "leave refuses",
				"end false"), board.events);
		assertFalse(board.ends.get(0).dropped());
	}

	@Test
	void aDropOnATargetThatTakesGivesItThePayload() {
		final Board board = new Board();
		board.ui.drag(center(board.card), center(board.takes));
		assertEquals(List.of("start the card", "enter takes", "drop takes", "end true"), board.events);
		assertEquals("the card", board.drops.get(0).payload().value());
		assertSame(board.card, board.drops.get(0).source());
		assertSame(board.takes, board.ends.get(0).target());
		assertFalse(has(board.takes, StyleState.DROP_OK));
		assertFalse(board.ui.isDragging());
	}

	@Test
	void escapeCancelsAndTheGhostGoesBack() {
		final Board board = new Board();
		final Vector2f from = center(board.card);
		board.ui.pointerMove(from).pointerDown(from).pointerDrag(center(board.takes));
		board.ui.press("escape");
		assertFalse(board.ui.isDragging());
		assertFalse(has(board.takes, StyleState.DROP_OK));
		assertEquals(List.of("start the card", "enter takes", "leave takes", "end false"), board.events);
		assertFalse(board.ui.getWindow().getDragManager().isReturning(), "no motion: the ghost is gone at once");
		// the release after Escape drops nothing
		board.ui.pointerUp(center(board.takes));
		assertTrue(board.drops.isEmpty());
	}

	@Test
	void withMotionTheGhostGlidesBack() {
		final Board board = new Board();
		// after show: a window without a screen starts with the animations off
		ThemeManager.setAnimations(true);
		final Vector2f from = center(board.card);
		board.ui.pointerMove(from).pointerDown(from).pointerDrag(center(board.nothing));
		board.ui.pointerUp(center(board.nothing));
		assertTrue(board.ui.getWindow().getDragManager().isReturning());
		board.ui.waitUntil(() -> !board.ui.getWindow().getDragManager().isReturning(), Duration.ofSeconds(2));
	}

	@Test
	void aDisabledSourceDoesNotDrag() {
		final Board board = new Board();
		board.card.setDisabled(true);
		final Vector2f from = center(board.card);
		board.ui.pointerMove(from).pointerDown(from).pointerDrag(offset(from, 20, 0));
		assertFalse(board.ui.isDragging());
		board.ui.pointerUp(offset(from, 20, 0));
	}

	// ========================================================================
	// Lists
	// ========================================================================

	private static Vector2f rowPoint(final Widget widget, final Object row) {
		return WidgetInternals.rowClickPoint(widget, row);
	}

	/** The point between two rows, on the top of a row of a list. */
	private static Vector2f topOf(final ListView<String> list, final String item) {
		final Vector2f point = rowPoint(list, item);
		final float rowHeight = rowHeight(list);
		return offset(point, 0, rowHeight * 0.5f - 1);
	}

	private static float rowHeight(final ListView<String> list) {
		return rowPoint(list, list.getItems().get(0)).y() - rowPoint(list, list.getItems().get(1)).y();
	}

	@Test
	void aListReordersByMouseWithALine() {
		final List<ListView.Move> moves = new ArrayList<>();
		final ListView<String> list = ListView.create("a", "b", "c", "d").reorderable(true).onMove(moves::add);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("List").size(400, 400).content(list));
		final Vector2f from = rowPoint(list, "a");
		final Vector2f to = topOf(list, "d");
		ui.pointerMove(from).pointerDown(from).pointerDrag(to);
		assertTrue(has(list, StyleState.DROP_OK));
		ui.pointerUp(to);
		assertEquals(List.of("b", "c", "a", "d"), list.getItems());
		assertEquals(1, moves.size());
		assertEquals(0, moves.get(0).fromIndex());
		assertEquals(2, moves.get(0).toIndex());
		assertSame(list, moves.get(0).from());
		assertEquals("a", list.getSelectedItem());
	}

	@Test
	void aListThatDoesNotReorderRefusesItsOwnRows() {
		final ListView<String> list = ListView.create("a", "b", "c").dragKind("test/letter");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("List").size(400, 400).content(list));
		final Vector2f from = rowPoint(list, "a");
		ui.pointerMove(from).pointerDown(from).pointerDrag(rowPoint(list, "c"));
		assertTrue(has(list, StyleState.DROP_REFUSED));
		ui.pointerUp(rowPoint(list, "c"));
		assertEquals(List.of("a", "b", "c"), list.getItems());
	}

	@Test
	void controlUpAndDownMoveTheSelectedRow() {
		final List<ListView.Move> moves = new ArrayList<>();
		final ListView<String> list = ListView.create("a", "b", "c").reorderable(true).onMove(moves::add);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("List").size(400, 400).content(list));
		ui.select(list, "b");
		ui.press("ctrl+down");
		assertEquals(List.of("a", "c", "b"), list.getItems());
		assertEquals("b", list.getSelectedItem());
		ui.press("ctrl+down");
		assertEquals(List.of("a", "c", "b"), list.getItems(), "the last row stays the last");
		ui.press("ctrl+up").press("ctrl+up");
		assertEquals(List.of("b", "a", "c"), list.getItems());
		assertEquals(3, moves.size());
		ui.press("down");
		assertEquals("a", list.getSelectedItem(), "Down alone still moves the selection");
	}

	@Test
	void itemsMoveOrCopyBetweenListsOfOneKind() {
		final List<ListView.Move> moves = new ArrayList<>();
		final ListView<String> left = ListView.create("x", "y").dragKind("test/task");
		final ListView<String> right = ListView.create("z", "w").dragKind("test/task").onMove(moves::add);
		final ListView<String> other = ListView.create("o", "p").dragKind("test/other");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Lists").size(700, 400)
				.content(Row.of(left.grow(), right.grow(), other.grow())));
		ui.drag(rowPoint(left, "x"), topOf(right, "w"));
		assertEquals(List.of("y"), left.getItems());
		assertEquals(List.of("z", "x", "w"), right.getItems());
		assertEquals(1, moves.size());
		assertSame(left, moves.get(0).from());
		assertFalse(moves.get(0).copy());
		// Control held on the drop copies
		final Vector2f from = rowPoint(left, "y");
		final Vector2f to = topOf(right, "z");
		ui.pointerMove(from).pointerDown(from).pointerDrag(to).pointerUpWithCtrl(to);
		assertEquals(List.of("y"), left.getItems());
		assertEquals(List.of("y", "z", "x", "w"), right.getItems());
		assertTrue(moves.get(1).copy());
		// a list of another kind refuses
		ui.pointerMove(rowPoint(left, "y")).pointerDown(rowPoint(left, "y")).pointerDrag(rowPoint(other, "o"));
		assertTrue(has(other, StyleState.DROP_REFUSED));
		assertSame(Cursor.notAllowed, ui.cursor());
		ui.pointerUp(rowPoint(other, "o"));
		assertEquals(List.of("o", "p"), other.getItems());
		assertEquals(List.of("y"), left.getItems());
	}

	// ========================================================================
	// Tree
	// ========================================================================

	/** Root > (Docs > (Sub, a.txt), Pics, b.txt), all open. */
	private static final class Files {
		final TreeNode<String> root = new TreeNode<>("root", "Root", false);
		final TreeNode<String> docs = new TreeNode<>("docs", "Docs", false);
		final TreeNode<String> sub = new TreeNode<>("sub", "Sub", false);
		final TreeNode<String> a = new TreeNode<>("a", "a.txt", true);
		final TreeNode<String> pics = new TreeNode<>("pics", "Pics", false);
		final TreeNode<String> b = new TreeNode<>("b", "b.txt", true);
		final List<TreeView.Move> moves = new ArrayList<>();
		final TreeView<String> tree;
		final HeadlessUi ui;

		Files() {
			this.root.addChild(this.docs);
			this.docs.addChild(this.sub);
			this.docs.addChild(this.a);
			this.root.addChild(this.pics);
			this.root.addChild(this.b);
			this.root.setExpanded(true);
			this.docs.setExpanded(true);
			this.tree = TreeView.create(this.root).reorderable(true).onMove(this.moves::add);
			this.ui = HeadlessUi.show(() -> Window.create("Tree").size(400, 400).content(this.tree));
		}

		float rowHeight() {
			// the root and its first child are always next to each other
			return rowPoint(this.tree, this.root).y() - rowPoint(this.tree, this.root.getChildren().get(0)).y();
		}

		/** A point of the row of a node at a fraction of its height from its top. */
		Vector2f at(final TreeNode<String> node, final float fromTop) {
			final Vector2f point = rowPoint(this.tree, node);
			return new Vector2f(this.tree.getOrigin().x() + this.tree.getSize().x() * 0.5f,
					point.y() + rowHeight() * (0.5f - fromTop));
		}
	}

	@Test
	void aNodeGoesIntoAFolder() {
		final Files files = new Files();
		files.ui.pointerMove(files.at(files.b, 0.5f)).pointerDown(files.at(files.b, 0.5f))
				.pointerDrag(files.at(files.pics, 0.5f));
		assertTrue(has(files.tree, StyleState.DROP_OK));
		files.ui.pointerUp(files.at(files.pics, 0.5f));
		assertSame(files.pics, files.b.getParent());
		assertEquals(List.of(files.b), files.pics.getChildren());
		assertEquals(1, files.moves.size());
		assertSame(files.root, files.moves.get(0).fromParent());
		assertSame(files.pics, files.moves.get(0).toParent());
	}

	@Test
	void aNodeGoesBetweenSiblings() {
		final Files files = new Files();
		// the top quarter of Docs: before it
		files.ui.drag(files.at(files.b, 0.5f), files.at(files.docs, 0.1f));
		assertEquals(List.of(files.b, files.docs, files.pics), files.root.getChildren());
		// the bottom of a.txt: after it, in Docs
		files.ui.drag(files.at(files.pics, 0.5f), files.at(files.a, 0.9f));
		assertEquals(List.of(files.sub, files.a, files.pics), files.docs.getChildren());
		assertEquals(2, files.moves.size());
		assertEquals(2, files.moves.get(1).toIndex());
	}

	@Test
	void aNodeNeverGoesUnderItself() {
		final Files files = new Files();
		files.ui.pointerMove(files.at(files.docs, 0.5f)).pointerDown(files.at(files.docs, 0.5f))
				.pointerDrag(files.at(files.sub, 0.5f));
		assertTrue(has(files.tree, StyleState.DROP_REFUSED));
		files.ui.pointerUp(files.at(files.sub, 0.5f));
		assertSame(files.root, files.docs.getParent());
		assertTrue(files.moves.isEmpty());
		assertThrows(IllegalArgumentException.class, () -> files.sub.insertChild(0, files.docs));
		assertFalse(files.sub.canHold(files.docs));
		assertTrue(files.docs.canHold(files.b));
	}

	@Test
	void theRootDoesNotMove() {
		final Files files = new Files();
		files.ui.pointerMove(files.at(files.root, 0.5f)).pointerDown(files.at(files.root, 0.5f))
				.pointerDrag(files.at(files.b, 0.5f));
		assertFalse(files.ui.isDragging());
		files.ui.pointerUp(files.at(files.b, 0.5f));
	}

	@Test
	void insertChildPlacesAtAnIndex() {
		final TreeNode<String> root = new TreeNode<>("r", "r", false);
		final TreeNode<String> one = new TreeNode<>("1", "1", true);
		final TreeNode<String> two = new TreeNode<>("2", "2", true);
		final TreeNode<String> three = new TreeNode<>("3", "3", true);
		root.addChild(one);
		root.addChild(two);
		root.insertChild(0, three);
		assertEquals(List.of(three, one, two), root.getChildren());
		// the index counts without the child: moving one to the end
		root.insertChild(2, one);
		assertEquals(List.of(three, two, one), root.getChildren());
		assertThrows(IndexOutOfBoundsException.class, () -> root.insertChild(5, two));
		assertThrows(IllegalArgumentException.class, () -> root.insertChild(0, root));
	}

	// ========================================================================
	// Auto-scroll
	// ========================================================================

	@Test
	void aDragNearTheEdgeOfAScrollViewScrollsIt() {
		final Column content = Column.create();
		final Label first = Label.create("First");
		DragSource.of(first, DragPayload.text("first"));
		content.add(first);
		for (int iii = 0; iii < 40; iii++) {
			content.add(Label.create("Line " + iii));
		}
		final ScrollView scroll = ScrollView.create().content(content);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Scroll").size(300, 200).content(scroll));
		final Vector2f from = center(first);
		final Vector2f nearBottom = new Vector2f(scroll.getOrigin().x() + 60, scroll.getOrigin().y() + 4);
		ui.pointerMove(from).pointerDown(from).pointerDrag(nearBottom);
		assertTrue(ui.isDragging());
		ui.waitFor(Duration.ofMillis(300));
		assertTrue(scroll.getScrollOffset().y() > 0.0f, "the content went up: " + scroll.getScrollOffset());
		// in the middle it stops
		final Vector2f middle = center(scroll);
		ui.pointerDrag(middle);
		final float stopped = scroll.getScrollOffset().y();
		ui.waitFor(Duration.ofMillis(200));
		assertEquals(stopped, scroll.getScrollOffset().y(), 0.01f);
		ui.press("escape");
	}

	@Test
	void aDragNearTheEdgeOfAListScrollsIt() {
		final List<String> items = new ArrayList<>();
		for (int iii = 0; iii < 60; iii++) {
			items.add("row " + iii);
		}
		final ListView<String> list = ListView.create(items).reorderable(true);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("List").size(300, 200).content(list));
		final Vector2f from = rowPoint(list, "row 0");
		final float visible = list.getSize().y() / rowHeight(list);
		final Vector2f nearBottom = new Vector2f(from.x(), list.getOrigin().y() + 8);
		ui.pointerMove(from).pointerDown(from).pointerDrag(nearBottom);
		ui.waitFor(Duration.ofMillis(400));
		ui.pointerUp(nearBottom);
		// the rows went up under the pointer: the drop goes past the rows that were in sight
		final int index = list.getItems().indexOf("row 0");
		assertTrue(index > visible + 1, "dropped at " + index + ", " + visible + " rows in sight");
	}

	// ========================================================================
	// Other programs
	// ========================================================================

	@Test
	void filesAndTextFromOtherProgramsGoToTheTargetUnderThePointer() {
		final List<Path> files = new ArrayList<>();
		final List<String> texts = new ArrayList<>();
		final Label fileZone = Label.create("Drop files");
		final Label textZone = Label.create("Drop text");
		final Label none = Label.create("None");
		DropTarget.of(fileZone, DragPayload.FILES).onDrop(drop -> files.addAll(drop.payload().files()));
		DropTarget.of(textZone, DragPayload.TEXT).onDrop(drop -> texts.add(drop.payload().text()));
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Drop").size(500, 300)
				.content(Column.of(fileZone, textZone, none)));
		final List<Path> dropped = List.of(Path.of("/data/a.png"), Path.of("/data/b.png"));
		assertTrue(ui.dropFiles(center(fileZone), dropped));
		assertEquals(dropped, files);
		assertFalse(ui.dropText(center(fileZone), "hello"), "the file zone refuses text");
		assertTrue(ui.dropText(center(textZone), "hello"));
		assertEquals(List.of("hello"), texts);
		assertFalse(ui.dropFiles(center(none), dropped));
		// over a target that refuses: its refused state, and the answer to the window system
		assertFalse(ui.externalDragOver(center(textZone), true));
		assertTrue(has(textZone, StyleState.DROP_REFUSED));
		assertTrue(ui.externalDragOver(center(fileZone), true));
		assertTrue(has(fileZone, StyleState.DROP_OK));
		assertFalse(has(textZone, StyleState.DROP_REFUSED));
		assertTrue(ui.getWindow().getDragManager().isMarkShown());
		ui.endExternalDrag();
		assertFalse(has(fileZone, StyleState.DROP_OK));
		assertFalse(ui.getWindow().getDragManager().isMarkShown(), "the frame goes with the drag that leaves");
		assertEquals(dropped, files, "leaving drops nothing");
	}

	// ========================================================================
	// The pointer: scrollbars, buttons, missed releases
	// ========================================================================

	@Test
	void aPressOnTheScrollbarOfAListDoesNotArmADrag() {
		final List<String> items = new ArrayList<>();
		for (int iii = 0; iii < 60; iii++) {
			items.add("row " + iii);
		}
		final ListView<String> list = ListView.create(items).reorderable(true);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("List").size(300, 200).content(list));
		final Vector2f row = rowPoint(list, "row 0");
		final Vector2f bar = new Vector2f(list.getOrigin().x() + list.getSize().x() - 3, row.y());
		ui.pointerMove(bar).pointerDown(bar).pointerDrag(offset(bar, 0, -30));
		assertFalse(ui.isDragging(), "the thumb scrolls, it does not drag a row");
		ui.pointerUp(offset(bar, 0, -30));
		// a press on the row does drag
		ui.pointerMove(row).pointerDown(row).pointerDrag(offset(row, 0, -30));
		assertTrue(ui.isDragging());
		ui.press("escape");
	}

	@Test
	void aPressOnTheScrollbarOfATreeDoesNotArmADrag() {
		final TreeNode<String> root = new TreeNode<>("root", "Root", false);
		for (int iii = 0; iii < 60; iii++) {
			root.addChild(new TreeNode<>("n" + iii, "Node " + iii, true));
		}
		root.setExpanded(true);
		final TreeView<String> tree = TreeView.create(root).reorderable(true);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Tree").size(300, 200).content(tree));
		final TreeNode<String> first = root.getChildren().get(0);
		final Vector2f row = rowPoint(tree, first);
		final Vector2f bar = new Vector2f(tree.getOrigin().x() + tree.getSize().x() - 3, row.y());
		ui.pointerMove(bar).pointerDown(bar).pointerDrag(offset(bar, 0, -30));
		assertFalse(ui.isDragging(), "the thumb scrolls, it does not drag a node");
		ui.pointerUp(offset(bar, 0, -30));
		ui.pointerMove(row).pointerDown(row).pointerDrag(offset(row, 0, -30));
		assertTrue(ui.isDragging());
		ui.press("escape");
	}

	@Test
	void aMoveWithNoButtonHeldDisarmsAMissedPress() {
		final Board board = new Board();
		final Vector2f from = center(board.card);
		board.ui.pointerMove(from).pointerDown(from);
		// the release happened outside the window: the next moves have no button (0)
		board.ui.pointerMove(center(board.nothing));
		assertFalse(board.ui.isDragging(), "a hover is no drag");
		board.ui.pointerDrag(offset(center(board.nothing), 20, 0));
		assertFalse(board.ui.isDragging(), "the press was forgotten");
		assertTrue(board.events.isEmpty());
	}

	@Test
	void onlyTheLeftButtonStartsADrag() {
		final Board board = new Board();
		final Vector2f from = center(board.card);
		board.ui.pointerMove(from);
		Ewol.getContext().onPointer(new KeySpecial(), KeyType.mouse, 3, from, KeyStatus.down);
		Ewol.getContext().onPointer(new KeySpecial(), KeyType.mouse, 3, offset(from, 30, 0), KeyStatus.move);
		assertFalse(board.ui.isDragging());
		Ewol.getContext().onPointer(new KeySpecial(), KeyType.mouse, 3, offset(from, 30, 0), KeyStatus.up);
	}

	// ========================================================================
	// What the application set, the trees
	// ========================================================================

	@Test
	void aListKeepsTheSourceAndTheTargetTheApplicationSet() {
		final ListView<String> list = ListView.create("a", "b");
		final DragSource source = DragSource.of(list, DragPayload.text("mine"));
		final DropTarget target = DropTarget.of(list, DragPayload.TEXT);
		list.setReorderable(true);
		list.setDragKind("test/letter");
		assertSame(source, DragSource.get(list));
		assertSame(target, DropTarget.get(list));
		// the list's own are installed when there are none, and go when the list stops
		final ListView<String> plain = ListView.create("a", "b").reorderable(true);
		assertTrue(DragSource.get(plain) != null && DropTarget.get(plain) != null);
		plain.setReorderable(false);
		assertNull(DragSource.get(plain));
		assertNull(DropTarget.get(plain));
	}

	@Test
	void aNodeMovedToAnotherTreeTellsTheViewsOfTheOldOne() {
		final TreeNode<String> first = new TreeNode<>("first", "First", false);
		final TreeNode<String> leaf = new TreeNode<>("leaf", "Leaf", true);
		first.addChild(leaf);
		first.setExpanded(true);
		final TreeView<String> view = TreeView.create(first);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Tree").size(300, 200).content(view));
		view.setSelectedNode(leaf);
		assertSame(leaf, view.getSelectedNode());
		final TreeNode<String> second = new TreeNode<>("second", "Second", false);
		second.insertChild(0, leaf);
		ui.frame();
		assertNull(view.getSelectedNode(), "the old tree's view heard that the node left");
		assertFalse(view.isNodeShown(leaf));
		assertTrue(first.getChildren().isEmpty());
	}
}
