package org.atriasoft.ewol.widget.code;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import org.atriasoft.ewol.internal.JsonHelper;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * The description of a language for the colours of a {@link CodeBlock}: a small set of rules, read from a JSON file
 * ({@link #fromJson(String)}), that a simple tokenizer follows line by line. It is not a parser: it knows the words,
 * the comments, the strings, the numbers and the symbols of the language, which is what a reader's eye needs.
 *
 * <p>The file is an object with these fields, all optional but {@code name}:</p>
 * <ul>
 * <li>{@code name}, {@code label} (shown in the title bar, the name by default), {@code aliases} (other names that
 * find it: {@code "py"}), {@code caseSensitive} (true by default);</li>
 * <li>{@code keywords}, {@code types}, {@code constants}: lists of words, or one text of words separated by blanks;</li>
 * <li>{@code capitalizedTypes}: a word that starts with a capital and holds a lower case letter is a type;</li>
 * <li>{@code lineComments}: the starts of a comment that goes to the end of the line ({@code ["//"]});</li>
 * <li>{@code blockComments}: pairs {@code ["/*", "*&#47;"]} (or objects {@code {"start", "end"}}), that may span lines;</li>
 * <li>{@code strings}: each item is a quote ({@code "\""}, closed by itself, with the backslash as escape) or an object
 * {@code {"start", "end", "escape", "multiline", "kind"}} ({@code escape} is a text, empty for none; {@code multiline}
 * lets the string span lines, as the triple quotes of Python);</li>
 * <li>{@code numbers}: the regular expression of a number (a default one reads decimals, hexadecimals, binaries,
 * exponents and suffixes), or false for none;</li>
 * <li>{@code annotations}: the characters that start an annotation or a decorator ({@code "@"});</li>
 * <li>{@code operators}, {@code punctuation}: the characters of each;</li>
 * <li>{@code patterns}: more rules, {@code {"regex", "kind"}}, tried at each position before the strings (the tags
 * of a markup, the keys of a data file, the variables of a shell). The regex is matched at the position, with
 * look-behind and look-ahead allowed.</li>
 * </ul>
 * The kind of a rule is one of {@link TokenKind}, in lower case.
 *
 * <p>The tokenizer works on a line at a time, and gives the state it ended in (0, or inside a block comment or a
 * multi-line string): the next line starts in it. A language is immutable and can be shared between blocks and
 * threads.</p>
 */
public final class CodeLanguage {
	/** The default regular expression of a number. */
	private static final String DEFAULT_NUMBER = "(?:0[xX][0-9a-fA-F_]+|0[bB][01_]+|0[oO][0-7_]+|(?:\\d[\\d_]*(?:\\.[\\d_]*)?|\\.\\d[\\d_]*)(?:[eE][+-]?\\d+)?)[a-zA-Z]{0,3}";

	/** A language that colours nothing. */
	public static final CodeLanguage PLAIN = new CodeLanguage("text", "", List.of("plain", "txt", "none"));

	/** A string or a comment that has a start and an end. */
	private record Span(String start, String end, String escape, boolean multiline, TokenKind kind) {
	}

	/** A pattern and what it matches. */
	private record Rule(Pattern pattern, TokenKind kind) {
	}

	private final String name;
	private final String label;
	private final List<String> aliases;
	private final boolean caseSensitive;
	private final Map<String, TokenKind> words;
	private final boolean capitalizedTypes;
	private final List<String> lineComments;
	private final List<Span> blocks;
	private final List<Span> strings;
	/** The constructs that may span lines: state n + 1 is inside the one at n. */
	private final List<Span> multi;
	private final List<Rule> rules;
	private final Pattern numbers;
	private final String annotations;
	private final String operators;
	private final String punctuation;

	private CodeLanguage(final String name, final String label, final List<String> aliases) {
		this(name, label, aliases, true, Map.of(), false, List.of(), List.of(), List.of(), List.of(), null, "", "", "");
	}

	private CodeLanguage(final String name, final String label, final List<String> aliases, final boolean caseSensitive,
			final Map<String, TokenKind> words, final boolean capitalizedTypes, final List<String> lineComments,
			final List<Span> blocks, final List<Span> strings, final List<Rule> rules, final Pattern numbers,
			final String annotations, final String operators, final String punctuation) {
		this.name = name;
		this.label = label.isEmpty() ? name : label;
		this.aliases = List.copyOf(aliases);
		this.caseSensitive = caseSensitive;
		this.words = Map.copyOf(words);
		this.capitalizedTypes = capitalizedTypes;
		final List<String> comments = new ArrayList<>(lineComments);
		comments.sort(Comparator.comparingInt(String::length).reversed());
		this.lineComments = List.copyOf(comments);
		this.blocks = byLongestStart(blocks);
		this.strings = byLongestStart(strings);
		final List<Span> spans = new ArrayList<>(this.blocks);
		for (final Span span : this.strings) {
			if (span.multiline()) {
				spans.add(span);
			}
		}
		this.multi = List.copyOf(spans);
		this.rules = List.copyOf(rules);
		this.numbers = numbers;
		this.annotations = annotations;
		this.operators = operators;
		this.punctuation = punctuation;
	}

	private static List<Span> byLongestStart(final List<Span> spans) {
		final List<Span> sorted = new ArrayList<>(spans);
		sorted.sort(Comparator.comparingInt((final Span span) -> span.start().length()).reversed());
		return List.copyOf(sorted);
	}

	// ========================================================================
	// Reading a description
	// ========================================================================

	/**
	 * Read the description of a language.
	 * @param json the JSON text of the description (comments and trailing commas are allowed)
	 * @return the language
	 * @throws IllegalArgumentException with the reason when the text is not JSON or the description is wrong
	 */
	public static CodeLanguage fromJson(final String json) {
		final JsonNode root;
		try {
			root = JsonHelper.parse(json);
		} catch (final IOException ex) {
			throw new IllegalArgumentException("a language is described by a JSON object: " + ex.getMessage(), ex);
		}
		if (root == null || !root.isObject()) {
			throw new IllegalArgumentException("a language is described by a JSON object");
		}
		final String name = text(root, "name", "");
		if (name.isBlank()) {
			throw new IllegalArgumentException("a language needs a \"name\"");
		}
		try {
			return read(name.trim(), root);
		} catch (final PatternSyntaxException ex) {
			throw new IllegalArgumentException("language '" + name + "': a regular expression is wrong: " + ex.getDescription()
					+ " in '" + ex.getPattern() + "'", ex);
		}
	}

	private static CodeLanguage read(final String name, final JsonNode root) {
		final Map<String, TokenKind> words = new HashMap<>();
		final boolean caseSensitive = !root.has("caseSensitive") || root.get("caseSensitive").asBoolean(true);
		putWords(words, root.get("constants"), TokenKind.CONSTANT, caseSensitive);
		putWords(words, root.get("types"), TokenKind.TYPE, caseSensitive);
		putWords(words, root.get("keywords"), TokenKind.KEYWORD, caseSensitive);
		final List<Span> blocks = new ArrayList<>();
		for (final JsonNode item : iterable(root.get("blockComments"))) {
			blocks.add(readSpan(name, item, TokenKind.COMMENT, true, ""));
		}
		final List<Span> strings = new ArrayList<>();
		for (final JsonNode item : iterable(root.get("strings"))) {
			strings.add(readSpan(name, item, TokenKind.STRING, false, "\\"));
		}
		final List<Rule> rules = new ArrayList<>();
		for (final JsonNode item : iterable(root.get("patterns"))) {
			if (!item.isObject() || !item.hasNonNull("regex")) {
				throw new IllegalArgumentException("language '" + name + "': a pattern is {\"regex\": \"...\", \"kind\": \"keyword\"}");
			}
			final TokenKind kind = TokenKind.parse(text(item, "kind", "keyword"));
			rules.add(new Rule(Pattern.compile(item.get("regex").asText()), kind));
		}
		final List<String> lineComments = new ArrayList<>();
		for (final JsonNode item : iterable(root.get("lineComments"))) {
			lineComments.add(item.asText());
		}
		final List<String> aliases = new ArrayList<>();
		for (final JsonNode item : iterable(root.get("aliases"))) {
			aliases.add(item.asText().toLowerCase(Locale.ROOT));
		}
		Pattern numbers = Pattern.compile(DEFAULT_NUMBER);
		final JsonNode numberNode = root.get("numbers");
		if (numberNode != null) {
			if (numberNode.isBoolean() && !numberNode.asBoolean() || numberNode.isTextual() && numberNode.asText().isEmpty()) {
				numbers = null;
			} else if (numberNode.isTextual()) {
				numbers = Pattern.compile(numberNode.asText());
			}
		}
		return new CodeLanguage(name, text(root, "label", ""), aliases, caseSensitive, words,
				root.has("capitalizedTypes") && root.get("capitalizedTypes").asBoolean(false), lineComments, blocks, strings,
				rules, numbers, characters(root.get("annotations")), characters(root.get("operators")),
				characters(root.get("punctuation")));
	}

	private static String text(final JsonNode node, final String field, final String fallback) {
		final JsonNode value = node.get(field);
		return value == null || value.isNull() ? fallback : value.asText();
	}

	/** The items of an array, or the one item of anything else, none for null. */
	private static Iterable<JsonNode> iterable(final JsonNode node) {
		if (node == null || node.isNull()) {
			return List.of();
		}
		if (node.isArray()) {
			final List<JsonNode> items = new ArrayList<>();
			node.forEach(items::add);
			return items;
		}
		return List.of(node);
	}

	/** The characters of a text, or of the texts of a list, each once. */
	private static String characters(final JsonNode node) {
		final Set<Character> chars = new LinkedHashSet<>();
		for (final JsonNode item : iterable(node)) {
			for (final char one : item.asText().toCharArray()) {
				chars.add(one);
			}
		}
		final StringBuilder out = new StringBuilder();
		chars.forEach(out::append);
		return out.toString();
	}

	private static void putWords(final Map<String, TokenKind> words, final JsonNode node, final TokenKind kind,
			final boolean caseSensitive) {
		for (final JsonNode item : iterable(node)) {
			for (final String word : item.asText().trim().split("\\s+")) {
				if (!word.isEmpty()) {
					words.put(caseSensitive ? word : word.toLowerCase(Locale.ROOT), kind);
				}
			}
		}
	}

	private static Span readSpan(final String language, final JsonNode item, final TokenKind kind, final boolean multiline,
			final String escape) {
		if (item.isTextual()) {
			if (item.asText().isEmpty()) {
				throw new IllegalArgumentException("language '" + language + "': a string starts with at least one character");
			}
			return new Span(item.asText(), item.asText(), escape, multiline, kind);
		}
		final String start;
		final String end;
		if (item.isArray() && item.size() == 2) {
			start = item.get(0).asText();
			end = item.get(1).asText();
		} else if (item.isObject() && item.hasNonNull("start")) {
			start = item.get("start").asText();
			end = item.has("end") ? item.get("end").asText() : start;
		} else {
			throw new IllegalArgumentException("language '" + language + "': a comment or a string is [\"start\", \"end\"]"
					+ " or {\"start\": ..., \"end\": ...}");
		}
		if (start.isEmpty() || end.isEmpty()) {
			throw new IllegalArgumentException("language '" + language + "': the start and the end of a span are not empty");
		}
		final boolean spans = item.isObject() && item.has("multiline") ? item.get("multiline").asBoolean(false) : multiline;
		final String esc = item.isObject() && item.has("escape") ? item.get("escape").asText() : escape;
		final TokenKind spanKind = item.isObject() && item.has("kind") ? TokenKind.parse(item.get("kind").asText()) : kind;
		return new Span(start, end, esc, spans, spanKind);
	}

	// ========================================================================
	// Description
	// ========================================================================

	/** @return the name of the language ({@code "java"}), the key of {@link CodeLanguages#get} */
	public String name() {
		return this.name;
	}

	/** @return the name shown to the reader ({@code "Java"}), the name when the file gives none */
	public String label() {
		return this.label;
	}

	/** @return the other names that find the language, in lower case */
	public List<String> aliases() {
		return this.aliases;
	}

	/** @return whether the words are matched with their case */
	public boolean isCaseSensitive() {
		return this.caseSensitive;
	}

	/** @return whether the language colours anything (false for plain text) */
	public boolean isPlain() {
		return this == PLAIN;
	}

	/**
	 * The kind of a word of the language.
	 * @param word the word
	 * @return its kind: keyword, type or constant, {@link TokenKind#PLAIN} for any other
	 */
	public TokenKind kindOfWord(final String word) {
		final TokenKind known = this.words.get(this.caseSensitive ? word : word.toLowerCase(Locale.ROOT));
		return known != null ? known : TokenKind.PLAIN;
	}

	@Override
	public String toString() {
		return "CodeLanguage[" + this.name + "]";
	}

	// ========================================================================
	// Tokenizer
	// ========================================================================

	/**
	 * Cut a text in lines and colour each of them, the state of a line starting the next.
	 * @param text the source code
	 * @return for each line (split on {@code \n}, a {@code \r} before it dropped), its tokens
	 */
	public List<List<CodeToken>> tokenize(final String text) {
		final List<List<CodeToken>> lines = new ArrayList<>();
		int state = 0;
		for (final String line : text.split("\n", -1)) {
			final String clean = line.endsWith("\r") ? line.substring(0, line.length() - 1) : line;
			final List<CodeToken> tokens = new ArrayList<>();
			state = tokenize(clean, state, tokens);
			lines.add(Collections.unmodifiableList(tokens));
		}
		return Collections.unmodifiableList(lines);
	}

	/**
	 * The state a line ends in, without building its tokens: what a block that shows the middle of a long text needs to
	 * know about the lines it skips. It is fast for a line that cannot open a multi-line construct.
	 * @param line the line, without its end of line
	 * @param startState the state the line starts in (0 at the start of a text)
	 * @return the state the next line starts in
	 */
	public int endState(final String line, final int startState) {
		if (this.multi.isEmpty()) {
			return 0;
		}
		if (startState == 0) {
			boolean mayOpen = false;
			for (final Span span : this.multi) {
				if (line.contains(span.start())) {
					mayOpen = true;
					break;
				}
			}
			if (!mayOpen) {
				return 0;
			}
		}
		return tokenize(line, startState, null);
	}

	/**
	 * Colour a line: the pieces that are not plain, in order.
	 * @param line the line, without its end of line
	 * @param startState the state the line starts in: 0, or the one the previous line ended in
	 * @param out where the tokens go, null to only get the end state
	 * @return the state the next line starts in: 0, or inside a block comment or a multi-line string
	 */
	public int tokenize(final String line, final int startState, final List<CodeToken> out) {
		final int length = line.length();
		int pos = 0;
		if (startState > 0 && startState <= this.multi.size()) {
			final Span span = this.multi.get(startState - 1);
			final int closed = findEnd(line, 0, span);
			if (closed < 0) {
				add(out, 0, length, span.kind());
				return startState;
			}
			add(out, 0, closed, span.kind());
			pos = closed;
		}
		final Matcher[] matchers = new Matcher[this.rules.size()];
		Matcher number = null;
		while (pos < length) {
			final char first = line.charAt(pos);
			if (Character.isWhitespace(first)) {
				pos++;
				continue;
			}
			// comments
			if (startsWithAny(line, pos, this.lineComments)) {
				add(out, pos, length, TokenKind.COMMENT);
				return 0;
			}
			final int opened = openSpan(line, pos, this.blocks);
			if (opened >= 0) {
				final int end = spanEnd(line, pos, this.blocks.get(opened), out);
				if (end < 0) {
					return 1 + this.multi.indexOf(this.blocks.get(opened));
				}
				pos = end;
				continue;
			}
			// the rules of the language
			int matched = -1;
			for (int iii = 0; iii < matchers.length; iii++) {
				if (matchers[iii] == null) {
					matchers[iii] = this.rules.get(iii).pattern().matcher(line);
					matchers[iii].useTransparentBounds(true);
					matchers[iii].useAnchoringBounds(false);
				}
				matchers[iii].region(pos, length);
				if (matchers[iii].lookingAt() && matchers[iii].end() > pos) {
					matched = matchers[iii].end();
					add(out, pos, matched, this.rules.get(iii).kind());
					break;
				}
			}
			if (matched > 0) {
				pos = matched;
				continue;
			}
			// the strings
			final int quoted = openSpan(line, pos, this.strings);
			if (quoted >= 0) {
				final Span span = this.strings.get(quoted);
				final int end = spanEnd(line, pos, span, out);
				if (end < 0) {
					return span.multiline() ? 1 + this.multi.indexOf(span) : 0;
				}
				pos = end;
				continue;
			}
			// an annotation
			if (this.annotations.indexOf(first) >= 0 && pos + 1 < length && isIdentifierStart(line.charAt(pos + 1))) {
				int end = pos + 1;
				while (end < length && (isIdentifierPart(line.charAt(end))
						|| line.charAt(end) == '.' && end + 1 < length && isIdentifierStart(line.charAt(end + 1)))) {
					end++;
				}
				add(out, pos, end, TokenKind.ANNOTATION);
				pos = end;
				continue;
			}
			// a number
			if (this.numbers != null && (first >= '0' && first <= '9'
					|| first == '.' && pos + 1 < length && line.charAt(pos + 1) >= '0' && line.charAt(pos + 1) <= '9')) {
				if (number == null) {
					number = this.numbers.matcher(line);
					number.useTransparentBounds(true);
					number.useAnchoringBounds(false);
				}
				number.region(pos, length);
				if (number.lookingAt() && number.end() > pos) {
					add(out, pos, number.end(), TokenKind.NUMBER);
					pos = number.end();
					continue;
				}
			}
			// a word
			if (isIdentifierStart(first)) {
				int end = pos + 1;
				while (end < length && isIdentifierPart(line.charAt(end))) {
					end++;
				}
				if (!this.words.isEmpty() || this.capitalizedTypes) {
					TokenKind kind = kindOfWord(line.substring(pos, end));
					if (kind == TokenKind.PLAIN && this.capitalizedTypes && Character.isUpperCase(first)
							&& hasLowerCase(line, pos, end)) {
						kind = TokenKind.TYPE;
					}
					if (kind != TokenKind.PLAIN) {
						add(out, pos, end, kind);
					}
				}
				pos = end;
				continue;
			}
			// symbols: a run of operators, a run of punctuation
			if (this.operators.indexOf(first) >= 0) {
				int end = pos + 1;
				while (end < length && this.operators.indexOf(line.charAt(end)) >= 0 && !startsComment(line, end)) {
					end++;
				}
				add(out, pos, end, TokenKind.OPERATOR);
				pos = end;
				continue;
			}
			if (this.punctuation.indexOf(first) >= 0) {
				int end = pos + 1;
				while (end < length && this.punctuation.indexOf(line.charAt(end)) >= 0) {
					end++;
				}
				add(out, pos, end, TokenKind.PUNCTUATION);
				pos = end;
				continue;
			}
			pos++;
		}
		return 0;
	}

	private static boolean hasLowerCase(final String line, final int start, final int end) {
		for (int iii = start; iii < end; iii++) {
			if (Character.isLowerCase(line.charAt(iii))) {
				return true;
			}
		}
		return false;
	}

	private static boolean isIdentifierStart(final char value) {
		return Character.isLetter(value) || value == '_' || value == '$';
	}

	private static boolean isIdentifierPart(final char value) {
		return Character.isLetterOrDigit(value) || value == '_' || value == '$';
	}

	private static void add(final List<CodeToken> out, final int start, final int end, final TokenKind kind) {
		if (out != null && end > start) {
			out.add(new CodeToken(start, end, kind));
		}
	}

	private static boolean startsWithAny(final String line, final int pos, final List<String> starts) {
		for (final String start : starts) {
			if (line.startsWith(start, pos)) {
				return true;
			}
		}
		return false;
	}

	private boolean startsComment(final String line, final int pos) {
		return startsWithAny(line, pos, this.lineComments) || openSpan(line, pos, this.blocks) >= 0;
	}

	/** @return the index in the spans of the one that starts at the position, -1 for none */
	private static int openSpan(final String line, final int pos, final List<Span> spans) {
		for (int iii = 0; iii < spans.size(); iii++) {
			if (line.startsWith(spans.get(iii).start(), pos)) {
				return iii;
			}
		}
		return -1;
	}

	/**
	 * Colour a span that starts at a position.
	 * @return the position after it, -1 when it goes on after the line (a multi-line span), or ends with the line (the
	 *         others): the whole rest of the line is the token then
	 */
	private static int spanEnd(final String line, final int pos, final Span span, final List<CodeToken> out) {
		final int closed = findEnd(line, pos + span.start().length(), span);
		if (closed < 0) {
			add(out, pos, line.length(), span.kind());
			return -1;
		}
		add(out, pos, closed, span.kind());
		return closed;
	}

	/** @return the position after the end of a span, searched from a position, -1 when the line does not close it */
	private static int findEnd(final String line, final int from, final Span span) {
		final int length = line.length();
		int iii = from;
		while (iii < length) {
			if (!span.escape().isEmpty() && line.startsWith(span.escape(), iii)) {
				iii += span.escape().length() + 1;
				continue;
			}
			if (line.startsWith(span.end(), iii)) {
				return iii + span.end().length();
			}
			iii++;
		}
		return -1;
	}
}
