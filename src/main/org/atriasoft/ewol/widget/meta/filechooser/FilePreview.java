/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.filechooser;

import java.nio.file.Path;
import java.time.ZonedDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.widget.AbstractBox;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.gale.context.Cursor;

/**
 * The preview pane of the file chooser: a thumbnail of the image selected (or the icon of its
 * kind), its name, its kind, size, date and, for an image, its dimensions.
 *
 * <p>The thumbnail is decoded on a worker thread, once the selection rests for
 * {@link #DEBOUNCE_NANOS} (holding Down through a folder of photos decodes nothing on the way),
 * one at a time; a result that comes after the selection changed is kept in the cache but not
 * shown. The last {@link #CACHE_SIZE} thumbnails are kept. Only regular files are read
 * ({@link Thumbnails#read}).</p>
 *
 * <p>Theme styles: {@code FileChooser.preview} (the pane), {@code FileChooser.thumbnail} (the
 * frame of the picture), {@code FileChooser.previewName} (the name).</p>
 */
public final class FilePreview extends AbstractBox {
	/** How long the selection rests before its thumbnail is decoded. */
	public static final long DEBOUNCE_NANOS = 120_000_000L;
	/** The number of thumbnails kept. */
	public static final int CACHE_SIZE = 32;
	private static final int THUMB_WIDTH = 208;
	private static final int THUMB_HEIGHT = 156;
	/** One daemon thread decodes the thumbnails of every preview. */
	private static final ExecutorService DECODER = Executors.newSingleThreadExecutor(runnable -> {
		final Thread thread = new Thread(runnable, "ewol-thumbnails");
		thread.setDaemon(true);
		return thread;
	});
	/** The thumbnails made, by file (path, size, date); read and written by the GUI thread only. */
	private static final Map<String, Thumbnails.Result> CACHE = new LinkedHashMap<>(16, 0.75f, true) {
		private static final long serialVersionUID = 1L;

		@Override
		protected boolean removeEldestEntry(final Map.Entry<String, Thumbnails.Result> eldest) {
			return size() > CACHE_SIZE;
		}
	};

	/** A thumbnail decoded by the worker, for the selection of a generation. */
	private record Decoded(
			long generation,
			String key,
			Thumbnails.Result result) {}

	private final ThumbnailView picture;
	private final Label name;
	private final Label kind;
	private final LinearLayout sizeRow;
	private final Label sizeValue;
	private final LinearLayout dimensionsRow;
	private final Label dimensionsValue;
	private final LinearLayout modifiedRow;
	private final Label modifiedValue;
	private final LinearLayout containsRow;
	private final Label containsValue;
	private FileEntry shown = null;
	private int shownItems = -1;
	/** Counts the selections shown: a thumbnail decoded for an older one is not shown. */
	private long generation = 0;
	/** The image waiting for the selection to rest, null for none. */
	private FileEntry pending = null;
	private long pendingSince = 0;
	/** A thumbnail is being decoded (one at a time). */
	private boolean decoding = false;
	private final AtomicReference<Decoded> decoded = new AtomicReference<>();

	/**
	 * @param list the list whose icon colors the pane takes
	 */
	public FilePreview(final FileList list) {
		setStyleName("FileChooser.preview");
		this.picture = new ThumbnailView(list, new Vector2f(THUMB_WIDTH, THUMB_HEIGHT));
		// the picture takes the width the frame gives it (the pane is 240 wide, the padding and the border of the
		// frame are inside): a picture wider than that is drawn smaller, never over the edge of the pane
		this.picture.setStretch(true);
		final Box frame = new Box();
		frame.setStyleName("FileChooser.thumbnail");
		frame.setStretch(true);
		frame.setContent(this.picture);
		this.name = new Label("");
		this.name.setStyleName("FileChooser.previewName");
		this.kind = Label.muted("");
		this.sizeValue = new Label("");
		this.sizeRow = row(ETranslate.tr("ewol.filechooser.preview.size"), this.sizeValue);
		this.dimensionsValue = new Label("");
		this.dimensionsRow = row(ETranslate.tr("ewol.filechooser.preview.dimensions"), this.dimensionsValue);
		this.modifiedValue = new Label("");
		// the date written in full does not fit beside its label in a pane this narrow: it goes under it
		this.modifiedRow = stackedRow(ETranslate.tr("ewol.filechooser.preview.modified"), this.modifiedValue);
		this.containsValue = new Label("");
		this.containsRow = row(ETranslate.tr("ewol.filechooser.preview.contains"), this.containsValue);
		final Column details = Column.of(this.sizeRow, this.dimensionsRow, this.modifiedRow, this.containsRow).gap(6);
		final Column column = Column.of(frame, this.name, this.kind, Spacer.create().minHeight(6), details,
				Spacer.flex()).gap(4);
		setPart(column);
		// as high as the row of the chooser, 240 wide whatever the name of the file (the whole box: the padding and
		// the border of the theme are inside)
		setStretch(true);
		setLeastInside(0, 100);
		width(240);
	}

