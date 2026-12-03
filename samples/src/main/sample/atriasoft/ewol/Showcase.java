package sample.atriasoft.ewol;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.LogManager;

import org.atriasoft.esignal.Connection;
import org.atriasoft.etk.Configs;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.context.EwolApplication;
import org.atriasoft.ewol.context.EwolContext;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.Sizer;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.Windows;

/**
 * The lab of ewol: one window to try the widgets, the dialogs, the file chooser, the color picker, the lists,
 * the popovers, tooltips and toasts, with a switch of theme (light, dark) and of language (English, French).
 * A sidebar lists the pages, each page tells what to try and which keys.
 *
 * <p>Launch it with {@code ewol/tools/showcase.sh} (options {@code --theme=dark}, {@code --lang=fr},
 * {@code --page=form}, {@code --start-dir=PATH}, {@code --help}).</p>
 */
public class Showcase extends Windows {
	private static final String USAGE = """
			ewol Showcase options:
			  --theme=light|dark   start in this theme
			  --lang=en|fr         start in this language
			  --page=NAME|N        start on a page: buttons, form, dialogs, files, color, lists, popovers (or 1 to 7)
			  --start-dir=PATH     folder where the file chooser opens (default: the home folder)
			  --help               this help""";

	private static String optionTheme;
	private static String optionLang;
	private static String optionPage;
	private static String optionStartDir;

	/** The folder where the file chooser of the Showcase opens, or null for the home folder. */
	static String startDir() {
		return Showcase.optionStartDir;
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
			} else {
				System.out.println(Showcase.USAGE);
				return;
			}
		}
		Ewol.init();
		Uri.setApplication(Showcase.class, "test-ewol/");
		ETranslate.addPath("showcase", new Uri("TRANSLATE", "showcase"));
		Ewol.run(new Application(), new String[0]);
	}

	/** The application that shows the Showcase. */
	private static final class Application implements EwolApplication {
		@Override
		public void onCreate(final EwolContext context) {
			context.setSize(new Vector2f(1280, 800));
			Configs.getConfigFonts().set("FreeSans", 12);
			if (Showcase.optionLang != null) {
				ETranslate.setLanguage(Showcase.optionLang);
			}
			if ("dark".equalsIgnoreCase(Showcase.optionTheme)) {
				ThemeManager.set(Theme.DARK);
			} else if ("light".equalsIgnoreCase(Showcase.optionTheme)) {
				ThemeManager.set(Theme.LIGHT);
			}
			context.setWindows(new Showcase());
		}

		@Override
		public void onDestroy(final EwolContext context) {}

		@Override
		public void onPause(final EwolContext context) {}

		@Override
		public void onResume(final EwolContext context) {}

		@Override
		public void onStart(final EwolContext context) {}

		@Override
		public void onStop(final EwolContext context) {}
	}

	private static final String[] PAGE_NAMES = { "buttons", "form", "dialogs", "files", "color", "lists", "popovers" };

	private final List<ShowcasePage> pages = List.of(new ShowcaseButtonsPage(), new ShowcaseFormPage(),
			new ShowcaseDialogsPage(), new ShowcaseFilePage(), new ShowcaseColorPage(), new ShowcaseListsPage(),
			new ShowcasePopoversPage());
	private final List<Button> sideButtons = new ArrayList<>();
	private ScrollView scroll;
	/** A signal keeps a callback only while its Connection lives (the fluent onXxx of RadioGroup drops it). */
	private final List<Connection> connections = new ArrayList<>();
	private int current = pageFromOption();

	public Showcase() {
		// A form: Tab from nothing goes to the first field.
		focusFirstOnTab(true);
		build();
	}

	private static int pageFromOption() {
		final String option = Showcase.optionPage;
		if (option == null) {
			return 0;
		}
		for (int iii = 0; iii < Showcase.PAGE_NAMES.length; iii++) {
			if (Showcase.PAGE_NAMES[iii].equalsIgnoreCase(option) || Integer.toString(iii + 1).equals(option)) {
				return iii;
			}
		}
		return 0;
	}

	/** Builds the whole window: the texts are translated at construction, so a language switch calls it again. */
	private void build() {
		setPropertyTitle(ShowcasePage.tr("showcase.title"));
		this.sideButtons.clear();
		this.connections.clear();
		final Sizer side = Sizer.vertical().gap(4).padding(4);
		for (int iii = 0; iii < this.pages.size(); iii++) {
			final int index = iii;
			final Button button = Button.create(ShowcasePage.tr(this.pages.get(iii).titleKey()),
					() -> select(index)).variant(ButtonVariant.FLAT);
			button.expand(true, false).fill(true, false);
			this.sideButtons.add(button);
			side.add(button);
		}
		side.expand(false, true).fill(true, true).gravity(Gravity.TOP);
		final Box sidebar = Box.panel(side);
		sidebar.padding(4);
		sidebar.expand(false, true).fill(true, true);

		this.scroll = ScrollView.create();
		this.scroll.expand(true, true).fill(true, true);
		select(this.current);

		final Sizer body = Sizer.horizontal(sidebar, this.scroll).gap(12).expand(true, true).fill(true, true);
		setSubWidget(Sizer.vertical(topBar(), body).gap(12).padding(12).expand(true, true).fill(true, true));
	}

	private Sizer topBar() {
		final boolean dark = Theme.DARK.equals(ThemeManager.get().getName());
		final RadioGroup theme = RadioGroup.horizontal().addRadio(ShowcasePage.tr("showcase.theme.light"))
				.addRadio(ShowcasePage.tr("showcase.theme.dark")).selectedIndex(dark ? 1 : 0);
		this.connections.add(theme.signalSelectionChanged
				.connect(index -> ThemeManager.set(index == 1 ? Theme.DARK : Theme.LIGHT)));
		theme.gap(12).expand(false, false).fill(false, false);
		final boolean french = "FR".equals(ETranslate.getLanguageLoaded());
		final RadioGroup lang = RadioGroup.horizontal().addRadio("English").addRadio("Français")
				.selectedIndex(french ? 1 : 0);
		this.connections.add(lang.signalSelectionChanged.connect(index -> {
			ETranslate.setLanguage(index == 1 ? "fr" : "en");
			build();
		}));
		lang.gap(12).expand(false, false).fill(false, false);
		final Label title = Label.title(ShowcasePage.tr("showcase.title"));
		final Sizer bar = Sizer.horizontal(title, Spacer.flex(), new Label(ShowcasePage.tr("showcase.theme")), theme,
				new Label(ShowcasePage.tr("showcase.language")), lang).gap(12);
		bar.expand(true, false).fill(true, true).gravity(Gravity.LEFT);
		return bar;
	}

	/** Shows a page: it is built again each time, so it starts as new. */
	private void select(final int index) {
		this.current = index;
		for (int iii = 0; iii < this.sideButtons.size(); iii++) {
			this.sideButtons.get(iii).checked(iii == index);
		}
		this.scroll.content(this.pages.get(index).create());
		this.scroll.scrollToTop();
	}
}
