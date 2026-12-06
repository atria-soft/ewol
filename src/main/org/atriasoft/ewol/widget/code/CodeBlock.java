package org.atriasoft.ewol.widget.code;

import java.time.Duration;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.EventShortCut;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.internal.AppClipboard;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.widget.AbstractBox;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.FocusCause;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;

/**
 * A read-only view of source code: monospace, coloured by the language, with line numbers, highlighted lines, a
 * selection the user copies, and a Copy button.
 *
 * <pre>{@code
 * CodeBlock.of("int answer = 42;", "java").highlight(1).title("Answer.java");
 * }</pre>
 *
 * <p>The colours come from a small language description in JSON: java, json, xml, html, python, shell, c, cpp and the
 * ewol theme format are built in, an application adds its own with {@link CodeLanguages#register(String)}. The colours
 * of the token kinds, the gutter, the highlighted lines and the selection are style keys of the theme. A text of tens
 * of thousands of lines is fine: only the lines that show are coloured and drawn.</p>
 *
 * <p>Lines are numbered from 1, as the gutter shows them. The text is the application's: the settings
 * ({@link #setText}, {@link #setLanguage}, ...) never emit; the only event is {@link #COPY}
 * ({@link #onCopy}), when the user copies (the Copy button or Ctrl+C).</p>
 */
public final class CodeBlock extends AbstractBox {
	/** The user copied: the copied text. Not emitted for a copy the application makes by a method. */
	public static final WidgetEvent<String> COPY = WidgetEvent.of(CodeBlock.class, "COPY");

	private static final long COPIED_MS = 1500;
	private static final int DEFAULT_MAX_LINES = 20;
	private static final float MIN_WIDTH = 160.0f;

	private static final EventShortCut CTRL_A = EventShortCut.parseOrThrow("CodeBlock", "ctrl+a");
	private static final EventShortCut CTRL_C = EventShortCut.parseOrThrow("CodeBlock", "ctrl+c");

	private final CodeText code = new CodeText();
	private final CodeView view;
	private final CompositingGC overlay = new CompositingGC();
	private final CompositingText overlayText = new CompositingText();

	private String languageName = "";
	private boolean lineNumbers = true;
	private boolean wrap = false;
	private boolean copyButton = true;
	private String title = null;
	private int maxLines = DEFAULT_MAX_LINES;
	private final BitSet highlighted = new BitSet();
	private boolean copied = false;
	private Subscription copiedTimer = null;
	private boolean overlayDirty = true;
	private boolean overlayPass = false;
	private int overlayTexts = -1;

	/** An empty block. */
	public CodeBlock() {
		setFocusable(true);
		setTabStop(true);
		// a block of code fills the width it is given (its own natural width is a short line)
		setStretch(true);
		this.view = new CodeView(this);
		this.view.setStretch(true);
		setPart(this.view);
		this.overlayText.setKerningMode(false);
		shortcut("ctrl+a", this::selectAll);
		shortcut("ctrl+c", this::userCopySelection);
	}

	/**
	 * A block with a text.
	 * @param code the text
	 * @param language the name or alias of the language ("java", "json", "xml", "python", "shell", "c", "cpp", ...), a
	 *        name that is not known shows the text plain
	 */
	public CodeBlock(final String code, final String language) {
		this();
		setText(code);
		setLanguage(language);
	}

	/**
	 * A block with a text, for a gallery or a page of documentation.
	 * @param code the text
	 * @param language the language, see {@link #setLanguage(String)}
	 * @return the block
	 */
	public static CodeBlock of(final String code, final String language) {
		return new CodeBlock(code, language);
	}

	/** @return an empty block */
	public static CodeBlock create() {
		return new CodeBlock();
	}

	// ========================================================================
	// For the view
	// ========================================================================

	CodeText code() {
		return this.code;
	}

	CodeView view() {
		return this.view;
	}

	boolean hasLineNumbers() {
		return this.lineNumbers;
	}

	boolean isWrap() {
		return this.wrap;
	}

