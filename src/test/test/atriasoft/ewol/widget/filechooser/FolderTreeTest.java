package test.atriasoft.ewol.widget.filechooser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.SplitPane;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.TreeNode;
import org.atriasoft.ewol.widget.TreeView;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.meta.FileChooser;
import org.atriasoft.ewol.widget.meta.filechooser.FileList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

/**
 * The folder tree of the file chooser, driven as the user does: it is off by default, reads a folder when it is
 * expanded, follows the list and is followed by it without an echo, and has its place in the keyboard focus order.
 */
@Timeout(60)
class FolderTreeTest {
	private final List<Path> unlock = new ArrayList<>();

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	/** A folder made unreadable by a test is made readable again, so that the temporary folder can be deleted. */
	@AfterEach
	void unlockFolders() throws IOException {
		for (final Path path : this.unlock) {
			if (Files.exists(path)) {
				Files.setPosixFilePermissions(path, PosixFilePermissions.fromString("rwxr-xr-x"));
			}
		}
	}

	private static HeadlessUi open(final FileChooser chooser) {
		final HeadlessUi ui = HeadlessUi.show(Window.create("Chooser").size(1000, 700).content(Label.create("x")));
		chooser.show(ui.getWindow());
		ui.frame();
		ui.checkLayout();
		return ui;
	}

	private static TreeView<Path> tree(final HeadlessUi ui) {
		@SuppressWarnings("unchecked")
		final TreeView<Path> view = ui.find(TreeView.class);
		return view;
	}

	private static TreeNode<Path> nodeOf(final TreeNode<Path> from, final Path path) {
		if (path.equals(from.getData())) {
			return from;
		}
		for (final TreeNode<Path> child : from.getChildren()) {
			if (child.getData() != null && path.startsWith(child.getData())) {
				final TreeNode<Path> found = nodeOf(child, path);
				if (found != null) {
					return found;
				}
			}
			if (child.getData() == null && from.getData() == null) {
				continue;
			}
		}
		return null;
	}

	private static List<String> names(final TreeNode<Path> node) {
		final List<String> out = new ArrayList<>();
		for (final TreeNode<Path> child : node.getChildren()) {
			if (child.getData() != null) {
				out.add(child.getData().getFileName().toString());
			}
		}
		return out;
	}

	private static Path selected(final HeadlessUi ui) {
		final TreeNode<Path> node = tree(ui).getSelectedNode();
		return node == null ? null : node.getData();
	}

	private static Path folders(final Path dir, final String... names) throws IOException {
		for (final String name : names) {
			Files.createDirectories(dir.resolve(name));
		}
		return dir;
	}

	@Test
	void theTreeIsOffByDefault(@TempDir final Path dir) throws IOException {
		folders(dir, "a/b");
		final FileChooser chooser = FileChooser.open().path(dir);
		assertFalse(chooser.isFolderTree());
		final HeadlessUi ui = open(chooser);
		assertTrue(ui.findAll(TreeView.class).isEmpty(), "no tree");
		assertTrue(ui.findAll(SplitPane.class).isEmpty(), "no split");
		assertEquals(dir.toString(), chooser.getPath());
	}

	@Test
	void theTreeShowsTheFolderOfTheListAndReadsOnlyWhatIsExpanded(@TempDir final Path dir) throws IOException {
		folders(dir, "a/b/c", "a/x", "y/z");
		final FileChooser chooser = FileChooser.open().path(dir.resolve("a")).folderTree(true);
		assertTrue(chooser.isFolderTree());
		final HeadlessUi ui = open(chooser);
		final TreeView<Path> tree = tree(ui);
		assertEquals(dir.resolve("a"), selected(ui));
		final TreeNode<Path> root = tree.getRootNode();
		final TreeNode<Path> a = nodeOf(root, dir.resolve("a"));
		assertNotNull(a);
		assertTrue(a.isExpanded(), "the folder of the list is expanded");
		assertEquals(List.of("b", "x"), names(a));
		// the folders beside and under it were not read: a chevron (one placeholder), no sub-folder
		final TreeNode<Path> b = nodeOf(root, dir.resolve("a/b"));
		assertEquals(1, b.getChildren().size());
		assertNull(b.getChildren().get(0).getData(), "b is not read yet");
		final TreeNode<Path> y = nodeOf(root, dir.resolve("y"));
		assertNull(y.getChildren().get(0).getData(), "y is not read yet");
		// expanding b reads it
		tree.requestFocus();
		ui.press("down");
		assertEquals(dir.resolve("a/b"), selected(ui));
		ui.press("right");
		assertEquals(List.of("c"), names(b));
		assertTrue(b.isExpanded());
	}

