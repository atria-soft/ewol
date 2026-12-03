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
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.DimensionBorderRadius;
import org.atriasoft.etk.DimensionInsets;
import org.atriasoft.etk.Distance;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.Widget;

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
public class FilePreview extends Box {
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
		this.picture.setExpand(Vector2b.TRUE);
		this.picture.setFill(Vector2b.FALSE);
		this.picture.setGravity(Gravity.CENTER);
		final Box frame = new Box();
		frame.setStyleName("FileChooser.thumbnail");
		frame.setExpand(Vector2b.TRUE_FALSE);
		frame.setFill(Vector2b.TRUE_FALSE);
		frame.setSubWidget(this.picture);
		this.name = new Label("");
		this.name.setStyleName("FileChooser.previewName");
		this.kind = Label.muted("");
		this.sizeValue = new Label("");
		this.sizeRow = row(ETranslate.tr("ewol.filechooser.preview.size"), this.sizeValue);
		this.dimensionsValue = new Label("");
		this.dimensionsRow = row(ETranslate.tr("ewol.filechooser.preview.dimensions"), this.dimensionsValue);
		this.modifiedValue = new Label("");
		this.modifiedRow = row(ETranslate.tr("ewol.filechooser.preview.modified"), this.modifiedValue);
		this.containsValue = new Label("");
		this.containsRow = row(ETranslate.tr("ewol.filechooser.preview.contains"), this.containsValue);
		final Column details = Column.of(this.sizeRow, this.dimensionsRow, this.modifiedRow, this.containsRow).gap(6);
		details.setExpand(Vector2b.TRUE_FALSE);
		details.setFill(Vector2b.TRUE_FALSE);
		final Column column = Column.of(frame, this.name, this.kind, Spacer.create().minSizePixelY(6), details,
				Spacer.flex()).gap(4);
		column.setExpand(Vector2b.TRUE);
		column.setFill(Vector2b.TRUE);
		setSubWidget(column);
		setExpand(Vector2b.FALSE_TRUE);
		setFill(Vector2b.TRUE);
		setMinSize(new Dimension2f(new Vector2f(240, 100), Distance.PIXEL));
		setMaxSize(new Dimension2f(new Vector2f(240, 100000), Distance.PIXEL));
	}

	private static LinearLayout row(final String label, final Label value) {
		value.setGravity(Gravity.RIGHT);
		final Row out = Row.of(Label.muted(label), Spacer.flex(), value).gap(8);
		out.setExpand(Vector2b.TRUE_FALSE);
		out.setFill(Vector2b.TRUE_FALSE);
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
	public void onRegenerateDisplay() {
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
	// from Box
	@Override
	public FilePreview borderWidth(final DimensionInsets borderWidth) {
		super.borderWidth(borderWidth);
		return this;
	}

	@Override
	public FilePreview cornerRadius(final DimensionBorderRadius borderRadius) {
		super.cornerRadius(borderRadius);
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
	public FilePreview margin(final DimensionInsets margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public FilePreview padding(final DimensionInsets padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public FilePreview border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public FilePreview cornerRadius(final float radius) {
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

	// from SingleContainer
	@Override
	public FilePreview child(final Widget widget) {
		super.child(widget);
		return this;
	}

	// from Widget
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
	public FilePreview expand(final boolean x, final boolean y) {
		super.expand(x, y);
		return this;
	}

	@Override
	public FilePreview expandX(final boolean expand) {
		super.expandX(expand);
		return this;
	}

	@Override
	public FilePreview expandY(final boolean expand) {
		super.expandY(expand);
		return this;
	}

	@Override
	public FilePreview fill(final boolean x, final boolean y) {
		super.fill(x, y);
		return this;
	}

	@Override
	public FilePreview fillX(final boolean fill) {
		super.fillX(fill);
		return this;
	}

	@Override
	public FilePreview fillY(final boolean fill) {
		super.fillY(fill);
		return this;
	}

	@Override
	public FilePreview expandIfFree(final boolean x, final boolean y) {
		super.expandIfFree(x, y);
		return this;
	}

	@Override
	public FilePreview expandIfFreeX(final boolean expand) {
		super.expandIfFreeX(expand);
		return this;
	}

	@Override
	public FilePreview expandIfFreeY(final boolean expand) {
		super.expandIfFreeY(expand);
		return this;
	}

	@Override
	public FilePreview gravity(final Gravity gravity) {
		super.gravity(gravity);
		return this;
	}

	@Override
	public FilePreview visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public FilePreview minSize(final Dimension2f size) {
		super.minSize(size);
		return this;
	}

	@Override
	public FilePreview minSizePixel(final float x, final float y) {
		super.minSizePixel(x, y);
		return this;
	}

	@Override
	public FilePreview minSizePixelX(final float x) {
		super.minSizePixelX(x);
		return this;
	}

	@Override
	public FilePreview minSizePixelY(final float y) {
		super.minSizePixelY(y);
		return this;
	}

	@Override
	public FilePreview maxSize(final Dimension2f size) {
		super.maxSize(size);
		return this;
	}

	@Override
	public FilePreview maxSizePixel(final float x, final float y) {
		super.maxSizePixel(x, y);
		return this;
	}

	@Override
	public FilePreview maxSizePixelX(final float x) {
		super.maxSizePixelX(x);
		return this;
	}

	@Override
	public FilePreview maxSizePixelY(final float y) {
		super.maxSizePixelY(y);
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
	// END fluent overrides
}