	boolean isHighlighted(final int line) {
		return this.highlighted.get(line);
	}

	boolean isCopied() {
		return this.copied;
	}

	// ========================================================================
	// Text and language
	// ========================================================================

	/**
	 * Set the text (the ends of the lines are normalized); the view goes back to the top and the selection is dropped.
	 * Silent.
	 * @param value the text, null for none
	 */
	public void setText(final String value) {
		this.code.setText(value);
		this.view.resetSelection();
		this.view.showTop();
		this.highlighted.clear(this.code.lineCount(), Math.max(this.code.lineCount(), this.highlighted.length()));
		requestLayout();
		requestRedraw();
	}

	/** @return the text */
	public String getText() {
		return this.code.text();
	}

	/**
	 * Set the language of the colours. Silent.
	 * @param name the name or an alias of a language ({@link CodeLanguages}); null, empty or unknown for plain text
	 */
	public void setLanguage(final String name) {
		this.languageName = name == null ? "" : name;
		this.code.setLanguage(CodeLanguages.find(this.languageName).orElse(CodeLanguage.PLAIN));
		requestRedraw();
	}

	/**
	 * Set the language of the colours with a language of the application's own. Silent.
	 * @param language the language, null for plain text
	 */
	public void setLanguage(final CodeLanguage language) {
		this.languageName = language == null ? "" : language.name();
		this.code.setLanguage(language == null ? CodeLanguage.PLAIN : language);
		requestRedraw();
	}

	/** @return the language as it was given ("" for none) */
	public String getLanguage() {
		return this.languageName;
	}

	/**
	 * Set the width of a tab, in columns. Silent.
	 * @param width 1 to 16, 4 by default
	 */
	public void setTabWidth(final int width) {
		this.code.setTabWidth(Math.max(1, Math.min(16, width)));
		requestLayout();
		requestRedraw();
	}

	/** @return the width of a tab, in columns */
	public int getTabWidth() {
		return this.code.tabWidth();
	}

	/** @return the number of lines of the text */
	public int getLineCount() {
		return this.code.lineCount();
	}

	// ========================================================================
	// Look
	// ========================================================================

	/**
	 * Show or hide the line numbers (shown by default).
	 * @param show true to show the gutter
	 */
	public void setLineNumbers(final boolean show) {
		if (this.lineNumbers != show) {
			this.lineNumbers = show;
			requestLayout();
			requestRedraw();
		}
	}

	/** @return true when the line numbers show */
	public boolean getLineNumbers() {
		return this.lineNumbers;
	}

	/**
	 * Wrap the long lines at the width of the block, instead of scrolling sideways (the default).
	 * @param wrap true to wrap
	 */
	public void setWrap(final boolean wrap) {
		if (this.wrap != wrap) {
			this.wrap = wrap;
			this.view.showTop();
			requestLayout();
			requestRedraw();
		}
	}

	/** @return true when the long lines wrap */
	public boolean getWrap() {
		return this.wrap;
	}

	/**
	 * Set the title of the block (a file name): a bar over the text, with the language on its right.
	 * @param value the title, null for no bar
	 */
	public void setTitle(final String value) {
		this.title = value;
		this.overlayDirty = true;
		requestLayout();
		requestRedraw();
	}

	/** @return the title, null for no bar */
	public String getTitle() {
		return this.title;
	}

	/**
	 * Show or hide the Copy button (shown by default, when the pointer is over the block or it has the focus).
	 * @param show true to have the button
	 */
	public void setCopyButton(final boolean show) {
		this.copyButton = show;
		this.overlayDirty = true;
		requestRedraw();
	}

	/** @return true when the block has a Copy button */
	public boolean getCopyButton() {
		return this.copyButton;
	}

	/**
	 * Set the number of lines the block shows by its own size, the text scrolling past it.
	 * @param lines 1 or more, 20 by default
	 */
	public void setMaxLines(final int lines) {
		this.maxLines = Math.max(1, lines);
		requestLayout();
	}

	/** @return the number of lines the block shows by its own size */
	public int getMaxLines() {
		return this.maxLines;
	}