	@Test
	void choosingAFolderInTheTreeShowsItInTheListWithoutExpandingIt(@TempDir final Path dir) throws IOException {
		folders(dir, "a/b/c", "a/x");
		Files.writeString(dir.resolve("a/b/file.txt"), "x");
		final FileChooser chooser = FileChooser.open().path(dir.resolve("a")).folderTree(true);
		final HeadlessUi ui = open(chooser);
		final TreeView<Path> tree = tree(ui);
		final List<Path> events = new ArrayList<>();
		tree.onSelect(node -> events.add(node.getData()));
		final TreeNode<Path> b = nodeOf(tree.getRootNode(), dir.resolve("a/b"));
		ui.select(tree, b);
		assertEquals(dir.resolve("a/b").toString(), chooser.getPath());
		assertEquals(List.of(dir.resolve("a/b")), events, "one select, the user's, no echo");
		assertEquals(dir.resolve("a/b"), selected(ui));
		assertFalse(b.isExpanded(), "a click in the tree does not expand");
		assertTrue(ui.find(FileList.class).getModel().indexOf(dir.resolve("a/b/file.txt")) >= 0, "the list shows b");
		// back in the history: the tree follows
		chooser.goBack();
		assertEquals(dir.resolve("a"), selected(ui));
		assertEquals(1, events.size(), "the tree did not emit for the move of the list");
	}

	@Test
	void goingToAFolderInTheListSelectsAndExpandsItInTheTree(@TempDir final Path dir) throws IOException {
		folders(dir, "a/b/c/d", "a/x", "y");
		final FileChooser chooser = FileChooser.open().path(dir).folderTree(true);
		final HeadlessUi ui = open(chooser);
		final TreeView<Path> tree = tree(ui);
		final List<Path> events = new ArrayList<>();
		tree.onSelect(node -> events.add(node.getData()));
		// the path field: a folder deep below, never expanded before
		ui.press("ctrl+l");
		final TextField field = assertInstanceOf(TextField.class, ui.getFocusedWidget());
		field.setText(dir.resolve("a/b/c").toString());
		ui.press("enter");
		assertEquals(dir.resolve("a/b/c").toString(), chooser.getPath());
		assertEquals(dir.resolve("a/b/c"), selected(ui));
		assertTrue(nodeOf(tree.getRootNode(), dir.resolve("a/b/c")).isExpanded());
		assertTrue(nodeOf(tree.getRootNode(), dir.resolve("a/b")).isExpanded());
		assertEquals(List.of("d"), names(nodeOf(tree.getRootNode(), dir.resolve("a/b/c"))));
		// the parent button
		chooser.goUp();
		assertEquals(dir.resolve("a/b"), selected(ui));
		// a double click in the list on a folder
		final FileList list = ui.find(FileList.class);
		list.requestFocus();
		ui.press("home");
		ui.press("enter");
		assertEquals(dir.resolve("a/b/c").toString(), chooser.getPath());
		assertEquals(dir.resolve("a/b/c"), selected(ui));
		assertTrue(events.isEmpty(), "the tree never emitted for what the list did: " + events);
	}

	@Test
	void aFolderAddedWhileTheChooserIsOpenShowsInTheTree(@TempDir final Path dir) throws IOException {
		folders(dir, "a");
		final FileChooser chooser = FileChooser.open().path(dir.resolve("a")).folderTree(true);
		final HeadlessUi ui = open(chooser);
		final TreeNode<Path> a = nodeOf(tree(ui).getRootNode(), dir.resolve("a"));
		assertTrue(names(a).isEmpty());
		Files.createDirectories(dir.resolve("a/new"));
		chooser.goUp();
		chooser.path(dir.resolve("a"));
		assertEquals(List.of("new"), names(nodeOf(tree(ui).getRootNode(), dir.resolve("a"))));
	}

