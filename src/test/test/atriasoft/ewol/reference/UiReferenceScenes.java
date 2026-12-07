package test.atriasoft.ewol.reference;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Badge;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Chip;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.Image;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ListView;
import org.atriasoft.ewol.widget.ProgressBar;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.Stack;
import org.atriasoft.ewol.widget.Switch;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.TreeNode;
import org.atriasoft.ewol.widget.TreeView;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.meta.Popover;
import org.atriasoft.ewol.widget.meta.PopoverPosition;
import org.atriasoft.ewol.widget.notification.Toast;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;

import test.atriasoft.ewol.author.AuthorWidgetsGateway;

/**
 * The scenes of the reference images of ewol ({@code tools/ui-reference.sh}, gale/doc/RENDER_R4_EWOL.md section 4.2): each one
 * is a window of 960x540 pixels with a fixed content, a fixed theme, the animations off (but for {@code motion}, whose clock
 * is frozen) and no focus, drawn by {@link UiReferenceApplication}. A scene sets what it needs in {@link #prepare()} (theme,
 * scale of the interface), gives its content in {@link #content()} and may act on the window at given frames
 * ({@link #step(Window, int)}: a pop-up shown, a clock moved). No wall clock may reach a picture.
 */
final class UiReferenceScenes {
	/** The scenes, in the order the script plays them. */
	static final List<String> NAMES = List.of("buttons_light", "buttons_dark", "buttons_medieval", "form_light", "form_dark",
			"form_medieval", "text", "images", "lists", "popovers", "dialogs", "motion", "tooltip", "inspector", "scale_150",
			"glyph", "author");
	/** The medieval theme pack of the test resources (a 9-slice image for the panels). */
	private static final Uri MEDIEVAL = new Uri("DATA", "theme/medieval");
	/** The clock of the animations of the scenes, in nanoseconds: only a scene that moves it moves it. */
	static final AtomicLong CLOCK = new AtomicLong(1_000_000_000L);

	private UiReferenceScenes() {}

	/** A scene: what is drawn, and what happens to it before the pictures are taken. */
	abstract static class Scene {
		/** Set the theme, the scale and the animations, before any widget is made. */
		void prepare() {
			ThemeManager.set(Theme.LIGHT);
		}

		/**
		 * @return the content of the window
		 */
		abstract Widget content();

		/**
		 * Act on the window at the start of a frame (the first frame is 1).
		 * @param window the window
		 * @param frame the number of the frame
		 */
		void step(final Window window, final int frame) {
			// nothing by default
		}

		/**
		 * @return true when the scene opens a pop-up that blurs the window under its veil (the mask of the text edges is made without the
		 *         content of the window then, see {@link UiReferenceApplication})
		 */
		boolean blursBackdrop() {
			return false;
		}

		/**
		 * @return the frame at which the first picture is asked (the second comes 3 frames later)
		 */
		int captureFrame() {
			return 10;
		}
	}

	/**
	 * The scene named {@code name}.
	 * @param name one of {@link #NAMES}
	 * @return the scene
	 * @throws IllegalArgumentException for another name
	 */
	static Scene named(final String name) {
		return switch (name) {
		case "buttons_light" -> new Buttons(Theme.LIGHT, null);
		case "buttons_dark" -> new Buttons(Theme.DARK, null);
		case "buttons_medieval" -> new Buttons(null, MEDIEVAL);
		case "form_light" -> new FormScene(Theme.LIGHT, null);
		case "form_dark" -> new FormScene(Theme.DARK, null);
		case "form_medieval" -> new FormScene(null, MEDIEVAL);
		case "text" -> new TextScene();
		case "images" -> new Images();
		case "lists" -> new Lists();
		case "popovers" -> new Popovers();
		case "dialogs" -> new Dialogs();
		case "motion" -> new Motion();
		case "tooltip" -> new Tooltip();
		case "inspector" -> new Inspector();
		case "scale_150" -> new Scale150();
		case "glyph" -> new Glyph();
		case "author" -> new Author();
		default -> throw new IllegalArgumentException("unknown scene '" + name + "', scenes: " + NAMES);
		};
	}

