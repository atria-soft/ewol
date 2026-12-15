package sample.atriasoft.ewol;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.logging.LogManager;

import org.atriasoft.etk.Configs;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.testing.LayoutDump;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.command.Command;
import org.atriasoft.ewol.widget.command.CommandPalette;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The lab of ewol: one window to try the widgets, the dialogs, the file chooser, the color picker, the lists,
 * the popovers, tooltips and toasts, the shapes and borders, images in themes, with a switch of theme (light, dark) and of language (English, French).
 * A sidebar lists the pages, each page tells what to try and which keys.
 *
 * <p>Launch it with {@code ewol/tools/showcase.sh} (options {@code --theme=dark}, {@code --lang=fr},
 * {@code --page=form}, {@code --start-dir=PATH}, {@code --help}).</p>
 */
public class Showcase extends Window {
	private static final Logger LOGGER = LoggerFactory.getLogger(Showcase.class);
	/** The name of the medieval theme pack, and its folder (theme.json, images/, fonts/, sounds/). */
	private static final String MEDIEVAL = "medieval";
	public static final Uri MEDIEVAL_PACK = Uri.valueOf("DATA:theme/medieval");
	private static final String USAGE = """
			ewol Showcase options:
			  --theme=system|light|dark|medieval   start in this theme (system: the light or dark preference of the desktop;
			                       medieval: the theme pack DATA:theme/medieval)
			  --lang=en|fr         start in this language
			  --page=NAME|N        start on a page, by name or by number (the pages are listed after the options)
			  --start-dir=PATH     folder where the file chooser opens (default: the home folder)
			  --dump=FILE          write the layout of the window as text in FILE after the first layout, and again at each
			                       Ctrl+Shift+D (the same text as tools/showcase-dump.sh)
			  --help               this help""";

	/** The usage, and the pages with their numbers (read from the list of the pages). */
	static String usage() {
		return USAGE + "\n\n" + pageList();
	}

	/** @return the pages with their numbers, one by line, for the help of the tools */
	static String pageList() {
		final StringBuilder text = new StringBuilder("Pages (--page=NAME or --page=N):");
		for (int iii = 0; iii < PAGES.size(); iii++) {
			text.append("\n  ").append(iii + 1).append(' ').append(PAGES.get(iii).name());
		}
		return text.toString();
	}

	private static String optionTheme;
	private static String optionLang;
	private static String optionPage;
	private static String optionStartDir;
	private static String optionDump;

	/** The folder where the file chooser of the Showcase opens, or null for the home folder. */
	static String startDir() {
		return Showcase.optionStartDir;
	}

	/** @param dir the folder where the file chooser opens, null for the home folder */
	static void setStartDir(final String dir) {
		Showcase.optionStartDir = dir;
	}

	/** @return a new page object of the list, bound to its name (for the tests) */
	static ShowcasePage newPage(final int index) {
		final PageEntry entry = Showcase.PAGES.get(index);
		final ShowcasePage page = entry.factory().get();
		page.bind(entry.name());
		return page;
	}

	/** @return the names of the pages, in the order of the sidebar */
	static List<String> pageNames() {
		final List<String> names = new ArrayList<>();
		for (final PageEntry entry : Showcase.PAGES) {
			names.add(entry.name());
		}
		return names;
	}

	/**
	 * @param option a page name or its number from 1
	 * @return the index of the page, from 0, or -1 when there is no such page
	 */
	static int pageIndex(final String option) {
		for (int iii = 0; iii < Showcase.PAGES.size(); iii++) {
			if (Showcase.PAGES.get(iii).name().equalsIgnoreCase(option) || Integer.toString(iii + 1).equals(option)) {
				return iii;
			}
		}
		return -1;
	}

	private static List<ShowcasePage> makePages() {
		final List<ShowcasePage> made = new ArrayList<>();
		for (final PageEntry entry : Showcase.PAGES) {
			final ShowcasePage page = entry.factory().get();
			page.bind(entry.name());
			made.add(page);
		}
		return made;
	}

	/**
	 * Tells ETranslate where the texts of the Showcase are: the folder {@code common} and one folder for each page
	 * of the list, so a page added by one change adds a folder and edits no shared file.
	 */
	public static void addTranslations() {
		ETranslate.addPath("showcase", new Uri("TRANSLATE", "showcase/common"));
		for (final PageEntry entry : Showcase.PAGES) {
			ETranslate.addPath("showcase." + entry.name(), new Uri("TRANSLATE", "showcase/" + entry.name()));
		}
	}

