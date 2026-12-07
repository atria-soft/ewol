package sample.atriasoft.ewol;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.LogManager;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.atriasoft.etk.Configs;
import org.atriasoft.etk.Uri;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.testing.LayoutDump;

/**
 * The Showcase without a screen: the layout of a page as text, with the problems of the layout flagged
 * ({@link LayoutDump}). Launch it with {@code ewol/tools/showcase-dump.sh}.
 *
 * <p>Options: {@code --page=NAME|N}, {@code --theme=light|dark|medieval}, {@code --lang=en|fr},
 * {@code --size=1280x900} (logical pixels), {@code --problems} (only the widgets with a flag), {@code --all} (every
 * page in every theme and language, only the problems), {@code --ignore=FLAG[,FLAG]} (kinds of problems left out),
 * {@code --start-dir=PATH}. The exit code is 0 when no problem is left, 1 when there are some, 2 for a wrong option.</p>
 */
public final class ShowcaseDump {
	private static final List<String> THEMES = List.of("light", "dark", "medieval");
	private static final List<String> LANGUAGES = List.of("en", "fr");
	private static final List<String> FLAGS = List.of("CUT", "OUT", "OVERLAP", "TEXT", "CONTRAST", "FOCUS-HIDDEN");
	private static final Pattern COUNT = Pattern.compile("(\\d+) problems");
	private static final String USAGE = """
			Showcase layout dump options:
			  --page=NAME|N        the page (see the Showcase --help), default the first
			  --theme=light|dark|medieval   default light
			  --lang=en|fr         default en
			  --size=WxH           the size of the window in logical pixels, default 1280x900
			  --problems           only the widgets that have a flag, with their path
			  --all                every page x theme x language, only the problems (not with --page, --theme, --lang)
			  --ignore=FLAG[,FLAG] leave out kinds of problems: CUT, OUT, OVERLAP, TEXT, CONTRAST, FOCUS-HIDDEN
			  --start-dir=PATH     the folder of the file chooser page
			  --help               this help
			Exit code: 0 when no problem is left, 1 when there are some, 2 for a wrong option.""";

	private ShowcaseDump() {}

	private static void fail(final String message) {
		System.err.println("showcase-dump: " + message + "\n" + USAGE);
		System.exit(2);
	}

	/**
	 * @param args the options, see the class
	 */
	public static void main(final String[] args) {
		LogManager.getLogManager().reset();
		String page = null;
		String theme = null;
		String lang = null;
		float width = 1280;
		float height = 900;
		boolean problemsOnly = false;
		boolean all = false;
		final List<String> ignored = new ArrayList<>();
		for (final String arg : args) {
			if (arg.equals("--help") || arg.equals("-h")) {
				System.out.println(USAGE);
				System.exit(0);
				return;
			} else if (arg.startsWith("--page=")) {
				page = arg.substring("--page=".length());
			} else if (arg.startsWith("--theme=")) {
				theme = arg.substring("--theme=".length());
			} else if (arg.startsWith("--lang=")) {
				lang = arg.substring("--lang=".length());
			} else if (arg.startsWith("--size=")) {
				final String[] parts = arg.substring("--size=".length()).split("x");
				try {
					if (parts.length != 2) {
						throw new NumberFormatException(arg);
					}
					width = Float.parseFloat(parts[0]);
					height = Float.parseFloat(parts[1]);
				} catch (final NumberFormatException ex) {
					fail("--size is WIDTHxHEIGHT, as 1280x900: " + arg);
					return;
				}
			} else if (arg.startsWith("--ignore=")) {
				for (final String flag : arg.substring("--ignore=".length()).split(",")) {
					if (!FLAGS.contains(flag)) {
						fail("unknown flag in --ignore: '" + flag + "'");
						return;
					}
					ignored.add(flag);
				}
			} else if (arg.equals("--problems")) {
				problemsOnly = true;
			} else if (arg.equals("--all")) {
				all = true;
			} else if (arg.startsWith("--start-dir=")) {
				Showcase.setStartDir(arg.substring("--start-dir=".length()));
			} else {
				fail("unknown option: " + arg);
				return;
			}
		}
		if (all && (page != null || theme != null || lang != null)) {
			fail("--all runs every page, theme and language: it does not go with --page, --theme or --lang");
			return;
		}
		final String pageName = page == null ? "1" : page;
		final String themeName = theme == null ? "light" : theme;
		final String langName = lang == null ? "en" : lang;
		final int pageIndex = Showcase.pageIndex(pageName);
		if (!all && (pageIndex < 0 || !THEMES.contains(themeName) || !LANGUAGES.contains(langName))) {
			fail("unknown page, theme or language: " + pageName + ", " + themeName + ", " + langName);
			return;
		}
		HeadlessUi.start();
		Uri.setApplication(Showcase.class, "test-ewol/");
		ETranslate.addPath("showcase", new Uri("TRANSLATE", "showcase"));
		Configs.getConfigFonts().set("FreeSans", 12);
		if (all) {
			System.exit(exitCode(dumpAll(width, height, ignored)));
			return;
		}
		final String text = dump(pageIndex, themeName, langName, width, height, problemsOnly, ignored);
		System.out.println(text);
		System.exit(exitCode(count(text)));
	}

	/**
	 * @param problems the number of problems left
	 * @return the exit code: 0 for none, 1 for some
	 */
	static int exitCode(final int problems) {
		return problems == 0 ? 0 : 1;
	}

	/**
	 * @param dump a dump
	 * @return the number of problems its last line says
	 */
	static int count(final String dump) {
		final Matcher count = COUNT.matcher(dump.substring(dump.lastIndexOf('\n') + 1));
		return count.find() ? Integer.parseInt(count.group(1)) : 0;
	}

	private static int dumpAll(final float width, final float height, final List<String> ignored) {
		int problems = 0;
		int cases = 0;
		for (final String theme : THEMES) {
			for (final String lang : LANGUAGES) {
				for (int iii = 0; iii < Showcase.pageNames().size(); iii++) {
					final String title = "page=" + Showcase.pageNames().get(iii) + " theme=" + theme + " lang=" + lang;
					cases++;
					final List<String> lines = new ArrayList<>(
							List.of(dump(iii, theme, lang, width, height, true, ignored).split("\n")));
					final String summary = lines.remove(lines.size() - 1);
					problems += count(summary);
					for (final String line : lines) {
						System.out.println(title + " | " + line);
					}
				}
			}
		}
		System.out.println(cases + " pages, " + problems + " problems");
		return problems;
	}

	private static String dump(final int page, final String theme, final String lang, final float width,
			final float height, final boolean problemsOnly, final List<String> ignored) {
		ETranslate.setLanguage(lang);
		switch (theme) {
			case "dark" -> ThemeManager.set(Theme.DARK);
			case "medieval" -> ThemeManager.load(Showcase.MEDIEVAL_PACK);
			default -> ThemeManager.set(Theme.LIGHT);
		}
		final Showcase window = new Showcase(page);
		window.size(width, height);
		// a cut widget is no failure here: the dump flags it
		final HeadlessUi ui = HeadlessUi.showUnchecked(window);
		// a few frames: what a page does when it appears (a first timer, a first scroll) is then done
		ui.frame().frame();
		return LayoutDump.of(window, problemsOnly, -1, ignored);
	}
}
