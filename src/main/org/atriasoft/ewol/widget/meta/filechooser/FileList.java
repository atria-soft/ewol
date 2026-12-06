/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.filechooser;

import java.nio.file.Path;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

import org.atriasoft.esignal.Connection;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.CompositingIcons;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.compositing.IconAtlas;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.EventTime;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.internal.UiLoop;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.FocusCause;
import org.atriasoft.ewol.widget.ScrollableWidget;
import org.atriasoft.ewol.widget.meta.TypeAhead;
import org.atriasoft.ewol.widget.meta.filechooser.FileListModel.SortKey;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;

/**
 * The list of a folder in the file chooser: one row per entry with the icon of its kind, its
 * name, size and date; a header to sort on a column; hover and selection; an empty state.
 *
 * <p>The rows are drawn by the list itself (no widget per row) and only those on screen: a
 * folder of thousands of entries costs the rows shown. Everything is built when the list is
 * regenerated (a scroll, a change, the mouse over another row), never per frame; the mouse
 * moving over the rows rebuilds the hover layer alone.</p>
 *
 * <p>Keyboard: arrows, Page up/down, Home/End move the selection (Shift extends it when
 * multi-selection is on, Ctrl+A selects all), Enter activates, Backspace asks for the parent,
 * letters jump to a name (type-ahead).</p>
 *
 * <p>Theme style {@code FileList}: {@code background}, {@code text}, {@code text-muted},
 * {@code header-text}, {@code header-text-hover}, {@code header-line}, {@code hover},
 * {@code selected} (its {@code focused} state when the list has the focus), {@code row-height},
 * {@code header-height}, {@code border-radius} (of the hover and selection), {@code empty-icon} and
 * one color per kind of file: {@code icon-folder}, {@code icon-file}, {@code icon-image},
 * {@code icon-text}, {@code icon-code}, {@code icon-document}, {@code icon-archive},
 * {@code icon-audio}, {@code icon-video}.</p>
 */
public class FileList extends ScrollableWidget {
	/** The icons the list draws (one atlas). */
	public static final List<String> ICONS = List.of("folder", "file", "file-image", "file-text", "file-code",
			"file-document", "file-archive", "file-audio", "file-video", "arrow-drop-up", "arrow-drop-down");
	private static final List<String> BIG_ICONS = List.of("folder-open", "search-off", "lock");
	public static final int ICON_SIZE = 18;
	private static final int BIG_ICON_SIZE = 48;
	private static final float PAD_X = 12.0f;
	private static final float ICON_GAP = 10.0f;
	private static final float SIZE_COLUMN = 72.0f;
	private static final float DATE_COLUMN = 120.0f;
	private static final float MIN_NAME_WIDTH = 150.0f;
	private static final float COLUMN_GAP = 20.0f;
	/** The room between a highlighted row and the sides of the list. */
	private static final float ROW_INSET = 4.0f;
	private static final String ELLIPSIS = "…";
	/** How long the keyboard must stay still for the selection to be settled, in seconds. */
	public static final float SETTLE_DELAY = 0.15f;

	/** The user selected a file: the file. */
	public static final WidgetEvent<FileEntry> SELECT = WidgetEvent.of(FileList.class, "SELECT");
	/** The selection rested for a while: the file. */
	public static final WidgetEvent<FileEntry> SETTLE = WidgetEvent.of(FileList.class, "SETTLE");
	/** The user activated a file (double click, Enter): the file. */
	public static final WidgetEvent<FileEntry> ACTIVATE = WidgetEvent.of(FileList.class, "ACTIVATE");
	/** The user asked for the parent folder (Backspace). */
	public static final WidgetEvent<Void> PARENT = WidgetEvent.of(FileList.class, "PARENT");

	private final FileListModel model = new FileListModel();
	private String error = null;
	private boolean multiSelect = false;
	private final Set<Path> selection = new LinkedHashSet<>();
	/** The row of the keyboard (and of the last click), by its path so that it survives a sort. */
	private Path cursor = null;
	/** The start of a Shift range. */
	private Path anchor = null;
	private int hoverRow = -1;
	private SortKey hoverColumn = null;
	private final TypeAhead typeAhead = new TypeAhead();
	/** The time left before the selection of the keyboard settles, when it waits to. */
	private float settleWait = 0.0f;
	private boolean settlePending = false;
	private Connection settlePeriodic = null;