	/** The theme of a scene: a built-in one by its name, or a pack of the test resources. */
	private static void applyTheme(final String builtin, final Uri pack) {
		ThemeManager.setAnimations(false);
		if (pack != null) {
			ThemeManager.load(pack);
		} else {
			ThemeManager.set(builtin);
		}
	}

	/** A bitmap of three bands: opaque red, blue at half transparency, and a transparent black as a PNG stores it. */
	private static BufferedImage bands() {
		final int band = 24;
		final BufferedImage image = new BufferedImage(3 * band, band, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < band; y++) {
			for (int x = 0; x < band; x++) {
				image.setRGB(x, y, 0xFFFF0000);
				image.setRGB(band + x, y, 0x800000FF);
				image.setRGB(2 * band + x, y, 0x00000000);
			}
		}
		return image;
	}

	/** A bitmap with no alpha channel at all (a texture the graphic API takes as RGB). */
	private static BufferedImage opaque() {
		final BufferedImage image = new BufferedImage(48, 24, BufferedImage.TYPE_INT_RGB);
		for (int y = 0; y < 24; y++) {
			for (int x = 0; x < 48; x++) {
				image.setRGB(x, y, x < 24 ? 0x20A040 : 0xE0B020);
			}
		}
		return image;
	}

	/** Shapes, gradients, 9-slices and the images of the theme: the buttons and the small widgets of the three themes. */
	private static final class Buttons extends Scene {
		private final String builtin;
		private final Uri pack;

		Buttons(final String builtin, final Uri pack) {
			this.builtin = builtin;
			this.pack = pack;
		}

		@Override
		void prepare() {
			applyTheme(this.builtin, this.pack);
		}

		@Override
		Widget content() {
			final Button disabled = Button.create("Disabled");
			disabled.setDisabled(true);
			return Column.of(
					Label.title("Buttons"),
					Row.of(Button.create("Default"), Button.primary("Primary"), Button.danger("Danger"),
							Button.create("Secondary").variant(ButtonVariant.SECONDARY),
							Button.create("Flat").variant(ButtonVariant.FLAT), Button.icon("save"), disabled).gap(8),
					Row.of(CheckBox.create("Checked").checked(true), CheckBox.create("Unchecked"),
							Switch.create("On").checked(true), Switch.create("Off")).gap(16),
					Row.of(Slider.create().range(0, 100).value(40).width(200), ProgressBar.create().progress(0.6f).width(200),
							Badge.primary("New"), Badge.danger("3"), Chip.create("Chip")).gap(12),
					Row.of(Box.panel(Label.create("A card of the theme")), Box.panel(Column.of(Label.heading("Heading"),
							Label.muted("Some quiet text")).gap(4))).gap(12)).gap(14).padding(16);
		}
	}

	/** The fields of a form, in the three themes. */
	private static final class FormScene extends Scene {
		private final String builtin;
		private final Uri pack;

		FormScene(final String builtin, final Uri pack) {
			this.builtin = builtin;
			this.pack = pack;
		}

		@Override
		void prepare() {
			applyTheme(this.builtin, this.pack);
		}

		@Override
		Widget content() {
			final TextField password = TextField.create().text("secret").password(true);
			final RadioGroup<String> contact = RadioGroup.<String>horizontal().add("mail", "E-mail").add("phone", "Phone")
					.value("mail");
			return Column.of(
					Label.title("Form"),
					Row.of(Label.create("Name").width(90), TextField.create().text("Ada Lovelace").width(260)).gap(8),
					Row.of(Label.create("E-mail").width(90), TextField.create().placeholder("name@example.com").width(260)).gap(8),
					Row.of(Label.create("Password").width(90), password.width(260)).gap(8),
					Row.of(Label.create("Country").width(90), Select.create("France", "Germany", "Italy").value("Germany")).gap(8),
					Row.of(Label.create("Contact by").width(90), contact).gap(8),
					CheckBox.create("Send me the newsletter").checked(true),
					Row.of(Spacer.flex(), Button.create("Cancel"), Button.primary("Save")).gap(8)).gap(12).padding(16);
		}
	}

