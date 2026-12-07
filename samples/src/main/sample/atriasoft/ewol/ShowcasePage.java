package sample.atriasoft.ewol;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Section;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;

/**
 * A page of the {@link Showcase}: a title, the help (what to try, which keys) and some sections of widgets.
 * A page holds no widget: {@link #create()} builds a new one each time (the texts are translated when the
 * widgets are made, so a change of language builds the page again).
 */
abstract class ShowcasePage {
	/** Called when the page is left (another page is shown, or this one is built again): it takes down what it put above the page. */
	void onLeave() {
	}

	private String name;

	/** Gives the page its name, the one of the list of {@link Showcase}: the texts of the page are named after it. */
	final void bind(final String pageName) {
		this.name = pageName;
	}

	/** The key of the title of the page in the sidebar: {@code showcase.page.NAME}. */
	final String titleKey() {
		return "showcase.page." + this.name;
	}

	/** The keys of the lines of the help: {@code showcase.NAME.help.1}, {@code .2}... up to the last one translated. */
	final String[] helpKeys() {
		final List<String> keys = new ArrayList<>();
		while (ETranslate.has("showcase." + this.name + ".help." + (keys.size() + 1))) {
			keys.add("showcase." + this.name + ".help." + (keys.size() + 1));
		}
		return keys.toArray(new String[0]);
	}

	/** Adds the sections (cards) of the page. */
	abstract void fill(List<Widget> sections);

	/**
	 * Builds the page.
	 * @param tools what sits at the right of the title, on its line (the theme and the language of the Showcase)
	 * @return a new widget: the title line, the help and the sections
	 */
	final Widget create(final Widget tools) {
		final List<Widget> helpLines = new ArrayList<>();
		helpLines.add(Label.heading(tr("showcase.help.title")));
		for (final String key : helpKeys()) {
			helpLines.add(new Label("").markup(tr(key)));
		}
		final List<Widget> content = new ArrayList<>();
		// the title line: the title, then the tools pushed to the right by a spacer, over the full width of the page
		content.add(Row.of(Label.title(tr(titleKey())), Spacer.flex(), tools).gap(12).stretch());
		content.add(Box.panel(stack(helpLines.toArray(new Widget[0]))).stretch());
		fill(content);
		return Column.of(content.toArray(new Widget[0])).gap(12).padding(12);
	}

	// ------------------------------------------------------------------ helpers

	/** A text of the showcase, in the language of the moment. */
	static String tr(final String key, final Object... args) {
		return ETranslate.tr(key, args);
	}

	/** The window, to push a dialog or show a toast. */
	static Window windows() {
		return Ewol.getContext().getWindow();
	}

	static void info(final String title, final String text) {
		windows().notifications().info(title, text);
	}

	/** A card with a title (a Section) around widgets stacked one under the other. */
	static Section section(final String title, final Widget... content) {
		final Section set = Section.create(title);
		set.add(stack(content));
		return set;
	}

	/** Widgets side by side, aligned to the left. */
	static LinearLayout row(final Widget... widgets) {
		return Row.of(widgets).gap(8);
	}

	/** Widgets one under the other, aligned to the left. */
	static LinearLayout stack(final Widget... widgets) {
		return Column.of(widgets).gap(8);
	}

	/** Buttons side by side, each of the size of its text. */
	static LinearLayout buttons(final Widget... widgets) {
		return row(widgets);
	}

	/** A label and its field on a row. */
	static LinearLayout field(final String label, final Widget widget) {
		final Label text = new Label(label);
		text.minWidth(150);
		widget.grow();
		return row(text, widget);
	}
}