	/** Starts the Showcase alone. */
	public static void main(final String[] args) {
		LogManager.getLogManager().reset();
		for (final String arg : args) {
			if (arg.startsWith("--theme=")) {
				Showcase.optionTheme = arg.substring("--theme=".length());
			} else if (arg.startsWith("--lang=")) {
				Showcase.optionLang = arg.substring("--lang=".length());
			} else if (arg.startsWith("--page=")) {
				Showcase.optionPage = arg.substring("--page=".length());
			} else if (arg.startsWith("--start-dir=")) {
				Showcase.optionStartDir = arg.substring("--start-dir=".length());
			} else if (arg.startsWith("--dump=")) {
				Showcase.optionDump = arg.substring("--dump=".length());
			} else if (arg.equals("--help") || arg.equals("-h")) {
				System.out.println(Showcase.usage());
				return;
			} else {
				System.err.println("Showcase: unknown option: " + arg + "\n" + Showcase.usage());
				System.exit(2);
				return;
			}
		}
		Ewol.init();
		Uri.setApplication(Showcase.class, "test-ewol/");
		Showcase.addTranslations();
		// the window manager's view of the window: its class (taskbar grouping) and its icon
		Ewol.setApplicationName("Showcase");
		Ewol.setIcon(Uri.valueOf("DATA:showcase-icon.svg"));
		Ewol.run(new String[0], context -> {
			context.setSize(new Vector2f(1280, 800));
			// ewol plays no sound itself: the Showcase plugs a small javax.sound player (the "Motion and sound" page)
			ThemeManager.setSoundPlayer(new ShowcaseSoundPlayer());
			Configs.getConfigFonts().set("FreeSans", 12);
			if (Showcase.optionLang != null) {
				ETranslate.setLanguage(Showcase.optionLang);
			}
			if ("system".equalsIgnoreCase(Showcase.optionTheme)) {
				ThemeManager.followSystem();
			} else if ("dark".equalsIgnoreCase(Showcase.optionTheme)) {
				ThemeManager.set(Theme.DARK);
			} else if ("light".equalsIgnoreCase(Showcase.optionTheme)) {
				ThemeManager.set(Theme.LIGHT);
			} else if (MEDIEVAL.equalsIgnoreCase(Showcase.optionTheme)) {
				ThemeManager.load(MEDIEVAL_PACK);
			}
			context.show(new Showcase());
		});
	}

	/** A page of the sidebar: its name and how to make it. */
	private record PageEntry(String name, Supplier<ShowcasePage> factory) {
	}

	/**
	 * THE list of the pages, in the order of the sidebar: the only place that names them. The number of a page
	 * ({@code --page=N}) is its rank here; the texts of a page are the keys {@code showcase.NAME.*} of the folder
	 * {@code translate/showcase/NAME/} (title {@code showcase.page.NAME}, help {@code showcase.NAME.help.1...}).
	 * To add a page: a line here, a {@code ShowcaseXxxPage} class, a folder of translations.
	 */
	private static final List<PageEntry> PAGES = List.of(
			new PageEntry("buttons", ShowcaseButtonsPage::new),
			new PageEntry("form", ShowcaseFormPage::new),
			new PageEntry("dialogs", ShowcaseDialogsPage::new),
			new PageEntry("files", ShowcaseFilePage::new),
			new PageEntry("color", ShowcaseColorPage::new),
			new PageEntry("lists", ShowcaseListsPage::new),
			new PageEntry("popovers", ShowcasePopoversPage::new),
			new PageEntry("shapes", ShowcaseShapesPage::new),
			new PageEntry("images", ShowcaseImagesPage::new),
			new PageEntry("text", ShowcaseTextPage::new),
			new PageEntry("motion", ShowcaseMotionPage::new),
			new PageEntry("pages", ShowcasePagesPage::new),
			new PageEntry("keys", ShowcaseKeysPage::new),
			new PageEntry("notes", ShowcaseNotesPage::new),
			new PageEntry("small", ShowcaseSmallPage::new),
			new PageEntry("more", ShowcaseMorePage::new),
			new PageEntry("cursors", ShowcaseCursorsPage::new),
			new PageEntry("resizable", ShowcaseResizablePage::new),
			new PageEntry("dates", ShowcaseDatesPage::new),
			new PageEntry("navigation", ShowcaseNavigationPage::new),
			new PageEntry("code", ShowcaseCodePage::new),
			new PageEntry("dragdrop", ShowcaseDragDropPage::new),
			new PageEntry("charts", ShowcaseChartsPage::new),
			new PageEntry("progress", ShowcaseProgressPage::new),
			new PageEntry("windows", ShowcaseWindowsPage::new),
			new PageEntry("media", ShowcaseMediaPage::new),
			new PageEntry("map", ShowcaseMapPage::new),
			new PageEntry("formats", ShowcaseFormatsPage::new),
			new PageEntry("steps", ShowcaseStepsPage::new),
			new PageEntry("radial", ShowcaseRadialPage::new),
			new PageEntry("editor", ShowcaseEditorPage::new),
			new PageEntry("properties", ShowcasePropertiesPage::new),
			new PageEntry("commands",ShowcaseCommandsPage::new),
			new PageEntry("gallery", ShowcaseGalleryPage::new));

