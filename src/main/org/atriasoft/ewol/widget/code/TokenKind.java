package org.atriasoft.ewol.widget.code;

import java.util.Locale;

/**
 * What a piece of source code is, for its colour: each kind but {@link #PLAIN} has a key of the style of the
 * {@link CodeBlock} ({@code token-keyword}, {@code token-string}...) that the theme colours.
 */
public enum TokenKind {
	/** What no rule of the language names: identifiers, spaces, text. Drawn in the text colour of the style. */
	PLAIN,
	/** A reserved word ({@code class}, {@code if}), a tag of a markup. */
	KEYWORD,
	/** A type or a built-in function, an attribute of a markup, a key of a data file. */
	TYPE,
	/** A named value ({@code true}, {@code null}), an entity, a reference. Drawn as a number unless the theme sets {@code token-constant}. */
	CONSTANT,
	/** A string or a character literal, escapes and quotes included. */
	STRING,
	/** A number, in any of its forms. */
	NUMBER,
	/** A comment, to the end of the line or of its block. */
	COMMENT,
	/** An annotation or a decorator ({@code @Override}), a preprocessor directive. */
	ANNOTATION,
	/** An operator ({@code +}, {@code ==}, {@code ->}). */
	OPERATOR,
	/** Brackets, separators ({@code ( ) { } ; ,}). */
	PUNCTUATION;

	/** @return the key of the theme that colours this kind ({@code token-keyword}), null for {@link #PLAIN} */
	public String styleKey() {
		return this == PLAIN ? null : "token-" + name().toLowerCase(Locale.ROOT);
	}

	/**
	 * @return the key of the theme that draws this kind in bold ({@code token-keyword-bold}, a boolean), null for
	 *         {@link #PLAIN}
	 */
	public String boldKey() {
		return this == PLAIN ? null : styleKey() + "-bold";
	}

	/**
	 * Read the name of a kind in a language file.
	 * @param name the name, in any case ({@code "keyword"})
	 * @return the kind
	 * @throws IllegalArgumentException for an unknown name
	 */
	public static TokenKind parse(final String name) {
		try {
			return valueOf(name.trim().toUpperCase(Locale.ROOT));
		} catch (final IllegalArgumentException ex) {
			throw new IllegalArgumentException("unknown kind of token '" + name
					+ "', expected plain, keyword, type, constant, string, number, comment, annotation, operator or punctuation");
		}
	}
}
