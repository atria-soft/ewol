package sample.atriasoft.ewol;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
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
	static final Uri MEDIEVAL_PACK = Uri.valueOf("DATA:theme/medieval");
	private static final String USAGE = """
			ewol Showcase options:
			  --theme=system|light|dark|medieval   start in this theme (system: the light or dark preference of the desktop;
			                       medieval: the theme pack DATA:theme/medieval)
			  --lang=en|fr         start in this language
			  --page=NAME|N        start on a page: buttons, form, dialogs, files, color, lists, popovers, shapes, images, text, motion,
			                       pages, keys, notes, small, more, cursors, resizable, dates, navigation, code, dragdrop, charts,
			                       progress, windows, media, formats, steps, radial, editor (or 1 to 30)
			  --start-dir=PATH     folder where the file chooser opens (default: the home folder)
			  --dump=FILE          write the layout of the window as text in FILE after the first layout, and again at each
			                       Ctrl+Shift+D (the same text as tools/showcase-dump.sh)
			  --help               this help""";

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

	/** @return the names of the pages, in the order of the sidebar */
	static List<String> pageNames() {
		return List.of(Showcase.PAGE_NAMES);
	}

	/**
	 * @param option a page name or its number from 1
	 * @return the index of the page, from 0, or -1 when there is no such page
	 */
	static int pageIndex(final String option) {
		for (int iii = 0; iii < Showcase.PAGE_NAMES.length; iii++) {
			if (Showcase.PAGE_NAMES[iii].equalsIgnoreCase(option) || Integer.toString(iii + 1).equals(option)) {
				return iii;
			}
		}
		return -1;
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
				System.out.println(Showcase.USAGE);
				return;
			} else {
				System.err.println("Showcase: unknown option: " + arg + "\n" + Showcase.USAGE);
				System.exit(2);
				return;
			}
		}
		Ewol.init();
		Uri.setApplication(Showcase.class, "test-ewol/");
		ETranslate.addPath("showcase", new Uri("TRANSLATE", "showcase"));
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

	private static final String[] PAGE_NAMES = { "buttons", "form", "dialogs", "files", "color", "lists", "popovers", "shapes",
			"images", "text", "motion", "pages", "keys", "notes", "small", "more", "cursors", "resizable", "dates", "navigation", "code",
			"dragdrop", "charts", "progress", "windows", "media", "formats", "steps", "radial", "editor" };

	private final List<ShowcasePage> pages = List.of(new ShowcaseButtonsPage(), new ShowcaseFormPage(),
			new ShowcaseDialogsPage(), new ShowcaseFilePage(), new ShowcaseColorPage(), new ShowcaseListsPage(),
			new ShowcasePopoversPage(), new ShowcaseShapesPage(), new ShowcaseImagesPage(), new ShowcaseTextPage(),
			new ShowcaseMotionPage(), new ShowcasePagesPage(), new ShowcaseKeysPage(), new ShowcaseNotesPage(),
			new ShowcaseSmallPage(), new ShowcaseMorePage(), new ShowcaseCursorsPage(), new ShowcaseResizablePage(),
			new ShowcaseDatesPage(), new ShowcaseNavigationPage(), new ShowcaseCodePage(), new ShowcaseDragDropPage(),
			new ShowcaseChartsPage(), new ShowcaseProgressPage(), new ShowcaseWindowsPage(), new ShowcaseMediaPage(),
			new ShowcaseFormatsPage(), new ShowcaseStepsPage(), new ShowcaseRadialPage(), new ShowcaseEditorPage());
	private final List<Button> sideButtons = new ArrayList<>();
	private ScrollView scroll;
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
		// A form: Tab from nothing goes to the first field.
		tabFromNothing(true);
		// the layout as text, to check the page without a screenshot: at each Ctrl+Shift+D when --dump is given
		if (Showcase.optionDump != null) {
			shortcut("ctrl+shift+d", this::writeDump);
		}
		build();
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
		final boolean french = "FR".equals(ETranslate.getLanguageLoaded());
		final Select<String> lang = Select.create("English", "Français").selectedIndex(french ? 1 : 0);
		lang.onChange((index, text) -> {
			ETranslate.setLanguage(index == 1 ? "fr" : "en");
			build();
		});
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
	private void select(final int index) {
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