	private final List<ShowcasePage> pages = makePages();
	private final List<Button> sideButtons = new ArrayList<>();
	private ScrollView scroll;
	private final CommandPalette palette = CommandPalette.create();
	private int current;
	/** The page on screen, told when it is left. */
	private ShowcasePage shown = null;

	/** The Showcase on the page of the {@code --page} option (the first one without it). */
	public Showcase() {
		this(pageFromOption());
	}

	/** @param page the page to start on, its index from 0 */
	Showcase(final int page) {
		this.current = page;
		// Ctrl+K on any page: the palette keeps its recent commands across the rebuilds of the window
		this.palette.install(this);
		// A form: Tab from nothing goes to the first field.
		tabFromNothing(true);
		// the layout as text, to check the page without a screenshot: at each Ctrl+Shift+D when --dump is given
		if (Showcase.optionDump != null) {
			shortcut("ctrl+shift+d", this::writeDump);
		}
		build();
		// the texts of the pages are written with tr: rebuilt at each change of language, the one of the menu and the
		// one the desktop gives (ETranslate follows the session's locale.conf while the language menu says System)
		ETranslate.onLanguageChange(this, (self, language) -> self.build());
	}

	private static int pageFromOption() {
		final String option = Showcase.optionPage;
		return option == null ? 0 : Math.max(0, pageIndex(option));
	}

	private boolean dumped = false;

	@Override
	protected void onLayout() {
		super.onLayout();
		// once after the first layout: the sizes are known then (a later change is dumped with Ctrl+Shift+D)
		if (Showcase.optionDump != null && !this.dumped && this.size.x() > 0) {
			this.dumped = true;
			Ewol.runLater(this::writeDump);
		}
	}

	/** Writes the layout of the window as text in the file of {@code --dump}. */
	private void writeDump() {
		try {
			Files.writeString(Path.of(Showcase.optionDump), LayoutDump.of(this) + "\n");
			LOGGER.info("Layout written in {}", Showcase.optionDump);
		} catch (final Throwable ex) {
			LOGGER.error("Can not write the layout in {}", Showcase.optionDump, ex);
		}
	}

	/** Builds the whole window: the texts are translated at construction, so a language switch calls it again. */
	private void build() {
		setTitle(ShowcasePage.tr("showcase.title"));
		this.sideButtons.clear();
		final Column side = Column.create().gap(4).padding(4);
		for (int iii = 0; iii < this.pages.size(); iii++) {
			final int index = iii;
			final Button button = Button.create(ShowcasePage.tr(this.pages.get(iii).titleKey()),
					() -> select(index)).variant(ButtonVariant.FLAT);
			button.stretch();
			this.sideButtons.add(button);
			side.add(button);
		}
		side.align(Alignment.TOP);
		// the list of pages scrolls by itself: its height must not push the page past the bottom of the window
		// its width is the list's own (the longest name of the language, the font, the scale of the interface) and
		// the scrollbar: a ScrollView only takes 100 pixels of a larger content, and does not grow in a row
		final ScrollView sideScroll = new ScrollView() {
			@Override
			protected void measure() {
				super.measure();
				this.minSize = new Vector2f(side.getMeasuredMinSize().x() + px(SCROLLBAR_WIDTH), this.minSize.y());
			}
		};
		sideScroll.content(side).showHorizontal(false).grow(0.0f);
		final Box sidebar = Box.panel(sideScroll);
		sidebar.padding(4);
		sidebar.stretch();

		this.scroll = ScrollView.create();
		select(this.current);

		final Row body = Row.of(sidebar, this.scroll).gap(12).grow();
		setContent(Column.of(body).gap(12).padding(12));
		this.palette.setCommands(commands());
	}

	/** Opens the command palette (the button of the commands page). */
	void openCommands() {
		this.palette.open(this);
	}

	/**
	 * Goes to a page by its name or number (the console of the commands page).
	 *
	 * @return false when there is no such page
	 */
	boolean openPage(final String option) {
		final int index = Showcase.pageIndex(option);
		if (index < 0) {
			return false;
		}
		select(index);
		return true;
	}

	/**
	 * Switches the theme by its name: light, dark or medieval (the console of the commands page).
	 *
	 * @return false when there is no such theme
	 */
	static boolean switchTheme(final String name) {
		final int index = switch (name.toLowerCase()) {
			case "light" -> 1;
			case "dark" -> 2;
			case "medieval" -> 3;
			default -> -1;
		};
		if (index < 0) {
			return false;
		}
		applyTheme(index);
		return true;
	}

