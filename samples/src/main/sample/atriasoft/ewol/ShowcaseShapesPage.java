package sample.atriasoft.ewol;

import java.util.List;

import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ProgressBar;
import org.atriasoft.ewol.widget.Section;
import org.atriasoft.ewol.widget.Widget;

/**
 * Shapes and borders: the radius of the corners, the width of the borders, a radius per corner, pills and circles,
 * and a Section whose frame opens under its title (an application style with {@code "legend": true}). Every edge
 * fades over one pixel: a screenshot shows them smooth at any radius.
 */
final class ShowcaseShapesPage extends ShowcasePage {
	/** A tile: the quiet fill of the theme, framed by its strong line; its colors follow the theme. */
	private static final String TILE = "showcase.tile";
	/** A tile framed by the accent. */
	private static final String TILE_ACCENT = "showcase.tile.accent";
	/** A tile of the accent, half transparent, its frame too: the fill shows under the frame. */
	private static final String TILE_GLASS = "showcase.tile.glass";
	/** Tiles filled with a gradient, framed by one, lit by a glow, lifted by a shadow (the fills of a game theme). */
	private static final String FILL_LINEAR = "showcase.fill.linear";
	private static final String FILL_SIDE = "showcase.fill.side";
	private static final String FILL_RADIAL = "showcase.fill.radial";
	private static final String FILL_HARD = "showcase.fill.hard";
	private static final String FILL_FRAME = "showcase.fill.frame";
	private static final String FILL_GLOW = "showcase.fill.glow";
	private static final String FILL_SHADOW = "showcase.fill.shadow";
	private static final String FILL_BUTTON = "showcase.fill.button";
	/** A Section drawn as an HTML fieldset: the title in the top line of the frame. */
	private static final String LEGEND = "showcase.legend";
	private static final float TILE_WIDTH = 96;
	private static final float TILE_HEIGHT = 64;

	@Override
	String titleKey() {
		return "showcase.page.shapes";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("shapes", 4);
	}

	@Override
	void fill(final List<Widget> sections) {
		defineStyles();
		sections.add(section(tr("showcase.shapes.radius"),
				row(tile(TILE, "0", 1, 0), tile(TILE, "2", 1, 2), tile(TILE, "4", 1, 4), tile(TILE, "8", 1, 8),
						tile(TILE, "16", 1, 16), tile(TILE, "24", 1, 24),
						tile(TILE, "32 " + tr("showcase.shapes.pill"), 1, 32))));
		sections.add(section(tr("showcase.shapes.width"),
				row(tile(TILE_ACCENT, "1 px", 1, 12), tile(TILE_ACCENT, "2 px", 2, 12), tile(TILE_ACCENT, "3 px", 3, 12),
						tile(TILE_ACCENT, "6 px", 6, 12), tile(TILE_ACCENT, "12 px", 12, 24),
						tile(TILE_GLASS, tr("showcase.shapes.translucent"), 4, 16))));
		sections.add(section(tr("showcase.shapes.corners"),
				row(tile(TILE_ACCENT, "24 0 24 0", 2, 24, 0, 24, 0), tile(TILE_ACCENT, "0 24 0 24", 2, 0, 24, 0, 24),
						tile(TILE_ACCENT, "32 32 0 0", 2, 32, 32, 0, 0), tile(TILE_ACCENT, "4 12 24 40", 2, 4, 12, 24, 40),
						tile(TILE_ACCENT, "60 60 60 60", 2, 60))));
		final ProgressBar progress = new ProgressBar();
		progress.setProgress(0.6f);
		progress.minWidth(240);
		sections.add(section(tr("showcase.shapes.round"),
				row(circle(24), circle(32), circle(48), pill(160, 32), pill(200, 48)),
				progress));
		sections.add(legend());
		sections.add(section(tr("showcase.shapes.fills"),
				row(tile(FILL_LINEAR, "linear", 1, 12), tile(FILL_SIDE, "to right", 1, 12),
						tile(FILL_RADIAL, "radial", 1, 12), tile(FILL_HARD, "50% | 50%", 1, 12),
						tile(FILL_FRAME, tr("showcase.shapes.frame"), 4, 16)),
				row(tile(FILL_GLOW, tr("showcase.shapes.glow"), 1, 12), tile(FILL_SHADOW, "[6, 6]", 1, 12),
						fillButton())));
	}

	/** A button whose gradient lightens on hover, and glows. */
	private static Button fillButton() {
		final Button button = Button.create(tr("showcase.shapes.hover"));
		button.setStyleName(FILL_BUTTON);
		button.align(Alignment.CENTER);
		return button;
	}