	/** Text: the four styles, the markup, the effects of the theme (shadow, outline, glow, gradient), clipped text. */
	private static final class TextScene extends Scene {
		@Override
		void prepare() {
			ThemeManager.setAnimations(false);
			ThemeManager.set(Theme.LIGHT);
			ThemeManager.defineStyle("Label.shadow", StyleDefinition.create().set("font-size", 22).set("text-shadow", "2px 2px 3px alpha(#000000, 0.6)"));
			ThemeManager.defineStyle("Label.outline", StyleDefinition.create().set("font-size", 22).set("text-color", "#FFF3B0")
					.set("-webkit-text-stroke", "2px #3E2804"));
			ThemeManager.defineStyle("Label.glow", StyleDefinition.create().set("font-size", 22).set("text-color", "#102040")
					.set("text-shadow", "0px 0px 6px #40A0FF"));
			ThemeManager.defineStyle("Label.gradient", StyleDefinition.create().set("font-size", 26)
					.set("text-color", "linear-gradient(#FFF3B0, #F2C14E 45%, #B07A1A 55%, #6E4708)")
					.set("-webkit-text-stroke", "1px #3E2804").set("letter-spacing", "2px").set("text-transform", "uppercase"));
		}

		@Override
		Widget content() {
			final Label longText = Label.create("A long text in a short view: the first line, the second line, the third line, the fourth line"
					+ " and the end of it, that the view cuts in the middle of a line.");
			longText.setMaxWidth(260.0f);
			final Label shadowInView = Label.create("Shadow cut at the edge").style("Label.shadow");
			return Column.of(
					Label.create("Regular 12: The quick brown fox jumps over the lazy dog 0123456789"),
					Label.create("").markup("<b>Bold</b>, <i>italic</i> and <b><i>bold italic</i></b>, <font color='red'>red</font>, <font color='#2060C0'>blue</font>"),
					Label.title("A title"), Label.heading("A heading"), Label.muted("A quiet note"),
					Label.create("Large 24").fontSize(24), Label.create("Small 9").fontSize(9),
					Label.create("Shadow").style("Label.shadow"), Label.create("Outline").style("Label.outline"),
					Label.create("Glow").style("Label.glow"), Label.create("Gradient").style("Label.gradient"),
					Row.of(ScrollView.create().content(longText).maxSize(280, 46), ScrollView.create().content(shadowInView).maxSize(120, 30)).gap(12))
					.gap(6).padding(14);
		}
	}

	/** Images: strips with transparent parts after an opaque photo, a texture without alpha, an SVG, icons tinted. */
	private static final class Images extends Scene {
		@Override
		void prepare() {
			ThemeManager.setAnimations(false);
			ThemeManager.set(Theme.LIGHT);
		}

		@Override
		Widget content() {
			final Image strips = new Image();
			strips.setSource(bands());
			strips.minSize(72, 24);
			final Image flat = new Image();
			flat.setSource(opaque());
			flat.minSize(48, 24);
			return Column.of(
					Label.title("Images"),
					Row.of(Image.create(new Uri("DATA", "photo.png")).imageSize(160, 120), strips, Button.create("A button"), strips2(),
							flat).gap(10),
					Row.of(Image.create(new Uri("DATA", "logo.svg")).imageSize(64, 64), Image.create(new Uri("DATA", "logo.svg")).imageSize(24, 24),
							Icon.create("home"), Icon.create("settings").iconSize(32), Icon.create("alert").tint(Color.ORANGE),
							Icon.create("save").iconSize(48).tint(new Color(0.1f, 0.5f, 0.2f, 1.0f))).gap(14),
					Row.of(Label.create("After the images"), Box.panel(Label.create("a card")), Badge.primary("badge")).gap(10)).gap(12).padding(16);
		}

		private static Widget strips2() {
			final Image strips = new Image();
			strips.setSource(bands());
			strips.minSize(72, 24);
			return strips;
		}
	}

	/** A list and a tree cut in the middle of a row by their view. */
	private static final class Lists extends Scene {
		@Override
		void prepare() {
			ThemeManager.setAnimations(false);
			ThemeManager.set(Theme.LIGHT);
		}