	// ========================================================================
	// Highlighted lines and scroll
	// ========================================================================

	/**
	 * Highlight lines, in addition to the ones already highlighted.
	 * @param lines the line numbers, from 1; the ones past the text are ignored (give the text first)
	 */
	public void addHighlight(final int... lines) {
		for (final int line : lines) {
			if (line >= 1 && line <= this.code.lineCount()) {
				this.highlighted.set(line - 1);
			}
		}
		requestRedraw();
	}

	/**
	 * Highlight exactly these lines.
	 * @param lines the line numbers, from 1; none to clear
	 */
	public void setHighlight(final int... lines) {
		this.highlighted.clear();
		addHighlight(lines);
	}

	/**
	 * Highlight a range of lines, in addition to the ones already highlighted.
	 * @param first the first line number, from 1
	 * @param last the last line number, included
	 */
	public void addHighlightRange(final int first, final int last) {
		final int end = Math.min(last, this.code.lineCount());
		if (first >= 1 && end >= first) {
			this.highlighted.set(first - 1, end);
			requestRedraw();
		}
	}

	/** @return the numbers of the highlighted lines, from 1, in order */
	public List<Integer> getHighlight() {
		final List<Integer> result = new ArrayList<>();
		for (int bit = this.highlighted.nextSetBit(0); bit >= 0; bit = this.highlighted.nextSetBit(bit + 1)) {
			if (bit < this.code.lineCount()) {
				result.add(bit + 1);
			}
		}
		return result;
	}

	/** Remove every highlight. */
	public void clearHighlight() {
		this.highlighted.clear();
		requestRedraw();
	}

	/**
	 * Scroll to put a line at the top of the block.
	 * @param line the line number, from 1
	 */
	public void scrollToLine(final int line) {
		this.view.scrollToLine(line - 1);
	}

	// ========================================================================
	// Selection and copy
	// ========================================================================

	/** Select the whole text. */
	public void selectAll() {
		this.view.select(0, this.code.length());
	}

	/**
	 * Select a part of the text.
	 * @param start the offset the selection starts at
	 * @param end the offset it ends at
	 */
	public void select(final int start, final int end) {
		this.view.select(start, end);
	}

	/** @return the selected text, empty when nothing is selected */
	public String getSelectedText() {
		if (!this.view.hasSelection()) {
			return "";
		}
		return this.code.text().substring(this.view.selectionStart(), this.view.selectionEnd());
	}

	/**
	 * Copy the whole text to the clipboard, as the Copy button does. No event: the application asked for it.
	 */
	public void copyAll() {
		AppClipboard.copy(this.code.text());
		showCopied();
	}

	/**
	 * Copy the selection to the clipboard (the whole text when nothing is selected). No event: the application asked
	 * for it (Ctrl+C is the user's copy and emits).
	 */
	public void copySelection() {
		final String selected = getSelectedText();
		AppClipboard.copy(selected.isEmpty() ? this.code.text() : selected);
		showCopied();
	}

	private void userCopySelection() {
		final String selected = getSelectedText();
		final String text = selected.isEmpty() ? this.code.text() : selected;
		AppClipboard.copy(text);
		showCopied();
		emit(COPY, text);
	}

	private void userCopyAll() {
		AppClipboard.copy(this.code.text());
		showCopied();
		emit(COPY, this.code.text());
	}

	private void showCopied() {
		this.copied = true;
		this.overlayDirty = true;
		requestRedraw();
		final Subscription previous = this.copiedTimer;
		if (previous != null) {
			previous.unsubscribe();
		}
		this.copiedTimer = every(Duration.ofMillis(COPIED_MS), this::expireCopied);
	}

	/** The feedback "Copied" is over. */
	void expireCopied() {
		this.copied = false;
		this.overlayDirty = true;
		final Subscription timer = this.copiedTimer;
		this.copiedTimer = null;
		if (timer != null) {
			timer.unsubscribe();
		}
		requestRedraw();
	}