	@Test
	void hiddenFoldersFollowTheShowHiddenOption(@TempDir final Path dir) throws IOException {
		folders(dir, "a/.secret/inner", "a/open");
		final FileChooser chooser = FileChooser.open().path(dir.resolve("a")).folderTree(true);
		final HeadlessUi ui = open(chooser);
		final TreeNode<Path> a = nodeOf(tree(ui).getRootNode(), dir.resolve("a"));
		assertEquals(List.of("open"), names(a));
		chooser.showHidden(true);
		ui.frame();
		final TreeNode<Path> shown = nodeOf(tree(ui).getRootNode(), dir.resolve("a"));
		assertEquals(List.of(".secret", "open"), names(shown));
		assertEquals(dir.resolve("a"), selected(ui), "the folder shown stays selected");
		chooser.showHidden(false);
		ui.frame();
		assertEquals(List.of("open"), names(nodeOf(tree(ui).getRootNode(), dir.resolve("a"))));
		// a hidden folder that is the folder of the list is shown, so that the tree can select it
		chooser.path(dir.resolve("a/.secret"));
		assertEquals(dir.resolve("a/.secret"), selected(ui));
	}

	@Test
	void aLinkBackToAFolderAboveIsALeafAndNeverHangs(@TempDir final Path dir) throws IOException {
		folders(dir, "a/b");
		try {
			Files.createSymbolicLink(dir.resolve("a/b/loop"), dir.resolve("a"));
		} catch (final UnsupportedOperationException | IOException | SecurityException ex) {
			assumeTrue(false, "no symbolic link here: " + ex);
		}
		final FileChooser chooser = FileChooser.open().path(dir.resolve("a/b")).folderTree(true);
		final HeadlessUi ui = open(chooser);
		final TreeView<Path> tree = tree(ui);
		final TreeNode<Path> b = nodeOf(tree.getRootNode(), dir.resolve("a/b"));
		assertEquals(List.of("loop"), names(b));
		final TreeNode<Path> loop = b.getChildren().get(0);
		assertFalse(loop.hasChildren(), "a loop is a leaf");
		assertTimeout(Duration.ofSeconds(10), () -> {
			ui.select(tree, loop);
			ui.press("right");
			// a path through the loop: the tree stops at the link
			chooser.path(dir.resolve("a/b/loop/b/loop/b"));
		});
		assertFalse(loop.isExpanded());
		assertNotNull(selected(ui));
	}