		@Override
		Widget content() {
			final List<String> cities = List.of("Paris", "Lyon", "Marseille", "Toulouse", "Nice", "Nantes", "Bordeaux", "Lille",
					"Strasbourg", "Rennes", "Reims", "Grenoble", "Dijon", "Angers", "Brest");
			final ListView<String> list = ListView.<String>create().items(cities).itemText(city -> city).selectedIndex(2);
			final TreeNode<String> root = new TreeNode<>(null, "Cities");
			for (final String country : List.of("France", "Germany", "Italy")) {
				final TreeNode<String> group = new TreeNode<>(null, country);
				for (int iii = 1; iii <= 5; iii++) {
					group.addChild(new TreeNode<>(country + " " + iii, "Town " + iii + " of " + country, true));
				}
				root.addChild(group);
			}
			final TreeView<String> tree = TreeView.create(root).showRoot(false);
			tree.expandAll();
			return Column.of(Label.title("Lists"),
					Row.of(list.width(220).height(118), tree.width(300).height(118)).gap(12),
					Label.muted("The views stop in the middle of a row")).gap(10).padding(16);
		}
	}

	/** A popover and its arrow, next to the widget it points at. */
	private static final class Popovers extends Scene {
		private final Button anchor = Button.create("Anchor");

		@Override
		void prepare() {
			ThemeManager.setAnimations(false);
			ThemeManager.set(Theme.LIGHT);
		}

		@Override
		Widget content() {
			return Column.of(Label.title("Popovers"), Row.of(Spacer.of(120), this.anchor).gap(8),
					Label.create("Below the popover")).gap(60).padding(24);
		}

		@Override
		void step(final Window window, final int frame) {
			if (frame == 4) {
				Popover.create().content(Column.of(Label.heading("Seed"), Label.create("The number the map is generated from.")).gap(4)
						.padding(8)).anchor(this.anchor.getOrigin(), this.anchor.getSize()).position(PopoverPosition.BOTTOM).show(window);
			}
		}

		@Override
		int captureFrame() {
			return 12;
		}
	}

	/** A dialog over the window, on the blurred veil. */
	private static final class Dialogs extends Scene {
		@Override
		void prepare() {
			ThemeManager.setAnimations(false);
			ThemeManager.set(Theme.LIGHT);
		}

		@Override
		Widget content() {
			return Column.of(Label.title("Under the dialog"),
					Row.of(Button.primary("Save"), Button.create("Open"), Switch.create("A switch").checked(true)).gap(8),
					Box.panel(Column.of(Label.heading("A card"), Label.create("with text the veil blurs"),
							ProgressBar.create().progress(0.4f).width(240)).gap(6))).gap(14).padding(16);
		}

		@Override
		void step(final Window window, final int frame) {
			if (frame == 4) {
				Dialog.confirm("Delete the map", "The map and its files are deleted for good. Do you want to go on?").show(window);
			}
		}

		@Override
		boolean blursBackdrop() {
			return true;
		}

		@Override
		int captureFrame() {
			return 24;
		}
	}

	/** An overlay stopped in the middle of its opening: a viewport that grows around its center, a half opacity. */
	private static final class Motion extends Scene {
		private static final long START = 5_000_000_000L;

		@Override
		void prepare() {
			ThemeManager.set(Theme.LIGHT);
			ThemeManager.setAnimations(true);
			CLOCK.set(START);
			ThemeManager.setAnimationClock(CLOCK::get);
		}

		@Override
		Widget content() {
			return Column.of(Label.title("Behind the opening dialog"), Row.of(Button.primary("Save"), Button.create("Open")).gap(8),
					Box.panel(Label.create("A card"))).gap(14).padding(16);
		}

		@Override
		void step(final Window window, final int frame) {
			if (frame == 4) {
				// the clock stands: the dialog opens at START and is drawn at START + 75 ms, half of its 150 ms, whatever the frames take
				Dialog.alert("Opening", "This dialog is stopped halfway through its opening.").show(window);
			}
			if (frame == 6) {
				CLOCK.set(START + 75_000_000L);
			}
		}

		@Override
		boolean blursBackdrop() {
			return true;
		}

		@Override
		int captureFrame() {
			return 14;
		}
	}

	/** A tooltip shown for the keyboard focus, and a notification. */
	private static final class Tooltip extends Scene {
		private final Button save = Button.icon("save").tooltip("Save the map (Ctrl+S)");