	private static LinearLayout row(final String label, final Label value) {
		value.setAlign(Alignment.RIGHT);
		final Row out = Row.of(Label.muted(label), Spacer.flex(), value).gap(8);
		out.setVisible(false);
		return out;
	}

	private static LinearLayout stackedRow(final String label, final Label value) {
		value.setAlign(Alignment.LEFT);
		final Column out = Column.of(Label.muted(label), value).gap(2);
		out.setVisible(false);
		return out;
	}

	private static void setRow(final LinearLayout row, final Label value, final String text) {
		if (text == null) {
			row.setVisible(false);
			return;
		}
		value.setText(text);
		row.setVisible(true);
	}

	private static String key(final FileEntry entry) {
		return entry.path() + "\n" + entry.size() + "\n" + entry.modified();
	}

	/**
	 * Describe an entry, or the folder shown when nothing is selected.
	 * @param entry  the entry selected, null for none
	 * @param folder the folder shown
	 * @param items  the number of entries in the folder shown
	 */
	public void show(final FileEntry entry, final Path folder, final int items) {
		if (entry != null && entry.equals(this.shown)) {
			return;
		}
		if (entry == null && this.shown == null && this.shownItems == items) {
			return;
		}
		this.shown = entry;
		this.shownItems = items;
		this.generation++;
		this.pending = null;
		if (entry == null) {
			final Path fileName = folder.getFileName();
			this.picture.showIcon(FileKind.FOLDER);
			this.name.setText(FileFormat.middleEllipsis(fileName == null ? folder.toString() : fileName.toString(), 26));
			this.kind.setText(FileKind.FOLDER.describe(""));
			showRows(null, null);
			setRow(this.containsRow, this.containsValue, ETranslate.trn("ewol.filechooser.preview.items", items));
			return;
		}
		this.name.setText(FileFormat.middleEllipsis(entry.name(), 26));
		this.kind.setText(entry.kind().describe(entry.name()));
		Thumbnails.Result cached = null;
		if (Thumbnails.accepts(entry)) {
			cached = CACHE.get(key(entry));
			if (cached == null) {
				this.pending = entry;
				this.pendingSince = System.nanoTime();
			}
		}
		if (cached != null) {
			this.picture.showImage(cached.image());
		} else {
			this.picture.showIcon(entry.kind());
		}
		showRows(entry, cached);
	}

	private void showRows(final FileEntry entry, final Thumbnails.Result thumbnail) {
		setRow(this.containsRow, this.containsValue, null);
		setRow(this.sizeRow, this.sizeValue, entry == null || entry.directory() ? null : FileFormat.size(entry.size()));
		setRow(this.dimensionsRow, this.dimensionsValue,
				thumbnail == null ? null : thumbnail.width() + " × " + thumbnail.height());
		setRow(this.modifiedRow, this.modifiedValue,
				entry == null || entry.modified() <= 0 ? null : FileFormat.longDate(entry.modified(), ZonedDateTime.now()));
	}

	@Override
	protected void onRegenerateDisplay() {
		pollThumbnail();
		super.onRegenerateDisplay();
	}

	/**
	 * Called every frame (on the GUI thread): show a thumbnail decoded, start the decoding of the
	 * one the selection rests on.
	 */
	private void pollThumbnail() {
		if (this.decoding) {
			final Decoded done = this.decoded.getAndSet(null);
			if (done != null) {
				this.decoding = false;
				if (done.result() != null) {
					CACHE.put(done.key(), done.result());
					if (done.generation() == this.generation && this.shown != null) {
						this.picture.showImage(done.result().image());
						showRows(this.shown, done.result());
					}
				}
			}
		}
		if (this.pending == null || this.decoding || System.nanoTime() - this.pendingSince < DEBOUNCE_NANOS) {
			return;
		}
		final FileEntry entry = this.pending;
		final long wanted = this.generation;
		final String key = key(entry);
		this.pending = null;
		this.decoding = true;
		DECODER.execute(() -> {
			Thumbnails.Result result = null;
			try {
				result = Thumbnails.read(entry.path(), THUMB_WIDTH, THUMB_HEIGHT);
			} finally {
				// always answer, so that the next thumbnail is decoded
				this.decoded.set(new Decoded(wanted, key, result));
			}
		});
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public FilePreview borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public FilePreview borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public FilePreview background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public FilePreview transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public FilePreview border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public FilePreview cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public FilePreview padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public FilePreview padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public FilePreview padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public FilePreview margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public FilePreview margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public FilePreview margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public FilePreview onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public FilePreview onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public FilePreview id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public FilePreview tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public FilePreview tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public FilePreview shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public FilePreview visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public FilePreview grow() {
		super.grow();
		return this;
	}

	@Override
	public FilePreview grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public FilePreview stretch() {
		super.stretch();
		return this;
	}

	@Override
	public FilePreview stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public FilePreview align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public FilePreview minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public FilePreview minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public FilePreview minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public FilePreview maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public FilePreview maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public FilePreview maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public FilePreview width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public FilePreview height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public FilePreview widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public FilePreview heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public FilePreview clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public FilePreview clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public FilePreview focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public FilePreview tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public FilePreview style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public FilePreview disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public FilePreview cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