	/** The commands of the palette: a page to go to, the theme and the language (the last two ask for a choice). */
	private List<Command> commands() {
		final List<Command> list = new ArrayList<>();
		final String pageCategory = ShowcasePage.tr("showcase.commands.category.page");
		for (int iii = 0; iii < this.pages.size(); iii++) {
			final int index = iii;
			final String title = ShowcasePage.tr(this.pages.get(iii).titleKey());
			list.add(Command.of("page." + iii, title).category(pageCategory).keywords(ShowcasePage.tr("showcase.commands.keyword.page"))
					.action(() -> select(index)));
		}
		list.add(Command.of("theme", ShowcasePage.tr("showcase.commands.theme")).keywords("dark", "light", "medieval")
				.choices(() -> List.of(
						Command.of("theme.system", ShowcasePage.tr("showcase.theme.system")).action(() -> applyTheme(0)),
						Command.of("theme.light", ShowcasePage.tr("showcase.theme.light")).action(() -> applyTheme(1)),
						Command.of("theme.dark", ShowcasePage.tr("showcase.theme.dark")).action(() -> applyTheme(2)),
						Command.of("theme.medieval", ShowcasePage.tr("showcase.theme.medieval")).action(() -> applyTheme(3)))));
		list.add(Command.of("language", ShowcasePage.tr("showcase.commands.language")).keywords("english", "francais")
				.choices(() -> List.of(
						Command.of("lang.system", ShowcasePage.tr("showcase.theme.system")).action(() -> ETranslate.setLanguage(null)),
						Command.of("lang.en", "English").action(() -> ETranslate.setLanguage("en")),
						Command.of("lang.fr", "Français").action(() -> ETranslate.setLanguage("fr")))));
		return list;
	}

	/**
	 * The theme and the language, two Selects at the right of the title of the page: the same line holds the title
	 * and these controls, over the full width of the page.
	 */
	private Widget headerTools() {
		// System follows the light or dark preference of the desktop (ThemeManager.followSystem); the others stay
		// as they were chosen. The Select shows the theme in use, so a page rebuilt later (another page, a new
		// language) reads the state from the manager and not from a field of its own.
		final String themeName = ThemeManager.getBase().getName();
		final int themeIndex = ThemeManager.isFollowingSystem() ? 0
				: Theme.DARK.equals(themeName) ? 2 : MEDIEVAL.equals(themeName) ? 3 : 1;
		final Select<String> theme = Select.create(ShowcasePage.tr("showcase.theme.system"),
				ShowcasePage.tr("showcase.theme.light"), ShowcasePage.tr("showcase.theme.dark"),
				ShowcasePage.tr("showcase.theme.medieval")).selectedIndex(themeIndex);
		theme.onChange((index, text) -> applyTheme(index));
		// System follows the language of the desktop (ETranslate.setLanguage(null)), the others hold theirs
		final boolean french = "FR".equals(ETranslate.getLanguageLoaded());
		final int langIndex = !ETranslate.isLanguageSet() ? 0 : french ? 2 : 1;
		final Select<String> lang = Select.create(ShowcasePage.tr("showcase.theme.system"), "English", "Français")
				.selectedIndex(langIndex);
		// the language listener of the window rebuilds the pages
		lang.onChange((index, text) -> ETranslate.setLanguage(index == 0 ? null : index == 2 ? "fr" : "en"));
		return Row.of(new Label(ShowcasePage.tr("showcase.theme")), theme,
				new Label(ShowcasePage.tr("showcase.language")), lang).gap(8);
	}

	/** Switches to the theme of an entry of the theme Select: system, light, dark, medieval. */
	private static void applyTheme(final int index) {
		try {
			switch (index) {
				case 0 -> ThemeManager.followSystem();
				case 2 -> ThemeManager.set(Theme.DARK);
				// a theme pack: theme.json and its images, font and sounds, in one folder
				case 3 -> ThemeManager.load(MEDIEVAL_PACK);
				default -> ThemeManager.set(Theme.LIGHT);
			}
		} catch (final Throwable ex) {
			LOGGER.error("Can not switch the theme", ex);
		}
	}

	/** Shows a page: it is built again each time, so it starts as new (the page before goes with its timers). */
	void select(final int index) {
		if (this.shown != null) {
			this.shown.onLeave();
		}
		this.current = index;
		this.shown = this.pages.get(index);
		for (int iii = 0; iii < this.sideButtons.size(); iii++) {
			this.sideButtons.get(iii).checked(iii == index);
		}
		this.scroll.content(this.pages.get(index).create(headerTools()));
		this.scroll.scrollToTop();
	}
}