	/**
	 * Listen to the user copying the text (the Copy button, Ctrl+C): the copied text.
	 * @param listener called with the text
	 * @return this block
	 */
	public CodeBlock onCopy(final Consumer<String> listener) {
		subscribe(COPY, listener);
		return this;
	}

	// ========================================================================
	// Fluent settings
	// ========================================================================

	/** @see #setText(String) @param value the text @return this block */
	public CodeBlock text(final String value) {
		setText(value);
		return this;
	}

	/** @see #setLanguage(String) @param name the language @return this block */
	public CodeBlock language(final String name) {
		setLanguage(name);
		return this;
	}

	/** @see #setLanguage(CodeLanguage) @param language the language @return this block */
	public CodeBlock language(final CodeLanguage language) {
		setLanguage(language);
		return this;
	}

	/** @see #setTabWidth(int) @param width the width @return this block */
	public CodeBlock tabWidth(final int width) {
		setTabWidth(width);
		return this;
	}

	/** @see #setLineNumbers(boolean) @param show true to show the numbers @return this block */
	public CodeBlock lineNumbers(final boolean show) {
		setLineNumbers(show);
		return this;
	}

	/** @see #setWrap(boolean) @param wrap true to wrap @return this block */
	public CodeBlock wrap(final boolean wrap) {
		setWrap(wrap);
		return this;
	}

	/** @see #setTitle(String) @param value the title @return this block */
	public CodeBlock title(final String value) {
		setTitle(value);
		return this;
	}

	/** @see #setCopyButton(boolean) @param show true for the button @return this block */
	public CodeBlock copyButton(final boolean show) {
		setCopyButton(show);
		return this;
	}

	/** @see #setMaxLines(int) @param lines the lines @return this block */
	public CodeBlock maxLines(final int lines) {
		setMaxLines(lines);
		return this;
	}

	/** @see #setHighlight(int...) @param lines the line numbers, from 1 @return this block */
	public CodeBlock highlight(final int... lines) {
		setHighlight(lines);
		return this;
	}

	/** @see #addHighlightRange(int, int) @param first the first line @param last the last line @return this block */
	public CodeBlock highlightRange(final int first, final int last) {
		addHighlightRange(first, last);
		return this;
	}

	// ========================================================================
	// Layout
	// ========================================================================

	/** The title bar sits in the padding, over the text. */
	@Override
	public Insets getPaddingPx() {
		final Insets base = super.getPaddingPx();
		return this.title == null ? base : base.withTop(base.top() + titleBarHeight());
	}

	/** @return a size of the style (in logical pixels) in device pixels */
	private float styleSize(final String key, final float fallback) {
		return px(Math.max(0.0f, getStyle().number(key, getStyleState(), fallback)));
	}

	private float titleBarHeight() {
		return this.view.lineHeight() + 2.0f * styleSize("title-padding", 6.0f);
	}

	@Override
	protected void measure() {
		this.view.followFont();
		final float padding = this.view.codePadding();
		final float width = this.view.textLeft() + 20.0f * this.view.cell() + padding;
		final int rows = Math.max(1, Math.min(this.maxLines, this.code.lineCount()));
		// the rows between the margins the view keeps (the bottom one holds the horizontal scrollbar)
		final float height = padding + rows * this.view.lineHeight() + this.view.textBottom();
		measure(new Vector2f(Math.max(width, px(MIN_WIDTH)), height));
	}

	@Override
	protected void onLayout() {
		super.onLayout();
		this.overlayDirty = true;
	}

	// ========================================================================
	// Events
	// ========================================================================

	@Override
	protected boolean editsTextWith(final KeySpecial special, final Character unicodeValue, final KeyKeyboard kbMove) {
		if (kbMove != KeyKeyboard.CHARACTER) {
			return switch (kbMove) {
				case LEFT, RIGHT, UP, DOWN, PAGE_UP, PAGE_DOWN, START, END -> true;
				default -> false;
			};
		}
		return unicodeValue != null && (CTRL_A.matches(special, unicodeValue, kbMove) || CTRL_C.matches(special, unicodeValue, kbMove));
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		try {
			if (event.status() != KeyStatus.down || event.type() == KeyKeyboard.CHARACTER) {
				return false;
			}
			final KeySpecial special = event.specialKey();
			final boolean control = special != null && special.getCtrl() && !special.getAltGr();
			final boolean shift = special != null && special.getShift();
			return this.view.navigate(event.type(), control, shift);
		} catch (final Throwable ex) {
			return false;
		}
	}