	// Drawing: rebuilt on regenerate only
	private final CompositingGC base = new CompositingGC();
	private final CompositingGC hoverLayer = new CompositingGC();
	private final CompositingIcons icons = new CompositingIcons();
	private final CompositingText text = new CompositingText();
	private final CompositingIcons bigIcons = new CompositingIcons();
	private final CompositingGC head = new CompositingGC();
	private final CompositingIcons headIcons = new CompositingIcons();
	private final CompositingText headText = new CompositingText();
	/** Something else than the hovered row changed since the last regenerate. */
	private boolean fullRedraw = true;
	private float drawnScroll = -1.0f;
	private float rowHeight = 30.0f;
	private float headerHeight = 30.0f;
	// Columns, from the last layout
	private float nameRight;
	/** The widths of the size and date columns: the default ones, or what the words of the language need. */
	private float sizeWidth = SIZE_COLUMN;
	private float dateWidth = DATE_COLUMN;
	/**
	 * What the widths were measured for: the texts (language) and the sizes of the fonts of the list and of its header.
	 */
	private int measuredRevision = -1;
	private float measuredTextSize = -1.0f;
	private float measuredHeadSize = -1.0f;
	private float measuredScale = -1.0f;
	private float sizeRight;
	private float dateLeft;
	private boolean showSize;
	private boolean showDate;

	public FileList() {
		setFocusable(true);
		setTabStop(true);
		setLimitScrolling(new Vector2f(1.0f, 1.0f));
		setScrollingSize(60.0f);
		setKeyboardRepeat(true);
	}

	// ========================================================================
	// Content
	// ========================================================================

	/**
	 * @return the model: entries shown, sort, filters (change them through the list)
	 */
	public FileListModel getModel() {
		return this.model;
	}

	/**
	 * Show a folder: its entries, or why it cannot be read. The selection and the scroll start
	 * over.
	 * @param listing the folder read
	 */
	public void setListing(final DirectoryListing listing) {
		this.model.setEntries(listing.entries());
		this.error = listing.error();
		this.selection.clear();
		this.cursor = null;
		this.anchor = null;
		this.hoverRow = -1;
		this.typeAhead.reset();
		stopSettle();
		this.scrollOrigin = Vector2f.ZERO;
		changed();
	}

	/**
	 * @return why the folder cannot be read, null when it was read
	 */
	public String getError() {
		return this.error;
	}

	public void setShowHidden(final boolean show) {
		this.model.setShowHidden(show);
		modelChanged();
	}

	public void setFoldersOnly(final boolean foldersOnly) {
		this.model.setFoldersOnly(foldersOnly);
		modelChanged();
	}

	/**
	 * Show the files alone (a list of files to pick, no folder). Clears the folders-only mode.
	 * @param filesOnly true to hide the folders
	 */
	public void setFilesOnly(final boolean filesOnly) {
		this.model.setFilesOnly(filesOnly);
		modelChanged();
	}

	public void setFilter(final FileTypeFilter filter) {
		this.model.setFilter(filter);
		modelChanged();
	}

	public void setQuery(final String query) {
		this.model.setQuery(query);
		modelChanged();
	}

	/**
	 * Sort on a column (as a click on its header).
	 * @param key the column
	 */
	public void toggleSort(final SortKey key) {
		this.model.toggleSort(key);
		modelChanged();
		ensureVisible(this.model.indexOf(this.cursor));
	}

	/**
	 * Allow selecting several entries (Ctrl+click, Shift+click, Shift+arrows, Ctrl+A).
	 * @param multiSelect true to allow it
	 */
	public void setMultiSelect(final boolean multiSelect) {
		this.multiSelect = multiSelect;
	}

	public boolean isMultiSelect() {
		return this.multiSelect;
	}

	// ========================================================================
	// Selection
	// ========================================================================

	/**
	 * @return the entry of the keyboard row (the last selected), null for none
	 */
	public FileEntry getCursorEntry() {
		final int index = this.model.indexOf(this.cursor);
		return index < 0 ? null : this.model.get(index);
	}

	/**
	 * @return the selected entries, in the order of the list
	 */
	public List<FileEntry> getSelection() {
		final List<FileEntry> out = new ArrayList<>();
		for (final FileEntry entry : this.model.visible()) {
			if (this.selection.contains(entry.path())) {
				out.add(entry);
			}
		}
		return out;
	}

	/**
	 * Select one entry alone and show it.
	 * @param path its path; null (or a path not shown) clears the selection
	 */
	public void select(final Path path) {
		final int index = this.model.indexOf(path);
		this.selection.clear();
		if (index < 0) {
			this.cursor = null;
			this.anchor = null;
		} else {
			this.cursor = path;
			this.anchor = path;
			this.selection.add(path);
			ensureVisible(index);
		}
		changed();
		emit(SELECT, getCursorEntry());
		settleNow();
	}

