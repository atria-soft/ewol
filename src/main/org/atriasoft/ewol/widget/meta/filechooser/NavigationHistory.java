/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.filechooser;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The folders visited, for back and forward: a new visit drops the forward ones, as a web
 * browser does.
 */
public final class NavigationHistory {
	private static final int LIMIT = 100;
	private final List<Path> entries = new ArrayList<>();
	private int index = -1;

	/**
	 * @return the folder shown, null before the first visit
	 */
	public Path current() {
		return this.index < 0 ? null : this.entries.get(this.index);
	}

	/**
	 * Visit a folder (nothing changes when it is the current one).
	 * @param folder the folder
	 */
	public void visit(final Path folder) {
		if (folder == null || folder.equals(current())) {
			return;
		}
		while (this.entries.size() > this.index + 1) {
			this.entries.remove(this.entries.size() - 1);
		}
		this.entries.add(folder);
		if (this.entries.size() > LIMIT) {
			this.entries.remove(0);
		}
		this.index = this.entries.size() - 1;
	}

	/**
	 * Show another folder in place of the current one, without a step in the history (the
	 * folder given by the application before the chooser is shown).
	 * @param folder the folder
	 */
	public void replace(final Path folder) {
		if (this.index < 0) {
			visit(folder);
			return;
		}
		this.entries.set(this.index, folder);
	}

	/**
	 * Change the current folder to another one, as a continuation of the same step (the arrows of the folder tree walk
	 * through folders: a walk is one step). When the folder is the one before, the step is undone.
	 * @param folder the folder
	 * @return true when the folder is a step of its own, false when the step was undone (it is the previous folder)
	 */
	public boolean revise(final Path folder) {
		if (this.index < 0) {
			visit(folder);
			return true;
		}
		if (this.index > 0 && this.entries.get(this.index - 1).equals(folder)) {
			while (this.entries.size() > this.index) {
				this.entries.remove(this.entries.size() - 1);
			}
			this.index--;
			return false;
		}
		this.entries.set(this.index, folder);
		return true;
	}

	public boolean canGoBack() {
		return this.index > 0;
	}

	public boolean canGoForward() {
		return this.index >= 0 && this.index < this.entries.size() - 1;
	}

	/**
	 * @return the previous folder, now the current one; null when there is none
	 */
	public Path back() {
		if (!canGoBack()) {
			return null;
		}
		this.index--;
		return current();
	}

	/**
	 * @return the next folder, now the current one; null when there is none
	 */
	public Path forward() {
		if (!canGoForward()) {
			return null;
		}
		this.index++;
		return current();
	}
}
