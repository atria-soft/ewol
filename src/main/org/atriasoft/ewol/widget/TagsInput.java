package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.UnaryOperator;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.compositing.TextBase;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.internal.TranslatedText;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.meta.MultiSelectPopup;
import org.atriasoft.ewol.widget.meta.MultiSelectRow;
import org.atriasoft.ewol.widget.meta.SearchMatch;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A field of free text tags: the user types a word, a separator or Enter turns it into a tag (a {@link Chip}), and the
 * tags go from line to line as those of a {@link MultiSelect}. Not a choice among options: any text is a tag, within
 * the rules the application gives.
 *
 * <pre>{@code
 * final TagsInput labels = TagsInput.create()
 *         .tags("java", "ui")
 *         .suggestions(List.of("java", "jvm", "ui", "ux"))
 *         .maxTags(8)
 *         .validator(text -> text.length() > 20 ? "20 characters at most" : null)
 *         .onChange(list -> issue.setLabels(list));
 * }</pre>
 *
 * <p><b>Typing.</b> One tab stop, the field; the text typed stands at the end of the chips. Enter or a
 * {@link #setSeparators(String) separator} (default {@code ","} and {@code ";"}) adds the text as a tag, after the
 * {@link #setNormalizer(UnaryOperator) normalizer} (default: the ends trimmed, the runs of spaces made one). An empty
 * text adds nothing and Enter goes on to the window (the default button of a form). A paste (Ctrl+V) is cut at the
 * separators and the line ends, each part is checked alone, and the parts refused stay in the text, joined by the
 * first separator. Leaving the field adds the text ({@link #setAddOnBlur(boolean)}). Backspace in an empty text
 * removes the last tag; Left and Right (empty text) move a cursor over the tags, which shows as the {@code checked}
 * state of a chip, and Delete or Backspace removes the tag of the cursor; Enter, F2 or a double click on a tag takes
 * its text back into the field to edit it (the tag leaves the list: one {@link #CHANGE}, which also tells the text
 * typed before, added as a tag first; when that text is refused nothing happens). On the "+N" chip they do nothing.
 * Any edit of the text takes the cursor off the tags: the keys of the cursor act on a tag only while the text is
 * empty.</p>
 *
 * <p><b>Width.</b> A tag is one line and is cut where the field ends: a field that keeps its minimum width cuts the
 * long tags of free text. Give such a field the width of its row with {@link #stretch()}.</p>
 *
 * <p><b>Refusals.</b> A text is refused when a tag already has it ({@link #setCaseSensitive(boolean)}), when
 * {@link #setMaxTags(int) the maximum} is reached, when it is not one of the suggestions of a field that is
 * {@link #setOnlySuggested(boolean) only suggested}, or when the {@link #setValidator(Function) validator} gives a
 * reason. The text stays, the field takes the invalid look and the reason shows as its tooltip, until the text
 * changes; a duplicate also puts the cursor on the tag that is already there. {@link #REFUSE}
 * ({@link #onRefuse(Consumer)}) tells it.</p>
 *
 * <p><b>Suggestions.</b> With {@link #setSuggestions(List) a list} or {@link #setSuggest(Function) a function} (the
 * function wins), a list opens under the field while a text is typed (Down in an empty text opens all of them): the
 * suggestions that hold the text anywhere, without regard to case or accents, the part found highlighted, the tags
 * already there left out, at most {@code max-suggestions} of the theme (8). The keyboard stays with the field: Up and
 * Down move the highlight, Enter or Tab takes the highlighted suggestion, a click takes one, Escape closes the list
 * and a second Escape clears the text. Nothing is highlighted before Down, so that Enter adds the text as typed
 * (with {@code onlySuggested} the first one is, as Enter then adds a suggestion or nothing).</p>
 *
 * <p><b>Events</b> (the user changed something, never a setter): {@link #CHANGE} ({@link #onChange(Consumer)}, the
 * list of the tags) and {@link #REFUSE} ({@link #onRefuse(Consumer)}, a {@link TagRefusal}).</p>
 */
public final class TagsInput extends AbstractBox {
	private static final Logger LOGGER = LoggerFactory.getLogger(TagsInput.class);
	private static final char BACKSPACE = 0x08;
	private static final char DELETE = 0x7F;
	private static final char ESCAPE = 0x1B;
	private static final char TAB = '\t';
	private static final String DEFAULT_SEPARATORS = ",;";

	/** The user changed the tags (never a setter): the list of the tags (a {@code List<String>}). */
	public static final WidgetEvent<Object> CHANGE = WidgetEvent.of(TagsInput.class, "CHANGE");
	/** The user typed a text the field did not take as a tag: a {@link TagRefusal}. */
	public static final WidgetEvent<TagRefusal> REFUSE = WidgetEvent.of(TagsInput.class, "REFUSE");

	private enum Outcome {
		EMPTY, ADDED, REFUSED
	}

	private final List<String> tags = new ArrayList<>();
	private int maxTags = 0;
	private int maxLines = 0;
	private String separators = DEFAULT_SEPARATORS;
	private boolean caseSensitive = false;
	private UnaryOperator<String> normalizer = TagsInput::defaultNormalize;
	private Function<String, String> validator = null;
	private boolean addOnBlur = true;
	private boolean onlySuggested = false;
	private List<String> suggestions = List.of();
	private Function<String, List<String>> suggestFunction = null;
	private String placeholder = null;
	/** The text typed in the field. */
	private String text = "";
	/** The tag the cursor is on, -1 for the text. */
	private int chipCursor = -1;
	private boolean invalid = false;
	/** The text was refused: the invalid look and the reason as tooltip last until the text changes. */
	private boolean refused = false;
	private String tooltipBackup = null;
	/** The tooltip the refusal set: the one to take back (an application may have set its own since). */
	private String refusalTooltip = null;
	private boolean destroying = false;
	/** Whether the field was drawn disabled (by itself or by a widget around it): a change closes the list. */
	private boolean disabledShown = false;

	// The chips shown now, one for each tag
	private final List<Chip> chips = new ArrayList<>();

	// The open list of suggestions, and the text of each of its options
	private MultiSelectPopup openPopup = null;
	private List<String> shownSuggestions = List.of();

	// Parts of the field
	private final ChipFlow flow;
	private final Chip moreChip;
	private final Label textLabel;

	/** An empty field of tags. */
	public TagsInput() {
		this.propertyCanFocus = true;
		this.propertyTabStop = true;
		setMaxClickCount(2);
		setLeastInside(160, 22);

		this.textLabel = new Label();
		this.textLabel.setAlign(Alignment.LEFT);
		this.moreChip = new Chip();
		this.flow = new ChipFlow(this.moreChip, this.textLabel);
		this.flow.setMaxLines(0);
		this.flow.setGrow(1.0f);

		final Row content = Row.create();
		content.add(this.flow);
		setPart(content);
		shortcut("ctrl+v", this::pasteClipboard);
		refresh();
	}

	// ========================================================================
	// The tags
	// ========================================================================

	/** @return a copy of the tags, in the order they were added */
	public List<String> getTags() {
		return List.copyOf(this.tags);
	}

	/**
	 * Replace the tags (no event). Each text goes through the normalizer; an empty one and a duplicate are left out.
	 * @param newTags the tags
	 */
	public void setTags(final List<String> newTags) {
		this.tags.clear();
		this.chipCursor = -1;
		for (final String tag : newTags) {
			final String normalized = normalize(tag);
			if (!normalized.isEmpty() && indexOfTag(normalized) < 0) {
				this.tags.add(normalized);
			}
		}
		refresh();
	}

	/**
	 * Add a tag from the code (no event). The text goes through the normalizer; the validator, the suggestions and the
	 * maximum are for the user: nothing but an empty text and a duplicate is left out.
	 * @param tag the text
	 * @return true when the tag was added
	 */
	public boolean addTag(final String tag) {
		final String normalized = normalize(tag);
		if (normalized.isEmpty() || indexOfTag(normalized) >= 0) {
			return false;
		}
		this.tags.add(normalized);
		refresh();
		return true;
	}

	/**
	 * Remove a tag from the code (no event).
	 * @param tag the text (the case counts only with {@link #setCaseSensitive(boolean)})
	 * @return true when a tag was removed
	 */
	public boolean removeTag(final String tag) {
		final int index = indexOfTag(normalize(tag));
		if (index < 0) {
			return false;
		}
		this.tags.remove(index);
		this.chipCursor = -1;
		refresh();
		return true;
	}

	/** @return the maximum number of tags, 0 for no limit */
	public int getMaxTags() {
		return this.maxTags;
	}

	/**
	 * @param max the most tags the user can add, 0 for no limit
	 */
	public void setMaxTags(final int max) {
		if (max < 0) {
			throw new IllegalArgumentException("TagsInput.setMaxTags(" + max + "): 0 for no limit, else the maximum");
		}
		this.maxTags = max;
	}

	/** @return the maximum number of lines of chips, 0 for all */
	public int getMaxLines() {
		return this.maxLines;
	}

	/**
	 * The chips wrap onto lines; past this number the chips that do not fit are replaced by a "+N" chip. By default
	 * all the chips show and the field grows.
	 * @param lines the maximum number of lines, 0 to show all the chips
	 */
	public void setMaxLines(final int lines) {
		if (lines < 0) {
			throw new IllegalArgumentException("TagsInput.setMaxLines(" + lines + "): 0 for no limit, else the maximum");
		}
		this.maxLines = lines;
		this.flow.setMaxLines(lines);
	}

	/** @return the characters that end a tag */
	public String getSeparators() {
		return this.separators;
	}

	/**
	 * @param chars the characters that end a tag when typed or pasted (default {@code ",;"}), may be empty
	 */
	public void setSeparators(final String chars) {
		this.separators = chars == null ? "" : chars;
	}

	/** @return whether two tags that differ by their case are different */
	public boolean isCaseSensitive() {
		return this.caseSensitive;
	}

	/**
	 * @param caseSensitive true to take {@code "Java"} and {@code "java"} for two tags (default false: a duplicate)
	 */
	public void setCaseSensitive(final boolean caseSensitive) {
		this.caseSensitive = caseSensitive;
	}

	/**
	 * The treatment of each text before it is checked and added.
	 * @param normalizer a function of the text (default: trimmed, the runs of spaces made one), null for the default
	 */
	public void setNormalizer(final UnaryOperator<String> normalizer) {
		this.normalizer = normalizer == null ? TagsInput::defaultNormalize : normalizer;
	}

	/**
	 * The rule of the application: it is given the normalised text and answers null to accept it, or the reason to
	 * refuse it (shown as the tooltip of the text). A validator that throws refuses the text too, with a generic reason
	 * ({@code ewol.tags.invalid}); the throwable is logged as a warning.
	 * @param validator the validator, null accepts everything
	 */
	public void setValidator(final Function<String, String> validator) {
		this.validator = validator;
	}

	/** @return whether leaving the field adds the text typed */
	public boolean isAddOnBlur() {
		return this.addOnBlur;
	}

	/**
	 * @param addOnBlur true (the default) to add the text typed when the field loses the focus
	 */
	public void setAddOnBlur(final boolean addOnBlur) {
		this.addOnBlur = addOnBlur;
	}

	/** @return the placeholder (a {@code _T{key}} stays one), the default one when none was set */
	public String getPlaceholder() {
		return this.placeholder == null ? "_T{ewol.tags.placeholder}" : this.placeholder;
	}

	/**
	 * @param text the text shown when there is no tag and no text (a plain text or a {@code _T{key}}), null for the
	 *        default
	 */
	public void setPlaceholder(final String text) {
		if (Objects.equals(this.placeholder, text)) {
			return;
		}
		this.placeholder = text;
		refresh();
	}

	/** @return the text typed in the field now */
	public String getText() {
		return this.text;
	}

	/** @return the index of the tag the cursor is on, -1 for the text */
	public int getChipCursor() {
		return this.chipCursor;
	}

	/** @return the number of chips shown (the others are behind the "+N" chip) */
	public int getShownChipCount() {
		return this.flow.getShownCount();
	}

	/** @return the number of lines of chips */
	public int getChipLines() {
		return this.flow.getLines();
	}

	/** @return the sentence of the refusal shown now (the tooltip of the text), null when the text was not refused */
	public String getRefusalMessage() {
		return this.refused ? getTooltip() : null;
	}

	/** @return true while the list of suggestions is open */
	public boolean isPopupOpen() {
		return this.openPopup != null;
	}

	// ========================================================================
	// The suggestions
	// ========================================================================

	/** @return a copy of the suggestions of the list */
	public List<String> getSuggestions() {
		return List.copyOf(this.suggestions);
	}

	/**
	 * @param texts the suggestions, filtered by the text typed (none for no list); {@link #setSuggest(Function)} wins
	 */
	public void setSuggestions(final List<String> texts) {
		this.suggestions = texts == null ? List.of() : List.copyOf(texts);
	}

	/**
	 * @param function the suggestions for a text typed (an empty one for all of them), computed at each key; null
	 *        for the list of {@link #setSuggestions(List)}
	 */
	public void setSuggest(final Function<String, List<String>> function) {
		this.suggestFunction = function;
	}

	/** @return whether only a suggestion is taken as a tag */
	public boolean isOnlySuggested() {
		return this.onlySuggested;
	}

	/**
	 * @param onlySuggested true to refuse a text that is not one of the suggestions (the first suggestion is then
	 *        highlighted at once)
	 */
	public void setOnlySuggested(final boolean onlySuggested) {
		this.onlySuggested = onlySuggested;
	}

	private List<String> suggestionsFor(final String typed) {
		final List<String> found = new ArrayList<>();
		if (this.suggestFunction != null) {
			try {
				final List<String> given = this.suggestFunction.apply(typed);
				if (given != null) {
					found.addAll(given);
				}
			} catch (final Throwable ex) {
				LOGGER.error("{}: the suggest function failed", getId(), ex);
			}
			return found;
		}
		for (final String candidate : this.suggestions) {
			// the text typed is looked for in the text the row shows
			if (typed.isEmpty() || SearchMatch.indexOf(TranslatedText.of(candidate), typed) >= 0) {
				found.add(candidate);
			}
		}
		return found;
	}

	private int maxSuggestions() {
		final float value = getStyle().number("max-suggestions", getStyleState(), 8.0f);
		return Math.max(1, Math.round(value));
	}

	/** The suggestions to show for the text typed: not a tag yet, no more than the theme allows. */
	private List<String> visibleSuggestions(final boolean all) {
		final String typed = all ? "" : this.text.trim();
		final List<String> shown = new ArrayList<>();
		final int limit = maxSuggestions();
		for (final String candidate : suggestionsFor(typed)) {
			if (candidate == null || candidate.isEmpty() || indexOfTag(normalize(candidate)) >= 0) {
				continue;
			}
			shown.add(candidate);
			if (shown.size() >= limit) {
				break;
			}
		}
		return shown;
	}

	private List<MultiSelectRow> suggestionRows(final List<String> shown, final String typed) {
		final List<MultiSelectRow> rows = new ArrayList<>();
		for (int iii = 0; iii < shown.size(); iii++) {
			final String label = TranslatedText.of(shown.get(iii));
			final int match = typed.isEmpty() ? -1 : SearchMatch.indexOf(label, typed);
			rows.add(new MultiSelectRow(iii, label, null, false, false, false, false, Math.max(match, 0),
					match < 0 ? 0 : typed.length()));
		}
		return rows;
	}

	/** Bring the list in line with the text typed: it opens, changes or closes with it. */
	private void updateSuggestions(final boolean all) {
		if (isDisabled() || (this.text.trim().isEmpty() && !all)) {
			closeList();
			return;
		}
		final List<String> shown = visibleSuggestions(all);
		if (shown.isEmpty()) {
			closeList();
			return;
		}
		final String typed = all ? "" : this.text.trim();
		this.shownSuggestions = shown;
		if (this.openPopup == null) {
			openList(shown, typed);
		} else {
			this.openPopup.setRows(suggestionRows(shown, typed), true);
			highlightFirstWhenOnlySuggested();
		}
	}

	private void highlightFirstWhenOnlySuggested() {
		if (this.onlySuggested && this.openPopup != null) {
			this.openPopup.highlightOption(0);
		}
	}

	private Window findWindows() {
		Widget widget = this;
		while (widget != null && !(widget instanceof Window)) {
			widget = widget.getParentWidget();
		}
		return widget instanceof final Window windows ? windows : getWindow();
	}

	private void openList(final List<String> shown, final String typed) {
		final Window windows = findWindows();
		if (windows == null) {
			LOGGER.error("Cannot open the list of suggestions: no window found");
			return;
		}
		final MultiSelectPopup popup = MultiSelectPopup.create();
		popup.setAutoHighlight(false);
		popup.setListStyle("TagsInput.list");
		popup.setWidthTexts(List.of());
		popup.setPassFilter(this::passesOutsideClick);
		popup.setAnchorShown(this::isInDisplayedWindow);
		popup.anchorPosition(this.origin, this.size);
		popup.onToggle(this::takeSuggestion);
		popup.onClose((final CloseResult result) -> listClosed());
		this.openPopup = popup;
		popup.setRows(suggestionRows(shown, typed), true);
		updateTextLabel();
		popup.show(windows);
		highlightFirstWhenOnlySuggested();
		requestRedraw();
		requestLayout();
	}

	/**
	 * A click outside of the list closed it: it goes on to what is under the pointer, except on the body of the field
	 * (the click that closed the list must not be lost), where only the cross of a chip is taken.
	 */
	private boolean passesOutsideClick(final Vector2f pos) {
		if (!isInside(relativePosition(pos))) {
			return true;
		}
		for (final Chip chip : this.chips) {
			if (chip.isVisible() && chip.overCross(pos)) {
				return true;
			}
		}
		return false;
	}

	/** Close the list of suggestions, from the code. */
	public void closeList() {
		if (this.openPopup != null) {
			this.openPopup.close();
		}
	}

	private void listClosed() {
		this.openPopup = null;
		this.shownSuggestions = List.of();
		if (this.destroying || isDisposed()) {
			return;
		}
		updateTextLabel();
		requestRedraw();
		requestLayout();
	}

	@Override
	protected void onDispose() {
		this.destroying = true;
		final MultiSelectPopup popup = this.openPopup;
		super.onDispose();
		if (popup != null) {
			popup.close();
		}
	}

	/** The user took the suggestion of an option of the list (a click, Enter, Tab). */
	private void takeSuggestion(final int option) {
		if (option < 0 || option >= this.shownSuggestions.size() || isDisabled()) {
			return;
		}
		final String chosen = this.shownSuggestions.get(option);
		final Outcome outcome = tryAdd(chosen);
		if (outcome == Outcome.ADDED) {
			setText("");
			refresh();
			emitChange();
		}
	}

	// ========================================================================
	// What the field shows
	// ========================================================================

	/** Bring the chips and the text in line with the tags. */
	private void refresh() {
		this.chips.clear();
		this.disabledShown = isDisabled();
		for (final String tag : this.tags) {
			final Chip chip = Chip.create(tag);
			chip.setStyleName("TagsInput.chip");
			chip.setRemovable(!this.disabledShown);
			// one tab stop for the field: the chips take no focus of their own
			chip.setFocusable(false);
			chip.setTabStop(false);
			chip.setCloseTooltip(ETranslate.tr("ewol.tags.remove", tag));
			this.chips.add(chip);
		}
		if (this.chipCursor >= this.chips.size()) {
			this.chipCursor = -1;
		}
		this.flow.setChips(this.chips);
		showCursor();
		updateTextLabel();
		requestRedraw();
		requestLayout();
	}

	private void updateTextLabel() {
		final boolean caret = !isDisabled() && (this.openPopup != null || isFocused());
		if (!this.text.isEmpty()) {
			this.textLabel.setText(this.text + (caret ? "|" : ""));
		} else if (this.tags.isEmpty() && this.openPopup == null) {
			this.textLabel.setMarkup("<i>" + TextBase.escapeMarkup(getPlaceholder()) + "</i>");
		} else {
			this.textLabel.setText(caret ? "|" : "");
		}
	}

	/** Change the text typed: a refusal ends, the list follows. */
	private void setText(final String newText) {
		if (this.text.equals(newText)) {
			return;
		}
		this.text = newText;
		if (this.chipCursor >= 0) {
			// any edit of the text takes the cursor off the tags (a refused duplicate had put it there)
			this.chipCursor = -1;
			showCursor();
		}
		clearRefusal();
		updateTextLabel();
		requestRedraw();
		requestLayout();
		updateSuggestions(false);
	}

	/** The places the cursor can stop on: the chips shown, then the "+N" chip when there is one. */
	private int cursorStops() {
		return this.flow.getShownCount() + (this.flow.isMoreShown() ? 1 : 0);
	}

	private void showCursor() {
		final int shown = this.flow.getShownCount();
		for (int iii = 0; iii < this.chips.size(); iii++) {
			this.chips.get(iii).setChecked(iii == this.chipCursor && iii < shown);
		}
		this.moreChip.setChecked(this.chipCursor >= 0 && this.chipCursor == shown && this.flow.isMoreShown());
	}

	private void moveCursor(final int target) {
		this.chipCursor = target >= cursorStops() ? -1 : target;
		showCursor();
		requestRedraw();
	}

	/** After a layout the chips shown may be fewer: the cursor stays on a stop. */
	private void clampCursor() {
		if (this.chipCursor >= 0) {
			final int stops = cursorStops();
			if (stops == 0) {
				this.chipCursor = -1;
			} else if (this.chipCursor >= stops) {
				this.chipCursor = stops - 1;
			}
		}
		showCursor();
	}

	// ========================================================================
	// Checking and adding
	// ========================================================================

	private static String defaultNormalize(final String value) {
		return value.trim().replaceAll("\\s+", " ");
	}

	private String normalize(final String value) {
		if (value == null) {
			return "";
		}
		final String result = this.normalizer.apply(value);
		return result == null ? "" : result;
	}

	private boolean sameTag(final String first, final String second) {
		return this.caseSensitive ? first.equals(second) : first.equalsIgnoreCase(second);
	}

	private int indexOfTag(final String normalized) {
		for (int iii = 0; iii < this.tags.size(); iii++) {
			if (sameTag(this.tags.get(iii), normalized)) {
				return iii;
			}
		}
		return -1;
	}

	/** @return true when the text is one of the suggestions (the case and the accents do not count) */
	private boolean isSuggested(final String normalized) {
		final String folded = SearchMatch.fold(normalized);
		for (final String candidate : suggestionsFor(normalized)) {
			if (candidate != null && SearchMatch.fold(normalize(candidate)).equals(folded)) {
				return true;
			}
		}
		return false;
	}

	/** @return why a text is not taken as a tag, null when it is */
	private TagRefusal refusalOf(final String normalized) {
		if (indexOfTag(normalized) >= 0) {
			return new TagRefusal(normalized, TagRefusal.Reason.DUPLICATE, ETranslate.tr("ewol.tags.duplicate", normalized));
		}
		if (this.maxTags > 0 && this.tags.size() >= this.maxTags) {
			return new TagRefusal(normalized, TagRefusal.Reason.MAX_REACHED,
					ETranslate.tr("ewol.tags.max", String.valueOf(this.maxTags)));
		}
		if (this.onlySuggested && !isSuggested(normalized)) {
			return new TagRefusal(normalized, TagRefusal.Reason.NOT_SUGGESTED, ETranslate.tr("ewol.tags.notSuggested", normalized));
		}
		if (this.validator != null) {
			final String reason = validate(normalized);
			if (reason != null && !reason.isEmpty()) {
				return new TagRefusal(normalized, TagRefusal.Reason.INVALID, reason);
			}
		}
		return null;
	}

	/** The validator's answer; a validator that throws refuses the text with a generic reason (and the throwable is logged). */
	private String validate(final String normalized) {
		try {
			return this.validator.apply(normalized);
		} catch (final Throwable ex) {
			LOGGER.warn("{}: the validator failed on \"{}\": the text is refused", getId(), normalized, ex);
			return ETranslate.tr("ewol.tags.invalid", normalized);
		}
	}

	/** Add a text as a tag when it passes; a refusal is shown and told. No change event, no refresh. */
	private Outcome tryAdd(final String raw) {
		final String normalized = normalize(raw);
		if (normalized.isEmpty()) {
			return Outcome.EMPTY;
		}
		final TagRefusal refusal = refusalOf(normalized);
		if (refusal != null) {
			announce(refusal);
			return Outcome.REFUSED;
		}
		this.tags.add(normalized);
		return Outcome.ADDED;
	}

	/** Show a refusal (invalid look, tooltip, cursor on the duplicate) and tell it. */
	private void announce(final TagRefusal refusal) {
		markRefused(refusal);
		emit(REFUSE, refusal);
	}

	private void markRefused(final TagRefusal refusal) {
		if (!this.refused) {
			this.tooltipBackup = getTooltip();
		}
		this.refused = true;
		this.refusalTooltip = refusal.message();
		setTooltip(refusal.message());
		if (refusal.reason() == TagRefusal.Reason.DUPLICATE) {
			final int index = indexOfTag(refusal.text());
			final int stops = cursorStops();
			if (index >= 0 && stops > 0) {
				// a tag folded behind the "+N" chip: the cursor stops on that chip
				moveCursor(Math.min(index, stops - 1));
			}
		}
		followSound();
		requestRedraw();
	}

	private void clearRefusal() {
		if (!this.refused) {
			return;
		}
		this.refused = false;
		// the tooltip an application set since (in onRefuse, say) is its own: only the refusal's own is taken back
		if (Objects.equals(getTooltip(), this.refusalTooltip)) {
			setTooltip(this.tooltipBackup);
		}
		this.tooltipBackup = null;
		this.refusalTooltip = null;
		followSound();
		requestRedraw();
	}

	private void emitChange() {
		emit(CHANGE, (Object) getTags());
	}

	/**
	 * Add the text typed as a tag, without a refresh of the chips and without the change event. The text goes when the
	 * tag is added (or is nothing but spaces), stays when it is refused.
	 * @return ADDED, REFUSED, or EMPTY (nothing to add: no text, or nothing but spaces)
	 */
	private Outcome addTypedText() {
		if (this.text.isEmpty()) {
			return Outcome.EMPTY;
		}
		final Outcome outcome = tryAdd(this.text);
		if (outcome != Outcome.REFUSED) {
			setText("");
		}
		return outcome;
	}

	/**
	 * Add the text typed as a tag, and tell it ({@link #CHANGE}) when it was added.
	 * @return what became of the text
	 */
	private Outcome commitText() {
		final Outcome outcome = addTypedText();
		if (outcome == Outcome.ADDED) {
			refresh();
			emitChange();
		}
		return outcome;
	}

	private void removeTagByUser(final int index) {
		if (index < 0 || index >= this.tags.size() || isDisabled()) {
			return;
		}
		this.tags.remove(index);
		this.chipCursor = -1;
		refresh();
		emitChange();
	}

	/** Delete or Backspace on the tag of the cursor (on the "+N" chip they do nothing). */
	private void removeCursorTag() {
		if (this.chipCursor < this.flow.getShownCount()) {
			removeTagByUser(this.chipCursor);
		}
	}

	/**
	 * The text of a tag goes back into the field to be edited: the tag leaves the list. A text typed before is added as a
	 * tag first (the edit would lose it); when it is refused nothing happens. Either way the user gets one
	 * {@link #CHANGE}, the list as the edit leaves it.
	 */
	private void editTag(final int index) {
		if (index < 0 || index >= this.tags.size() || isDisabled()) {
			return;
		}
		if (addTypedText() == Outcome.REFUSED) {
			// what was typed is neither added nor empty: the edit would lose it
			return;
		}
		final String tag = this.tags.remove(index);
		this.chipCursor = -1;
		this.text = "";
		setText(tag);
		refresh();
		emitChange();
	}

	/** Ctrl+V: the clipboard is cut at the separators and the line ends, each part is checked alone. */
	private void pasteClipboard() {
		if (isDisabled()) {
			return;
		}
		try {
			final String pasted = TextEditing.paste();
			if (pasted == null || pasted.isEmpty()) {
				return;
			}
			final String all = this.text + pasted;
			final List<String> parts = new ArrayList<>();
			final StringBuilder part = new StringBuilder();
			for (int iii = 0; iii < all.length(); iii++) {
				final char value = all.charAt(iii);
				if (value == '\n' || value == '\r' || this.separators.indexOf(value) >= 0) {
					parts.add(part.toString());
					part.setLength(0);
				} else {
					part.append(value);
				}
			}
			parts.add(part.toString());
			final List<String> kept = new ArrayList<>();
			final List<TagRefusal> refusals = new ArrayList<>();
			boolean added = false;
			for (final String each : parts) {
				final String normalized = normalize(each);
				if (normalized.isEmpty()) {
					continue;
				}
				final TagRefusal refusal = refusalOf(normalized);
				if (refusal == null) {
					this.tags.add(normalized);
					added = true;
				} else {
					refusals.add(refusal);
					kept.add(each.trim());
				}
			}
			final String joiner = this.separators.isEmpty() ? " " : this.separators.substring(0, 1);
			this.chipCursor = -1;
			this.text = String.join(joiner, kept);
			clearRefusal();
			refresh();
			closeList();
			TagRefusal refusal = null;
			if (!refusals.isEmpty()) {
				// one refusal for the whole paste: the first part's reason, every part refused in `texts`
				final TagRefusal first = refusals.get(0);
				final List<String> refusedTexts = new ArrayList<>();
				for (final TagRefusal each : refusals) {
					refusedTexts.add(each.text());
				}
				refusal = new TagRefusal(first.text(), first.reason(), first.message(), refusedTexts);
				markRefused(refusal);
			}
			if (added) {
				emitChange();
			}
			if (refusal != null) {
				emit(REFUSE, refusal);
			}
		} catch (final Throwable ex) {
			LOGGER.error("{}: paste failed", getId(), ex);
			refresh();
		}
	}

	// ========================================================================
	// Events
	// ========================================================================

	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		if (this.propertyHide) {
			return null;
		}
		if (!isInside(relativePosition(pos))) {
			return null;
		}
		return this;
	}

	private int chipAt(final Vector2f pos) {
		for (int iii = 0; iii < this.chips.size(); iii++) {
			final Chip chip = this.chips.get(iii);
			if (!chip.isVisible()) {
				continue;
			}
			final Vector2f origin = chip.getOrigin();
			final Vector2f size = chip.getSize();
			if (pos.x() >= origin.x() && pos.x() <= origin.x() + size.x() && pos.y() >= origin.y()
					&& pos.y() <= origin.y() + size.y()) {
				return iii;
			}
		}
		return -1;
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		final boolean over = isInside(relativePosition(event.pos()));
		if (event.status() == KeyStatus.leave) {
			requestRedraw();
			return true;
		}
		if (event.inputId() != 1) {
			return over;
		}
		if ((KeyStatus.pressSingle == event.status() || KeyStatus.pressDouble == event.status()) && over) {
			if (isDisabled()) {
				return true;
			}
			requestFocus(FocusCause.POINTER);
			for (int iii = 0; iii < this.chips.size(); iii++) {
				final Chip chip = this.chips.get(iii);
				if (chip.isVisible() && chip.overCross(event.pos())) {
					removeTagByUser(iii);
					return true;
				}
			}
			if (KeyStatus.pressDouble == event.status()) {
				editTag(chipAt(event.pos()));
			}
			return true;
		}
		return over;
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (isDisabled() || !isInDisplayedWindow()) {
			// a field that was hidden while it had the focus (the list never takes it) answers no key
			return super.onEventEntry(event);
		}
		if (handleKey(event)) {
			return true;
		}
		// the list never has the focus: the keys the field did not use are the list's (arrows, Enter, Space)
		final MultiSelectPopup popup = this.openPopup;
		if (popup != null && popup.handleListKey(event)) {
			return true;
		}
		return super.onEventEntry(event);
	}

	/**
	 * The keys of the field (see {@link Widget#editsTextWith}): a character that is text, a separator, Backspace and
	 * Delete, Left and Right (they move the chip cursor), Ctrl+V, and Enter only when the field uses it (a text that is
	 * not blank, the chip cursor on a tag or on the "+N" chip, a suggestion highlighted): with nothing to add Enter is
	 * the window's, as {@code handleKey} leaves it. The field keeps the focus while the list of suggestions is open.
	 */
	@Override
	protected boolean editsTextWith(final KeySpecial special, final Character unicodeValue, final KeyKeyboard kbMove) {
		if (isDisabled()) {
			return false;
		}
		if (special != null && !special.getAltGr() && (special.getCtrl() || special.getAlt() || special.getMeta())) {
			return kbMove == KeyKeyboard.CHARACTER && !special.getAlt() && isPasteKey(unicodeValue);
		}
		if (kbMove != KeyKeyboard.CHARACTER) {
			return kbMove == KeyKeyboard.LEFT || kbMove == KeyKeyboard.RIGHT;
		}
		if (unicodeValue == null) {
			return false;
		}
		final char typed = unicodeValue;
		if (typed == '\n' || typed == '\r') {
			return usesEnter();
		}
		return typed == BACKSPACE || typed == DELETE || this.separators.indexOf(typed) >= 0
				|| TextEditing.isText(typed, special);
	}

	/** @return true when Enter does something in the field (it is not the window's) */
	private boolean usesEnter() {
		if (!this.text.isBlank()) {
			return true;
		}
		if (this.openPopup != null && this.openPopup.getHighlightedOption() >= 0) {
			return true;
		}
		// the cursor is on a tag or on the "+N" chip, only while the text is empty
		return this.text.isEmpty() && this.chipCursor >= 0;
	}

	@Override
	protected void onGetFocus() {
		super.onGetFocus();
		updateTextLabel();
		requestRedraw();
	}

	@Override
	protected void onLostFocus() {
		super.onLostFocus();
		if (this.destroying || isDisposed()) {
			return;
		}
		if (this.openPopup != null) {
			// the focus went elsewhere (a click, a script) with the list open: the list goes, as the text is committed
			closeList();
		}
		if (this.addOnBlur && !isDisabled() && !this.text.isEmpty()) {
			commitText();
		}
		updateTextLabel();
		requestRedraw();
	}

	/**
	 * Enter with nothing to add: it is not ours. With the list open the shortcuts of what the field is in stay silent (a
	 * pop-up holds the keyboard), so the key would never reach the default button of a dialog: the list is closed, and
	 * the key is offered from the field as if the list had not been there.
	 * @param event the Enter
	 * @param wasOpen whether the list was open
	 * @return true when something around used the key
	 */
	private boolean passEnterOn(final EventEntry event, final boolean wasOpen) {
		if (!wasOpen) {
			return false;
		}
		closeList();
		return WidgetInternals.systemEventEntry(this, new EntrySystem(event));
	}

	/** @return true for the character of Ctrl+V: the letter (whatever the case), or the control character SYN */
	private static boolean isPasteKey(final Character value) {
		return value != null && (Character.toLowerCase(value) == 'v' || value == 0x16);
	}

	/**
	 * A key, for the field; the keys it leaves go on to the list when it is open.
	 * @param event the key
	 * @return true when the field used it
	 */
	private boolean handleKey(final EventEntry event) {
		if (event.status() != KeyStatus.down) {
			return false;
		}
		final KeySpecial special = event.specialKey();
		final boolean ctrl = special != null && (special.getCtrl() || special.getMeta());
		final boolean alt = special != null && special.getAlt();
		final boolean open = this.openPopup != null;
		final KeyKeyboard type = event.type();
		if (open && !isInDisplayedWindow()) {
			// the field was hidden or taken out of the window with its list open: the list goes, the key is not for us
			closeList();
			return false;
		}
		if (open && ctrl && !alt && type == KeyKeyboard.CHARACTER && isPasteKey(event.getChar())) {
			// the shortcut of the field (Ctrl+V) stays silent under the open list, so it is done here
			pasteClipboard();
			return true;
		}
		if (type == KeyKeyboard.DOWN) {
			if (open) {
				// the list moves its highlight
				return false;
			}
			if (this.chipCursor >= 0 && this.text.isEmpty()) {
				return false;
			}
			updateSuggestions(this.text.isEmpty());
			return this.openPopup != null;
		}
		if (type == KeyKeyboard.UP) {
			return false;
		}
		// the cursor is on a tag: only while the text is empty (a refused duplicate leaves it there with the text)
		final boolean onTag = this.text.isEmpty() && this.chipCursor >= 0 && this.chipCursor < this.flow.getShownCount()
				&& this.chipCursor < this.tags.size();
		final boolean onMore = this.text.isEmpty() && this.chipCursor >= 0 && !onTag;
		if (type == KeyKeyboard.F2 && onTag) {
			closeList();
			editTag(this.chipCursor);
			return true;
		}
		if (type == KeyKeyboard.LEFT && this.text.isEmpty() && cursorStops() > 0) {
			closeList();
			moveCursor(this.chipCursor < 0 ? cursorStops() - 1 : Math.max(0, this.chipCursor - 1));
			return true;
		}
		if (type == KeyKeyboard.RIGHT && this.text.isEmpty() && this.chipCursor >= 0) {
			moveCursor(this.chipCursor + 1);
			return true;
		}
		if (type != KeyKeyboard.CHARACTER || event.getChar() == null || ctrl) {
			return false;
		}
		final char value = event.getChar();
		if (value == TAB) {
			final boolean forward = special == null || !special.getShift();
			if (open && forward && this.openPopup.getHighlightedOption() >= 0) {
				takeSuggestion(this.openPopup.getHighlightedOption());
				return true;
			}
			// the focus goes on: back to the field first, then to the next widget (which adds the text)
			closeList();
			return false;
		}
		if (value == ESCAPE) {
			if (open) {
				closeList();
				return true;
			}
			if (!this.text.isEmpty()) {
				setText("");
				return true;
			}
			if (this.chipCursor >= 0) {
				moveCursor(-1);
				return true;
			}
			return false;
		}
		if (event.isEnter()) {
			if (onTag) {
				editTag(this.chipCursor);
				return true;
			}
			if (onMore) {
				// the "+N" chip stands for tags that are not shown: nothing to edit there (as in a MultiSelect)
				return true;
			}
			if (open && this.openPopup.getHighlightedOption() >= 0) {
				takeSuggestion(this.openPopup.getHighlightedOption());
				return true;
			}
			if (this.text.isEmpty()) {
				// nothing to add: Enter is the window's (the default button of a form)
				return passEnterOn(event, open);
			}
			final Outcome outcome = commitText();
			if (outcome == Outcome.EMPTY) {
				// nothing but spaces: nothing to add either, Enter is the window's
				return passEnterOn(event, open);
			}
			if (outcome == Outcome.ADDED) {
				closeList();
			}
			return true;
		}
		if (value == BACKSPACE) {
			if (!this.text.isEmpty()) {
				setText(this.text.substring(0, this.text.length() - 1));
			} else if (this.chipCursor >= 0) {
				removeCursorTag();
			} else if (!this.tags.isEmpty()) {
				removeTagByUser(this.tags.size() - 1);
			} else {
				return false;
			}
			return true;
		}
		if (value == DELETE) {
			if (onTag) {
				removeTagByUser(this.chipCursor);
				return true;
			}
			// on the "+N" chip it does nothing; with a text typed it is not for the tags
			return onMore;
		}
		if (alt || Character.isISOControl(value) || !Character.isDefined(value)) {
			return false;
		}
		if (this.chipCursor >= 0) {
			this.chipCursor = -1;
			showCursor();
		}
		if (this.separators.indexOf(value) >= 0) {
			if (commitText() == Outcome.ADDED) {
				closeList();
			}
			return true;
		}
		setText(this.text + value);
		return true;
	}

	// ========================================================================
	// Look
	// ========================================================================

	/** @return true while the field shows that its value is not valid (set by the application) */
	public boolean isInvalid() {
		return this.invalid;
	}

	/**
	 * Show that the value is not valid (or that it is again): the frame takes the danger color of the theme. A
	 * refused text shows the same look, by itself, until the text changes.
	 * @param invalid true for the invalid state
	 */
	public void setInvalid(final boolean invalid) {
		if (this.invalid == invalid) {
			return;
		}
		this.invalid = invalid;
		followSound();
		requestRedraw();
	}

	/** The room between the chips comes from the style (logical pixels there). */
	private void applyStyle() {
		final Style style = getStyle();
		final int state = getStyleState();
		this.flow.setGaps(px(style.number("chip-gap-x", state, 4.0f)), px(style.number("chip-gap-y", state, 4.0f)));
	}

	@Override
	protected void measure() {
		applyStyle();
		super.measure();
	}

	@Override
	protected void onThemeChange() {
		super.onThemeChange();
		applyStyle();
	}

	@Override
	protected void onLayout() {
		super.onLayout();
		clampCursor();
		if (this.openPopup != null) {
			// the field grows and shrinks with its chips: the list follows it
			this.openPopup.anchorPosition(this.origin, this.size);
		}
	}

	/** A widget around the field was disabled or enabled: no list stays open on a disabled field, no cross shows. */
	@Override
	protected void onRegenerateDisplay() {
		final boolean disabled = isDisabled();
		if (disabled != this.disabledShown) {
			if (disabled) {
				closeList();
			}
			refresh();
		}
		super.onRegenerateDisplay();
	}

	@Override
	public void setDisabled(final boolean disabled) {
		super.setDisabled(disabled);
		if (disabled) {
			closeList();
		}
		refresh();
	}

	@Override
	protected int getStyleState(final boolean disabled) {
		int state = super.getStyleState(disabled);
		if (this.invalid || this.refused) {
			state |= StyleState.INVALID;
		}
		if (this.openPopup != null && !disabled) {
			// the list of suggestions holds the keyboard for the field
			state |= StyleState.FOCUSED;
		}
		return state;
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/** @return a new empty field of tags */
	public static TagsInput create() {
		return new TagsInput();
	}

	/**
	 * Fluent {@link #setTags(List)}.
	 * @param texts the tags
	 * @return this field
	 */
	public TagsInput tags(final String... texts) {
		setTags(List.of(texts));
		return this;
	}

	/**
	 * Fluent {@link #setTags(List)}.
	 * @param texts the tags
	 * @return this field
	 */
	public TagsInput tags(final List<String> texts) {
		setTags(texts);
		return this;
	}

	/**
	 * Fluent {@link #setMaxTags(int)}.
	 * @param max the most tags, 0 for no limit
	 * @return this field
	 */
	public TagsInput maxTags(final int max) {
		setMaxTags(max);
		return this;
	}

	/**
	 * Fluent {@link #setMaxLines(int)}.
	 * @param lines the most lines of chips, 0 for all
	 * @return this field
	 */
	public TagsInput maxLines(final int lines) {
		setMaxLines(lines);
		return this;
	}

	/**
	 * Fluent {@link #setSeparators(String)}.
	 * @param chars the characters that end a tag
	 * @return this field
	 */
	public TagsInput separators(final String chars) {
		setSeparators(chars);
		return this;
	}

	/**
	 * Fluent {@link #setCaseSensitive(boolean)}.
	 * @param caseSensitive true to take two texts that differ by their case for two tags
	 * @return this field
	 */
	public TagsInput caseSensitive(final boolean caseSensitive) {
		setCaseSensitive(caseSensitive);
		return this;
	}

	/**
	 * Fluent {@link #setNormalizer(UnaryOperator)}.
	 * @param function the treatment of each text, null for the default
	 * @return this field
	 */
	public TagsInput normalizer(final UnaryOperator<String> function) {
		setNormalizer(function);
		return this;
	}

	/**
	 * Fluent {@link #setValidator(Function)}.
	 * @param function null to accept a text, else the reason to refuse it
	 * @return this field
	 */
	public TagsInput validator(final Function<String, String> function) {
		setValidator(function);
		return this;
	}

	/**
	 * Fluent {@link #setAddOnBlur(boolean)}.
	 * @param addOnBlur true to add the text when the field loses the focus
	 * @return this field
	 */
	public TagsInput addOnBlur(final boolean addOnBlur) {
		setAddOnBlur(addOnBlur);
		return this;
	}

	/**
	 * Fluent {@link #setPlaceholder(String)}.
	 * @param text the placeholder
	 * @return this field
	 */
	public TagsInput placeholder(final String text) {
		setPlaceholder(text);
		return this;
	}

	/**
	 * Fluent {@link #setSuggestions(List)}.
	 * @param texts the suggestions
	 * @return this field
	 */
	public TagsInput suggestions(final List<String> texts) {
		setSuggestions(texts);
		return this;
	}

	/**
	 * Fluent {@link #setSuggest(Function)}.
	 * @param function the suggestions for a text typed
	 * @return this field
	 */
	public TagsInput suggest(final Function<String, List<String>> function) {
		setSuggest(function);
		return this;
	}

	/**
	 * Fluent {@link #setOnlySuggested(boolean)}.
	 * @param onlySuggested true to take only the suggestions
	 * @return this field
	 */
	public TagsInput onlySuggested(final boolean onlySuggested) {
		setOnlySuggested(onlySuggested);
		return this;
	}

	/**
	 * Fluent {@link #setInvalid(boolean)}.
	 * @param invalid true for the invalid state
	 * @return this field
	 */
	public TagsInput invalid(final boolean invalid) {
		setInvalid(invalid);
		return this;
	}

	/**
	 * Add a listener of {@link #CHANGE}, called each time the user changes the tags (a key, a click, a paste), with
	 * the list of the tags. It lives as long as the widget, with nothing to keep; {@code subscribe(CHANGE, listener)}
	 * returns a subscription that removes it.
	 * @param listener called with the tags, in the order they were added (not null)
	 * @return this field for chaining
	 */
	@SuppressWarnings("unchecked")
	public TagsInput onChange(final Consumer<? super List<String>> listener) {
		subscribe(CHANGE, listener == null ? null : (final Object values) -> listener.accept((List<String>) values));
		return this;
	}

	/**
	 * Add a listener of {@link #REFUSE}, called each time a text typed is refused, or a paste has a part refused (once for the
	 * whole paste), with the {@link TagRefusal}.
	 * It lives as long as the widget, with nothing to keep.
	 * @param listener called with the refusal (not null)
	 * @return this field for chaining
	 */
	public TagsInput onRefuse(final Consumer<TagRefusal> listener) {
		subscribe(REFUSE, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public TagsInput borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public TagsInput borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public TagsInput background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public TagsInput transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public TagsInput border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public TagsInput cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public TagsInput padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public TagsInput padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public TagsInput padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public TagsInput margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public TagsInput margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public TagsInput margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public TagsInput onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public TagsInput onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public TagsInput id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public TagsInput tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public TagsInput tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public TagsInput shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public TagsInput visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public TagsInput grow() {
		super.grow();
		return this;
	}

	@Override
	public TagsInput grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public TagsInput stretch() {
		super.stretch();
		return this;
	}

	@Override
	public TagsInput stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public TagsInput align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public TagsInput minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public TagsInput minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public TagsInput minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public TagsInput maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public TagsInput maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public TagsInput maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public TagsInput width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public TagsInput height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public TagsInput widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public TagsInput heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public TagsInput clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public TagsInput clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public TagsInput focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public TagsInput tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public TagsInput style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public TagsInput disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public TagsInput cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
