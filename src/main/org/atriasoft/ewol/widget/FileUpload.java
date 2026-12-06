/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.meta.FileChooser;
import org.atriasoft.ewol.widget.meta.filechooser.FileFormat;
import org.atriasoft.ewol.widget.meta.filechooser.FileTypeFilter;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A zone to give files to an application: a frame with an icon, "Drop files here or" and a Browse button that opens
 * the {@link FileChooser}, and under it the files chosen (name, size, a remove button, and a progress bar when the
 * application reports one with {@link #setProgress(Path, float)}).
 *
 * <p>Files come from a drop of the file manager (a {@link DropTarget} of {@link DragPayload#FILES} on the zone) or from
 * the chooser. They are checked against the options: {@link #accept(String...)} (extensions {@code ".png"} or
 * {@code "*.png"}, or types {@code "image/*"}, {@code "image/png"}), {@link #maxSize(long)}, {@link #maxFiles(int)} and
 * {@link #multiple(boolean)}. A file that fails is not added: it is listed under the zone with its reason
 * ({@link Rejection}) until the next try. While a drag hovers the zone only its kind is known: the zone shows the
 * {@code drop-ok} state for files and {@code drop-refused} for anything else, and the check of each file is made at the
 * drop.</p>
 *
 * <p>The zone is a tab stop: Enter and Space open the chooser. Events are for the user's actions only
 * ({@link #onFilesAdded}, {@link #onFileRemoved}, {@link #onRejected}); {@link #setFiles}, {@link #clear} and
 * {@link #removeFile} are silent.</p>
 *
 * <pre>{@code
 * FileUpload.create().accept(".png", ".jpg").maxSize(5_000_000).maxFiles(3).onFilesAdded(files -> send(files));
 * }</pre>
 *
 * <p>Style: {@code FileUpload} ({@code gap}), {@code FileUpload.zone} (states {@code hover}, {@code focused},
 * {@code drop-ok}, {@code drop-refused}, {@code disabled}), {@code FileUpload.row}, {@code FileUpload.remove}.</p>
 */
public final class FileUpload extends AbstractBox {
	private static final Logger LOGGER = LoggerFactory.getLogger(FileUpload.class);
	/** The longest name of a file shown whole: a longer one is shortened, so that it never widens the widget. */
	private static final int NAME_LENGTH_MAX = 32;

	/** Why a file was refused. */
	public enum Reason {
		/** The type of the file is not one of the accepted ones (or it is not a file). */
		TYPE,
		/** The file is larger than {@link FileUpload#getMaxSize()}. */
		SIZE,
		/** There are too many files ({@link FileUpload#getMaxFiles()}, or one in single mode). */
		COUNT
	}

	/**
	 * A file that was refused.
	 * @param path the file
	 * @param reason why
	 * @param message the sentence shown for it, in the language of the application
	 */
	public record Rejection(Path path, Reason reason, String message) {}

	/** The id of the drop zone, to find it in a tree ({@code findById}) or to drive it in a test. */
	public static final String ZONE_ID = "file-upload-zone";

	/** The user added files (a drop, the chooser): the files that were accepted. */
	public static final WidgetEvent<List<Path>> FILES_ADDED = WidgetEvent.of(FileUpload.class, "FILES_ADDED");
	/** The user removed a file from the list: the file. */
	public static final WidgetEvent<Path> FILE_REMOVED = WidgetEvent.of(FileUpload.class, "FILE_REMOVED");
	/** Files of a drop or of the chooser were refused: each with its reason. */
	public static final WidgetEvent<List<Rejection>> REJECTED = WidgetEvent.of(FileUpload.class, "REJECTED");

	/** The extension of the common files and their type, to read an accepted type ("image/*") and to filter the chooser. */
	private static final Map<String, String> MIME_OF_EXTENSION = new LinkedHashMap<>();

	static {
		final String[][] table = { { "png", "image/png" }, { "jpg", "image/jpeg" }, { "jpeg", "image/jpeg" },
				{ "gif", "image/gif" }, { "webp", "image/webp" }, { "bmp", "image/bmp" }, { "svg", "image/svg+xml" },
				{ "tif", "image/tiff" }, { "tiff", "image/tiff" }, { "pdf", "application/pdf" },
				{ "txt", "text/plain" }, { "md", "text/markdown" }, { "csv", "text/csv" }, { "html", "text/html" },
				{ "json", "application/json" }, { "xml", "application/xml" }, { "zip", "application/zip" },
				{ "gz", "application/gzip" }, { "mp3", "audio/mpeg" }, { "wav", "audio/wav" }, { "ogg", "audio/ogg" },
				{ "flac", "audio/flac" }, { "mp4", "video/mp4" }, { "webm", "video/webm" },
				{ "mkv", "video/x-matroska" } };
		for (final String[] row : table) {
			MIME_OF_EXTENSION.put(row[0], row[1]);
		}
	}

	private final Column main = Column.create();
	private final Zone zone;
	private final Label dropLabel;
	private final Label hintLabel;
	private final Button browseButton;
	private final Column rows = Column.create();
	private final Column rejects = Column.create();
	private final List<Path> files = new ArrayList<>();
	private final Map<Path, Long> sizes = new HashMap<>();
	private final Map<Path, Float> progress = new HashMap<>();
	/** The widgets of each row of the list: a change of one file touches its row only (the focus stays on the others). */
	private final Map<Path, RowParts> rowParts = new HashMap<>();
	private final List<Rejection> rejections = new ArrayList<>();
	/** The revision of the translations the hint, the refusals and the rows were written with. */
	private int textRevision = -1;
	/** The width, in pixels of the screen, the refusals wrap on at the last measure. */
	private float wrappedAt = 0.0f;
	private boolean propertyMultiple = true;
	private List<String> propertyAccept = List.of();
	private long propertyMaxSize = 0L;
	private int propertyMaxFiles = 0;

	// ========================================================================
	// The zone: the frame that takes the drops and the keys
	// ========================================================================

	/** The widgets of a row of the list. */
	private static final class RowParts {
		final Box card;
		/** The line, then the progress bar when there is one. */
		final Column inner;
		final Button remove;
		ProgressBar bar = null;

		RowParts(final Box card, final Column inner, final Button remove) {
			this.card = card;
			this.inner = inner;
			this.remove = remove;
		}
	}

	/** The frame of the drop: a click or Enter or Space opens the chooser, a drop adds the files. */
	private final class Zone extends Box {
		/** The press began on the zone itself (not on its button): the click that ends it opens the chooser. */
		private boolean armed = false;

		Zone() {
			setStyleName("FileUpload.zone");
			setId(ZONE_ID);
			setFocusable(true);
			setTabStop(true);
		}

		@Override
		protected boolean hidesFocusRingOnPointer() {
			return true;
		}

		@Override
		protected Widget getWidgetAtPos(final Vector2f pos) {
			if (!isVisible()) {
				return null;
			}
			// the gaps between the icon, the text and the button belong to the zone: they take a drop and a click
			final Widget inside = super.getWidgetAtPos(pos);
			return inside != null ? inside : this;
		}

		/** Whether a position is on the Browse button: the widget hit is a part of it (its label), not the button. */
		private boolean onBrowseButton(final Vector2f pos) {
			for (Widget up = getWidgetAtPos(pos); up != null && up != this; up = up.getParentWidget()) {
				if (up == FileUpload.this.browseButton) {
					return true;
				}
			}
			return false;
		}

		@Override
		protected boolean onEventEntry(final EventEntry event) {
			// the keys of the button in the zone pass through here first: only the focus of the zone itself browses
			if (!isFocused() || isDisabled() || event.status() != KeyStatus.down) {
				return false;
			}
			if (event.isEnter() || event.type() == KeyKeyboard.CHARACTER && event.getChar() != null && event.getChar() == ' ') {
				FileUpload.this.browse();
				return true;
			}
			return false;
		}

		@Override
		protected boolean onEventInput(final EventInput event) {
			if (event.inputId() != 1 || isDisabled()) {
				return false;
			}
			if (event.status() == KeyStatus.down) {
				// the Browse button handles its own presses
				this.armed = isInside(relativePosition(event.pos())) && !onBrowseButton(event.pos());
				if (this.armed) {
					requestFocus(FocusCause.POINTER);
				}
				return this.armed;
			}
			if (event.status() == KeyStatus.up || event.status() == KeyStatus.upAfter) {
				final boolean click = this.armed && isInside(relativePosition(event.pos()));
				this.armed = false;
				if (click && event.status() == KeyStatus.up) {
					FileUpload.this.browse();
				}
				return click;
			}
			if (event.status() == KeyStatus.abort) {
				this.armed = false;
			}
			return false;
		}
	}

	// ========================================================================
	// Construction
	// ========================================================================

	/** An upload zone that takes any number of files of any type: set the options, then listen. */
	public FileUpload() {
		final Icon icon = Icon.create("upload");
		icon.setIconSize(32);
		this.dropLabel = Label.create("_T{ewol.fileupload.drop}");
		this.browseButton = Button.create("_T{ewol.fileupload.browse}");
		this.browseButton.setTabStop(false);
		this.browseButton.onClick(this::browse);
		this.hintLabel = Label.muted("");
		this.hintLabel.setVisible(false);
		final Row line = Row.of(this.dropLabel, this.browseButton).gap(8);
		line.setAlign(Alignment.CENTER);
		icon.setAlign(Alignment.CENTER);
		this.hintLabel.setAlign(Alignment.CENTER);
		final Column inside = Column.of(icon, line, this.hintLabel).gap(8);
		this.zone = new Zone();
		this.zone.setStretch(true);
		this.zone.setContent(inside);
		DropTarget.of(this.zone, DragPayload.FILES).accept(payload -> !this.zone.isDisabled())
				.onDrop(drop -> addByUser(drop.payload().files()));
		this.main.add(this.zone, this.rows, this.rejects);
		setPart(this.main);
		this.propertyStretch = true;
		this.textRevision = ETranslate.getRevision();
	}

	/**
	 * A new upload zone.
	 * @return the widget
	 */
	public static FileUpload create() {
		return new FileUpload();
	}

	@Override
	protected void measure() {
		// the room between the zone, the list and the refused files comes from the theme
		final float gap = getStyle().number("gap", StyleState.NORMAL, 8.0f);
		this.main.setGap(gap);
		this.rows.setGap(gap / 2.0f);
		this.rejects.setGap(gap / 2.0f);
		if (this.textRevision != ETranslate.getRevision()) {
			// a new language: the texts written by the code (hint, refusals) are written again
			refreshTexts();
		}
		super.measure();
		// the refusals wrap on the width of the zone: a long sentence never widens the widget
		final float zoneWidth = this.zone.getMeasuredMinSize().x();
		if (zoneWidth > 0.0f && Math.abs(zoneWidth - this.wrappedAt) > 0.5f) {
			this.wrappedAt = zoneWidth;
			for (final Widget child : this.rejects.getChildren()) {
				if (child instanceof final Label label) {
					label.setWrapWidth(zoneWidth);
				}
			}
			super.measure();
		}
	}

	/** The hint and the refusals again, in the language now active. */
	private void refreshTexts() {
		this.textRevision = ETranslate.getRevision();
		updateHint();
		for (int index = 0; index < this.rejections.size(); index++) {
			final Rejection old = this.rejections.get(index);
			this.rejections.set(index, new Rejection(old.path(), old.reason(), messageOf(old.reason(), old.path())));
		}
		rebuildRejects();
	}

	// ========================================================================
	// Options
	// ========================================================================

	/**
	 * Whether several files can be kept.
	 * @return true by default; false to keep one file, a new one replacing it
	 */
	public boolean isMultiple() {
		return this.propertyMultiple;
	}

	/**
	 * Allow several files, or one only (a new file replaces the one chosen; the others of the same drop are refused
	 * with {@link Reason#COUNT}). Going to one file with several kept keeps the first one and drops the others without
	 * a word: like any setter, it emits nothing ({@link #FILE_REMOVED} is for the user's own removals and for a file
	 * replaced by a drop); read {@link #getFiles()} afterwards.
	 * @param multiple true for several
	 */
	public void setMultiple(final boolean multiple) {
		if (this.propertyMultiple == multiple) {
			return;
		}
		this.propertyMultiple = multiple;
		this.dropLabel.setText(multiple ? "_T{ewol.fileupload.drop}" : "_T{ewol.fileupload.drop.single}");
		updateHint();
		if (!multiple && this.files.size() > 1) {
			final List<Path> dropped = new ArrayList<>(this.files.subList(1, this.files.size()));
			for (final Path path : dropped) {
				removeFile(path);
			}
		}
	}

	/**
	 * Allow several files, or one only.
	 * @param multiple true for several
	 * @return this widget for chaining
	 */
	public FileUpload multiple(final boolean multiple) {
		setMultiple(multiple);
		return this;
	}

	/**
	 * The types of file accepted.
	 * @return the entries as given ({@code ".png"}, {@code "*.png"}, {@code "image/*"}, {@code "image/png"}), empty for
	 *         every type
	 */
	public List<String> getAccept() {
		return this.propertyAccept;
	}

	/**
	 * Accept some types of file only: extensions ({@code ".png"} or {@code "*.png"}, in any case) and types
	 * ({@code "image/png"}, {@code "image/*"}: the type is read from the extension, then from the system). A file of
	 * another type is refused with {@link Reason#TYPE}. The chooser shows only these files.
	 * @param patterns the entries, none for every type
	 */
	public void setAccept(final List<String> patterns) {
		final List<String> clean = new ArrayList<>();
		if (patterns != null) {
			for (final String pattern : patterns) {
				if (pattern != null && !pattern.isBlank()) {
					clean.add(pattern.trim());
				}
			}
		}
		this.propertyAccept = List.copyOf(clean);
		updateHint();
	}

	/**
	 * Accept some types of file only (see {@link #setAccept(List)}).
	 * @param patterns the entries, none for every type
	 * @return this widget for chaining
	 */
	public FileUpload accept(final String... patterns) {
		setAccept(patterns == null ? List.of() : List.of(patterns));
		return this;
	}

	/**
	 * The largest file accepted.
	 * @return the size in bytes, 0 for no limit
	 */
	public long getMaxSize() {
		return this.propertyMaxSize;
	}

	/**
	 * Refuse the files larger than a size ({@link Reason#SIZE}).
	 * @param bytes the largest size in bytes, 0 or less for no limit
	 */
	public void setMaxSize(final long bytes) {
		this.propertyMaxSize = Math.max(0L, bytes);
		updateHint();
	}

	/**
	 * Refuse the files larger than a size ({@link Reason#SIZE}).
	 * @param bytes the largest size in bytes, 0 or less for no limit
	 * @return this widget for chaining
	 */
	public FileUpload maxSize(final long bytes) {
		setMaxSize(bytes);
		return this;
	}

	/**
	 * The most files kept.
	 * @return the count, 0 for no limit
	 */
	public int getMaxFiles() {
		return this.propertyMaxFiles;
	}

	/**
	 * Keep at most some files; the others are refused ({@link Reason#COUNT}).
	 * @param count the most files, 0 or less for no limit
	 */
	public void setMaxFiles(final int count) {
		this.propertyMaxFiles = Math.max(0, count);
		updateHint();
	}

	/**
	 * Keep at most some files (see {@link #setMaxFiles(int)}).
	 * @param count the most files, 0 or less for no limit
	 * @return this widget for chaining
	 */
	public FileUpload maxFiles(final int count) {
		setMaxFiles(count);
		return this;
	}

	// ========================================================================
	// Files
	// ========================================================================

	/**
	 * The files kept.
	 * @return a copy of the list, in the order they were added
	 */
	public List<Path> getFiles() {
		return List.copyOf(this.files);
	}

	/**
	 * Replace the files kept, from the code: nothing is checked and no event is emitted.
	 * @param paths the files
	 */
	public void setFiles(final Collection<Path> paths) {
		this.files.clear();
		this.sizes.clear();
		this.progress.clear();
		if (paths != null) {
			final Set<Path> unique = new LinkedHashSet<>(paths);
			this.files.addAll(unique);
		}
		this.rejections.clear();
		rebuildRows();
		rebuildRejects();
	}

	/**
	 * Replace the files kept, from the code (see {@link #setFiles(Collection)}).
	 * @param paths the files
	 * @return this widget for chaining
	 */
	public FileUpload files(final Collection<Path> paths) {
		setFiles(paths);
		return this;
	}

	/** Empty the list and the refused files, from the code: no event is emitted. */
	public void clear() {
		setFiles(List.of());
	}

	/**
	 * Take a file out of the list, from the code: no event is emitted.
	 * @param path the file
	 * @return true when it was in the list
	 */
	public boolean removeFile(final Path path) {
		if (!this.files.remove(path)) {
			return false;
		}
		this.sizes.remove(path);
		this.progress.remove(path);
		final RowParts row = this.rowParts.remove(path);
		if (row != null) {
			this.rows.remove(row.card);
		}
		requestLayout();
		requestRedraw();
		return true;
	}

	/**
	 * The files refused by the last try.
	 * @return a copy of the list, empty when the last try had none or the list was cleared
	 */
	public List<Rejection> getRejections() {
		return List.copyOf(this.rejections);
	}

	/**
	 * Show the progress of a file (a transfer the application makes): a bar under its name. The widget does not move
	 * it by itself.
	 * @param path a file of the list (another one is ignored)
	 * @param fraction the part done, from 0 to 1; a negative value hides the bar
	 */
	public void setProgress(final Path path, final float fraction) {
		if (!this.files.contains(path)) {
			return;
		}
		final RowParts row = this.rowParts.get(path);
		if (fraction < 0.0f) {
			this.progress.remove(path);
			if (row != null && row.bar != null) {
				// only the bar of this row goes: the other rows keep their widgets, and the focus on them
				row.inner.remove(row.bar);
				row.bar = null;
				requestLayout();
				requestRedraw();
			}
			return;
		}
		final float value = Math.min(1.0f, fraction);
		this.progress.put(path, value);
		if (row == null) {
			return;
		}
		if (row.bar != null) {
			row.bar.setProgress(value);
		} else {
			addBar(row, value);
		}
	}

	private void addBar(final RowParts row, final float value) {
		final ProgressBar bar = ProgressBar.create();
		bar.setProgress(value);
		row.bar = bar;
		row.inner.add(bar);
		requestLayout();
		requestRedraw();
	}

	/**
	 * The progress shown for a file.
	 * @param path the file
	 * @return the part done from 0 to 1, a negative value when no bar is shown
	 */
	public float getProgress(final Path path) {
		final Float value = this.progress.get(path);
		return value == null ? -1.0f : value;
	}

	// ========================================================================
	// Events
	// ========================================================================

	/**
	 * Add a listener of {@link #FILES_ADDED}: the files the user added and that were accepted (not for
	 * {@link #setFiles}).
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public FileUpload onFilesAdded(final Consumer<List<Path>> listener) {
		subscribe(FILES_ADDED, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #FILE_REMOVED}: the file the user took out of the list with its button (not for
	 * {@link #removeFile} or {@link #clear}; a file replaced in single mode is reported too).
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public FileUpload onFileRemoved(final Consumer<Path> listener) {
		subscribe(FILE_REMOVED, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #REJECTED}: the files refused by a drop or by the chooser, with their reasons.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public FileUpload onRejected(final Consumer<List<Rejection>> listener) {
		subscribe(REJECTED, listener);
		return this;
	}

	// ========================================================================
	// The chooser and the checks
	// ========================================================================

	/** Open the file chooser, as the Browse button does: the files confirmed are checked and added. */
	public void browse() {
		if (isDisabled()) {
			return;
		}
		final FileChooser chooser = FileChooser.open().multiSelect(this.propertyMultiple);
		final List<String> patterns = chooserPatterns();
		if (!patterns.isEmpty()) {
			chooser.filter(FileTypeFilter.of("_T{ewol.fileupload.filter}", patterns.toArray(new String[0])));
		}
		chooser.onConfirmAll(paths -> {
			try {
				addByUser(paths);
			} catch (final Throwable error) {
				LOGGER.error("The files of the chooser could not be added", error);
			}
		});
		chooser.show();
	}

	/**
	 * The glob patterns the chooser filters with: the extensions asked for, and those of the types asked for. Empty
	 * (no filter: the chooser hides nothing) when a type is not covered by the table of extensions: {@link #accept}
	 * would let files of it in, and a filter would hide them from the chooser.
	 */
	private List<String> chooserPatterns() {
		final Set<String> out = new LinkedHashSet<>();
		for (final String entry : this.propertyAccept) {
			final String low = entry.toLowerCase(Locale.ROOT);
			if (low.equals("*/*")) {
				return List.of();
			}
			if (low.contains("/")) {
				boolean covered = false;
				for (final Map.Entry<String, String> known : MIME_OF_EXTENSION.entrySet()) {
					if (mimeMatches(low, known.getValue())) {
						out.add("*." + known.getKey());
						covered = true;
					}
				}
				if (!covered) {
					return List.of();
				}
			} else {
				out.add("*" + extensionOf(low));
			}
		}
		return new ArrayList<>(out);
	}

	/** An accepted entry as an extension with its dot: ".png" for "png", "*.png" and ".png". */
	private static String extensionOf(final String entry) {
		String out = entry.startsWith("*") ? entry.substring(1) : entry;
		if (!out.startsWith(".")) {
			out = "." + out;
		}
		return out;
	}

	private static boolean mimeMatches(final String wanted, final String mime) {
		if (wanted.equals("*/*")) {
			return true;
		}
		if (mime == null) {
			return false;
		}
		if (wanted.endsWith("/*")) {
			return mime.startsWith(wanted.substring(0, wanted.length() - 1));
		}
		return mime.equals(wanted);
	}

	private static String mimeOf(final Path path, final String lowerName) {
		final int dot = lowerName.lastIndexOf('.');
		if (dot >= 0) {
			final String known = MIME_OF_EXTENSION.get(lowerName.substring(dot + 1));
			if (known != null) {
				return known;
			}
		}
		try {
			return Files.probeContentType(path);
		} catch (final IOException | SecurityException error) {
			return null;
		}
	}

	private boolean typeAccepted(final Path path) {
		if (this.propertyAccept.isEmpty()) {
			return true;
		}
		final Path fileName = path.getFileName();
		final String name = (fileName == null ? path.toString() : fileName.toString()).toLowerCase(Locale.ROOT);
		for (final String entry : this.propertyAccept) {
			final String low = entry.toLowerCase(Locale.ROOT);
			if (low.contains("/")) {
				if (mimeMatches(low, mimeOf(path, name))) {
					return true;
				}
			} else if (name.endsWith(extensionOf(low))) {
				return true;
			}
		}
		return false;
	}

	private static String nameOf(final Path path) {
		final Path fileName = path.getFileName();
		return fileName == null ? path.toString() : fileName.toString();
	}

	/** The files of a drop or of the chooser: checked one by one, the accepted ones added, the others listed. */
	private void addByUser(final List<Path> candidates) {
		if (candidates == null || candidates.isEmpty() || isDisabled()) {
			return;
		}
		final int limit = this.propertyMultiple ? this.propertyMaxFiles : 1;
		final List<Path> accepted = new ArrayList<>();
		final List<Rejection> refused = new ArrayList<>();
		final Map<Path, Long> newSizes = new HashMap<>();
		for (final Path path : candidates) {
			// a file already kept is not picked again, in single mode too (nothing changes: its progress stays)
			if (path == null || this.files.contains(path) || accepted.contains(path)) {
				continue;
			}
			if (!Files.isRegularFile(path) || !typeAccepted(path)) {
				refused.add(new Rejection(path, Reason.TYPE, messageOf(Reason.TYPE, path)));
				continue;
			}
			long size = 0L;
			try {
				size = Files.size(path);
			} catch (final IOException error) {
				LOGGER.debug("The size of {} is unknown", path, error);
			}
			if (this.propertyMaxSize > 0L && size > this.propertyMaxSize) {
				refused.add(new Rejection(path, Reason.SIZE, messageOf(Reason.SIZE, path)));
				continue;
			}
			// in single mode the new file replaces the old one: the room is the limit, not what is kept
			final int kept = this.propertyMultiple ? this.files.size() : 0;
			if (limit > 0 && kept + accepted.size() >= limit) {
				refused.add(new Rejection(path, Reason.COUNT, messageOf(Reason.COUNT, path)));
				continue;
			}
			accepted.add(path);
			newSizes.put(path, size);
		}
		if (accepted.isEmpty() && refused.isEmpty()) {
			return;
		}
		final List<Path> replaced = new ArrayList<>();
		if (!this.propertyMultiple && !accepted.isEmpty()) {
			replaced.addAll(this.files);
			for (final Path old : replaced) {
				removeFile(old);
			}
		}
		this.files.addAll(accepted);
		this.sizes.putAll(newSizes);
		for (final Path path : accepted) {
			addRow(path);
		}
		this.rejections.clear();
		this.rejections.addAll(refused);
		rebuildRejects();
		requestLayout();
		requestRedraw();
		for (final Path old : replaced) {
			emit(FILE_REMOVED, old);
		}
		if (!accepted.isEmpty()) {
			emit(FILES_ADDED, List.copyOf(accepted));
		}
		if (!refused.isEmpty()) {
			emit(REJECTED, List.copyOf(refused));
		}
	}

	/** The sentence of a refusal, in the language now active. */
	private String messageOf(final Reason reason, final Path path) {
		final String name = elide(nameOf(path));
		return switch (reason) {
		case TYPE -> ETranslate.tr("ewol.fileupload.reject.type", name);
		case SIZE -> ETranslate.tr("ewol.fileupload.reject.size", name, FileFormat.size(this.propertyMaxSize));
		case COUNT -> ETranslate.tr("ewol.fileupload.reject.count", name, this.propertyMultiple ? this.propertyMaxFiles : 1);
		};
	}

	/** A name no longer than {@link #NAME_LENGTH_MAX} characters: its end (with the extension) is kept, the middle is dots. */
	private static String elide(final String name) {
		if (name.length() <= NAME_LENGTH_MAX) {
			return name;
		}
		final int tail = NAME_LENGTH_MAX / 3;
		return name.substring(0, NAME_LENGTH_MAX - tail - 3) + "..." + name.substring(name.length() - tail);
	}

	private void removeByUser(final Path path) {
		final boolean focusInside = hasFocusInside();
		// the remove button of the next row (else of the one before), where the focus goes if it was in this row
		Widget next = null;
		final int index = this.files.indexOf(path);
		if (index >= 0) {
			if (index + 1 < this.files.size()) {
				next = this.rowParts.get(this.files.get(index + 1)).remove;
			} else if (index > 0) {
				next = this.rowParts.get(this.files.get(index - 1)).remove;
			}
		}
		if (!removeFile(path)) {
			return;
		}
		if (focusInside) {
			// the button that was pressed is gone: the focus goes to the next remove button, else to the zone, where
			// Tab goes on from
			(next != null ? next : this.zone).requestFocus(FocusCause.OTHER);
		}
		emit(FILE_REMOVED, path);
	}

	private boolean hasFocusInside() {
		final Widget focused = getWidgetManager().focusGet();
		for (Widget up = focused; up != null; up = up.getParentWidget()) {
			if (up == this) {
				return true;
			}
		}
		return false;
	}

	// ========================================================================
	// The list
	// ========================================================================

	/** The line under the text of the zone: what is accepted, how large, how many. */
	private void updateHint() {
		final List<String> parts = new ArrayList<>();
		if (!this.propertyAccept.isEmpty()) {
			parts.add(ETranslate.tr("ewol.fileupload.hint.types", String.join(", ", this.propertyAccept)));
		}
		if (this.propertyMaxSize > 0L) {
			parts.add(ETranslate.tr("ewol.fileupload.hint.size", FileFormat.size(this.propertyMaxSize)));
		}
		final int limit = this.propertyMultiple ? this.propertyMaxFiles : 1;
		if (this.propertyMultiple && limit > 0) {
			parts.add(ETranslate.tr("ewol.fileupload.hint.count", limit));
		}
		this.hintLabel.setAutoTranslate(false);
		this.hintLabel.setText(String.join(" - ", parts));
		this.hintLabel.setVisible(!parts.isEmpty());
		requestLayout();
	}

	private long sizeOf(final Path path) {
		return this.sizes.computeIfAbsent(path, key -> {
			try {
				return Files.size(key);
			} catch (final IOException error) {
				return -1L;
			}
		});
	}

	private RowParts buildRow(final Path path) {
		final Box card = new Box();
		card.setStyleName("FileUpload.row");
		final float gap = card.getStyle().number("gap", StyleState.NORMAL, 8.0f);
		final String name = nameOf(path);
		final Icon icon = Icon.create("file-document");
		icon.setIconSize(16);
		// a long name is shortened (the whole name is in the tooltip): it never widens the widget
		final Label nameLabel = Label.create(elide(name)).grow().align(Alignment.LEFT);
		nameLabel.setAutoTranslate(false);
		if (!elide(name).equals(name)) {
			nameLabel.setTooltip(name);
		}
		final Row line = Row.create().gap(gap);
		line.add(icon, nameLabel);
		final long size = sizeOf(path);
		if (size >= 0L) {
			final Label sizeLabel = Label.muted(FileFormat.size(size));
			sizeLabel.setAutoTranslate(false);
			line.add(sizeLabel);
		}
		final Icon removeIcon = Icon.create("close");
		removeIcon.setIconSize(14);
		final Button remove = new Button();
		remove.setStyleName("FileUpload.remove");
		remove.setContent(removeIcon);
		// a marker: the tooltip is translated when it is shown, in the language of that moment
		remove.setTooltip("_T{ewol.fileupload.remove}");
		remove.onClick(() -> removeByUser(path));
		line.add(remove);
		final Column inner = Column.create().gap(gap / 2.0f);
		inner.add(line);
		card.setContent(inner);
		final RowParts row = new RowParts(card, inner, remove);
		final Float value = this.progress.get(path);
		if (value != null) {
			addBar(row, value);
		}
		return row;
	}

	/** Add the row of a file at the end of the list. */
	private void addRow(final Path path) {
		final RowParts row = buildRow(path);
		this.rowParts.put(path, row);
		this.rows.add(row.card);
	}

	/** Draw the whole list again (the files were replaced). */
	private void rebuildRows() {
		this.rows.clear();
		this.rowParts.clear();
		for (final Path path : this.files) {
			addRow(path);
		}
		requestLayout();
		requestRedraw();
	}

	/** Draw the refused files again. */
	private void rebuildRejects() {
		this.rejects.clear();
		for (final Rejection rejection : this.rejections) {
			final Label label = Label.error(rejection.message());
			label.setAutoTranslate(false);
			label.setWrapWidth(this.wrappedAt);
			this.rejects.add(label);
		}
		requestLayout();
		requestRedraw();
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public FileUpload borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public FileUpload borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public FileUpload background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public FileUpload transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public FileUpload border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public FileUpload cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public FileUpload padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public FileUpload padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public FileUpload padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public FileUpload margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public FileUpload margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public FileUpload margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public FileUpload onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public FileUpload onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public FileUpload id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public FileUpload tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public FileUpload tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public FileUpload shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public FileUpload visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public FileUpload grow() {
		super.grow();
		return this;
	}

	@Override
	public FileUpload grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public FileUpload stretch() {
		super.stretch();
		return this;
	}

	@Override
	public FileUpload stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public FileUpload align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public FileUpload minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public FileUpload minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public FileUpload minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public FileUpload maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public FileUpload maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public FileUpload maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public FileUpload width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public FileUpload height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public FileUpload widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public FileUpload heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public FileUpload clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public FileUpload clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public FileUpload focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public FileUpload tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public FileUpload style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public FileUpload disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public FileUpload cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
