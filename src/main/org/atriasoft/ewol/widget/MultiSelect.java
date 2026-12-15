/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.compositing.TextBase;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.internal.TranslatedText;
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
 * A field that shows the values chosen as {@link Chip}s and chooses them in a list that opens below it: the choice of
 * several values among many. Each chip has its icon (optional) and a cross that removes it; a cross at the end clears
 * them all.
 *
 * <pre>{@code
 * final MultiSelect<String> tags = MultiSelect.<String>create()
 *         .option("java", "Java")
 *         .option("rust", "Rust")
 *         .option("zig", "Zig")
 *         .maxChosen(3)
 *         .onChange(chosen -> settings.setTags(chosen));
 * }</pre>
 *
 * <p><b>The field.</b> The chips go from line to line; past {@link #setMaxLines(int) a maximum of lines} the chips
 * that do not fit are counted by a "+N" chip (the default is 2 lines). With nothing chosen, the
 * {@link #setPlaceholder(String) placeholder} shows. A {@link #setSearchable(boolean) searchable} select (the
 * default) takes the text typed in the field as a search: the list keeps the options whose label holds it anywhere,
 * without regard to case or accents ({@code "ete"} finds {@code "Été"}), the part found is highlighted, and "no
 * result" shows when none is left.</p>
 *
 * <p><b>The list.</b> A chosen option has a check mark; a click, Enter or Space toggles an option and the list stays
 * open. An option can be {@link Option#disabled(boolean) disabled}, and belong to a labelled
 * {@link Option#group(String) group} (the options of a group go together, the groups in the order they first appear,
 * the options without a group last). With a
 * {@link #setMaxChosen(int) maximum} of values chosen, the other options are disabled once it is reached.</p>
 *
 * <p><b>The keyboard.</b> One tab stop, the field. Down, Enter or Space opens the list; Up and Down move in it;
 * Enter or Space (Space is a letter of the search when one is typed) toggles; Escape closes it, and a second Escape
 * clears the search; Backspace in an empty search removes the last chip. Left and Right (search empty) move a cursor
 * over the chips shown (then the "+N" chip, where Delete does nothing), which shows as the {@code checked} state of
 * a chip, and Delete or Backspace removes the chip of the cursor. A chosen disabled option keeps its chip, without a
 * cross: nothing the user does removes it. A click outside of the open list closes it and goes on to the widget under
 * the pointer (a cross of a chip, the clear cross). The chips are not tab stops of their own: the cursor is the field's.</p>
 *
 * <p><b>The values.</b> {@link #getChosen()} lists the values in the order they were chosen (not the order of the
 * options), and {@link #setChosen(List)} keeps the order it is given. A value chosen before its option is there is
 * kept and shows once it is. Events (the user changed the choice, never a setter): {@link #CHANGE}
 * ({@link #onChange(Consumer)}, the list of the values chosen).</p>
 *
 * @param <T> the type of the values
 */
public final class MultiSelect<T> extends AbstractBox {
	private static final Logger LOGGER = LoggerFactory.getLogger(MultiSelect.class);
	private static final char BACKSPACE = 0x08;
	private static final char DELETE = 0x7F;
	private static final char ESCAPE = 0x1B;

	/** The user changed what is chosen (never a setter): the list of the values chosen (a {@code List<T>}). */
	public static final WidgetEvent<Object> CHANGE = WidgetEvent.of(MultiSelect.class, "CHANGE");

	/**
	 * An option of the list.
	 *
	 * @param value the value (not null)
	 * @param label the text of the option, in the list and on its chip
	 * @param icon the name of an icon of the theme, before the label (null for none)
	 * @param disabled true when the user can not choose nor remove it
	 * @param group the title of the group it belongs to, null for none
	 * @param <T> the type of the value
	 */
	public record Option<T>(T value, String label, String icon, boolean disabled, String group) {
		/**
		 * @param value the value (not null)
		 * @param label the text of the option
		 */
		public Option {
			if (value == null) {
				throw new IllegalArgumentException("MultiSelect.Option(null, ...): an option has a value");
			}
			if (label == null) {
				throw new IllegalArgumentException("MultiSelect.Option(" + value + ", null): an option has a label, "
						+ "\"\" for an option without text");
			}
		}

		/**
		 * @param <T> the type of the value
		 * @param value the value
		 * @param label the text of the option
		 * @return an option without icon, enabled, out of a group
		 */
		public static <T> Option<T> of(final T value, final String label) {
			return new Option<>(value, label, null, false, null);
		}

		/**
		 * @param iconName the name of the icon, null for none
		 * @return a copy of the option with the icon
		 */
		public Option<T> icon(final String iconName) {
			return new Option<>(this.value, this.label, iconName, this.disabled, this.group);
		}

		/**
		 * @param isDisabled true for an option the user can not choose
		 * @return a copy of the option, disabled or not
		 */
		public Option<T> disabled(final boolean isDisabled) {
			return new Option<>(this.value, this.label, this.icon, isDisabled, this.group);
		}

		/**
		 * @param title the title of the group, null for none
		 * @return a copy of the option in the group
		 */
		public Option<T> group(final String title) {
			return new Option<>(this.value, this.label, this.icon, this.disabled, title);
		}
	}

	private final List<Option<T>> options = new ArrayList<>();
	/** The values chosen, in the order they were chosen. */
	private final List<T> chosen = new ArrayList<>();
	private int maxChosen = 0;
	private boolean searchable = true;
	private String placeholder = null;
	/** The text typed in the field. */
	private String search = "";
	/** The chip the cursor is on, -1 for the search text. */
	private int chipCursor = -1;
	private boolean invalid = false;
	private boolean destroying = false;
	/** Whether the field was drawn disabled (by itself or by a widget around it): a change closes the list. */
	private boolean disabledShown = false;

	// The chips shown now: the chip and the index of its option
	private final List<Chip> chips = new ArrayList<>();
	private final List<Integer> chipOptions = new ArrayList<>();

	// The open list, to close it with the select
	private MultiSelectPopup openPopup = null;

	// Parts of the field
	private final ChipFlow flow;
	private final Chip moreChip;
	private final Label searchLabel;
	private final Icon clearIcon;
	private final Icon arrowIcon;

	/** An empty multiple select. */
	public MultiSelect() {
		this.propertyCanFocus = true;
		this.propertyTabStop = true;
		setMaxClickCount(1);
		setLeastInside(160, 22);

		this.searchLabel = new Label();
		this.searchLabel.setAlign(Alignment.LEFT);
		this.moreChip = new Chip();
		this.flow = new ChipFlow(this.moreChip, this.searchLabel);
		this.flow.setGrow(1.0f);

		this.clearIcon = Icon.create("close").iconSize(16).minSize(16, 16);
		this.clearIcon.setStyleName("MultiSelect.clear");
		this.clearIcon.setAlign(Alignment.CENTER);
		this.clearIcon.setTooltip("_T{ewol.multiselect.clear}");
		this.clearIcon.setVisible(false);

		this.arrowIcon = Icon.create("chevron-down").iconSize(16).minSize(16, 16);
		this.arrowIcon.setStyleName("MultiSelect.arrow");
		this.arrowIcon.setAlign(Alignment.CENTER);

		final Row content = Row.create();
		content.add(this.flow);
		content.add(this.clearIcon);
		content.add(this.arrowIcon);
		setPart(content);
		refresh();
	}

	// ========================================================================
	// Options
	// ========================================================================

	/** @return a copy of the options, in their order */
	public List<Option<T>> getOptions() {
		return List.copyOf(this.options);
	}

	/**
	 * Replace the options. What was chosen stays chosen (a value with no option yet is kept, and shows once its option
	 * arrives); nothing is emitted.
	 * @param newOptions the options (none null)
	 */
	public void setOptions(final List<Option<T>> newOptions) {
		if (newOptions == null) {
			throw new IllegalArgumentException("MultiSelect.setOptions(null): give a list, clearOptions() empties it");
		}
		for (final Option<T> option : newOptions) {
			if (option == null) {
				throw new IllegalArgumentException("MultiSelect.setOptions: an option is null");
			}
		}
		this.options.clear();
		this.options.addAll(newOptions);
		refresh();
	}

	/**
	 * Add an option at the end.
	 * @param option the option (not null)
	 */
	public void addOption(final Option<T> option) {
		if (option == null) {
			throw new IllegalArgumentException("MultiSelect.addOption(null): give an Option.of(value, label)");
		}
		this.options.add(option);
		refresh();
	}

	/** Remove every option (and so every chip: the values chosen are kept for when the options come back). */
	public void clearOptions() {
		this.options.clear();
		refresh();
	}

	private int optionIndex(final T value) {
		for (int iii = 0; iii < this.options.size(); iii++) {
			if (this.options.get(iii).value().equals(value)) {
				return iii;
			}
		}
		return -1;
	}

	// ========================================================================
	// Values chosen
	// ========================================================================

	/**
	 * @return the values chosen that have an option, in the order they were chosen
	 */
	public List<T> getChosen() {
		final List<T> out = new ArrayList<>(this.chosen.size());
		for (final T value : this.chosen) {
			if (optionIndex(value) >= 0) {
				out.add(value);
			}
		}
		return out;
	}

	/**
	 * Choose these values, in this order; nothing is emitted. A value twice is chosen once; past the
	 * {@link #getMaxChosen() maximum} the last ones are left out.
	 * @param values the values (none null)
	 */
	public void setChosen(final List<? extends T> values) {
		if (values == null) {
			throw new IllegalArgumentException("MultiSelect.setChosen(null): give a list, setChosen(List.of()) clears");
		}
		final List<T> next = new ArrayList<>();
		for (final T value : values) {
			if (value == null) {
				throw new IllegalArgumentException("MultiSelect.setChosen: a value is null");
			}
			if (!next.contains(value) && (this.maxChosen <= 0 || next.size() < this.maxChosen)) {
				next.add(value);
			}
		}
		this.chosen.clear();
		this.chosen.addAll(next);
		this.chipCursor = -1;
		refresh();
	}

	/**
	 * @param value a value
	 * @return true when it is chosen
	 */
	public boolean isChosen(final T value) {
		return this.chosen.contains(value) && optionIndex(value) >= 0;
	}

	/** @return the maximum number of values chosen, 0 for no limit */
	public int getMaxChosen() {
		return this.maxChosen;
	}

	/**
	 * Limit the values chosen: when it is reached the other options are disabled (the chosen ones stay free to be
	 * removed). A value chosen already past the limit is left out; nothing is emitted.
	 * @param max the maximum, 0 for no limit
	 */
	public void setMaxChosen(final int max) {
		if (max < 0) {
			throw new IllegalArgumentException("MultiSelect.setMaxChosen(" + max + "): 0 for no limit, else the maximum");
		}
		this.maxChosen = max;
		while (max > 0 && this.chosen.size() > max) {
			this.chosen.remove(this.chosen.size() - 1);
		}
		refresh();
	}

	/** @return the maximum number of lines of chips before the "+N" chip, 0 for no limit */
	public int getMaxLines() {
		return this.flow.getMaxLines();
	}

	/**
	 * The chips wrap onto lines; past this number the chips that do not fit are replaced by a "+N" chip.
	 * @param lines the maximum number of lines, 0 to show all the chips
	 */
	public void setMaxLines(final int lines) {
		if (lines < 0) {
			throw new IllegalArgumentException("MultiSelect.setMaxLines(" + lines + "): 0 for no limit, else the maximum");
		}
		this.flow.setMaxLines(lines);
	}

	/** @return whether the text typed in the field searches the list */
	public boolean isSearchable() {
		return this.searchable;
	}

	/**
	 * @param searchable true (the default) when the text typed in the field filters the list
	 */
	public void setSearchable(final boolean searchable) {
		if (this.searchable == searchable) {
			return;
		}
		this.searchable = searchable;
		this.search = "";
		refresh();
	}

	/** @return the placeholder (a {@code _T{key}} stays one), the default one when none was set */
	public String getPlaceholder() {
		return this.placeholder == null ? "_T{ewol.multiselect.placeholder}" : this.placeholder;
	}

	/**
	 * @param text the text shown when nothing is chosen (a plain text or a {@code _T{key}}), null for the default
	 */
	public void setPlaceholder(final String text) {
		if (Objects.equals(this.placeholder, text)) {
			return;
		}
		this.placeholder = text;
		refresh();
	}

	/** @return the text typed in the field now */
	public String getSearchText() {
		return this.search;
	}

	/** @return true while the list is open */
	public boolean isPopupOpen() {
		return this.openPopup != null;
	}

	/** @return the number of chips shown in the field (the others are in the "+N" chip) */
	public int getShownChipCount() {
		return this.flow.getShownCount();
	}

	/** @return the number of lines of chips now */
	public int getChipLines() {
		return this.flow.getLines();
	}

	/** @return the "+N" chip text now, null when it does not show */
	public String getMoreText() {
		return this.flow.isMoreShown() ? this.moreChip.getText() : null;
	}

	/** @return the index of the chip the cursor is on, -1 for the search */
	public int getChipCursor() {
		return this.chipCursor;
	}

	// ========================================================================
	// What the field shows
	// ========================================================================

	/** Bring the chips, the text, the clear cross and the list in line with the state. */
	private void refresh() {
		this.chips.clear();
		this.chipOptions.clear();
		for (final T value : this.chosen) {
			final int index = optionIndex(value);
			if (index < 0) {
				continue;
			}
			final Option<T> option = this.options.get(index);
			final Chip chip = Chip.create(option.label());
			chip.setIcon(option.icon());
			// a disabled option can not be removed by the user: its chip has no cross
			chip.setRemovable(!option.disabled());
			// one tab stop for the field: the chips take no focus of their own
			chip.setFocusable(false);
			chip.setTabStop(false);
			chip.setCloseTooltip(ETranslate.tr("ewol.multiselect.remove", option.label()));
			this.chips.add(chip);
			this.chipOptions.add(index);
		}
		if (this.chipCursor >= this.chips.size()) {
			this.chipCursor = -1;
		}
		this.flow.setChips(this.chips);
		showCursor();
		this.disabledShown = isDisabled();
		this.clearIcon.setVisible(!this.disabledShown && anyRemovable());
		updateSearchLabel();
		if (this.openPopup != null) {
			this.openPopup.setRows(buildRows(), false);
		}
		requestRedraw();
		requestLayout();
	}

	private void updateSearchLabel() {
		final boolean empty = this.chips.isEmpty();
		final boolean shown = this.searchable || empty;
		this.searchLabel.setVisible(shown);
		final String caret = this.openPopup != null && this.searchable ? "|" : "";
		if (!this.search.isEmpty()) {
			this.searchLabel.setText(this.search + caret);
		} else if (empty && this.openPopup == null) {
			this.searchLabel.setMarkup("<i>" + TextBase.escapeMarkup(getPlaceholder()) + "</i>");
		} else {
			this.searchLabel.setText(caret);
		}
	}

	/**
	 * The rows of the list: the options that hold the search, gathered by group (the groups in the order each first
	 * appears, the options of a group in their order), then the options without a group; a title before each group.
	 */
	private List<MultiSelectRow> buildRows() {
		final boolean full = this.maxChosen > 0 && this.chosen.size() >= this.maxChosen;
		final Map<String, List<Integer>> groups = new LinkedHashMap<>();
		final List<Integer> ungrouped = new ArrayList<>();
		final Map<Integer, Integer> found = new HashMap<>();
		for (int iii = 0; iii < this.options.size(); iii++) {
			final Option<T> option = this.options.get(iii);
			// the search is looked for in the text the row shows
			final int match = SearchMatch.indexOf(TranslatedText.of(option.label()), this.search);
			if (match < 0) {
				continue;
			}
			found.put(iii, match);
			if (option.group() == null) {
				ungrouped.add(iii);
			} else {
				groups.computeIfAbsent(option.group(), (final String title) -> new ArrayList<>()).add(iii);
			}
		}
		final List<MultiSelectRow> rows = new ArrayList<>();
		for (final Map.Entry<String, List<Integer>> group : groups.entrySet()) {
			rows.add(MultiSelectRow.header(TranslatedText.of(group.getKey())));
			for (final int iii : group.getValue()) {
				rows.add(rowOf(iii, found.get(iii), full));
			}
		}
		for (final int iii : ungrouped) {
			rows.add(rowOf(iii, found.get(iii), full));
		}
		return rows;
	}

	private MultiSelectRow rowOf(final int index, final int match, final boolean full) {
		final Option<T> option = this.options.get(index);
		final boolean checked = this.chosen.contains(option.value());
		final boolean disabled = option.disabled() || (full && !checked);
		return new MultiSelectRow(index, TranslatedText.of(option.label()), option.icon(), false, checked, disabled,
				option.group() != null, this.search.isEmpty() ? 0 : match, this.search.length());
	}

	private List<String> allLabels() {
		final List<String> labels = new ArrayList<>(this.options.size());
		for (final Option<T> option : this.options) {
			labels.add(TranslatedText.of(option.label()));
		}
		return labels;
	}

	// ========================================================================
	// What the user does
	// ========================================================================

	private void emitChange() {
		emit(CHANGE, (Object) getChosen());
	}

	/** The user toggles an option (from the list). */
	private void toggleByUser(final int index) {
		if (index < 0 || index >= this.options.size() || isDisabled()) {
			return;
		}
		final Option<T> option = this.options.get(index);
		final T value = option.value();
		if (this.chosen.contains(value)) {
			if (option.disabled()) {
				// a disabled option stays as it is, chosen or not
				return;
			}
			this.chosen.remove(value);
		} else {
			if (option.disabled() || (this.maxChosen > 0 && this.chosen.size() >= this.maxChosen)) {
				return;
			}
			this.chosen.add(value);
		}
		this.chipCursor = -1;
		refresh();
		emitChange();
	}

	/** The user removes a chip. */
	private void removeChipByUser(final int chip) {
		if (chip < 0 || chip >= this.chips.size() || isDisabled()) {
			return;
		}
		final Option<T> option = this.options.get(this.chipOptions.get(chip));
		if (option.disabled()) {
			return;
		}
		this.chosen.remove(option.value());
		this.chipCursor = -1;
		refresh();
		emitChange();
	}

	private void clearByUser() {
		if (this.chosen.isEmpty() || isDisabled()) {
			return;
		}
		// the chosen disabled options stay
		final int before = this.chosen.size();
		this.chosen.removeIf((final T value) -> !isLocked(value));
		if (this.chosen.size() == before) {
			return;
		}
		this.chipCursor = -1;
		refresh();
		emitChange();
	}

	/** @return true for a value whose option is disabled: the user can not remove it */
	private boolean isLocked(final T value) {
		final int index = optionIndex(value);
		return index >= 0 && this.options.get(index).disabled();
	}

	/** @return true when at least one chip has a cross (the clear cross has something to clear) */
	private boolean anyRemovable() {
		for (final int index : this.chipOptions) {
			if (!this.options.get(index).disabled()) {
				return true;
			}
		}
		return false;
	}

	/** Delete or Backspace on the chip of the cursor (on the "+N" chip they do nothing). */
	private void removeCursorChip() {
		if (this.chipCursor < this.flow.getShownCount()) {
			removeChipByUser(this.chipCursor);
		}
	}

	private void setSearch(final String text) {
		if (this.search.equals(text)) {
			return;
		}
		this.search = text;
		updateSearchLabel();
		if (this.openPopup != null) {
			this.openPopup.setRows(buildRows(), true);
		}
		requestRedraw();
		requestLayout();
	}

	/**
	 * The places the cursor can stop on: the chips shown, then the "+N" chip when there is one (the chips behind it
	 * are not on screen: the cursor never lands on one).
	 */
	private int cursorStops() {
		return this.flow.getShownCount() + (this.flow.isMoreShown() ? 1 : 0);
	}

	/** Mark the chip the cursor is on (the "+N" chip is the last stop when it shows). */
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
		if (over(this.clearIcon, pos)) {
			return this.clearIcon;
		}
		return this;
	}

	private static boolean over(final Widget widget, final Vector2f pos) {
		if (!widget.isVisible()) {
			return false;
		}
		final Vector2f origin = widget.getOrigin();
		final Vector2f size = widget.getSize();
		return pos.x() >= origin.x() && pos.x() <= origin.x() + size.x() && pos.y() >= origin.y()
				&& pos.y() <= origin.y() + size.y();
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
		if (KeyStatus.pressSingle == event.status() && over) {
			if (isDisabled()) {
				return true;
			}
			requestFocus(FocusCause.POINTER);
			if (over(this.clearIcon, event.pos())) {
				clearByUser();
				return true;
			}
			for (int iii = 0; iii < this.chips.size(); iii++) {
				final Chip chip = this.chips.get(iii);
				if (chip.isVisible() && chip.overCross(event.pos())) {
					removeChipByUser(iii);
					return true;
				}
			}
			openList();
			return true;
		}
		return over;
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (isDisabled()) {
			return super.onEventEntry(event);
		}
		if (this.openPopup != null && event.type() == KeyKeyboard.CHARACTER && event.status() == KeyStatus.down
				&& event.getChar() != null && event.getChar() == '\t') {
			// Tab with the list open: the list goes (it is a pop-up, the scope of Tab: it would hold the focus), and the
			// key is left unused, so that the focus moves on from the field
			closeList();
			return false;
		}
		if (handleKey(event)) {
			return true;
		}
		// the popup never has the focus: the keys the select did not use are the list's (arrows, Enter, Space)
		final MultiSelectPopup popup = this.openPopup;
		if (popup != null && popup.handleListKey(event)) {
			return true;
		}
		return super.onEventEntry(event);
	}

	/**
	 * A key, for the field; the keys it leaves go on to the open list.
	 * @param event the key
	 * @return true when the select used it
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
		if (type == KeyKeyboard.DOWN && !open) {
			openList();
			return true;
		}
		if (type == KeyKeyboard.LEFT && this.search.isEmpty() && cursorStops() > 0) {
			moveCursor(this.chipCursor < 0 ? cursorStops() - 1 : Math.max(0, this.chipCursor - 1));
			return true;
		}
		if (type == KeyKeyboard.RIGHT && this.chipCursor >= 0) {
			moveCursor(this.chipCursor + 1);
			return true;
		}
		if (type != KeyKeyboard.CHARACTER || event.getChar() == null || ctrl) {
			return false;
		}
		final char value = event.getChar();
		if (value == ESCAPE) {
			if (open) {
				this.openPopup.close();
				return true;
			}
			if (!this.search.isEmpty()) {
				setSearch("");
				return true;
			}
			if (this.chipCursor >= 0) {
				moveCursor(-1);
				return true;
			}
			return false;
		}
		if (event.isEnter()) {
			if (!open) {
				openList();
				return true;
			}
			return false;
		}
		if (value == BACKSPACE) {
			if (!this.search.isEmpty()) {
				setSearch(this.search.substring(0, this.search.length() - 1));
			} else if (this.chipCursor >= 0) {
				removeCursorChip();
			} else if (anyRemovable()) {
				// the last chip that has a cross
				int last = this.chips.size() - 1;
				while (this.options.get(this.chipOptions.get(last)).disabled()) {
					last--;
				}
				removeChipByUser(last);
			} else {
				return false;
			}
			return true;
		}
		if (value == DELETE) {
			if (this.chipCursor >= 0) {
				removeCursorChip();
				return true;
			}
			return false;
		}
		if (alt || Character.isISOControl(value) || !Character.isDefined(value)) {
			return false;
		}
		if (value == ' ' && (this.search.isEmpty() || !this.searchable)) {
			if (!open) {
				openList();
				return true;
			}
			// the list toggles the highlighted option
			return false;
		}
		if (!this.searchable) {
			return false;
		}
		setSearch(this.search + value);
		if (!open) {
			openList();
		}
		return true;
	}

	// ========================================================================
	// The list
	// ========================================================================

	private Window findWindows() {
		Widget widget = this;
		while (widget != null && !(widget instanceof Window)) {
			widget = widget.getParentWidget();
		}
		return widget instanceof final Window windows ? windows : getWindow();
	}

	/** Open the list below the field (above it when there is no room). */
	private void openList() {
		if (this.openPopup != null || isDisabled()) {
			return;
		}
		final Window windows = findWindows();
		if (windows == null) {
			LOGGER.error("Cannot open the list: no window found");
			return;
		}
		final MultiSelectPopup popup = MultiSelectPopup.create();
		popup.setWidthTexts(allLabels());
		popup.setEmptyText(ETranslate.tr("ewol.multiselect.empty"));
		popup.setPassFilter(this::passesOutsideClick);
		popup.setAnchorShown(this::isInDisplayedWindow);
		popup.anchorPosition(this.origin, this.size);
		popup.onToggle(this::toggleByUser);
		popup.onClose((final CloseResult result) -> listClosed());
		this.openPopup = popup;
		this.arrowIcon.setIcon("chevron-up");
		moveCursor(-1);
		popup.setRows(buildRows(), true);
		updateSearchLabel();
		popup.show(windows);
		requestRedraw();
		requestLayout();
	}

	/**
	 * A click outside of the list closed it: it goes on to what is under the pointer, except on the body of the field
	 * (the click that closed the list must not open it again), where only a cross of a chip and the clear cross are
	 * taken.
	 */
	private boolean passesOutsideClick(final Vector2f pos) {
		if (!isInside(relativePosition(pos))) {
			return true;
		}
		if (over(this.clearIcon, pos)) {
			return true;
		}
		for (final Chip chip : this.chips) {
			if (chip.isVisible() && chip.overCross(pos)) {
				return true;
			}
		}
		return false;
	}

	/** Close the list, from the code. */
	public void closeList() {
		if (this.openPopup != null) {
			this.openPopup.close();
		}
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

	@Override
	protected void onLostFocus() {
		super.onLostFocus();
		if (this.destroying || isDisposed()) {
			return;
		}
		if (this.openPopup != null) {
			// the focus went elsewhere (Tab, a script) with the list open: the list goes with it
			closeList();
		}
	}

	private void listClosed() {
		this.openPopup = null;
		if (this.destroying || isDisposed()) {
			return;
		}
		this.arrowIcon.setIcon("chevron-down");
		updateSearchLabel();
		requestRedraw();
		requestLayout();
	}

	// ========================================================================
	// Look
	// ========================================================================

	/** @return true while the select shows that its value is not valid */
	public boolean isInvalid() {
		return this.invalid;
	}

	/**
	 * Show that the value is not valid (or that it is again): the frame takes the danger color of the theme.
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
			this.disabledShown = disabled;
			if (disabled) {
				closeList();
			}
			this.clearIcon.setVisible(!disabled && anyRemovable());
			requestRedraw();
			requestLayout();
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
	protected boolean hidesFocusRingOnPointer() {
		return true;
	}

	@Override
	protected int getStyleState(final boolean disabled) {
		int state = super.getStyleState(disabled);
		if (this.invalid) {
			state |= StyleState.INVALID;
		}
		return state;
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * @param <T> the type of the values
	 * @return a new multiple select without options
	 */
	public static <T> MultiSelect<T> create() {
		return new MultiSelect<>();
	}

	/**
	 * Fluent {@link #setOptions(List)}.
	 * @param newOptions the options
	 * @return this select
	 */
	public MultiSelect<T> options(final List<Option<T>> newOptions) {
		setOptions(newOptions);
		return this;
	}

	/**
	 * Add an option: fluent {@link #addOption(Option)}.
	 * @param value the value
	 * @param label the text of the option
	 * @return this select
	 */
	public MultiSelect<T> option(final T value, final String label) {
		addOption(Option.of(value, label));
		return this;
	}

	/**
	 * Add an option: fluent {@link #addOption(Option)}.
	 * @param option the option
	 * @return this select
	 */
	public MultiSelect<T> option(final Option<T> option) {
		addOption(option);
		return this;
	}

	/**
	 * Fluent {@link #setChosen(List)}.
	 * @param values the values chosen
	 * @return this select
	 */
	public MultiSelect<T> chosen(final List<? extends T> values) {
		setChosen(values);
		return this;
	}

	/**
	 * Fluent {@link #setMaxChosen(int)}.
	 * @param max the maximum, 0 for no limit
	 * @return this select
	 */
	public MultiSelect<T> maxChosen(final int max) {
		setMaxChosen(max);
		return this;
	}

	/**
	 * Fluent {@link #setMaxLines(int)}.
	 * @param lines the maximum number of lines of chips
	 * @return this select
	 */
	public MultiSelect<T> maxLines(final int lines) {
		setMaxLines(lines);
		return this;
	}

	/**
	 * Fluent {@link #setSearchable(boolean)}.
	 * @param searchable true when the text typed filters the list
	 * @return this select
	 */
	public MultiSelect<T> searchable(final boolean searchable) {
		setSearchable(searchable);
		return this;
	}

	/**
	 * Fluent {@link #setPlaceholder(String)}.
	 * @param text the placeholder
	 * @return this select
	 */
	public MultiSelect<T> placeholder(final String text) {
		setPlaceholder(text);
		return this;
	}

	/**
	 * Fluent {@link #setInvalid(boolean)}.
	 * @param invalid true for the invalid state
	 * @return this select
	 */
	public MultiSelect<T> invalid(final boolean invalid) {
		setInvalid(invalid);
		return this;
	}

	/**
	 * Add a listener of {@link #CHANGE}, called each time the user changes what is chosen (a click, a key, a cross),
	 * with the list of the values chosen. It lives as long as the widget, with nothing to keep;
	 * {@code subscribe(CHANGE, listener)} returns a subscription that removes it.
	 * @param listener called with the values chosen, in the order they were chosen (not null)
	 * @return this select for chaining
	 */
	@SuppressWarnings("unchecked")
	public MultiSelect<T> onChange(final Consumer<? super List<T>> listener) {
		subscribe(CHANGE, listener == null ? null : (final Object values) -> listener.accept((List<T>) values));
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public MultiSelect<T> borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public MultiSelect<T> borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public MultiSelect<T> background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public MultiSelect<T> transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public MultiSelect<T> border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public MultiSelect<T> cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public MultiSelect<T> padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public MultiSelect<T> padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public MultiSelect<T> padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public MultiSelect<T> margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public MultiSelect<T> margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public MultiSelect<T> margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public MultiSelect<T> onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public MultiSelect<T> onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public MultiSelect<T> id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public MultiSelect<T> tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public MultiSelect<T> tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public MultiSelect<T> shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public MultiSelect<T> visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public MultiSelect<T> grow() {
		super.grow();
		return this;
	}

	@Override
	public MultiSelect<T> grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public MultiSelect<T> stretch() {
		super.stretch();
		return this;
	}

	@Override
	public MultiSelect<T> stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public MultiSelect<T> align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public MultiSelect<T> minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public MultiSelect<T> minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public MultiSelect<T> minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public MultiSelect<T> maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public MultiSelect<T> maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public MultiSelect<T> maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public MultiSelect<T> width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public MultiSelect<T> height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public MultiSelect<T> widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public MultiSelect<T> heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public MultiSelect<T> clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public MultiSelect<T> clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public MultiSelect<T> focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public MultiSelect<T> tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public MultiSelect<T> style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public MultiSelect<T> disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public MultiSelect<T> cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