	private void selectRow(final int index, final boolean extend, final boolean toggle, final boolean keyboard) {
		if (index < 0 || index >= this.model.size()) {
			return;
		}
		final Path path = this.model.get(index).path();
		if (this.multiSelect && extend && this.anchor != null && this.model.indexOf(this.anchor) >= 0) {
			final int from = this.model.indexOf(this.anchor);
			this.selection.clear();
			for (int iii = Math.min(from, index); iii <= Math.max(from, index); iii++) {
				this.selection.add(this.model.get(iii).path());
			}
		} else if (this.multiSelect && toggle) {
			if (!this.selection.remove(path)) {
				this.selection.add(path);
			}
			this.anchor = path;
		} else {
			this.selection.clear();
			this.selection.add(path);
			this.anchor = path;
		}
		this.cursor = path;
		ensureVisible(index);
		changed();
		emit(SELECT, getCursorEntry());
		if (keyboard) {
			settleLater();
		} else {
			settleNow();
		}
	}

	/** The selection is final: tell it, and drop the wait of the keyboard. */
	private void settleNow() {
		stopSettle();
		emit(SETTLE, getCursorEntry());
	}

	/** The keyboard moved the selection: tell it once the keyboard is still. */
	private void settleLater() {
		this.settleWait = SETTLE_DELAY;
		this.settlePending = true;
		if (this.settlePeriodic == null) {
			this.settlePeriodic = UiLoop.FRAME.connect(this::onSettlePeriodic);
		}
	}

	private void stopSettle() {
		this.settlePending = false;
		if (this.settlePeriodic != null) {
			this.settlePeriodic.close();
			this.settlePeriodic = null;
		}
	}

	private void onSettlePeriodic(final EventTime event) {
		if (isDisposed() || !this.settlePending) {
			stopSettle();
			return;
		}
		settleTick(event.getTimeDeltaCallSecond());
	}

	/**
	 * Let time pass for the keyboard selection to settle.
	 * @param seconds the time since the last call
	 */
	protected void settleTick(final float seconds) {
		if (!this.settlePending) {
			return;
		}
		this.settleWait -= seconds;
		if (this.settleWait <= 0.0f) {
			settleNow();
		}
	}

	/**
	 * @return whether a selection of the keyboard waits to settle
	 */
	protected boolean isSettling() {
		return this.settlePending;
	}

	@Override
	protected void onDispose() {
		// the periodic call must not outlive the list
		stopSettle();
		super.onDispose();
	}

	private void selectAll() {
		this.selection.clear();
		for (final FileEntry entry : this.model.visible()) {
			this.selection.add(entry.path());
		}
		changed();
		emit(SELECT, getCursorEntry());
		settleNow();
	}

	/** The shown entries changed: keep the selection that is still shown. */
	private void modelChanged() {
		final FileEntry before = getCursorEntry();
		this.selection.removeIf(path -> !this.model.contains(path));
		if (!this.model.contains(this.cursor)) {
			this.cursor = null;
		}
		this.hoverRow = -1;
		clampScroll();
		changed();
		if (before != getCursorEntry()) {
			emit(SELECT, getCursorEntry());
			settleNow();
		}
	}

	private void changed() {
		this.fullRedraw = true;
		requestRedraw();
	}

	// ========================================================================
	// Geometry
	// ========================================================================

	/** The icons' size in pixels of the screen (whole pixels: an atlas of that size). */
	private static int iconSize() {
		return Math.round(px(ICON_SIZE));
	}

	private static int bigIconSize() {
		return Math.round(px(BIG_ICON_SIZE));
	}

	private float viewTop() {
		return this.size.y() - this.headerHeight;
	}

	private float contentHeight() {
		return this.headerHeight + this.model.size() * this.rowHeight + px(ROW_INSET);
	}

	private void clampScroll() {
		final float max = Math.max(0.0f, contentHeight() - this.size.y());
		final float value = Math.max(0.0f, Math.min(this.scrollOrigin.y(), max));
		this.scrollOrigin = new Vector2f(0.0f, value);
	}

	/**
	 * Scroll the least so that a row is fully shown.
	 * @param index the row, nothing done when negative
	 */
	private void ensureVisible(final int index) {
		if (index < 0) {
			return;
		}
		final float top = index * this.rowHeight;
		final float bottom = top + this.rowHeight;
		final float view = Math.max(this.rowHeight, viewTop());
		float scroll = this.scrollOrigin.y();
		if (top < scroll) {
			scroll = top;
		} else if (bottom > scroll + view) {
			scroll = bottom - view + px(ROW_INSET);
		}
		this.scrollOrigin = new Vector2f(0.0f, scroll);
		clampScroll();
	}