	/** @return the Copy button as x, y, width, height in the block (null when it is not there) */
	float[] copyButtonRect() {
		if (!this.copyButton || this.code.length() == 0 || !(isHovered() || isFocused() || this.copied)) {
			return null;
		}
		final String label = ETranslate.tr(this.copied ? "ewol.code.copied" : "ewol.code.copy");
		this.overlayText.setFont(this.view.fontName(), this.view.fontPixels());
		final float pad = styleSize("button-padding", 8.0f);
		final float gap = styleSize("button-gap", 6.0f);
		final float width = this.overlayText.calculateSize(label).x() + 2.0f * pad;
		final float height = this.view.lineHeight() + 0.75f * pad;
		final Insets around = getMarginPx().add(getBorderWidthPx());
		// over the code, the pill stays clear of the vertical scrollbar; in the title bar nothing is under it
		final float clear = this.title == null ? this.view.scrollbarReserve() : 0.0f;
		final float x = this.size.x() - around.right() - width - gap - clear;
		final float y = this.title == null
				? this.size.y() - around.top() - height - gap
				: this.size.y() - around.top() - (titleBarHeight() + height) / 2.0f;
		return new float[] { x, y, width, height };
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		try {
			if (event.type() == KeyType.mouse && event.inputId() == 1 && event.status() != KeyStatus.move) {
				final float[] rect = copyButtonRect();
				if (rect != null) {
					final Vector2f at = relativePosition(event.pos());
					if (at.x() >= rect[0] && at.x() <= rect[0] + rect[2] && at.y() >= rect[1] && at.y() <= rect[1] + rect[3]) {
						if (event.status() == KeyStatus.down) {
							requestFocus(FocusCause.POINTER);
							userCopyAll();
						}
						return true;
					}
				}
			}
		} catch (final Throwable ex) {
			return false;
		}
		return false;
	}

	@Override
	protected void onHoverChange(final boolean hovered) {
		super.onHoverChange(hovered);
		this.overlayDirty = true;
		requestRedraw();
	}

	@Override
	protected void onGetFocus() {
		super.onGetFocus();
		this.overlayDirty = true;
		requestRedraw();
	}

	@Override
	protected void onLostFocus() {
		super.onLostFocus();
		this.overlayDirty = true;
		requestRedraw();
	}

	@Override
	public void requestRedraw() {
		this.overlayDirty = true;
		super.requestRedraw();
	}

	// ========================================================================
	// Drawing of the title bar and the Copy button
	// ========================================================================

