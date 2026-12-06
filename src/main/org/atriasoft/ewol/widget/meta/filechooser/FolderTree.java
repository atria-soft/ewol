/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.filechooser;

import java.io.IOException;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.atriasoft.ewol.widget.TreeNode;
import org.atriasoft.ewol.widget.TreeView;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The folder tree of the file chooser: a {@link TreeView} of the folders under a few roots (the home, the
 * application's places, the roots of the file system), read lazily.
 *
 * <ul>
 * <li>A folder is read when it is expanded, never before: an unread folder shows a chevron (it holds one placeholder
 * child) and a folder found empty of sub-folders becomes a leaf.</li>
 * <li>A hidden folder is shown only with {@link #setShowHidden(boolean)}, or when the tree is asked to show it
 * ({@link #reveal}). A folder that cannot be read is not shown, without an error.</li>
 * <li>A link to a folder that holds the folder it is in (a loop) is a leaf: it is never expanded.</li>
 * <li>{@link #reveal} selects and shows a folder from the code, without any event: only the user's click or key
 * makes the view emit.</li>
 * </ul>
 */
public final class FolderTree {
	private static final Logger LOGGER = LoggerFactory.getLogger(FolderTree.class);
	/** How many sub-folders of the folder shown are scrolled into view with it. */
	private static final int PEEK_CHILDREN = 5;
	private static final Comparator<FileEntry> BY_NAME = Comparator.comparing(FileEntry::name,
			String.CASE_INSENSITIVE_ORDER).thenComparing(FileEntry::name);

	private final TreeView<Path> view = TreeView.create();
	/** The invisible root: its children are the roots shown. */
	private final TreeNode<Path> top = new TreeNode<>(null, "");
	/** The folders read, or never to be read (a loop). */
	private final Set<TreeNode<Path>> loaded = Collections.newSetFromMap(new IdentityHashMap<>());
	private final Set<TreeNode<Path>> loops = Collections.newSetFromMap(new IdentityHashMap<>());
	private final Map<TreeNode<Path>, Path> realPaths = new IdentityHashMap<>();
	private List<Place> roots = List.of();
	private boolean showHidden = false;
	/** The folder last revealed, shown again when the roots or the hidden folders change. */
	private Path current = null;

	public FolderTree() {
		this.view.showRoot(false).showHeaders(false);
		this.view.setStyleName("FileChooser.tree");
		this.top.setExpanded(true);
		this.view.setRootNode(this.top);
		this.view.onExpand(this::onExpand);
	}

	/** @return the widget to put in the chooser */
	public TreeView<Path> getView() {
		return this.view;
	}

	/** @return the folder of the node selected, null for none */
	public Path getSelectedFolder() {
		final TreeNode<Path> node = this.view.getSelectedNode();
		return node == null ? null : node.getData();
	}

	/** @return whether the hidden folders are shown */
	public boolean isShowHidden() {
		return this.showHidden;
	}

	/**
	 * Show the hidden folders or not. The folders expanded stay expanded.
	 * @param show true to show them
	 */
	public void setShowHidden(final boolean show) {
		if (this.showHidden != show) {
			this.showHidden = show;
			rebuild();
		}
	}

	/**
	 * The roots of the tree, in their order. A root that is also an earlier one is left out. The folders expanded stay
	 * expanded when they are still under a root.
	 * @param places the roots: a label and a folder each
	 */
	public void setRoots(final List<Place> places) {
		final List<Place> wanted = new ArrayList<>();
		final Set<Path> seen = new HashSet<>();
		for (final Place place : places) {
			if (place.path() != null && seen.add(place.path())) {
				wanted.add(place);
			}
		}
		if (wanted.equals(this.roots)) {
			return;
		}
		this.roots = List.copyOf(wanted);
		rebuild();
	}

	// ========================================================================
	// Showing a folder
	// ========================================================================

	/**
	 * Select a folder, expand what is above it, and scroll to it, from the code: nothing is emitted. A folder that is
	 * not in the tree (not under a root, hidden and not asked for, unreadable, under a loop) selects the nearest folder
	 * above it that is.
	 * @param folder  the folder, absolute and normalized
	 * @param expand  also expand the folder (its sub-folders are read)
	 * @param listing what is known of the folder, to read its sub-folders from; null to read them from the disk
	 */
	public void reveal(final Path folder, final boolean expand, final DirectoryListing listing) {
		this.current = folder;
		TreeNode<Path> node = rootOf(folder);
		if (node == null) {
			this.view.setSelectedNode(null);
			return;
		}
		Path at = node.getData();
		final Path relative = at.relativize(folder);
		final int count = relative.toString().isEmpty() ? 0 : relative.getNameCount();
		for (int iii = 0; iii < count && !this.loops.contains(node); iii++) {
			final Path next = at.resolve(relative.getName(iii).toString());
			refresh(node, next, null);
			final TreeNode<Path> child = childOf(node, next);
			if (child == null) {
				break;
			}
			node.setExpanded(true);
			node = child;
			at = next;
		}
		if (expand && at.equals(folder) && !this.loops.contains(node)) {
			refresh(node, null, listing);
			node.setExpanded(node.hasChildren());
		}
		this.view.setSelectedNode(node);
		// the folder and, when it is open, its first sub-folders (scrolling to the folder alone leaves it at the very
		// bottom of the view with what it holds out of sight); the folder itself always wins when they do not both fit
		final List<TreeNode<Path>> inside = node.getChildren();
		this.view.scrollToNode(node, node.isExpanded() && !inside.isEmpty()
				? inside.get(Math.min(inside.size(), PEEK_CHILDREN) - 1)
				: null);
	}

	/** @return the root node that holds a folder, the deepest one when several do; null when none does */
	private TreeNode<Path> rootOf(final Path folder) {
		TreeNode<Path> best = null;
		for (final TreeNode<Path> root : this.top.getChildren()) {
			final Path path = root.getData();
			if (folder.startsWith(path) && (best == null || path.getNameCount() > best.getData().getNameCount())) {
				best = root;
			}
		}
		return best;
	}

	private static TreeNode<Path> childOf(final TreeNode<Path> node, final Path path) {
		for (final TreeNode<Path> child : node.getChildren()) {
			if (path.equals(child.getData())) {
				return child;
			}
		}
		return null;
	}

	// ========================================================================
	// Roots, rebuilding
	// ========================================================================

	/** Build the roots again (they, or the hidden folders, changed): the folders expanded stay, the folder shown too. */
	private void rebuild() {
		final Set<Path> expanded = new HashSet<>();
		collectExpanded(this.top, expanded);
		this.top.removeAllChildren();
		this.loaded.clear();
		this.loops.clear();
		this.realPaths.clear();
		for (final Place place : this.roots) {
			this.top.addChild(newNode(place.path(), place.label(), false));
		}
		restore(this.top, expanded);
		if (this.current != null) {
			reveal(this.current, false, null);
		}
	}

	private static void collectExpanded(final TreeNode<Path> node, final Set<Path> out) {
		for (final TreeNode<Path> child : node.getChildren()) {
			if (child.getData() != null && child.isExpanded() && child.hasChildren()) {
				out.add(child.getData());
				collectExpanded(child, out);
			}
		}
	}

	private void restore(final TreeNode<Path> node, final Set<Path> expanded) {
		for (final TreeNode<Path> child : node.getChildren()) {
			if (expanded.contains(child.getData()) && !this.loops.contains(child)) {
				refresh(child, null, null);
				child.setExpanded(child.hasChildren());
				restore(child, expanded);
			}
		}
	}

	// ========================================================================
	// Reading the folders
	// ========================================================================

	/** The user expanded a node: read its folder (again when it was read before: it may have changed). */
	private void onExpand(final TreeNode<Path> node) {
		try {
			if (node.getData() == null || this.loops.contains(node)) {
				return;
			}
			refresh(node, null, null);
			if (!node.hasChildren()) {
				node.setExpanded(false);
			}
		} catch (final Throwable ex) {
			LOGGER.warn("Folder tree: cannot expand {}", node.getData(), ex);
		}
	}

	/**
	 * A node of a folder: it shows a chevron until it is read, which is one placeholder child (a node without data).
	 * @param path the folder
	 * @param label what is written
	 * @param loop whether it is a link back to a folder above it: a leaf, never read
	 */
	private TreeNode<Path> newNode(final Path path, final String label, final boolean loop) {
		final TreeNode<Path> node = new TreeNode<>(path, label, loop);
		if (loop) {
			this.loops.add(node);
			this.loaded.add(node);
		} else {
			node.addChild(new TreeNode<>(null, "", true));
		}
		return node;
	}

	/**
	 * Make the children of a node the sub-folders of its folder, when they are not already.
	 * @param node    the node
	 * @param keep    a hidden sub-folder to show though the hidden ones are not, null for none
	 * @param listing what is known of the folder, null to read the disk
	 */
	private void refresh(final TreeNode<Path> node, final Path keep, final DirectoryListing listing) {
		final Path folder = node.getData();
		if (folder == null || this.loops.contains(node)) {
			return;
		}
		final boolean read = this.loaded.contains(node);
		if (read && keep != null && childOf(node, keep) != null) {
			return;
		}
		final List<FileEntry> subs = subFolders(folder, keep, listing);
		if (read && sameFolders(node, subs)) {
			return;
		}
		// the folders still there keep their node (and so what is expanded under them, and the selection)
		final Map<Path, TreeNode<Path>> before = new HashMap<>();
		final List<TreeNode<Path>> gone = new ArrayList<>();
		for (final TreeNode<Path> child : node.getChildren()) {
			if (child.getData() == null) {
				gone.add(child);
			} else {
				before.put(child.getData(), child);
			}
		}
		final List<TreeNode<Path>> next = new ArrayList<>();
		for (final FileEntry sub : subs) {
			final TreeNode<Path> same = before.remove(sub.path());
			next.add(same != null ? same : newNode(sub.path(), sub.name(), isLoop(node, sub.path())));
		}
		gone.addAll(before.values());
		node.removeAllChildren();
		for (final TreeNode<Path> child : next) {
			node.addChild(child);
		}
		for (final TreeNode<Path> child : gone) {
			forget(child);
		}
		this.loaded.add(node);
		node.setLeaf(subs.isEmpty());
		if (subs.isEmpty()) {
			node.setExpanded(false);
		}
	}

	/** A node left the tree: drop it and everything under it from what the tree remembers, and from the selection. */
	private void forget(final TreeNode<Path> node) {
		for (final TreeNode<Path> child : node.getChildren()) {
			forget(child);
		}
		this.loaded.remove(node);
		this.loops.remove(node);
		this.realPaths.remove(node);
		if (this.view.getSelectedNode() == node) {
			this.view.setSelectedNode(null);
		}
	}

	private static boolean sameFolders(final TreeNode<Path> node, final List<FileEntry> subs) {
		final List<TreeNode<Path>> children = node.getChildren();
		if (children.size() != subs.size()) {
			return false;
		}
		for (int iii = 0; iii < subs.size(); iii++) {
			if (!subs.get(iii).path().equals(children.get(iii).getData())) {
				return false;
			}
		}
		return true;
	}

	/** The sub-folders to show in a folder, sorted by name. */
	private List<FileEntry> subFolders(final Path folder, final Path keep, final DirectoryListing listing) {
		final List<FileEntry> entries;
		if (listing != null && !listing.failed() && folder.equals(listing.folder())) {
			entries = listing.entries();
		} else {
			entries = scan(folder);
		}
		final List<FileEntry> out = new ArrayList<>();
		for (final FileEntry entry : entries) {
			if (entry.directory() && (this.showHidden || !entry.hidden() || entry.path().equals(keep)
					|| onWayToCurrent(entry.path())) && Files.isReadable(entry.path())) {
				out.add(entry);
			}
		}
		out.sort(BY_NAME);
		return out;
	}

	/** Whether a folder is the folder shown, or holds it: a hidden folder there stays in the tree, so does the selection. */
	private boolean onWayToCurrent(final Path folder) {
		return this.current != null && this.current.startsWith(folder);
	}

	/** The entries of a folder, none when it cannot be read. */
	private static List<FileEntry> scan(final Path folder) {
		final List<FileEntry> out = new ArrayList<>();
		try (DirectoryStream<Path> stream = Files.newDirectoryStream(folder)) {
			for (final Path child : stream) {
				final FileEntry entry = FileEntry.read(child);
				if (entry != null) {
					out.add(entry);
				}
			}
		} catch (final IOException | DirectoryIteratorException | SecurityException ex) {
			LOGGER.trace("Folder tree: {} is not readable", folder, ex);
			return List.of();
		}
		return out;
	}

	/**
	 * Whether a sub-folder is a link to one of the folders above it: showing it as a folder would give an endless path.
	 * Only a link is looked into, so a tree without one reads no real path.
	 */
	private boolean isLoop(final TreeNode<Path> parent, final Path child) {
		if (!Files.isSymbolicLink(child)) {
			return false;
		}
		final Path real = realPath(child);
		if (real == null) {
			return true;
		}
		for (TreeNode<Path> up = parent; up != null && up.getData() != null; up = up.getParent()) {
			if (real.equals(realPathOf(up))) {
				return true;
			}
		}
		return false;
	}

	private Path realPathOf(final TreeNode<Path> node) {
		if (!this.realPaths.containsKey(node)) {
			this.realPaths.put(node, realPath(node.getData()));
		}
		return this.realPaths.get(node);
	}

	private static Path realPath(final Path path) {
		try {
			return path.toRealPath();
		} catch (final IOException | SecurityException ex) {
			return null;
		}
	}
}
