package sample.atriasoft.ewol;

import java.util.List;

import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Widget;

/**
 * The text of a game theme, from its styles alone: a font of its own ({@code font-family: url(...)}), an outline
 * ({@code -webkit-text-stroke}), shadows ({@code text-shadow}, an emboss is a pair of them), a gold gradient
 * ({@code text-color: linear-gradient(...)}), {@code letter-spacing} and {@code text-transform}.
 */
final class ShowcaseTextPage extends ShowcasePage {
	/** The font of the page: MedievalSharp (SIL Open Font License 1.1) as an SVG font, renamed as its license asks. */
	private static final String FONT = "url(showcase-medieval.svg), serif";
	private static final String GAME_TITLE = "showcase.text.game";
	private static final String EMBOSS = "showcase.text.emboss";
	private static final String GOLD = "showcase.text.gold";
	private static final String GOLD_BLOCK = "showcase.text.gold.block";
	private static final String SPACED = "showcase.text.spaced";
	private static final String SHADOWED = "showcase.text.shadowed";
	private static final String FALLBACK = "showcase.text.fallback";
	private static final String GAME_BUTTON = "showcase.text.button";

	@Override
	String titleKey() {
		return "showcase.page.text";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("text", 4);
	}

	@Override
	void fill(final List<Widget> sections) {
		defineStyles();
		sections.add(section(tr("showcase.text.titles"),
				label(GAME_TITLE, tr("showcase.text.game.text")),
				label(EMBOSS, tr("showcase.text.emboss.text"))));
		sections.add(section(tr("showcase.text.gradients"),
				row(label(GOLD, tr("showcase.text.gold.text")), label(GOLD_BLOCK, tr("showcase.text.gold.block.text")))));
		sections.add(section(tr("showcase.text.buttons"),
				row(button(tr("showcase.text.button.new")), button(tr("showcase.text.button.load")),
						button(tr("showcase.text.button.quit")))));
		sections.add(section(tr("showcase.text.spacing"),
				label(SPACED, tr("showcase.text.spaced.text")),
				label(SHADOWED, tr("showcase.text.shadowed.text")),
				label(FALLBACK, tr("showcase.text.fallback.text"))));
	}

	private static Label label(final String style, final String text) {
		final Label label = new Label(text);
		label.setStyleName(style);
		label.align(Alignment.LEFT);
		return label;
	}

	/** A button in the font of the page: its label inherits the font and the effects of the button's style. */
	private static Button button(final String text) {
		final Button button = Button.create(text);
		button.setStyleName(GAME_BUTTON);
		button.align(Alignment.CENTER);
		return button;
	}

	/** The styles of the page: defined again on each build, the last definition wins. */
	private static void defineStyles() {
		ThemeManager.defineStyle(GAME_TITLE, StyleDefinition.create()
				.extend("Label.title")
				.set("font-family", FONT)
				.set("font-size", 44)
				.set("font-weight", "normal")
				.set("text-color", "mix(@primary, #FFFFFF, 0.85)")
				.set("-webkit-text-stroke", "2px mix(@primary, #000000, 0.55)")
				.set("text-shadow", "3px 4px 4px alpha(#000000, 0.6)"));
		ThemeManager.defineStyle(EMBOSS, StyleDefinition.create()
				.extend("Label.title")
				.set("font-family", FONT)
				.set("font-size", 40)
				.set("font-weight", "normal")
				.set("text-color", "mix(@surface, @borderStrong, 0.3)")
				.set("text-shadow", "-1px -1px 0 alpha(#FFFFFF, 0.8), 1px 1px 1px alpha(#000000, 0.6)"));
		ThemeManager.defineStyle(GOLD, StyleDefinition.create()
				.extend("Label.title")
				.set("font-family", FONT)
				.set("font-size", 44)
				.set("font-weight", "normal")
				.set("text-color", "linear-gradient(#FFF3B0, #F2C14E 45%, #B07A1A 55%, #6E4708)")
				.set("-webkit-text-stroke", "1px #3E2804")
				.set("text-shadow", "0 2px 3px alpha(#000000, 0.5)"));
		ThemeManager.defineStyle(GOLD_BLOCK, StyleDefinition.create()
				.extend("Label.title")
				.set("font-size", 32)
				.set("text-color", "linear-gradient(to right, @primary, #E0A82E)"));
		ThemeManager.defineStyle(SPACED, StyleDefinition.create()
				.extend("Label.title")
				.set("letter-spacing", "6px")
				.set("text-transform", "uppercase"));
		ThemeManager.defineStyle(SHADOWED, StyleDefinition.create()
				.extend("Label")
				.set("font-size", 18)
				.set("text-shadow", "2px 2px 3px @shadow"));
		ThemeManager.defineStyle(FALLBACK, StyleDefinition.create()
				.extend("Label")
				.set("font-family", "\"No Such Font\", monospace"));
		ThemeManager.defineStyle(GAME_BUTTON, StyleDefinition.create()
				.extend("Button.primary")
				.set("font-family", FONT)
				.set("letter-spacing", "1px")
				.set("text-shadow", "1px 1px 4px alpha(#000000, 0.7)")
				.set("margin", 6)
				// the room of the effects is the base's: a glow of the hover stays within it
				.set(StyleState.HOVER, "text-shadow", "0 0 4px #FFE9A0, 0 0 4px #FFE9A0"));
	}
}
