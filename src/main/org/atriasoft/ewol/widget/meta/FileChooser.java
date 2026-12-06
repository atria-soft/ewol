/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.CloseResult;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.DialogSkin;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.SplitPane;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.TreeNode;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.meta.filechooser.ChooserChoice;
import org.atriasoft.ewol.widget.meta.filechooser.DirectoryListing;
import org.atriasoft.ewol.widget.meta.filechooser.FileEntry;
import org.atriasoft.ewol.widget.meta.filechooser.FileList;
import org.atriasoft.ewol.widget.meta.filechooser.FileListModel.SortKey;
import org.atriasoft.ewol.widget.meta.filechooser.FilePreview;
import org.atriasoft.ewol.widget.meta.filechooser.FileTypeFilter;
import org.atriasoft.ewol.widget.meta.filechooser.FolderTree;
import org.atriasoft.ewol.widget.meta.filechooser.NavigationHistory;
import org.atriasoft.ewol.widget.meta.filechooser.PathBar;
import org.atriasoft.ewol.widget.meta.filechooser.PathCompletion;
import org.atriasoft.ewol.widget.meta.filechooser.PathCrumb;
import org.atriasoft.ewol.widget.meta.filechooser.Place;
import org.atriasoft.ewol.widget.meta.filechooser.PlacesList;
import org.atriasoft.ewol.widget.meta.filechooser.SaveTarget;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A dialog to choose a file to open, a folder, or the name of a file to save.
 *
 * <pre>{@code
 * FileChooser.open()                                  // or openFolder(), save()
 *     .title("Open a map")
 *     .filter("Maps", "*.emap", "*.mapFactory")       // "All files" is added in open mode
 *     .bookmark("Maps", mapsFolder)
 *     .onConfirm(path -> load(path))                  // onConfirmAll(paths -> ...) for several at once
 *     .show();                                        // or show(window)
 * }</pre>
 *
 * <p>A sidebar of places (home and its folders, devices, the application's bookmarks, the folders
 * chosen recently), a path bar (click a folder, or type a path: Ctrl+L, Tab completes), a search
 * that filters the folder as you type, the list sorted by name, size or date (folders first), an
 * optional preview, and the type filters. Keyboard: arrows, Enter, Backspace or Alt+Up (parent),
 * Alt+Left/Right (history), letters (jump to a name), Ctrl+H (hidden files), Ctrl+F (search),
 * Escape (cancel).</p>
 *
 * <p>{@link #folderTree(boolean) folderTree(true)} adds a tree of the folders at the left of the list, in a split
 * the user resizes: the home, the application's bookmarks and the roots of the file system, each folder read when it is
 * expanded. Choosing a folder in the tree shows it in the list; going to a folder from the list (double click, path
 * bar, Backspace, history) selects it in the tree. It is off by default.</p>
 *
 * <p>The legacy form ({@code new FileChooser()}, {@link #create()}) is an open dialog with a name
 * field: a typed name is taken as is, with the extension of {@link #filterExtension} added
 * when it has none. {@link #save()} asks before replacing a file.</p>
 *
 * <p>Shown again, the dialog opens on the folder it was left in.</p>
 */
public final class FileChooser extends Dialog {
	private static final Logger LOGGER = LoggerFactory.getLogger(FileChooser.class);

	/** What the dialog chooses. */
	public enum Mode {
		/** One file (or several with {@link FileChooser#multiSelect}) to open. */
		OPEN,
		/** A folder. */
		OPEN_FOLDER,
		/** The name of a file to write, in a folder. */
		SAVE
	}

	private static final int RECENT_MAX = 5;
	// Remembered for the run of the application
	private static Path lastFolder = null;
	private static final List<Path> RECENT = new ArrayList<>();
	private static boolean rememberedShowHidden = false;
	private static boolean rememberedShowPreview = false;
	private static SortKey rememberedSortKey = SortKey.NAME;
	private static boolean rememberedAscending = true;

	// The tooltips of the icon-only buttons of the toolbar: keys of the translations ({@code _T{key}} markers),
	// translated when the tooltip is shown (see doc/I18N.md)
	public static final String TIP_BACK = "_T{ewol.filechooser.tip.back}";
	public static final String TIP_FORWARD = "_T{ewol.filechooser.tip.forward}";
	public static final String TIP_UP = "_T{ewol.filechooser.tip.up}";
	public static final String TIP_NEW_FOLDER = "_T{ewol.filechooser.tip.newFolder}";
	public static final String TIP_HIDDEN = "_T{ewol.filechooser.tip.hidden}";
	public static final String TIP_PREVIEW = "_T{ewol.filechooser.tip.preview}";
	public static final String TIP_TREE = "_T{ewol.filechooser.tip.tree}";
	/** How long the arrows of the folder tree stay still before the list shows the folder they stopped on. */
	private static final Duration TREE_SETTLE = Duration.ofMillis(150);

	// ========================================================================
	// Events
	// ========================================================================

	/** The user chose: the paths chosen, all at once (one for a single choice), before the {@link #CLOSE} listeners. */
	public static final WidgetEvent<List<Path>> CONFIRM = WidgetEvent.of(FileChooser.class, "CONFIRM");

	// ========================================================================
	// Properties
	// ========================================================================

	private Mode mode = Mode.OPEN;
	/** The legacy form: an open dialog with a name field. */
	private boolean nameFieldInOpen = true;
	private String propertyPath = null;
	private String propertyFile = "";
	private String propertyLabelTitle = null;
	private String propertyLabelValidate = null;
	private String propertyLabelCancel = ETranslate.tr("ewol.common.cancel");
	private String propertyFilterExtension = null;
	private final List<FileTypeFilter> filters = new ArrayList<>();
	private FileTypeFilter currentFilter = FileTypeFilter.ALL;
	private final List<Place> bookmarks = new ArrayList<>();
	private final Path home;
	private Path folder = null;
	private boolean loaded = false;
	private final NavigationHistory history = new NavigationHistory();
	/** The paths chosen, given to the {@link #CONFIRM} listeners when the dialog closes. */
	private List<Path> chosen = List.of();

	// ========================================================================
	// Widgets
	// ========================================================================

	private final PlacesList places;
	private final Button backButton;
	private final Button forwardButton;
	private final Button upButton;
	private final PathBar pathBar;
	private final TextField pathEntry;
	private final TextField searchEntry;
	private final Button newFolderButton;
	private final Button hiddenButton;
	private final Button previewButton;
	private final FileList fileList;
	private final FilePreview preview;
	private final Label nameLabel;
	private final TextField nameEntry;
	private final Select<String> filterSelect;
	private final Label errorLabel;
	private final Button cancelButton;
	private final Button validateButton;
	/** The tool bar over the body: the column the folder tree's split pane joins. */
	private final Column main;
	/** The list and the preview, alone in {@link #main} or the second side of {@link #split}. */
	private final Row body;
	/** The folder tree, null until {@link #setFolderTree} asked for it. */
	private FolderTree tree = null;
	private SplitPane split = null;
	private boolean folderTreeShown = false;
	/** The split between the tree and the body takes its width from the theme once the chooser is laid out. */
	private boolean treeSized = false;
	/** The folder shown is the one the user chose in the tree: the tree selects it, and does not expand it. */
	private boolean fromTree = false;
	/** The folder of the tree that the arrows stopped on, not shown yet (the arrows can go on), and the timer that shows it. */
	private TreeNode<Path> pendingTree = null;
	private Subscription treeTimer = null;
	/** The history entry made by the arrows of the tree: the next stop of the arrows replaces it, a walk is one step. */
	private Path walkEntry = null;
	private boolean walking = false;

	// ========================================================================
	// Constructor
	// ========================================================================

	public FileChooser() {
		this.home = Path.of(System.getProperty("user.home")).toAbsolutePath().normalize();

		this.places = new PlacesList();
		// a list grows: not this one, it keeps its width beside the files (and takes the height)
		this.places.setGrow(0.0f);
		this.places.minSize(196, 120);
		this.places.maxSize(196, 100000);
		this.places.onSelect(this::onPlace);

		this.backButton = tool("arrow-back", TIP_BACK, this::goBack);
		this.forwardButton = tool("arrow-forward", TIP_FORWARD, this::goForward);
		this.upButton = tool("arrow-upward", TIP_UP, this::goUp);
		this.pathBar = new PathBar();
		this.pathBar.setGrow(1.0f);
		this.pathBar.onNavigate(this::onCrumb);
		this.pathBar.onEdit(this::startPathEdit);
		this.pathEntry = TextField.create().placeholder(ETranslate.tr("ewol.filechooser.placeholder.path"));
		this.pathEntry.setGrow(1.0f);
		this.pathEntry.setVisible(false);
		this.pathEntry.onSubmit(this::onPathEnter);
		// Enter goes to the folder typed: it does not go on to the default button
		this.pathEntry.setSubmitPassesToDialog(false);
		this.searchEntry = TextField.create().placeholder(ETranslate.tr("ewol.filechooser.placeholder.search"));
		// wide enough for "Rechercher dans ce dossier" (the placeholder is longer in French)
		this.searchEntry.minSize(230, 10);
		this.searchEntry.onChange(this::onSearch);
		this.searchEntry.onSubmit(this::onSearchEnter);
		// Enter jumps to the first match: it does not go on to the default button
		this.searchEntry.setSubmitPassesToDialog(false);
		this.newFolderButton = tool("folder-new", TIP_NEW_FOLDER, this::askNewFolder);
		this.hiddenButton = tool("eye", TIP_HIDDEN, this::toggleHidden);
		this.previewButton = tool("view-sidebar", TIP_PREVIEW, this::togglePreview);
		final Row topBar = Row.of(this.backButton, this.forwardButton, this.upButton, gap(6), this.pathBar,
				this.pathEntry, gap(6), this.searchEntry, gap(2), this.newFolderButton, this.hiddenButton,
				this.previewButton).gap(2);

		this.fileList = new FileList();
		this.fileList.onSelect(this::onSelect);
		this.fileList.onActivate(this::onActivate);
		this.fileList.onParent(this::goUp);
		this.fileList.getModel().setSort(rememberedSortKey, rememberedAscending);
		this.fileList.setShowHidden(rememberedShowHidden);
		this.hiddenButton.setChecked(rememberedShowHidden);
		this.preview = new FilePreview(this.fileList);
		this.preview.setVisible(rememberedShowPreview);
		this.previewButton.setChecked(rememberedShowPreview);
		this.body = Row.of(this.fileList, this.preview).gap(12);
		this.body.setGrow(1.0f);

		this.main = Column.of(topBar, this.body).gap(10);
		this.main.setGrow(1.0f);
		final Row content = Row.of(this.places, this.main).gap(14);
		// the chooser takes the room a growing content gets: 80 % of the window
		content.setGrow(1.0f);
		super.setContent(content);

		// Footer: [Name: ______] [type] ........ [Cancel] [Open]
		this.nameLabel = new Label(ETranslate.tr("ewol.filechooser.name"));
		this.nameEntry = TextField.create().placeholder(ETranslate.tr("ewol.filechooser.placeholder.name"));
		this.nameEntry.setGrow(1.0f);
		this.nameEntry.minSize(300, 10);
		this.nameEntry.onChange(this::onNameChange);
		// Enter in the name is not wired: it goes on to the default button, which validates
		this.filterSelect = Select.create();
		this.filterSelect.onIndexChange(this::onFilterChange);
		this.errorLabel = new Label("");
		this.errorLabel.setStyleName("FileChooser.error");
		this.errorLabel.setVisible(false);
		this.cancelButton = Button.create(this.propertyLabelCancel, this::cancel);
		this.validateButton = Button.primary(ETranslate.tr("ewol.filechooser.button.open"), this::validate);
		this.validateButton.minSize(88, 10);
		addFooter(this.nameLabel);
		addFooter(this.nameEntry);
		addFooter(this.filterSelect);
		addFooter(this.errorLabel);
		addFooter(Spacer.flex());
		addFooter(this.cancelButton);
		addFooter(this.validateButton);
		setCancelButton(this.cancelButton);
		setPrimaryButton(this.validateButton);
		applyMode();
	}

	private static Spacer gap(final float width) {
		return Spacer.create().minWidth(width);
	}

	private Button tool(final String icon, final String tooltip, final Runnable action) {
		final Icon image = Icon.create(icon);
		image.setIconSize(20);
		final Button out = Button.create();
		out.setContent(image);
		out.setStyleName("FileChooser.tool");
		out.setTooltip(tooltip);
		return out.onClick(action);
	}

	// ========================================================================
	// Factories and fluent API
	// ========================================================================

	/**
	 * The legacy dialog: open a file, with a name field ({@link #open()} has none).
	 * @return a new dialog
	 */
	public static FileChooser create() {
		return new FileChooser();
	}

	/**
	 * @return a new dialog to open a file
	 */
	public static FileChooser open() {
		final FileChooser out = new FileChooser();
		out.nameFieldInOpen = false;
		out.applyMode();
		return out;
	}

	/**
	 * @return a new dialog to choose a folder
	 */
	public static FileChooser openFolder() {
		return new FileChooser().mode(Mode.OPEN_FOLDER);
	}

	/**
	 * @return a new dialog to choose where to save a file (it asks before replacing one)
	 */
	public static FileChooser save() {
		return new FileChooser().mode(Mode.SAVE);
	}

	public FileChooser mode(final Mode newMode) {
		this.mode = newMode == null ? Mode.OPEN : newMode;
		applyMode();
		return this;
	}

	public Mode getMode() {
		return this.mode;
	}

	public FileChooser title(final String title) {
		setTitle(title);
		return this;
	}

	public FileChooser confirmLabel(final String label) {
		setConfirmLabel(label);
		return this;
	}

	public FileChooser cancelLabel(final String label) {
		setCancelLabel(label);
		return this;
	}

	/**
	 * @param path the folder shown first; without a call, the last one chosen during this run, else the home
	 *             folder. Not null: a null (an unset option, a missing property) is a mistake of the caller, it
	 *             would open the home folder (IllegalArgumentException).
	 * @return this
	 */
	public FileChooser path(final String path) {
		if (path == null) {
			throw new IllegalArgumentException("FileChooser.path(null): give a folder, or do not call path() to start"
					+ " in the last folder chosen during the run, else in the home folder");
		}
		setPath(path);
		return this;
	}

	/**
	 * @param path the folder shown first (not null: see {@link #path(String)})
	 * @return this
	 */
	public FileChooser path(final Path path) {
		if (path == null) {
			throw new IllegalArgumentException("FileChooser.path(null): give a folder, or do not call path() to start"
					+ " in the last folder chosen during the run, else in the home folder");
		}
		setPath(path.toString());
		return this;
	}

	/**
	 * @param file the name proposed (save), or the file selected first
	 * @return this
	 */
	public FileChooser file(final String file) {
		setFile(file);
		return this;
	}

	/**
	 * Show only one extension (legacy form of {@link #filter}).
	 * @param extension the extension (".png")
	 * @return this
	 */
	public FileChooser filterExtension(final String extension) {
		setFilterExtension(extension);
		return this;
	}

	/**
	 * Add a type of file to the type list (the first one added is chosen).
	 * @param name     what the user reads ("Images")
	 * @param patterns the names it accepts ("*.png", "*.jpg"), case ignored
	 * @return this
	 */
	public FileChooser filter(final String name, final String... patterns) {
		return filter(FileTypeFilter.of(name, patterns));
	}

	public FileChooser filter(final FileTypeFilter filter) {
		if (filter != null && !this.filters.contains(filter)) {
			this.filters.add(filter);
			applyFilters();
		}
		return this;
	}

	/**
	 * Add a folder of the application to the sidebar.
	 * @param name   its label
	 * @param folder the folder
	 * @return this
	 */
	public FileChooser bookmark(final String name, final Path folder) {
		if (folder != null) {
			this.bookmarks.add(new Place(name, "bookmark", folder.toAbsolutePath().normalize(), Place.Section.BOOKMARKS));
			if (this.loaded) {
				refreshPlaces();
			}
		}
		return this;
	}

	/**
	 * @param multiSelect allow choosing several files (Ctrl+click, Shift+click, Ctrl+A)
	 * @return this
	 */
	public FileChooser multiSelect(final boolean multiSelect) {
		this.fileList.setMultiSelect(multiSelect);
		return this;
	}

	public FileChooser directoryOnly(final boolean directoryOnly) {
		setDirectoryOnly(directoryOnly);
		return this;
	}

	/**
	 * @param showHidden show the hidden files
	 * @return this
	 */
	public FileChooser showHidden(final boolean showHidden) {
		setShowHidden(showHidden);
		return this;
	}

	/**
	 * @param showPreview show the preview pane
	 * @return this
	 */
	public FileChooser showPreview(final boolean showPreview) {
		setShowPreview(showPreview);
		return this;
	}

	/**
	 * Show a tree of the folders at the left of the list, in a split the user resizes (off by default). Its roots are
	 * the home, the {@link #bookmark(String, Path) bookmarks}, then the roots of the file system; a folder is read
	 * when it is expanded. The tree and the list follow each other, without echo: choosing a folder in the tree shows
	 * it in the list, going to a folder in the list selects it in the tree. The tree is a tab stop before the list;
	 * it takes the hidden folders from {@link #showHidden(boolean)}.
	 * @param folderTree show the folder tree
	 * @return this
	 */
	public FileChooser folderTree(final boolean folderTree) {
		setFolderTree(folderTree);
		return this;
	}

	/**
	 * Add a listener of {@link #CONFIRM} that takes the paths one by one: called with each path the user chose (once
	 * for a single choice), before the {@link #CLOSE} listeners. It lives as long as the widget, with nothing to keep.
	 * {@code onCancel(Runnable)} hears a closing without a choice. Unlike {@link #onConfirm(Runnable)}, which runs
	 * once per closing, this one runs once per path: three files chosen, three calls.
	 * A lambda picks the overload by its parameter list ({@code () -> ...} or {@code value -> ...}); a method reference
	 * to an overloaded method ({@code onConfirm(System.out::println)}) does not compile as it fits both: write the
	 * lambda.
	 * @param listener called with the path chosen, once per path (not null)
	 * @return this
	 */
	public FileChooser onConfirm(final Consumer<Path> listener) {
		subscribe(CONFIRM, listener == null ? null : (final List<Path> paths) -> paths.forEach(listener));
		return this;
	}

	/**
	 * Add a listener of {@link #CONFIRM}: called once with all the paths the user chose, before the {@link #CLOSE}
	 * listeners. It lives as long as the widget, with nothing to keep; {@code subscribe(CONFIRM, listener)} returns a
	 * subscription that removes it.
	 * @param listener called once with all the paths chosen (not null)
	 * @return this
	 */
	public FileChooser onConfirmAll(final Consumer<List<Path>> listener) {
		subscribe(CONFIRM, listener);
		return this;
	}

	// ========================================================================
	// Legacy properties
	// ========================================================================

	public String getFile() {
		return this.propertyFile;
	}

	public void setFile(final String file) {
		final String value = file == null ? "" : file;
		this.propertyFile = value;
		if (!value.equals(this.nameEntry.getText())) {
			this.nameEntry.setText(value);
		}
		if (this.loaded && this.mode == Mode.OPEN && !value.isEmpty()) {
			this.fileList.select(this.folder.resolve(value));
		}
	}

	public String getCancelLabel() {
		return this.propertyLabelCancel;
	}

	public void setCancelLabel(final String label) {
		this.propertyLabelCancel = label == null ? ETranslate.tr("ewol.common.cancel") : label;
		this.cancelButton.text(this.propertyLabelCancel);
	}

	public String getTitle() {
		return this.propertyLabelTitle == null ? defaultTitle() : this.propertyLabelTitle;
	}

	public void setTitle(final String title) {
		this.propertyLabelTitle = title;
		super.setTitle(getTitle());
	}

	public String getConfirmLabel() {
		return this.propertyLabelValidate == null ? defaultValidateLabel() : this.propertyLabelValidate;
	}

	public void setConfirmLabel(final String label) {
		this.propertyLabelValidate = label;
		this.validateButton.text(getConfirmLabel());
	}

	/**
	 * @return the folder shown (or the one to show first, before the dialog is shown)
	 */
	public String getPath() {
		if (this.folder != null) {
			return this.folder.toString();
		}
		return this.propertyPath == null ? startFolder().toString() : this.propertyPath;
	}

	public void setPath(final String path) {
		this.propertyPath = path;
		if (this.loaded && path != null) {
			navigate(Path.of(path), true, null);
		}
	}

	public String getFilterExtension() {
		return this.propertyFilterExtension;
	}

	public void setFilterExtension(final String extension) {
		this.propertyFilterExtension = extension;
		this.filters.clear();
		final FileTypeFilter filter = FileTypeFilter.forExtension(extension);
		if (!filter.acceptsAll()) {
			this.filters.add(filter);
		}
		applyFilters();
	}

	public boolean isDirectoryOnly() {
		return this.mode == Mode.OPEN_FOLDER;
	}

	public void setDirectoryOnly(final boolean directoryOnly) {
		if (directoryOnly) {
			mode(Mode.OPEN_FOLDER);
		} else if (this.mode == Mode.OPEN_FOLDER) {
			mode(Mode.OPEN);
		}
	}

	public boolean isShowHidden() {
		return this.fileList.getModel().isShowHidden();
	}

	public void setShowHidden(final boolean show) {
		rememberedShowHidden = show;
		this.fileList.setShowHidden(show);
		this.hiddenButton.setChecked(show);
		if (this.tree != null) {
			this.tree.setShowHidden(show);
		}
		updatePreview();
	}

	public boolean isFolderTree() {
		return this.folderTreeShown;
	}

	public void setFolderTree(final boolean show) {
		if (show == this.folderTreeShown) {
			return;
		}
		this.folderTreeShown = show;
		if (show) {
			if (this.tree == null) {
				createFolderTree();
			}
			this.main.remove(this.body);
			this.split.setFirst(this.tree.getView());
			this.split.setSecond(this.body);
			this.main.add(this.split);
			this.treeSized = false;
			refreshTreeRoots();
			if (this.folder != null) {
				this.tree.reveal(this.folder, true, null);
			}
		} else {
			this.main.remove(this.split);
			this.split.setSecond(null);
			this.split.setFirst(null);
			this.main.add(this.body);
		}
	}

	private void createFolderTree() {
		this.tree = new FolderTree();
		this.tree.setShowHidden(isShowHidden());
		this.tree.getView().setTooltip(TIP_TREE);
		this.tree.getView().onSelect(this::onTreeSelect);
		this.tree.getView().onActivate(this::onTreeActivate);
		this.split = SplitPane.horizontal().minSizes(120, 200).splitPosition(0.25f);
		this.split.setGrow(1.0f);
	}

	/** The roots of the tree: the home, the bookmarks of the application, then the roots of the file system. */
	private void refreshTreeRoots() {
		final List<Place> roots = new ArrayList<>();
		roots.add(new Place(ETranslate.tr("ewol.filechooser.place.home"), "home", this.home, Place.Section.PLACES));
		for (final Place bookmark : this.bookmarks) {
			if (Files.isDirectory(bookmark.path())) {
				roots.add(bookmark);
			}
		}
		for (final Path root : FileSystems.getDefault().getRootDirectories()) {
			roots.add(new Place(PathCrumb.rootLabel(root), "computer", root, Place.Section.DEVICES));
		}
		this.tree.setRoots(roots);
	}

	/** The user chose a folder in the tree: the list shows it (the tree already shows it selected, it is not told). */
	private void onTreeSelect(final TreeNode<Path> node) {
		try {
			if (this.tree.getView().isSelectionFromKeyboard()) {
				// the arrows go through the folders: the disk is read, and the history written, once they stop
				this.pendingTree = node;
				stopTreeTimer();
				this.treeTimer = every(TREE_SETTLE, this::settleTree);
				return;
			}
			this.pendingTree = null;
			stopTreeTimer();
			showTreeFolder(node, false);
		} catch (final Throwable ex) {
			LOGGER.warn("FileChooser: cannot show the folder chosen in the tree", ex);
		}
	}

	/** The arrows of the tree stopped: show the folder they stopped on. */
	private void settleTree() {
		try {
			stopTreeTimer();
			final TreeNode<Path> node = this.pendingTree;
			this.pendingTree = null;
			if (node != null) {
				showTreeFolder(node, true);
			}
		} catch (final Throwable ex) {
			LOGGER.warn("FileChooser: cannot show the folder the arrows stopped on", ex);
		}
	}

	private void stopTreeTimer() {
		if (this.treeTimer != null) {
			this.treeTimer.unsubscribe();
			this.treeTimer = null;
		}
	}

	/**
	 * Show the folder of a node of the tree in the list.
	 * @param node the node
	 * @param walk the arrows chose it: a walk through several folders is one step of the history, not one per folder
	 */
	private void showTreeFolder(final TreeNode<Path> node, final boolean walk) {
		final Path path = node.getData();
		if (path == null || path.equals(this.folder)) {
			return;
		}
		this.fromTree = true;
		try {
			this.walking = walk;
			if (walk && this.walkEntry != null && this.walkEntry.equals(this.history.current())) {
				final boolean step = this.history.revise(path);
				navigate(path, false, null);
				this.walkEntry = step ? this.history.current() : null;
			} else {
				navigate(path, true, null);
				this.walkEntry = walk ? this.history.current() : null;
			}
		} finally {
			this.fromTree = false;
			this.walking = false;
		}
	}

	/** Enter, or a double click, on a folder without sub-folders: on to its files. */
	private void onTreeActivate(final TreeNode<Path> node) {
		try {
			if (this.pendingTree != null) {
				// Enter validates the folder the arrows stopped on, now
				final TreeNode<Path> waiting = this.pendingTree;
				this.pendingTree = null;
				stopTreeTimer();
				showTreeFolder(waiting, false);
			}
			if (!node.hasChildren()) {
				this.fileList.requestFocus();
			}
		} catch (final Throwable ex) {
			LOGGER.warn("FileChooser: cannot leave the tree", ex);
		}
	}

	public boolean isShowPreview() {
		return this.preview.isVisible();
	}

	public void setShowPreview(final boolean show) {
		rememberedShowPreview = show;
		this.preview.setVisible(show);
		this.previewButton.setChecked(show);
		updatePreview();
	}

	/**
	 * @return the folder shown, and the name chosen in it when there is one
	 */
	public String getFullPath() {
		final String base = getPath();
		if (this.propertyFile.isEmpty()) {
			return base;
		}
		final String separator = base.endsWith("/") ? "" : "/";
		return base + separator + this.propertyFile;
	}

	// ========================================================================
	// Mode
	// ========================================================================

	private String defaultTitle() {
		return switch (this.mode) {
			case OPEN -> ETranslate.tr("ewol.filechooser.title.open");
			case OPEN_FOLDER -> ETranslate.tr("ewol.filechooser.title.openFolder");
			case SAVE -> ETranslate.tr("ewol.filechooser.title.save");
		};
	}

	private String defaultValidateLabel() {
		return switch (this.mode) {
			case OPEN -> ETranslate.tr("ewol.filechooser.button.open");
			case OPEN_FOLDER -> ETranslate.tr("ewol.common.select");
			case SAVE -> ETranslate.tr("ewol.filechooser.button.save");
		};
	}

	private boolean hasNameField() {
		return this.mode == Mode.SAVE || this.mode == Mode.OPEN && this.nameFieldInOpen;
	}

	private void applyMode() {
		super.setTitle(getTitle());
		this.validateButton.text(getConfirmLabel());
		final boolean nameField = hasNameField();
		this.nameLabel.setVisible(nameField);
		this.nameEntry.setVisible(nameField);
		this.newFolderButton.setVisible(!(this.mode == Mode.OPEN));
		this.fileList.setFoldersOnly(this.mode == Mode.OPEN_FOLDER);
		applyFilters();
		updateValidate();
	}

	private void applyFilters() {
		final List<FileTypeFilter> shown = shownFilters();
		final List<String> labels = new ArrayList<>();
		for (final FileTypeFilter filter : shown) {
			labels.add(filter.label());
		}
		this.filterSelect.setItems(labels);
		this.filterSelect.setSelectedIndex(0);
		this.currentFilter = shown.get(0);
		this.filterSelect.setVisible(!(this.mode == Mode.OPEN_FOLDER || this.filters.isEmpty()));
		this.fileList.setFilter(this.currentFilter);
	}

	/**
	 * @return the types of the list: those given, then "All files" to open (it is not a type to
	 *         save as); "All files" alone when none is given
	 */
	private List<FileTypeFilter> shownFilters() {
		final List<FileTypeFilter> shown = new ArrayList<>(this.filters);
		if (this.mode == Mode.OPEN && !shown.isEmpty() && !shown.contains(FileTypeFilter.ALL)) {
			shown.add(FileTypeFilter.ALL);
		}
		if (shown.isEmpty()) {
			shown.add(FileTypeFilter.ALL);
		}
		return shown;
	}

	// ========================================================================
	// Navigation
	// ========================================================================

	private Path startFolder() {
		if (this.propertyPath != null) {
			try {
				return Path.of(this.propertyPath).toAbsolutePath().normalize();
			} catch (final InvalidPathException ex) {
				LOGGER.warn("Not a path: '{}'", this.propertyPath);
			}
		}
		if (lastFolder != null && Files.isDirectory(lastFolder)) {
			return lastFolder;
		}
		return this.home;
	}

	/** Read the first folder when the dialog is shown (not when it is configured). */
	private void ensureLoaded() {
		if (this.loaded) {
			return;
		}
		this.loaded = true;
		refreshPlaces();
		Path start = startFolder();
		String select = null;
		if (Files.isRegularFile(start)) {
			select = start.getFileName().toString();
			start = start.getParent();
		}
		final Path selected = select == null ? null : start.resolve(select);
		navigate(start, true, selected);
		if (!this.propertyFile.isEmpty()) {
			setFile(this.propertyFile);
			if (this.mode == Mode.SAVE) {
				selectBaseName();
			}
		}
	}

	private void refreshPlaces() {
		final List<Place> all = new ArrayList<>(Place.standard(this.home));
		all.addAll(Place.devices(System.getProperty("user.name")));
		all.addAll(this.bookmarks);
		for (final Path recent : RECENT) {
			boolean known = false;
			for (final Place place : all) {
				known |= place.path().equals(recent);
			}
			if (!known) {
				final Path name = recent.getFileName();
				all.add(new Place(name == null ? recent.toString() : name.toString(), "history", recent,
						Place.Section.RECENT));
			}
		}
		this.places.setPlaces(all);
		if (this.folderTreeShown) {
			refreshTreeRoots();
		}
	}

	/**
	 * Show a folder.
	 * @param target the folder
	 * @param record add it to the history (not when going back or forward)
	 * @param select the entry to select in it, null for none
	 */
	private void navigate(final Path target, final boolean record, final Path select) {
		// any other way to a folder ends what the arrows of the tree were waiting for, and their walk in the history
		this.pendingTree = null;
		stopTreeTimer();
		if (!this.walking) {
			this.walkEntry = null;
		}
		final Path normalized = target.toAbsolutePath().normalize();
		final DirectoryListing listing = DirectoryListing.read(normalized);
		this.folder = normalized;
		if (record) {
			this.history.visit(normalized);
		}
		endPathEdit(false);
		if (!this.searchEntry.getText().isEmpty()) {
			this.searchEntry.setText("");
			this.fileList.getModel().setQuery("");
		}
		this.fileList.setListing(listing);
		this.pathBar.setCrumbs(PathCrumb.split(normalized, this.home));
		this.places.setCurrent(normalized);
		if (this.folderTreeShown) {
			// the folder chosen in the tree is only selected there; one reached from the list is also expanded
			this.tree.reveal(normalized, !this.fromTree, listing);
		}
		this.backButton.setDisabled(!this.history.canGoBack());
		this.forwardButton.setDisabled(!this.history.canGoForward());
		this.upButton.setDisabled(normalized.getParent() == null);
		this.newFolderButton.setDisabled(listing.failed() || !Files.isWritable(normalized));
		showError(null);
		if (select != null) {
			this.fileList.select(select);
		}
		updatePreview();
		updateValidate();
	}

	/**
	 * Show the previous folder of the history (Alt+Left).
	 */
	public void goBack() {
		final Path target = this.history.back();
		if (target != null) {
			navigate(target, false, landing(this.folder));
		}
	}

	/**
	 * Show the next folder of the history (Alt+Right).
	 */
	public void goForward() {
		final Path target = this.history.forward();
		if (target != null) {
			navigate(target, false, null);
		}
	}

	/**
	 * Show the parent folder (Backspace, Alt+Up).
	 */
	public void goUp() {
		if (this.folder != null && this.folder.getParent() != null) {
			navigate(this.folder.getParent(), true, landing(this.folder));
		}
	}

	/**
	 * The entry to select when coming back to a folder from one of its sub-folders: that
	 * sub-folder, to find one's way; none to choose a folder, since the primary button would give
	 * that sub-folder, not the folder shown.
	 * @param left the folder left
	 * @return the entry to select, null for none
	 */
	private Path landing(final Path left) {
		return this.mode == Mode.OPEN_FOLDER ? null : left;
	}

	private void onPlace(final Place place) {
		navigate(place.path(), true, null);
		this.fileList.requestFocus();
	}

	private void onCrumb(final Path target) {
		if (!target.equals(this.folder)) {
			navigate(target, true, this.folder.startsWith(target) ? landing(childOf(target, this.folder)) : null);
		}
	}

	private static Path childOf(final Path parent, final Path inside) {
		return parent.resolve(parent.relativize(inside).getName(0));
	}

	// ---- typed path ----

	private void startPathEdit() {
		this.pathBar.setVisible(false);
		this.pathEntry.setVisible(true);
		// the home folder is written "~": shorter, and Tab completes from it as well
		String text = this.folder.startsWith(this.home) ? "~/" + this.home.relativize(this.folder) : this.folder.toString();
		if (!text.endsWith("/")) {
			text += "/";
		}
		this.pathEntry.setText(text);
		this.pathEntry.requestFocus();
	}

	private boolean isEditingPath() {
		return this.pathEntry.isVisible();
	}

	private void endPathEdit(final boolean focusList) {
		if (!isEditingPath()) {
			return;
		}
		this.pathEntry.setVisible(false);
		this.pathBar.setVisible(true);
		if (focusList) {
			this.fileList.requestFocus();
		}
	}

	private void onPathEnter(final String typed) {
		final Path target = SaveTarget.resolve(this.folder, typed, this.home);
		if (target == null) {
			endPathEdit(true);
			return;
		}
		if (Files.isDirectory(target)) {
			navigate(target, true, null);
			this.fileList.requestFocus();
		} else if (Files.isRegularFile(target)) {
			navigate(target.getParent(), true, target);
			this.fileList.requestFocus();
		} else {
			showError(ETranslate.tr("ewol.filechooser.error.noFolder", typed.strip()));
		}
	}

	/**
	 * Complete the typed path (Tab).
	 * @return true when the text changed; false when there is nothing to complete: Tab then moves the focus on
	 */
	private boolean completePath() {
		final String completed = PathCompletion.complete(this.pathEntry.getText(), this.folder, this.home);
		if (completed.equals(this.pathEntry.getText())) {
			return false;
		}
		this.pathEntry.setText(completed);
		return true;
	}

	// ---- search ----

	private void onSearch(final String text) {
		this.fileList.setQuery(text);
		updatePreview();
	}

	private void onSearchEnter(final String text) {
		this.fileList.requestFocus();
		if (this.fileList.getModel().size() > 0) {
			this.fileList.select(this.fileList.getModel().get(0).path());
		}
	}

	// ---- toggles ----

	private void toggleHidden() {
		setShowHidden(!isShowHidden());
	}

	private void togglePreview() {
		setShowPreview(!isShowPreview());
	}

	private void onFilterChange(final Integer index) {
		final List<FileTypeFilter> shown = shownFilters();
		if (index == null || index < 0 || index >= shown.size()) {
			return;
		}
		final FileTypeFilter previous = this.currentFilter;
		this.currentFilter = shown.get(index);
		this.fileList.setFilter(this.currentFilter);
		// a name typed with the extension of the previous type takes the one of the new type
		final String name = this.nameEntry.getText();
		final String before = previous.defaultExtension();
		final String after = this.currentFilter.defaultExtension();
		if (this.mode == Mode.SAVE && before != null && after != null
				&& name.toLowerCase(Locale.ROOT).endsWith(before.toLowerCase(Locale.ROOT))) {
			this.nameEntry.setText(name.substring(0, name.length() - before.length()) + after);
		}
		updatePreview();
		updateValidate();
	}

	// ========================================================================
	// Selection and validation
	// ========================================================================

	private void onSelect(final FileEntry entry) {
		if (entry != null && !entry.directory() && hasNameField() && this.fileList.getSelection().size() == 1) {
			this.propertyFile = entry.name();
			this.nameEntry.setText(entry.name());
		}
		showError(null);
		updatePreview();
		updateValidate();
	}

	private void onActivate(final FileEntry entry) {
		if (entry.directory()) {
			navigate(entry.path(), true, null);
			return;
		}
		if (this.mode == Mode.OPEN) {
			finish(List.of(entry.path()));
		} else if (this.mode == Mode.SAVE) {
			this.nameEntry.setText(entry.name());
			validate();
		}
	}

	private void onNameChange(final String text) {
		this.propertyFile = text;
		showError(null);
		updateValidate();
	}

	private void updatePreview() {
		if (this.folder == null || !this.preview.isVisible()) {
			return;
		}
		this.preview.show(this.fileList.getCursorEntry(), this.folder, this.fileList.getModel().size());
	}

	private void updateValidate() {
		final boolean enabled = switch (this.mode) {
			case OPEN_FOLDER -> this.folder != null;
			case SAVE -> !this.nameEntry.getText().isBlank();
			case OPEN -> !this.fileList.getSelection().isEmpty()
					|| hasNameField() && !this.nameEntry.getText().isBlank();
		};
		this.validateButton.setDisabled(!enabled);
	}

	private void showError(final String message) {
		if (message == null) {
			if (this.errorLabel.isVisible()) {
				this.errorLabel.setVisible(false);
			}
			return;
		}
		this.errorLabel.setText(message);
		this.errorLabel.setVisible(true);
	}

	/**
	 * What the primary button does (Enter in the name field): open the folder typed or selected
	 * alone, choose the file(s) or the folder, ask before replacing a file.
	 */
	public void validate() {
		if (this.folder == null) {
			return;
		}
		final ChooserChoice.Outcome outcome = ChooserChoice.decide(this.mode, hasNameField(), this.folder, this.home,
				this.nameEntry.getText(), this.fileList.getSelection(),
				ChooserChoice.extensionFilter(this.mode, hasNameField(), this.currentFilter, this.propertyFilterExtension));
		switch (outcome.action()) {
			case OPEN_FOLDER -> {
				navigate(outcome.folder(), true, null);
				if (outcome.clearName()) {
					this.nameEntry.setText("");
				}
			}
			case CHOOSE -> finish(outcome.paths());
			case ASK_REPLACE -> confirmReplace(outcome.paths().get(0));
			case ERROR -> showError(outcome.error());
			case NOTHING -> {
				// nothing chosen yet
			}
		}
	}

	private void confirmReplace(final Path target) {
		final Window windows = getShownWindow();
		if (windows == null) {
			finish(List.of(target));
			return;
		}
		final Path parent = target.getParent();
		final Column message = Column.of(
				new Label(ETranslate.tr("ewol.filechooser.replace.message",
						parent.getFileName() == null ? parent : parent.getFileName())),
				Label.muted(ETranslate.tr("ewol.filechooser.replace.detail"))).gap(6);
		// Escape or Cancel gives the focus back to the chooser; Enter replaces
		Dialog.confirm(ETranslate.tr("ewol.filechooser.replace.title", target.getFileName()), "")
				.content(message)
				.confirmButton(ETranslate.tr("ewol.filechooser.replace.button"), ButtonVariant.DANGER)
				.onConfirm(() -> finish(List.of(target)))
				.onCancel(this::focusMain)
				.minWidth(420)
				.show(windows);
	}

	private void askNewFolder() {
		final Window windows = getShownWindow();
		if (windows == null || this.folder == null) {
			return;
		}
		// Enter creates (also from the name); a name refused, or a folder that cannot be made, keeps it open with why;
		// Escape or Cancel gives the focus back to the chooser
		Dialog.prompt(ETranslate.tr("ewol.filechooser.newFolder.title"),
				ETranslate.tr("ewol.filechooser.newFolder.message", folderName()))
				.text(ETranslate.tr("ewol.filechooser.newFolder.default"))
				.validator(this::createFolder)
				.confirmButton(ETranslate.tr("ewol.filechooser.newFolder.button"))
				.onConfirm(() -> this.fileList.requestFocus())
				.onCancel(this::focusMain)
				.minWidth(400)
				.show(windows);
	}

	/** Give the focus back to the part of the chooser a key goes to. */
	private void focusMain() {
		if (this.mode == Mode.SAVE) {
			this.nameEntry.requestFocus();
		} else {
			this.fileList.requestFocus();
		}
	}

	private String folderName() {
		final Path name = this.folder.getFileName();
		return name == null ? this.folder.toString() : name.toString();
	}

	/**
	 * Create a folder in the folder shown and select it.
	 * @param typed the name typed
	 * @return why it was not created, null when it was
	 */
	private String createFolder(final String typed) {
		final String problem = SaveTarget.checkFolderName(typed);
		if (problem != null) {
			return problem;
		}
		final Path created = this.folder.resolve(typed.strip());
		try {
			Files.createDirectory(created);
		} catch (final FileAlreadyExistsException ex) {
			return ETranslate.tr("ewol.filechooser.newFolder.exists", typed.strip());
		} catch (final IOException | SecurityException ex) {
			return ETranslate.tr("ewol.filechooser.newFolder.failed");
		}
		navigate(this.folder, false, created);
		return null;
	}

	private void selectBaseName() {
		final String name = this.nameEntry.getText();
		final int dot = name.lastIndexOf('.');
		this.nameEntry.select(0, dot > 0 ? dot : name.length());
	}

	/**
	 * Give the paths chosen and close.
	 * @param paths the paths
	 */
	private void finish(final List<Path> paths) {
		if (paths.isEmpty()) {
			return;
		}
		lastFolder = this.folder;
		final Path first = paths.get(0);
		remember(this.mode == Mode.OPEN_FOLDER ? first : first.getParent());
		final SortKey key = this.fileList.getModel().getSortKey();
		rememberedSortKey = key;
		rememberedAscending = this.fileList.getModel().isAscending();
		if (first.getFileName() != null && this.mode != Mode.OPEN_FOLDER) {
			this.propertyFile = first.getFileName().toString();
		}
		LOGGER.trace("Chosen: {}", paths);
		this.chosen = List.copyOf(paths);
		close(CloseResult.CONFIRMED);
	}

	/** Confirmed: the paths chosen go to the {@link #CONFIRM} listeners (a confirm without a choice gives none). */
	@Override
	protected void onClosing(final CloseResult result) {
		final List<Path> paths = this.chosen;
		this.chosen = List.of();
		if (result == CloseResult.CONFIRMED && !paths.isEmpty()) {
			emit(CONFIRM, paths);
		}
	}

	private static void remember(final Path chosen) {
		if (chosen == null) {
			return;
		}
		RECENT.remove(chosen);
		RECENT.add(0, chosen);
		while (RECENT.size() > RECENT_MAX) {
			RECENT.remove(RECENT.size() - 1);
		}
	}

	// ========================================================================
	// Events
	// ========================================================================

	@Override
	protected void onGetFocus() {
		ensureLoaded();
		focusMain();
	}

	@Override
	protected void onLayout() {
		ensureLoaded();
		super.onLayout();
		sizeTheTree();
	}

	/**
	 * Give the split its first position: the width of the tree from the theme ({@code width} of the style
	 * {@code FileChooser.tree}), once the split has a width. Later layouts keep what the user dragged.
	 */
	private void sizeTheTree() {
		if (!this.folderTreeShown || this.treeSized || this.split.getSize().x() <= 0.0f) {
			return;
		}
		this.treeSized = true;
		final float width = px(this.tree.getView().getStyle().number("width", this.tree.getView().getStyleState(), 240.0f));
		this.split.setSplitPosition(Math.max(0.1f, Math.min(0.5f, width / this.split.getSize().x())));
	}

	/**
	 * The keys of the whole dialog. A dialog sees the keys before the widget that has the focus:
	 * what it does not take goes on to that widget. Escape and Enter are the dialog's
	 * ({@link #onEscape()}, the default button).
	 */
	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down) {
			return false;
		}
		final KeySpecial special = event.specialKey();
		final boolean ctrl = special != null && special.getCtrl();
		final boolean alt = special != null && special.getAlt();
		if (alt && !ctrl) {
			if (event.type() == KeyKeyboard.LEFT) {
				goBack();
				return true;
			}
			if (event.type() == KeyKeyboard.RIGHT) {
				goForward();
				return true;
			}
			if (event.type() == KeyKeyboard.UP) {
				goUp();
				return true;
			}
		}
		if (event.type() == KeyKeyboard.DOWN && this.searchEntry.isFocused() && this.fileList.getModel().size() > 0) {
			onSearchEnter(this.searchEntry.getText());
			return true;
		}
		if (event.type() != KeyKeyboard.CHARACTER || event.getChar() == null) {
			return false;
		}
		final char typed = event.getChar();
		if (ctrl && !alt) {
			final char letter = typed < 0x20 ? (char) (typed + 'a' - 1) : Character.toLowerCase(typed);
			switch (letter) {
				case 'l':
					startPathEdit();
					return true;
				case 'f':
					this.searchEntry.requestFocus();
					return true;
				case 'h':
					toggleHidden();
					return true;
				default:
					return false;
			}
		}
		// Tab completes the typed path; with nothing to complete, and Shift+Tab always, it moves the focus
		if (typed == '\t' && !(special != null && special.getShift()) && isEditingPath() && this.pathEntry.isFocused()
				&& completePath()) {
			return true;
		}
		return super.onEventEntry(event);
	}

	/**
	 * Escape leaves what is being edited first (the typed path, then the search), then cancels.
	 */
	@Override
	protected boolean onEscape() {
		if (isEditingPath()) {
			endPathEdit(true);
		} else if (this.searchEntry.isFocused() && !this.searchEntry.getText().isEmpty()) {
			this.searchEntry.setText("");
			onSearch("");
		} else {
			cancel();
		}
		return true;
	}

	/**
	 * Add a listener of a closing {@link org.atriasoft.ewol.widget.CloseResult#CONFIRMED}: it runs once per closing,
	 * whatever the number of paths chosen, and does not get them ({@link #onConfirm(Consumer)} runs once per path,
	 * {@link #onConfirmAll(Consumer)} once with all of them).
	 * A lambda picks the overload by its parameter list ({@code () -> ...} or {@code value -> ...}); a method reference
	 * to an overloaded method ({@code onConfirm(System.out::println)}) does not compile as it fits both: write the
	 * lambda.
	 * @param listener the listener (not null)
	 * @return this
	 */
	@Override
	public FileChooser onConfirm(final Runnable listener) {
		super.onConfirm(listener);
		return this;
	}

	/**
	 * The content of a file chooser is its places, its list and its preview: it is not replaced (a dialog of your own is {@code Dialog.create().content(widget)}).
	 * A {@code Dialog} subclass keeps the content API of the dialog: this one refuses it (see doc/API_CONVENTIONS.md).
	 * @param widget ignored
	 * @throws IllegalStateException always
	 */
	@Override
	public void setContent(final Widget widget) {
		throw refuse("setContent(widget)");
	}

	/**
	 * The content of a file chooser is its places, its list and its preview: it is not taken away.
	 * @throws IllegalStateException always
	 */
	@Override
	public void clearContent() {
		throw refuse("clearContent()");
	}

	/**
	 * A file chooser has no content of yours: its body (its places, its list and its preview) is its own and stays out of reach.
	 * @return null always
	 */
	@Override
	public Widget getContent() {
		return null;
	}

	private static IllegalStateException refuse(final String call) {
		return new IllegalStateException("FileChooser." + call + ": a file chooser is made of its places, its list and its preview and nothing else, "
				+ "it has no content of yours; Dialog.create().content(widget) builds a dialog of your own");
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Dialog
	@Override
	public FileChooser skin(final DialogSkin skin) {
		super.skin(skin);
		return this;
	}

	@Override
	public FileChooser button(final String label, final Runnable action) {
		super.button(label, action);
		return this;
	}

	@Override
	public FileChooser button(final String label) {
		super.button(label);
		return this;
	}

	@Override
	public FileChooser primaryButton(final String label, final Runnable action) {
		super.primaryButton(label, action);
		return this;
	}

	@Override
	public FileChooser primaryButton(final String label) {
		super.primaryButton(label);
		return this;
	}

	@Override
	public FileChooser cancelButton(final String label) {
		super.cancelButton(label);
		return this;
	}

	@Override
	public FileChooser cancelButton() {
		super.cancelButton();
		return this;
	}

	@Override
	public FileChooser confirmButton(final String label) {
		super.confirmButton(label);
		return this;
	}

	@Override
	public FileChooser confirmButton(final String label, final ButtonVariant variant) {
		super.confirmButton(label, variant);
		return this;
	}

	@Override
	public FileChooser onCancel(final Runnable listener) {
		super.onCancel(listener);
		return this;
	}

	@Override
	public FileChooser addFooter(final Widget widget) {
		super.addFooter(widget);
		return this;
	}

	@Override
	public FileChooser content(final Widget widget) {
		super.content(widget);
		return this;
	}

	// from Popup
	@Override
	public FileChooser placement(final Alignment placement) {
		super.placement(placement);
		return this;
	}

	@Override
	public FileChooser windowMargin(final float margin) {
		super.windowMargin(margin);
		return this;
	}

	@Override
	public FileChooser windowMargin(final float vertical, final float horizontal) {
		super.windowMargin(vertical, horizontal);
		return this;
	}

	@Override
	public FileChooser windowMargin(final float top, final float right, final float bottom, final float left) {
		super.windowMargin(top, right, bottom, left);
		return this;
	}

	@Override
	public FileChooser size(final float width, final float height) {
		super.size(width, height);
		return this;
	}

	@Override
	public FileChooser sizePercent(final float widthPercent, final float heightPercent) {
		super.sizePercent(widthPercent, heightPercent);
		return this;
	}

	@Override
	public FileChooser show() {
		super.show();
		return this;
	}

	@Override
	public FileChooser show(final Window window) {
		super.show(window);
		return this;
	}

	@Override
	public FileChooser onClose(final Consumer<CloseResult> listener) {
		super.onClose(listener);
		return this;
	}

	@Override
	public FileChooser cancelAction(final Runnable action) {
		super.cancelAction(action);
		return this;
	}

	@Override
	public FileChooser closeOnOutsideClick(final boolean closeOnOutside) {
		super.closeOnOutsideClick(closeOnOutside);
		return this;
	}

	// from AbstractBox
	@Override
	public FileChooser borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public FileChooser borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public FileChooser background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public FileChooser transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public FileChooser border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public FileChooser cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public FileChooser padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public FileChooser padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public FileChooser padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public FileChooser margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public FileChooser margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public FileChooser margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public FileChooser onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public FileChooser onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public FileChooser id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public FileChooser tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public FileChooser tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public FileChooser shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public FileChooser visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public FileChooser grow() {
		super.grow();
		return this;
	}

	@Override
	public FileChooser grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public FileChooser stretch() {
		super.stretch();
		return this;
	}

	@Override
	public FileChooser stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public FileChooser align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public FileChooser minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public FileChooser minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public FileChooser minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public FileChooser maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public FileChooser maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public FileChooser maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public FileChooser width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public FileChooser height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public FileChooser widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public FileChooser heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public FileChooser clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public FileChooser clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public FileChooser focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public FileChooser tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public FileChooser style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public FileChooser disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public FileChooser cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