		@Override
		void prepare() {
			ThemeManager.setAnimations(false);
			ThemeManager.set(Theme.LIGHT);
		}

		@Override
		Widget content() {
			return Column.of(Label.title("Tooltip and notification"), Row.of(this.save, Button.create("Other")).gap(8)).gap(14).padding(16);
		}

		@Override
		void step(final Window window, final int frame) {
			if (frame == 3) {
				Toast.info("Saved", "The map was saved in the folder of the project.").overrideTimeout(3600.0f).show(window);
			}
			if (frame == 5) {
				window.getTooltipManager().onKeyboardFocus(this.save);
			}
		}

		@Override
		int captureFrame() {
			return 16;
		}
	}

	/** The widget inspector: the outline of a widget and its tooltip. */
	private static final class Inspector extends Scene {
		private final Widget target = InspectorProbe.target();

		@Override
		void prepare() {
			ThemeManager.setAnimations(false);
			ThemeManager.set(Theme.LIGHT);
		}

		@Override
		Widget content() {
			return Column.of(Label.title("Inspector"), Row.of(Button.create("A button"), this.target, Button.primary("Another")).gap(20))
					.gap(14).padding(16);
		}

		@Override
		void step(final Window window, final int frame) {
			if (frame == 4) {
				window.getWidgetInspector().toggle();
			}
			if (frame == 6) {
				final Vector2f inside = this.target.getOrigin().add(this.target.getSize().x() / 2.0f, this.target.getSize().y() / 2.0f);
				window.getWidgetInspector().onEventInput(new EventInput(KeyType.mouse, KeyStatus.move, 0, inside, new KeySpecial()), window);
			}
		}

		@Override
		int captureFrame() {
			return 14;
		}
	}

	/** The scale of the interface at 1.5: the geometry in pixels of the screen, the text, the borders, the icons. */
	private static final class Scale150 extends Scene {
		@Override
		void prepare() {
			ThemeManager.setAnimations(false);
			ThemeManager.set(Theme.LIGHT);
			Ewol.setUiScale(1.5f);
		}

		@Override
		Widget content() {
			return Column.of(Label.title("Scale 1.5"),
					Row.of(Button.create("Default"), Button.primary("Primary"), Button.icon("save")).gap(8),
					Row.of(CheckBox.create("Checked").checked(true), Switch.create("On").checked(true)).gap(12),
					TextField.create().text("A text field").width(220),
					Row.of(Icon.create("home"), Icon.create("settings"), Badge.primary("New")).gap(10),
					Box.panel(Label.create("A card"))).gap(10).padding(12);
		}
	}

	/** Glyphs out of the first atlas of the font (0x20 to 0x7E): the atlas that grows. */
	private static final class Glyph extends Scene {
		@Override
		void prepare() {
			ThemeManager.setAnimations(false);
			ThemeManager.set(Theme.LIGHT);
		}

		private static String range(final int from, final int to) {
			final StringBuilder out = new StringBuilder();
			for (int code = from; code <= to; code++) {
				out.append((char) code);
			}
			return out.toString();
		}

		@Override
		Widget content() {
			return Column.of(Label.title("Glyphs"),
					Label.create(range(0xA1, 0xFF)).fontSize(14),
					Label.create(range(0x100, 0x17F)).fontSize(14),
					Label.create(range(0x391, 0x3C9)).fontSize(14),
					Label.create(range(0x410, 0x44F)).fontSize(14),
					Label.create("").markup("<b>" + range(0xC0, 0xFF) + "</b> <i>" + range(0xC0, 0xFF) + "</i>").fontSize(14),
					Label.create("Bold glyphs: <b>").fontSize(14)).gap(6).padding(12);
		}

		@Override
		int captureFrame() {
			return 16;
		}
	}

	/** The widgets of an application author. */
	private static final class Author extends Scene {
		@Override
		void prepare() {
			ThemeManager.setAnimations(false);
			ThemeManager.set(Theme.LIGHT);
		}

		@Override
		Widget content() {
			return Stack.create().add(AuthorWidgetsGateway.row());
		}
	}
}
