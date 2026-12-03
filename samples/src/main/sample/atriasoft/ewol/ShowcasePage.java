package sample.atriasoft.ewol;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.Distance;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Section;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;

/**
 * A page of the {@link Showcase}: a title, the help (what to try, which keys) and some sections of widgets.
 * A page holds no widget: {@link #create()} builds a new one each time (the texts are translated when the
 * widgets are made, so a change of language builds the page again).
 */
abstract class ShowcasePage {
	/** The key of the title of the page in the sidebar. */
	abstract String titleKey();

	/** The keys of the lines of the help: what to try, which keys. */
	abstract String[] helpKeys();

	/** The keys {@code showcase.NAME.help.1} to {@code .COUNT}. */
	static String[] helpKeys(final String name, final int count) {
		final String[] keys = new String[count];
		for (int iii = 0; iii < count; iii++) {
			keys[iii] = "showcase." + name + ".help." + (iii + 1);
		}
		return keys;
	}

	/** Adds the sections (cards) of the page. */
	abstract void fill(List<Widget> sections);

	/**
	 * Builds the page.
	 * @return a new widget: the title, the help and the sections
	 */
	final Widget create() {
		final List<Widget> helpLines = new ArrayList<>();
		helpLines.add(Label.heading(tr("showcase.help.title")));
		for (final String key : helpKeys()) {
			// Filling the width: the help lines start at the left of the panel.
			helpLines.add(new Label(tr(key)).expand(true, false).fill(true, false));
		}
		final List<Widget> content = new ArrayList<>();
		content.add(Label.title(tr(titleKey())));
		content.add(Box.panel(stack(helpLines.toArray(new Widget[0]))).expand(true, false).fill(true, false));
		fill(content);
		final Column page = Column.of(content.toArray(new Widget[0])).gap(12).padding(12);
		page.expand(true, false).fill(true, true).gravity(Gravity.TOP_LEFT);
		return page;
	}

	// ------------------------------------------------------------------ helpers

	/** A text of the showcase, in the language of the moment. */
	static String tr(final String key, final Object... args) {
		return ETranslate.tr(key, args);
	}

	/** The window, to push a dialog or show a toast. */
	static Window windows() {
		return Ewol.getContext().getWindows();
	}

	static void info(final String title, final String text) {
		windows().getNotification().info(title, text);
	}

	/** A card with a title (a Section) around widgets stacked one under the other. */
	static Section section(final String title, final Widget... content) {
		final Section set = Section.create(title);
		set.add(stack(content));
		set.expand(true, false).fill(true, true);
		return set;
	}

	/** Widgets side by side, aligned to the left. */
	static LinearLayout row(final Widget... widgets) {
		return Row.of(widgets).gap(8).expand(true, false).fill(true, true).gravity(Gravity.LEFT);
	}

	/** Widgets one under the other, aligned to the left (a vertical sizer centers its children). */
	static LinearLayout stack(final Widget... widgets) {
		return Column.of(widgets).gap(8).expand(true, false).fill(true, true).gravity(Gravity.TOP_LEFT);
	}

	/** Buttons side by side, each of the size of its text. */
	static LinearLayout buttons(final Widget... widgets) {
		for (final Widget widget : widgets) {
			widget.expand(false, false).fill(false, false);
		}
		return row(widgets);
	}

	/** A label and its field on a row. */
	static LinearLayout field(final String label, final Widget widget) {
		final Label text = new Label(label);
		text.expand(false, false).fill(false, true).gravity(Gravity.LEFT);
		text.setPropertyMinSize(new Dimension2f(new Vector2f(150, 0), Distance.PIXEL));
		widget.expand(true, false).fill(true, false);
		return row(text, widget);
	}

	/** A button of the footer of a dialog. */
	static Button footerButton(final String text, final Runnable action, final ButtonVariant variant) {
		final Button button = Button.create(text, action).variant(variant);
		button.expand(false, false).fill(false, true);
		return button;
	}

	/** A dialog sized in percent of the window, closed by Escape. */
	static Dialog dialog(final String title, final Widget content, final int percentWidth, final int percentHeight) {
		return Dialog.create().title(title).content(content).dialogSizePercent(percentWidth, percentHeight);
	}
}