	@Test
	void anUnreadableFolderIsSkippedWithoutAnError(@TempDir final Path dir) throws IOException {
		folders(dir, "a/open", "a/locked/inner");
		final Path locked = dir.resolve("a/locked");
		try {
			Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("---------"));
			this.unlock.add(locked);
		} catch (final UnsupportedOperationException ex) {
			assumeTrue(false, "no POSIX permissions here");
		}
		assumeFalse(Files.isReadable(locked), "the folder is readable (root?)");
		final FileChooser chooser = FileChooser.open().path(dir.resolve("a")).folderTree(true);
		final HeadlessUi ui = open(chooser);
		assertEquals(List.of("open"), names(nodeOf(tree(ui).getRootNode(), dir.resolve("a"))));
		assertEquals(dir.resolve("a"), selected(ui));
	}

	@Test
	void theKeysWalkTheTreeAndTheFocusGoesTreeThenList(@TempDir final Path dir) throws IOException {
		folders(dir, "a/b", "a/c/d");
		final FileChooser chooser = FileChooser.open().path(dir.resolve("a")).folderTree(true);
		final HeadlessUi ui = open(chooser);
		final TreeView<Path> tree = tree(ui);
		final FileList list = ui.find(FileList.class);
		tree.requestFocus();
		assertSame(tree, ui.getFocusedWidget());
		// Left collapses the folder, Right expands it
		ui.press("left");
		assertFalse(nodeOf(tree.getRootNode(), dir.resolve("a")).isExpanded());
		ui.press("right");
		assertTrue(nodeOf(tree.getRootNode(), dir.resolve("a")).isExpanded());
		// Down moves to a sub-folder, the list follows
		ui.press("down");
		assertEquals(dir.resolve("a/b"), selected(ui));
		assertEquals(dir.resolve("a").toString(), chooser.getPath(), "the list waits for the arrows to stop");
		ui.waitFor(Duration.ofMillis(400));
		assertEquals(dir.resolve("a/b").toString(), chooser.getPath());
		ui.press("down");
		ui.waitFor(Duration.ofMillis(400));
		assertEquals(dir.resolve("a/c").toString(), chooser.getPath());
		// Enter on a folder with sub-folders opens it
		ui.press("enter");
		assertTrue(nodeOf(tree.getRootNode(), dir.resolve("a/c")).isExpanded());
		assertSame(tree, ui.getFocusedWidget());
		// Enter on a folder without sub-folders goes on to the files
		ui.press("down");
		assertEquals(dir.resolve("a/c/d"), selected(ui));
		ui.press("enter");
		assertSame(list, ui.getFocusedWidget());
		// the tab order: the tree, then the list, then the rest
		tree.requestFocus();
		ui.press("tab");
		assertSame(list, ui.getFocusedWidget());
		ui.press("shift+tab");
		assertSame(tree, ui.getFocusedWidget());
	}

	@Test
	void revealingAFolderKeepsItsOwnRowInViewWhateverItHolds(@TempDir final Path dir) throws IOException {
		folders(dir, "a1", "a2", "a3", "a4", "a5", "a6", "a7", "a8");
		final Path big = dir.resolve("z");
		for (int iii = 0; iii < 80; iii++) {
			Files.createDirectories(big.resolve(String.format("f%02d", Integer.valueOf(iii))));
		}
		final FileChooser chooser = FileChooser.open().path(big).folderTree(true);
		final HeadlessUi ui = open(chooser);
		final TreeView<Path> tree = tree(ui);
		final TreeNode<Path> bigNode = nodeOf(tree.getRootNode(), big);
		final TreeNode<Path> parent = nodeOf(tree.getRootNode(), dir);
		// scrolled to the bottom of a long expanded folder: the parent is far above the view
		tree.scrollToNode(bigNode.getChildren().get(79));
		ui.frame();
		assertFalse(tree.isNodeShown(parent), "the parent is out of view");
		// the parent is revealed: it is in view, though its sub-folders go on below
		chooser.path(dir);
		ui.frame();
		assertEquals(dir, selected(ui));
		assertTrue(tree.isNodeShown(parent), "the folder shown has its row in view");
	}

	@Test
	void aRefreshKeepsTheNodesThatAreStillThere(@TempDir final Path dir) throws IOException {
		folders(dir, "a/b/c", "x", ".h");
		// a hidden folder shown by the chooser stays in the tree, with its selection, when its parent is read again
		final FileChooser chooser = FileChooser.open().path(dir.resolve(".h")).folderTree(true);
		final HeadlessUi ui = open(chooser);
		final TreeView<Path> tree = tree(ui);
		final TreeNode<Path> parent = nodeOf(tree.getRootNode(), dir);
		final TreeNode<Path> hidden = nodeOf(tree.getRootNode(), dir.resolve(".h"));
		assertNotNull(hidden);
		assertSame(hidden, tree.getSelectedNode());
		tree.requestFocus();
		ui.press("left");
		assertSame(parent, tree.getSelectedNode(), "Left goes to the parent");
		ui.press("left");
		assertFalse(parent.isExpanded());
		ui.press("right");
		assertTrue(parent.isExpanded());
		assertSame(hidden, nodeOf(tree.getRootNode(), dir.resolve(".h")), "the same node, still in the tree");
		ui.press("down");
		assertSame(hidden, tree.getSelectedNode(), "Down goes to the first sub-folder");
		assertSame(parent, hidden.getParent());
		// an expanded sub-tree survives the reading of its parent when a folder appears
		final TreeNode<Path> a = nodeOf(tree.getRootNode(), dir.resolve("a"));
		ui.select(tree, a);
		ui.press("right");
		assertTrue(a.isExpanded());
		Files.createDirectories(dir.resolve("new"));
		chooser.path(dir);
		ui.frame();
		assertSame(a, nodeOf(tree.getRootNode(), dir.resolve("a")), "the same node");
		assertTrue(a.isExpanded(), "still expanded");
		assertEquals(List.of("b"), names(a));
		assertTrue(names(parent).contains("new"), "the new folder is there: " + names(parent));
	}

	@Test
	void theArrowsOfTheTreeAreOneStepOfTheHistoryAndReadTheDiskOnceTheyStop(@TempDir final Path dir)
			throws IOException {
		folders(dir, "a/b", "a/c", "a/d", "a/e", "a/f", "a/g");
		final FileChooser chooser = FileChooser.open().path(dir.resolve("a")).folderTree(true);
		final HeadlessUi ui = open(chooser);
		final TreeView<Path> tree = tree(ui);
		tree.requestFocus();
		for (int iii = 0; iii < 5; iii++) {
			ui.press("down");
		}
		assertEquals(dir.resolve("a/f"), selected(ui));
		assertEquals(dir.resolve("a").toString(), chooser.getPath(), "the list did not follow each key");
		ui.waitFor(Duration.ofMillis(400));
		assertEquals(dir.resolve("a/f").toString(), chooser.getPath(), "the list shows where the arrows stopped");
		chooser.goBack();
		assertEquals(dir.resolve("a").toString(), chooser.getPath(), "Back goes to before the walk");
		assertEquals(dir.resolve("a"), selected(ui));
		chooser.goForward();
		assertEquals(dir.resolve("a/f").toString(), chooser.getPath());
		// a walk that comes back to where it started leaves no step
		chooser.goBack();
		tree.requestFocus();
		ui.press("down");
		ui.waitFor(Duration.ofMillis(400));
		assertEquals(dir.resolve("a/b").toString(), chooser.getPath());
		ui.press("up");
		ui.waitFor(Duration.ofMillis(400));
		assertEquals(dir.resolve("a").toString(), chooser.getPath());
		chooser.goBack();
		assertEquals(dir.resolve("a").toString(), chooser.getPath(), "no step to go back to");
	}

	@Test
	void aLargeFolderStaysFast(@TempDir final Path dir) throws IOException {
		final Path big = dir.resolve("big");
		Files.createDirectories(big);
		for (int iii = 0; iii < 2000; iii++) {
			Files.createDirectory(big.resolve(String.format("folder%04d", Integer.valueOf(iii))));
		}
		Files.createDirectories(big.resolve("folder1500/inner"));
		final FileChooser chooser = FileChooser.open().path(big).folderTree(true);
		final HeadlessUi ui = assertTimeout(Duration.ofSeconds(20), () -> open(chooser));
		final TreeView<Path> tree = tree(ui);
		assertEquals(2000, nodeOf(tree.getRootNode(), big).getChildren().size());
		assertTimeout(Duration.ofSeconds(10), () -> {
			chooser.path(big.resolve("folder1500/inner"));
			ui.frame();
		});
		assertEquals(big.resolve("folder1500/inner"), selected(ui));
	}

	@Test
	void turningTheTreeOffAndOnKeepsTheListAndTheFolder(@TempDir final Path dir) throws IOException {
		folders(dir, "a/b");
		final FileChooser chooser = FileChooser.open().path(dir.resolve("a"));
		final HeadlessUi ui = open(chooser);
		assertTrue(ui.findAll(TreeView.class).isEmpty());
		chooser.folderTree(true);
		ui.frame();
		assertEquals(dir.resolve("a"), selected(ui));
		assertEquals(dir.resolve("a").toString(), chooser.getPath());
		chooser.folderTree(false);
		ui.frame();
		assertTrue(ui.findAll(TreeView.class).isEmpty());
		assertEquals(dir.resolve("a").toString(), chooser.getPath());
		ui.checkLayout();
	}
}