	/** The styles of the tiles and of the legend: defined again on each build, the last definition wins. */
	private static void defineStyles() {
		ThemeManager.defineStyle(TILE, StyleDefinition.create()
				.extend("Box")
				.set("background", "@surfaceVariant")
				.set("border-color", "@borderStrong")
				.set("border-width", 1)
				.set("padding", 6));
		ThemeManager.defineStyle(TILE_ACCENT, StyleDefinition.create()
				.extend(TILE)
				.set("border-color", "@primary"));
		ThemeManager.defineStyle(TILE_GLASS, StyleDefinition.create()
				.extend(TILE)
				.set("background", "alpha(@primary, 0.2)")
				.set("border-color", "alpha(@primary, 0.5)"));
		ThemeManager.defineStyle(FILL_LINEAR, StyleDefinition.create()
				.extend(TILE)
				.set("background", "linear-gradient(@surfaceVariant, mix(@surfaceVariant, @primary, 0.35))"));
		ThemeManager.defineStyle(FILL_SIDE, StyleDefinition.create()
				.extend(TILE)
				.set("background", "linear-gradient(to right, @surfaceVariant, alpha(@primary, 0.5) 70%, @primary)"));
		ThemeManager.defineStyle(FILL_RADIAL, StyleDefinition.create()
				.extend(TILE)
				.set("background", "radial-gradient(@surface, @surfaceVariant 40%, mix(@surfaceVariant, @primary, 0.5))"));
		ThemeManager.defineStyle(FILL_HARD, StyleDefinition.create()
				.extend(TILE)
				.set("background", "linear-gradient(to right, alpha(@primary, 0.35) 50%, @surfaceVariant 50%)"));
		ThemeManager.defineStyle(FILL_FRAME, StyleDefinition.create()
				.extend(TILE)
				.set("background", "@surface")
				.set("border-color", "linear-gradient(135deg, @primary, alpha(@primary, 0.15), @primary)"));
		ThemeManager.defineStyle(FILL_GLOW, StyleDefinition.create()
				.extend(TILE)
				.set("border-color", "@primary")
				.set("glow-color", "alpha(@primary, 0.6)")
				.set("glow-blur", 16)
				.set("glow-spread", 2)
				.set("margin", 12));
		ThemeManager.defineStyle(FILL_SHADOW, StyleDefinition.create()
				.extend(TILE)
				.set("shadow-color", "@shadow")
				.set("shadow-blur", 10)
				.set("shadow-offset", List.of(6, 6))
				.set("margin", 12));
		ThemeManager.defineStyle(FILL_BUTTON, StyleDefinition.create()
				.extend("Button.primary")
				.set("background", "linear-gradient(mix(@primary, #FFFFFF, 0.25), mix(@primary, #000000, 0.2))")
				.set("margin", 12)
				.set(StyleState.HOVER, "background", "mix(@base, #FFFFFF, 0.15)")
				.set(StyleState.HOVER, "glow-color", "alpha(@primary, 0.9)")
				.set(StyleState.HOVER, "glow-blur", 16)
				.set(StyleState.HOVER, "glow-spread", 2));
		ThemeManager.defineStyle(LEGEND, StyleDefinition.create()
				.extend("Section")
				.set("legend", true));
	}

	/** A tile of a style, a border width and its radius (one value, or four: top left, top right, bottom right, bottom left). */
	private static Box tile(final String style, final String text, final float border, final float... radius) {
		final Label label = Label.muted(text);
		label.align(Alignment.CENTER);
		final Box box = new Box().content(label);
		box.setStyleName(style);
		box.borderWidth(border);
		box.cornerRadius(radius);
		box.minSize(TILE_WIDTH, TILE_HEIGHT);
		return box;
	}

	/** A circle: a square box whose radius is half its side. */
	private static Box circle(final float radius) {
		final Box box = new Box();
		box.setStyleName(TILE_ACCENT);
		box.borderWidth(2);
		box.cornerRadius(radius);
		box.minSize(radius * 2, radius * 2);
		box.maxSize(radius * 2, radius * 2);
		box.align(Alignment.CENTER);
		return box;
	}

	/** A pill: a radius larger than half the height, shrunk to it. */
	private static Box pill(final float width, final float height) {
		final Box box = new Box();
		box.setStyleName(TILE_GLASS);
		box.borderWidth(1);
		box.cornerRadius(height);
		box.minSize(width, height);
		box.maxSize(width, height);
		box.align(Alignment.CENTER);
		return box;
	}

	/** Two Sections in the legend style: a plain one, and a checkable one whose box hides the content. */
	private static Widget legend() {
		final Section plain = Section.create(tr("showcase.shapes.legend"));
		plain.setStyleName(LEGEND);
		plain.add(new Label(tr("showcase.shapes.legend.text")));
		plain.icon("information");
		final Section checkable = Section.create(tr("showcase.shapes.legend.checkable"));
		checkable.setStyleName(LEGEND);
		checkable.add(new Label(tr("showcase.shapes.legend.checkable.text")));
		checkable.checkable(true);
		return section(tr("showcase.shapes.legends"), row(plain, checkable));
	}
}