	/**
	 * @param yyy a height in the widget (0 at the bottom)
	 * @return the row there, -1 for none
	 */
	private int rowAt(final float yyy) {
		final float fromTop = viewTop() - yyy + this.scrollOrigin.y();
		if (yyy >= viewTop() || fromTop < 0) {
			return -1;
		}
		final int index = (int) (fromTop / this.rowHeight);
		return index < this.model.size() ? index : -1;
	}

	private SortKey columnAt(final float xxx) {
		if (this.showDate && xxx >= this.dateLeft - px(COLUMN_GAP) * 0.5f) {
			return SortKey.MODIFIED;
		}
		if (this.showSize && xxx >= this.nameRight) {
			return SortKey.SIZE;
		}
		return SortKey.NAME;
	}

	/**
	 * Measure the widest text of the size and date columns in the language of the user ("Aujourd'hui 09:41" is
	 * longer than "Today 09:41"): again when the texts or the fonts change.
	 */
	private void measureColumns() {
		final int revision = ETranslate.getRevision();
		final float textSize = this.text.getSize();
		final float headSize = this.headText.getSize();
		if (revision == this.measuredRevision && textSize == this.measuredTextSize && headSize == this.measuredHeadSize
				&& px(1.0f) == this.measuredScale) {
			return;
		}
		this.measuredRevision = revision;
		this.measuredTextSize = textSize;
		this.measuredHeadSize = headSize;
		this.measuredScale = px(1.0f);
		final float arrow = iconSize();
		final float headSizeWidth = this.headText.calculateSize(ETranslate.tr("ewol.filechooser.column.size")).x() + arrow;
		final float headDate = this.headText.calculateSize(ETranslate.tr("ewol.filechooser.column.modified")).x() + arrow;
		final float bytes = Math.max(this.text.calculateSize(ETranslate.tr("ewol.size.bytes", "0000")).x(),
				this.text.calculateSize(ETranslate.tr("ewol.size.mb", "000")).x());
		final float today = Math.max(this.text.calculateSize(ETranslate.tr("ewol.format.today", "00:00")).x(),
				this.text.calculateSize(ETranslate.tr("ewol.format.yesterday", "00:00")).x());
		this.sizeWidth = Math.max(px(SIZE_COLUMN), Math.max(headSizeWidth, bytes) + px(4.0f));
		this.dateWidth = Math.max(px(DATE_COLUMN), Math.max(headDate, today) + px(4.0f));
	}

	private void layoutColumns() {
		measureColumns();
		final boolean scrollable = contentHeight() > this.size.y();
		final float right = this.size.x() - px(PAD_X) - (scrollable ? px(SCROLLBAR_WIDTH) : 0.0f);
		final float nameLeft = px(PAD_X) + iconSize() + px(ICON_GAP);
		// the date goes first when the names lack room, then the size
		this.showDate = true;
		this.showSize = true;
		this.dateLeft = right - this.dateWidth;
		this.sizeRight = this.dateLeft - px(COLUMN_GAP);
		this.nameRight = this.sizeRight - this.sizeWidth;
		if (this.nameRight - nameLeft < px(MIN_NAME_WIDTH)) {
			this.showDate = false;
			this.sizeRight = right;
			this.nameRight = this.sizeRight - this.sizeWidth;
		}
		if (this.nameRight - nameLeft < px(MIN_NAME_WIDTH) || this.model.isFoldersOnly()) {
			// (a folder has no size to show)
			this.showSize = false;
			this.nameRight = right;
		}
	}

	private float rowsPerPage() {
		return Math.max(1.0f, (float) Math.floor(viewTop() / this.rowHeight) - 1.0f);
	}

	// ========================================================================
	// Events
	// ========================================================================

	@Override
	protected void measure() {
		this.minSize = new Vector2f(px(260.0f), px(160.0f));
	}

	@Override
	protected void onLayout() {
		super.onLayout();
		changed();
	}

	@Override
	protected void onThemeChange() {
		this.fullRedraw = true;
	}

	@Override
	protected void onGetFocus() {
		changed();
	}

	@Override
	protected void onLostFocus() {
		changed();
	}