	@Override
	protected void onRegenerateDisplay() {
		super.onRegenerateDisplay();
		final int texts = ETranslate.getRevision();
		if (!this.overlayDirty && texts == this.overlayTexts) {
			return;
		}
		this.overlayDirty = false;
		this.overlayTexts = texts;
		this.overlay.clear();
		this.overlayText.clear();
		final Style style = getStyle();
		final int state = getStyleState();
		final Color plain = getInheritedTextColor();
		final Color muted = style.color("title-text-color", state, plain);
		this.overlayText.setFont(this.view.fontName(), this.view.fontPixels());
		final Insets around = getMarginPx().add(getBorderWidthPx());
		final float height = this.view.lineHeight();
		if (this.title != null) {
			final float bar = titleBarHeight();
			final float barTop = this.size.y() - around.top();
			this.overlay.setColor(style.color("gutter-line-color", state, plain));
			this.overlay.setPos(new Vector2f(around.left(), barTop - bar));
			this.overlay.rectangleWidth(new Vector2f(this.size.x() - around.left() - around.right(), Math.max(1.0f, px(1.0f))));
			final float textY = barTop - (bar + height) / 2.0f;
			this.overlayText.setColor(plain);
			this.overlayText.setPos(new Vector2f(around.left() + this.view.codePadding(), textY));
			this.overlayText.print(this.title);
			final CodeLanguage language = this.code.language();
			if (!language.isPlain()) {
				final String label = language.label();
				final float labelWidth = this.overlayText.calculateSize(label).x();
				final float[] rect = buttonRectIgnoringVisibility();
				this.overlayText.setColor(muted);
				this.overlayText.setPos(new Vector2f(rect[0] - labelWidth - this.view.codePadding(), textY));
				this.overlayText.print(label);
			}
		}
		final float[] rect = copyButtonRect();
		if (rect != null) {
			final String label = ETranslate.tr(this.copied ? "ewol.code.copied" : "ewol.code.copy");
			this.overlay.setColor(style.color(this.copied ? "button-done-color" : "button-color", state, plain));
			this.overlay.setPos(new Vector2f(rect[0], rect[1]));
			this.overlay.rectangleRadius(new Vector2f(rect[0] + rect[2], rect[1] + rect[3]), styleSize("button-radius", 4.0f));
			this.overlayText.setColor(style.color("button-text-color", state, plain));
			this.overlayText.setPos(new Vector2f(rect[0] + styleSize("button-padding", 8.0f), rect[1] + (rect[3] - height) / 2.0f));
			this.overlayText.print(label);
		}
		this.overlay.flush();
		this.overlayText.flush();
	}

	/** Where the button is or would be, for the language label beside it. */
	private float[] buttonRectIgnoringVisibility() {
		final String label = ETranslate.tr("ewol.code.copied");
		this.overlayText.setFont(this.view.fontName(), this.view.fontPixels());
		final float width = Math.max(this.overlayText.calculateSize(label).x(),
				this.overlayText.calculateSize(ETranslate.tr("ewol.code.copy")).x()) + 2.0f * styleSize("button-padding", 8.0f);
		final Insets around = getMarginPx().add(getBorderWidthPx());
		return new float[] { this.size.x() - around.right() - width - styleSize("button-gap", 6.0f), 0.0f, width, 0.0f };
	}

	/**
	 * The title bar and the Copy button are drawn after the text, in a second pass of the widget: the text, the
	 * highlights and the selection of the view must not cover the button.
	 */
	@Override
	protected void systemDraw(final DrawProperty displayProp) {
		super.systemDraw(displayProp);
		this.overlayPass = true;
		try {
			systemDrawWidget(displayProp);
		} finally {
			this.overlayPass = false;
		}
	}

	@Override
	protected void onDraw() {
		if (this.overlayPass) {
			this.overlay.draw();
			this.overlayText.draw();
			return;
		}
		super.onDraw();
	}

	/** The row count the last drawing printed, and what was tokenized (the tests). */
	int drawnRows() {
		return this.view.drawnRows;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public CodeBlock borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public CodeBlock borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public CodeBlock background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public CodeBlock transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public CodeBlock border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public CodeBlock cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public CodeBlock padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public CodeBlock padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public CodeBlock padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public CodeBlock margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public CodeBlock margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public CodeBlock margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public CodeBlock onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public CodeBlock onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public CodeBlock id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public CodeBlock tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public CodeBlock tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public CodeBlock shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public CodeBlock visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public CodeBlock grow() {
		super.grow();
		return this;
	}

	@Override
	public CodeBlock grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public CodeBlock stretch() {
		super.stretch();
		return this;
	}

	@Override
	public CodeBlock stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public CodeBlock align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public CodeBlock minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public CodeBlock minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public CodeBlock minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public CodeBlock maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public CodeBlock maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public CodeBlock maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public CodeBlock width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public CodeBlock height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public CodeBlock widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public CodeBlock heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public CodeBlock clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public CodeBlock clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public CodeBlock focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public CodeBlock tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public CodeBlock style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public CodeBlock disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public CodeBlock cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
