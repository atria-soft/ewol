package sample.atriasoft.ewol;

import java.util.List;

import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Widget;

/**
 * Images in themes, in the syntax of CSS: frames cut in nine ({@code border-image}: wood, stone, parchment, pixel
 * art), backgrounds that tile inside round corners and shapes ({@code background-image}, {@code background-size},
 * {@code background-repeat}, {@code background-position}). The images are made by {@code data/gen-theme-images.py}.
 */
final class ShowcaseImagesPage extends ShowcasePage {
	/** A panel framed with wood: the corners keep their rivets, the sides tile by whole boards. */
	private static final String WOOD = "showcase.image.wood";
	/** A button of stone: another frame on hover and pressed. */
	private static final String STONE = "showcase.image.stone";
	/** A parchment, its edge torn: a dialog of a game. */
	private static final String PARCHMENT = "showcase.image.parchment";
	/** The title of the parchment. */
	private static final String PARCHMENT_TITLE = "showcase.image.parchment.title";
	/** A pixel art frame, sampled at the nearest texel, then smooth. */
	private static final String PIXEL = "showcase.image.pixel";
	private static final String PIXEL_SMOOTH = "showcase.image.pixel.smooth";
	/** Backgrounds that tile: in round corners, in a shape, one image placed. */
	private static final String TILED_ROUND = "showcase.image.tiled.round";
	private static final String TILED_SHAPE = "showcase.image.tiled.shape";
	private static final String TILED_STAR = "showcase.image.tiled.star";
	private static final String PLACED = "showcase.image.placed";
	private static final String TILED_SMALL = "showcase.image.tiled.small";
	/** A five pointed star, in the units of its own path: stretched to the box. */
	private static final String STAR = "M 50 0 L 61 35 L 98 35 L 68 57 L 79 91 L 50 70 L 21 91 L 32 57 L 2 35 L 39 35 Z";

	@Override
	String titleKey() {
		return "showcase.page.images";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("images", 4);
	}

	@Override
	void fill(final List<Widget> sections) {
		defineStyles();
		sections.add(section(tr("showcase.images.frames"),
				row(box(WOOD, tr("showcase.images.wood"), 240, 140), parchment(),
						box(PIXEL, tr("showcase.images.pixelated"), 120, 120),
						box(PIXEL_SMOOTH, tr("showcase.images.smooth"), 120, 120))));
		sections.add(section(tr("showcase.images.buttons"),
				row(stoneButton(tr("showcase.images.open")), stoneButton(tr("showcase.images.attack")))));
		sections.add(section(tr("showcase.images.backgrounds"),
				row(box(TILED_ROUND, tr("showcase.images.round"), 200, 120),
						box(TILED_SHAPE, tr("showcase.images.hexagon"), 200, 120),
						box(TILED_STAR, "", 150, 150),
						box(TILED_SMALL, "16 px", 140, 120),
						box(PLACED, tr("showcase.images.placed"), 200, 120))));
	}

	/** A box of a style, a text in the middle, at least that size. */
	private static Box box(final String style, final String text, final float width, final float height) {
		final Label label = new Label(text);
		label.align(Alignment.CENTER);
		final Box box = new Box().content(label);
		box.setStyleName(style);
		box.minSize(width, height);
		return box;
	}

	/** A parchment like a dialog of a game: a title, a text, a stone button. */
	private static Widget parchment() {
		final Label title = new Label(tr("showcase.images.parchment.title"));
		title.setStyleName(PARCHMENT_TITLE);
		final Label text = new Label(tr("showcase.images.parchment.text"));
		final Box box = new Box().content(stack(title, text, stoneButton(tr("showcase.images.accept"))));
		box.setStyleName(PARCHMENT);
		box.minSize(280, 160);
		return box;
	}

	private static Button stoneButton(final String text) {
		final Button button = Button.create(text);
		button.setStyleName(STONE);
		button.align(Alignment.CENTER);
		return button;
	}

	/** The styles of the page: defined again on each build, the last definition wins. */
	private static void defineStyles() {
		ThemeManager.defineStyle(WOOD, StyleDefinition.create()
				.extend("Box")
				.set("border-image", "url(wood-frame.png) 16 fill / 24px round")
				.set("text-color", "#F3E3C8")
				.set("padding", 30)
				.set("margin", 4));
		ThemeManager.defineStyle(STONE, StyleDefinition.create()
				.extend("Button")
				.set("border-image", "url(stone-button.png) 14 fill / 10px")
				.set("text-color", "#F6F2EA")
				.set("padding", 10, 22)
				.set(StyleState.HOVER, "border-image-source", "url(stone-button-hover.png)")
				.set(StyleState.PRESSED, "border-image-source", "url(stone-button-down.png)"));
		ThemeManager.defineStyle(PARCHMENT, StyleDefinition.create()
				.extend("Box")
				.set("border-image", "url(parchment.png) 20 fill / 20px stretch")
				.set("text-color", "#3B2A1A")
				.set("padding", 24)
				.set("margin", 4));
		ThemeManager.defineStyle(PARCHMENT_TITLE, StyleDefinition.create()
				.extend("Label")
				.set("text-color", "#5A2E10")
				.set("font-bold", true));
		ThemeManager.defineStyle(PIXEL, StyleDefinition.create()
				.extend("Box")
				.set("border-image", "url(pixel-frame.png) 4 fill / 16px repeat")
				.set("image-rendering", "pixelated")
				.set("text-color", "#F0CE60")
				.set("padding", 18)
				.set("margin", 4));
		ThemeManager.defineStyle(PIXEL_SMOOTH, StyleDefinition.create()
				.extend(PIXEL)
				.set("image-rendering", "auto"));
		ThemeManager.defineStyle(TILED_ROUND, StyleDefinition.create()
				.extend("Box")
				.set("background-image", "url(stone-tile.png)")
				.set("border-radius", 28)
				.set("border-width", 3)
				.set("border-color", "@primary")
				.set("text-color", "#FFFFFF")
				.set("padding", 12)
				.set("margin", 4));
		ThemeManager.defineStyle(TILED_SHAPE, StyleDefinition.create()
				.extend(TILED_ROUND)
				.set("background-image", "url(wood-tile.png)")
				.set("shape", "hexagon")
				.set("border-color", "#3A2410"));
		ThemeManager.defineStyle(TILED_STAR, StyleDefinition.create()
				.extend(TILED_ROUND)
				.set("shape", "path('" + STAR + "')")
				.set("border-width", 0)
				.set("shadow-color", "@shadow")
				.set("shadow-blur", 8)
				.set("shadow-offset", List.of(3, 3)));
		ThemeManager.defineStyle(TILED_SMALL, StyleDefinition.create()
				.extend(TILED_ROUND)
				.set("background-size", "16px")
				.set("border-radius", 8)
				.set("corner-shape", "bevel"));
		ThemeManager.defineStyle(PLACED, StyleDefinition.create()
				.extend(TILED_ROUND)
				.set("background", "@surfaceVariant")
				.set("background-image", "url(pixel-frame.png)")
				.set("background-size", "contain")
				.set("background-repeat", "no-repeat")
				.set("background-position", "center")
				.set("image-rendering", "pixelated")
				.set("border-color", "@borderStrong")
				.set("text-color", "@text"));
	}
}