	private void setHover(final int row, final SortKey column) {
		if (row == this.hoverRow && column == this.hoverColumn) {
			return;
		}
		final boolean headerChanged = column != this.hoverColumn;
		this.hoverRow = row;
		this.hoverColumn = column;
		if (headerChanged) {
			this.fullRedraw = true;
		}
		requestRedraw();
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		final Vector2f rel = relativePosition(event.pos());
		if (super.onEventInput(event)) {
			// the scrollbar or the wheel moved the rows
			this.fullRedraw = true;
			return true;
		}
		if (event.status() == KeyStatus.leave) {
			setHover(-1, null);
			return false;
		}
		final boolean inHeader = rel.y() >= viewTop();
		if (event.inputId() == 0) {
			if (inHeader) {
				setHover(-1, columnAt(rel.x()));
			} else {
				setHover(rowAt(rel.y()), null);
			}
			return false;
		}
		if (event.inputId() != 1) {
			return false;
		}
		if (event.status() == KeyStatus.down) {
			requestFocus(FocusCause.POINTER);
			if (inHeader) {
				toggleSort(columnAt(rel.x()));
				return true;
			}
			final int row = rowAt(rel.y());
			if (row < 0) {
				select(null);
				return true;
			}
			final KeySpecial special = event.specialKey();
			selectRow(row, special != null && special.getShift(), special != null && special.getCtrl(), false);
			return true;
		}
		if (event.status() == KeyStatus.pressDouble && !inHeader) {
			final int row = rowAt(rel.y());
			if (row >= 0) {
				emit(ACTIVATE, this.model.get(row));
			}
			return true;
		}
		return event.status() == KeyStatus.pressSingle || event.status() == KeyStatus.up;
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down) {
			return false;
		}
		final KeySpecial special = event.specialKey();
		final boolean shift = special != null && special.getShift();
		final boolean ctrl = special != null && special.getCtrl();
		final boolean alt = special != null && special.getAlt();
		final int count = this.model.size();
		final int current = this.model.indexOf(this.cursor);
		switch (event.type()) {
			case UP:
				moveTo(current < 0 ? count - 1 : current - 1, shift);
				return true;
			case DOWN:
				moveTo(current < 0 ? 0 : current + 1, shift);
				return true;
			case PAGE_UP:
				moveTo(Math.max(0, current - (int) rowsPerPage()), shift);
				return true;
			case PAGE_DOWN:
				moveTo(Math.min(count - 1, current + (int) rowsPerPage()), shift);
				return true;
			case START:
				moveTo(0, shift);
				return true;
			case END:
				moveTo(count - 1, shift);
				return true;
			case CHARACTER:
				break;
			default:
				return false;
		}
		final Character typed = event.getChar();
		if (typed == null) {
			return false;
		}
		final char value = typed;
		if (value == '\n' || value == '\r') {
			final FileEntry entry = getCursorEntry();
			if (entry != null) {
				settleNow();
				emit(ACTIVATE, entry);
			}
			return true;
		}
		if (value == 0x08) {
			emit(PARENT);
			return true;
		}
		if (ctrl && !alt && Character.toLowerCase(value) == 'a' && this.multiSelect) {
			selectAll();
			return true;
		}
		if (ctrl || alt || Character.isISOControl(value) || !Character.isDefined(value)) {
			return false;
		}
		if (value == ' ' && this.multiSelect && this.cursor != null) {
			selectRow(current, false, true, true);
			return true;
		}
		final TypeAhead.Query query = this.typeAhead.type(value, System.nanoTime());
		final int found = this.model.find(query.prefix(), query.next() ? current + 1 : Math.max(0, current));
		if (found >= 0) {
			selectRow(found, false, false, true);
		}
		return true;
	}

	private void moveTo(final int index, final boolean extend) {
		if (this.model.size() == 0) {
			return;
		}
		selectRow(Math.max(0, Math.min(this.model.size() - 1, index)), extend, false, true);
	}

	// ========================================================================
	// Drawing
	// ========================================================================

	private Color color(final Style style, final int state, final String key, final Color fallback) {
		return style.color(key, state, fallback);
	}

	@Override
	protected void onRegenerateDisplay() {
		if (!consumeRedraw()) {
			return;
		}
		final Style style = getStyle();
		final int state = getStyleState();
		if (!this.fullRedraw && this.drawnScroll == this.scrollOrigin.y()) {
			// the mouse moved to another row: the hover layer alone
			this.hoverLayer.clear();
			drawHover(style, state);
			this.hoverLayer.flush();
			return;
		}
		this.fullRedraw = false;
		this.rowHeight = px(style.number("row-height", state, 30.0f));
		this.headerHeight = px(style.number("header-height", state, this.rowHeight / px(1.0f)));
		this.icons.setAtlas(IconAtlas.get(iconSize(), ICONS));
		this.headIcons.setAtlas(this.icons.getAtlas());
		this.base.clear();
		this.hoverLayer.clear();
		this.icons.clear();
		this.text.clear();
		this.bigIcons.clear();
		this.head.clear();
		this.headIcons.clear();
		this.headText.clear();
		clampScroll();
		this.maxSize = new Vector2f(this.size.x(), contentHeight());
		layoutColumns();

		final Color background = color(style, state, "background", Color.WHITE);
		this.base.setColor(background);
		this.base.setPos(Vector2f.ZERO);
		this.base.rectangleWidth(this.size);

		final int count = this.model.size();
		if (count > 0) {
			drawRows(style, state);
		} else {
			drawEmptyState(style, state);
		}
		drawHover(style, state);
		drawHeader(style, state, background);

		// scrollbar
		super.onRegenerateDisplay();
		this.base.flush();
		this.hoverLayer.flush();
		this.icons.flush();
		this.text.flush();
		this.bigIcons.flush();
		this.head.flush();
		this.headIcons.flush();
		this.headText.flush();
		this.drawnScroll = this.scrollOrigin.y();
	}

	private float rowBottom(final int index) {
		return Math.round(viewTop() + this.scrollOrigin.y() - (index + 1) * this.rowHeight);
	}

	private void drawRows(final Style style, final int state) {
		final float scroll = this.scrollOrigin.y();
		final int first = Math.max(0, (int) Math.floor(scroll / this.rowHeight));
		final int last = Math.min(this.model.size() - 1, (int) Math.floor((scroll + viewTop()) / this.rowHeight));
		final Color selected = color(style, state, "selected", Color.BLUE);
		final Color textColor = color(style, state, "text", Color.BLACK);
		final Color mutedColor = color(style, state, "text-muted", Color.GRAY);
		final float radius = px(style.number("border-radius", state, 6.0f));
		final float one = px(1.0f);
		final float textHeight = this.text.calculateSize("Ay").y();
		final ZonedDateTime now = ZonedDateTime.now();
		final float nameLeft = px(PAD_X) + iconSize() + px(ICON_GAP);
		for (int index = first; index <= last; index++) {
			final FileEntry entry = this.model.get(index);
			final float bottom = rowBottom(index);
			if (this.selection.contains(entry.path())) {
				this.base.setColor(selected);
				this.base.setPos(new Vector2f(px(ROW_INSET), bottom + one));
				this.base.rectangleRadius(new Vector2f(this.size.x() - px(ROW_INSET), bottom + this.rowHeight - one), radius);
			}
			final float iconY = bottom + Math.round((this.rowHeight - iconSize()) * 0.5f);
			this.icons.print(entry.kind().icon(), new Vector2f(px(PAD_X), iconY),
					color(style, state, "icon-" + entry.kind().name().toLowerCase(Locale.ROOT), mutedColor));
			final float textY = bottom + Math.round((this.rowHeight - textHeight) * 0.5f);
			this.text.setColor(entry.hidden() ? mutedColor : textColor);
			this.text.setPos(new Vector2f(nameLeft, textY));
			this.text.print(fit(entry.name(), this.nameRight - nameLeft - px(8.0f)));
			this.text.setColor(mutedColor);
			if (this.showSize && !entry.directory()) {
				final String sizeText = FileFormat.size(entry.size());
				this.text.setPos(new Vector2f(Math.round(this.sizeRight - this.text.calculateSize(sizeText).x()), textY));
				this.text.print(sizeText);
			}
			if (this.showDate) {
				this.text.setPos(new Vector2f(this.dateLeft, textY));
				this.text.print(fit(FileFormat.date(entry.modified(), now), this.dateWidth));
			}
		}
	}

	private void drawHover(final Style style, final int state) {
		if (this.hoverRow < 0 || this.hoverRow >= this.model.size()) {
			return;
		}
		if (this.selection.contains(this.model.get(this.hoverRow).path())) {
			return;
		}
		final float bottom = rowBottom(this.hoverRow);
		final float top = Math.min(bottom + this.rowHeight - px(1.0f), viewTop());
		if (top <= bottom + px(1.0f)) {
			return;
		}
		this.hoverLayer.setColor(color(style, state, "hover", Color.NONE));
		this.hoverLayer.setPos(new Vector2f(px(ROW_INSET), bottom + px(1.0f)));
		this.hoverLayer.rectangleRadius(new Vector2f(this.size.x() - px(ROW_INSET), top), px(style.number("border-radius", state, 6.0f)));
	}

	private void drawHeader(final Style style, final int state, final Color background) {
		final float bottom = viewTop();
		// the header hides the rows scrolled under it
		this.head.setColor(background);
		this.head.setPos(new Vector2f(0, bottom));
		this.head.rectangleWidth(new Vector2f(this.size.x(), this.headerHeight));
		this.head.setColor(color(style, state, "header-line", Color.GRAY));
		this.head.setPos(new Vector2f(px(ROW_INSET), bottom));
		this.head.rectangleWidth(new Vector2f(this.size.x() - 2 * px(ROW_INSET), px(1.0f)));
		final float textY = bottom + Math.round((this.headerHeight - this.headText.calculateSize("Ay").y()) * 0.5f);
		final float arrowY = bottom + Math.round((this.headerHeight - iconSize()) * 0.5f);
		final Color normal = color(style, state, "header-text", Color.GRAY);
		final Color hovered = color(style, state, "header-text-hover", normal);
		final float nameLeft = px(PAD_X) + iconSize() + px(ICON_GAP);
		drawHeaderLabel(ETranslate.tr("ewol.filechooser.column.name"), SortKey.NAME, nameLeft, false, textY, arrowY, normal, hovered);
		if (this.showSize) {
			drawHeaderLabel(ETranslate.tr("ewol.filechooser.column.size"), SortKey.SIZE, this.sizeRight, true, textY, arrowY, normal, hovered);
		}
		if (this.showDate) {
			drawHeaderLabel(ETranslate.tr("ewol.filechooser.column.modified"), SortKey.MODIFIED, this.dateLeft, false, textY, arrowY, normal, hovered);
		}
	}

	private void drawHeaderLabel(final String label, final SortKey key, final float xxx, final boolean alignRight,
			final float textY, final float arrowY, final Color normal, final Color hovered) {
		final boolean sorted = this.model.getSortKey() == key;
		final Color color = key == this.hoverColumn || sorted ? hovered : normal;
		final float width = this.headText.calculateSize(label).x();
		final float arrow = sorted ? iconSize() : 0.0f;
		final float left = alignRight ? xxx - width - arrow : xxx;
		this.headText.setColor(color);
		this.headText.setPos(new Vector2f(Math.round(left), textY));
		this.headText.print(label);
		if (sorted) {
			this.headIcons.print(this.model.isAscending() ? "arrow-drop-up" : "arrow-drop-down",
					new Vector2f(left + width, arrowY), color);
		}
	}

	/** Why the list shows no row. */
	public enum EmptyReason {
		/** The folder cannot be read. */
		ERROR,
		/** The folder holds nothing. */
		FOLDER_EMPTY,
		/** The search text matches no name. */
		NO_MATCH,
		/** Only folders here, and the list shows files alone. */
		NO_FILE,
		/** Only files here, and the list shows folders alone. */
		NO_FOLDER,
		/** The type filter hides every file. */
		NO_FILE_OF_TYPE
	}

	/**
	 * @param model the list shown
	 * @param error why the folder cannot be read, null when it was read
	 * @return why the list shows no row (to call when it shows none)
	 */
	public static EmptyReason emptyReason(final FileListModel model, final String error) {
		if (error != null) {
			return EmptyReason.ERROR;
		}
		if (model.isFolderEmpty()) {
			return EmptyReason.FOLDER_EMPTY;
		}
		if (!model.getQuery().isEmpty()) {
			return EmptyReason.NO_MATCH;
		}
		if (model.isFilesOnly() && FileTypeFilter.ALL.equals(model.getFilter())) {
			return EmptyReason.NO_FILE;
		}
		if (model.isFoldersOnly()) {
			return EmptyReason.NO_FOLDER;
		}
		return EmptyReason.NO_FILE_OF_TYPE;
	}

	private void drawEmptyState(final Style style, final int state) {
		final String icon;
		final String title;
		final String detail;
		switch (emptyReason(this.model, this.error)) {
			case ERROR:
				icon = "lock";
				title = ETranslate.tr("ewol.filechooser.empty.error");
				detail = this.error;
				break;
			case FOLDER_EMPTY:
				icon = "folder-open";
				title = ETranslate.tr("ewol.filechooser.empty.folder");
				detail = "";
				break;
			case NO_MATCH:
				icon = "search-off";
				title = ETranslate.tr("ewol.filechooser.empty.noMatch", this.model.getQuery());
				detail = ETranslate.tr("ewol.filechooser.empty.noMatchDetail");
				break;
			case NO_FILE:
				icon = "folder-open";
				title = ETranslate.tr("ewol.filechooser.empty.noFile");
				detail = "";
				break;
			case NO_FOLDER:
				icon = "folder-open";
				title = ETranslate.tr("ewol.filechooser.empty.noFolder");
				detail = "";
				break;
			default:
				icon = "search-off";
				title = ETranslate.tr("ewol.filechooser.empty.noFileOfType");
				detail = ETranslate.tr("ewol.filechooser.empty.noFileOfTypeDetail");
				break;
		}
		this.bigIcons.setAtlas(IconAtlas.get(bigIconSize(), BIG_ICONS));
		final float textHeight = this.text.calculateSize("Ay").y();
		final float block = bigIconSize() + px(12.0f) + textHeight + (detail.isEmpty() ? 0 : px(6.0f) + textHeight);
		final float centerX = this.size.x() * 0.5f;
		float yyy = Math.round(viewTop() * 0.5f + block * 0.5f + px(12.0f));
		yyy -= bigIconSize();
		this.bigIcons.print(icon, new Vector2f(Math.round(centerX - bigIconSize() * 0.5f), yyy),
				color(style, state, "empty-icon", Color.GRAY));
		yyy -= px(12.0f) + textHeight;
		final String shownTitle = fit(title, this.size.x() - 2 * px(PAD_X));
		this.text.setColor(color(style, state, "text", Color.BLACK));
		this.text.setPos(new Vector2f(Math.round(centerX - this.text.calculateSize(shownTitle).x() * 0.5f), yyy));
		this.text.print(shownTitle);
		if (!detail.isEmpty()) {
			yyy -= px(6.0f) + textHeight;
			final String shownDetail = fit(detail, this.size.x() - 2 * px(PAD_X));
			this.text.setColor(color(style, state, "text-muted", Color.GRAY));
			this.text.setPos(new Vector2f(Math.round(centerX - this.text.calculateSize(shownDetail).x() * 0.5f), yyy));
			this.text.print(shownDetail);
		}
	}

	/**
	 * Cut a text that does not fit, with an ellipsis.
	 * @param value the text
	 * @param width the room, in pixels
	 * @return the text, cut when it is too wide
	 */
	private String fit(final String value, final float width) {
		if (this.text.calculateSize(value).x() <= width) {
			return value;
		}
		final float ellipsis = this.text.calculateSize(ELLIPSIS).x();
		int low = 0;
		int high = value.length();
		while (low < high) {
			final int middle = (low + high + 1) / 2;
			if (this.text.calculateSize(value.substring(0, middle)).x() + ellipsis <= width) {
				low = middle;
			} else {
				high = middle - 1;
			}
		}
		return value.substring(0, low).stripTrailing() + ELLIPSIS;
	}

	@Override
	protected void onDraw() {
		this.base.draw();
		this.hoverLayer.draw();
		this.icons.draw();
		this.text.draw();
		this.bigIcons.draw();
		this.head.draw();
		this.headIcons.draw();
		this.headText.draw();
		super.onDraw();
	}

	/**
	 * Add a listener of {@link #SELECT}, called for each file the user selects. It lives as long as the widget, with
	 * nothing to keep; {@code subscribe(SELECT, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public FileList onSelect(final Consumer<FileEntry> listener) {
		subscribe(SELECT, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #SETTLE}, called for each selection that rests. It lives as long as the widget, with
	 * nothing to keep; {@code subscribe(SETTLE, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public FileList onSettle(final Consumer<FileEntry> listener) {
		subscribe(SETTLE, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #ACTIVATE}, called for each file the user activates. It lives as long as the widget,
	 * with nothing to keep; {@code subscribe(ACTIVATE, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public FileList onActivate(final Consumer<FileEntry> listener) {
		subscribe(ACTIVATE, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #PARENT}, called for each request of the parent folder. It lives as long as the widget,
	 * with nothing to keep; {@code subscribe(PARENT, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public FileList onParent(final Runnable listener) {
		subscribe(PARENT, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public FileList onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public FileList onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public FileList id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public FileList tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public FileList tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public FileList shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public FileList visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public FileList grow() {
		super.grow();
		return this;
	}

	@Override
	public FileList grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public FileList stretch() {
		super.stretch();
		return this;
	}

	@Override
	public FileList stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public FileList align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public FileList minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public FileList minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public FileList minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public FileList maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public FileList maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public FileList maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public FileList width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public FileList height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public FileList widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public FileList heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public FileList clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public FileList clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public FileList focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public FileList tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public FileList style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public FileList disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public FileList cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
