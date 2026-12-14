/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.command;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * An entry of a {@link CommandPalette}: what the user can run from the keyboard. Built fluently:
 * <pre>{@code
 * Command.of("file.open", "Open").category("File").shortcut("ctrl+o").keywords("load", "browse")
 *         .action(() -> openFile());
 * Command.of("theme", "Theme").choices(() -> List.of(Command.of("light", "Light").action(...), ...));
 * }</pre>
 *
 * <p>The title and the category are the texts the user reads: the application gives them translated. The keywords are
 * searched and never shown. A command has an action, or choices: picking it then opens a second step of the palette
 * that lists them.</p>
 */
public final class Command {
	private final String id;
	private String title;
	private String category = "";
	private final List<String> keywords = new ArrayList<>();
	private String icon = "";
	private String shortcut = "";
	private BooleanSupplier enabled = null;
	private Runnable action = null;
	private Supplier<List<Command>> choices = null;

	private Command(final String id, final String title) {
		if (id == null || id.isEmpty()) {
			throw new IllegalArgumentException("Command.of(id, title): the id is not empty");
		}
		this.id = id;
		this.title = title == null ? id : title;
	}

	/**
	 * @param id the identifier, stable (the recent commands are kept by id); not empty
	 * @param title the text the user reads
	 * @return a new command
	 */
	public static Command of(final String id, final String title) {
		return new Command(id, title);
	}

	/**
	 * @param id the identifier, also the title
	 * @return a new command
	 */
	public static Command of(final String id) {
		return new Command(id, id);
	}

	/**
	 * @param title the text the user reads
	 * @return this command for chaining
	 */
	public Command title(final String title) {
		this.title = title == null ? this.id : title;
		return this;
	}

	/**
	 * @param category shown before the title ("File: Open"), empty for none
	 * @return this command for chaining
	 */
	public Command category(final String category) {
		this.category = category == null ? "" : category;
		return this;
	}

	/**
	 * @param words searched with the title, never shown
	 * @return this command for chaining
	 */
	public Command keywords(final String... words) {
		this.keywords.clear();
		if (words != null) {
			this.keywords.addAll(Arrays.asList(words));
		}
		return this;
	}

	/**
	 * @param icon the name of an icon of the theme, empty for none
	 * @return this command for chaining
	 */
	public Command icon(final String icon) {
		this.icon = icon == null ? "" : icon;
		return this;
	}

	/**
	 * @param keys the shortcut as {@code Window.shortcut} takes it ({@code "ctrl+shift+p"}), shown as key caps; empty for
	 *        none. {@link CommandPalette#bindShortcuts} registers them on a window.
	 * @return this command for chaining
	 */
	public Command shortcut(final String keys) {
		this.shortcut = keys == null ? "" : keys;
		return this;
	}

	/**
	 * @param enabled asked each time the palette lists its commands: a command that is not enabled is not listed
	 * @return this command for chaining
	 */
	public Command enabled(final BooleanSupplier enabled) {
		this.enabled = enabled;
		return this;
	}

	/**
	 * @param action what it does, run after the palette closed
	 * @return this command for chaining
	 */
	public Command action(final Runnable action) {
		this.action = action;
		return this;
	}

	/**
	 * Make this command open a second step of the palette.
	 * @param choices the commands of the step, asked when the user picks this one
	 * @return this command for chaining
	 */
	public Command choices(final Supplier<List<Command>> choices) {
		this.choices = choices;
		return this;
	}

	public String getId() {
		return this.id;
	}

	public String getTitle() {
		return this.title;
	}

	public String getCategory() {
		return this.category;
	}

	public List<String> getKeywords() {
		return Collections.unmodifiableList(this.keywords);
	}

	public String getIcon() {
		return this.icon;
	}

	public String getShortcut() {
		return this.shortcut;
	}

	public Runnable getAction() {
		return this.action;
	}

	/** @return true when picking this command opens a second step */
	public boolean hasChoices() {
		return this.choices != null;
	}

	/** @return the commands of the second step now, empty when there are none */
	public List<Command> getChoices() {
		if (this.choices == null) {
			return List.of();
		}
		final List<Command> list = this.choices.get();
		return list == null ? List.of() : list;
	}

	/** @return false when the command says it is not available now */
	public boolean isEnabled() {
		return this.enabled == null || this.enabled.getAsBoolean();
	}

	/** @return the text shown: {@code "Category: Title"}, or the title alone without a category */
	public String getLabel() {
		return this.category.isEmpty() ? this.title : this.category + ": " + this.title;
	}

	@Override
	public String toString() {
		return "Command[" + this.id + "]";
	}
}
