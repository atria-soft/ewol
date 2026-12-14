/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.console;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import org.atriasoft.etranslate.ETranslate;

/**
 * A command of the {@link Console}: a name, a help text, what it does and, optionally, what completes its arguments.
 */
public final class ConsoleCommand {
	private final String name;
	private final String help;
	private final Consumer<ConsoleCall> handler;
	private final Function<List<String>, List<String>> completer;

	ConsoleCommand(final String name, final String help, final Consumer<ConsoleCall> handler,
			final Function<List<String>, List<String>> completer) {
		if (name == null || name.isBlank() || name.chars().anyMatch(Character::isWhitespace)) {
			throw new IllegalArgumentException("the name of a command is one word: '" + name + "'");
		}
		if (handler == null) {
			throw new IllegalArgumentException("a command needs a handler: " + name);
		}
		this.name = name;
		this.help = help == null ? "" : help;
		this.handler = handler;
		this.completer = completer;
	}

	/** @return the name of the command, one word */
	public String name() {
		return this.name;
	}

	/** @return the help text, translated when it is the key of a translation */
	public String help() {
		return ETranslate.has(this.help) ? ETranslate.tr(this.help) : this.help;
	}

	Consumer<ConsoleCall> handler() {
		return this.handler;
	}

	/**
	 * The candidates for the word being typed.
	 * @param words the words typed so far, the name first, the word being typed last (possibly empty)
	 * @return the candidates (they need not start with the word being typed: the console keeps those that do)
	 */
	List<String> complete(final List<String> words) {
		return this.completer == null ? List.of() : this.completer.apply(words);
	}
}
