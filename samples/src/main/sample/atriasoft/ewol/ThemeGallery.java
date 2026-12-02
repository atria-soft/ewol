package sample.atriasoft.ewol;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.LogManager;

import org.atriasoft.esignal.Connection;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Configs;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.Distance;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.context.EwolApplication;
import org.atriasoft.ewol.context.EwolContext;
import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Entry;
import org.atriasoft.ewol.widget.FieldSet;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.NumberInput;
import org.atriasoft.ewol.widget.ProgressBar;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Sizer;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.SplitPane;
import org.atriasoft.ewol.widget.TreeNode;
import org.atriasoft.ewol.widget.TreeView;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Windows;
import org.atriasoft.ewol.widget.menu.MenuBar;
import org.atriasoft.ewol.widget.menu.MenuPopup;
import org.slf4j.bridge.SLF4JBridgeHandler;

/**
 * Widget gallery of the themes: every button variant, the states of the
 * controls (normal, checked, disabled; hover and focus with the mouse), an
 * application style and an application override, and a live light/dark switch.
 *
 * Run it with {@code -Dewol.theme=dark} to start in the dark theme.
 */
public class ThemeGallery extends Windows {
	/** eMapFactory's toolbar colors, set by the application on its icon buttons. */
	private static final Color TOOLBAR_GREY = new Color(0.2f, 0.2f, 0.2f, 1.0f);
	private static final Color TOOLBAR_SELECTED = new Color(0.3f, 0.5f, 0.8f, 1.0f);

	/** Starts the gallery alone. */
	public static void main(final String[] args) {
		LogManager.getLogManager().reset();
		SLF4JBridgeHandler.install();
		Ewol.init();
		Uri.setApplication(ThemeGallery.class, "test-ewol/");
		Ewol.run(new Application(), args);
	}

	/** The application that shows the gallery. */
	private static final class Application implements EwolApplication {
		@Override
		public void onCreate(final EwolContext context) {
			context.setSize(new Vector2f(1180, 760));
			Configs.getConfigFonts().set("FreeSans", 12);
			context.setWindows(new ThemeGallery());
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

	private final Label themeName = Label.heading("");
	/** The connections of the gallery: a signal keeps a callback only while its Connection lives. */
	private final List<Connection> connections = new ArrayList<>();

	public ThemeGallery() {
		setPropertyTitle("ewol theme gallery");
		// An application style: a call-to-action button made of the primary one.
		ThemeManager.defineStyle("Gallery.cta", StyleDefinition.create()
				.extend("Button.primary")
				.set("background", "@success")
				.set("border-color", "@success")
				.set("text-color", "@onSuccess")
				.set("border-radius", 16.0f));

		final Button switchButton = Button.primary("Switch theme", () -> ThemeManager.set(
				Theme.DARK.equals(ThemeManager.get().getName()) ? Theme.LIGHT : Theme.DARK));
		switchButton.expand(false, false).fill(false, false);
		this.connections.add(ThemeManager.signalThemeChanged.connect(theme -> showThemeName()));
		showThemeName();

		final Sizer header = Sizer.horizontal(switchButton, this.themeName, Spacer.flex(), menuBar()
				.expand(false, false)).gap(8).expand(true, false).fill(true, true).gravity(Gravity.LEFT);

		final Sizer left = column(templates(), buttons(), choices(), inputs());
		final Sizer right = column(values(), texts(), overlays(), lists());
		// Both columns take the width of the window: the free width is shared between them.
		final Sizer columns = Sizer.horizontal(left, right).gap(12).expand(true, false).fill(true, true)
				.gravity(Gravity.TOP_LEFT);
		columns.setPropertyLockExpand(Vector2b.FALSE);

		final ScrollView scroll = ScrollView.create().content(columns);
		scroll.expand(true, true).fill(true, true);

		setSubWidget(Sizer.vertical(header, scroll).gap(12).padding(12).expand(true, true).fill(true, true));
	}

	private void showThemeName() {
		this.themeName.setPropertyValue("  Theme: " + ThemeManager.get().getName());
	}

	// ------------------------------------------------------------------ sections

	/** The ready-made styles: Label.title, heading and muted, a Panel card, the button factories. */
	private static Widget templates() {
		final Box card = Box.panel(stack(
				Label.heading("A card"),
				Label.muted("Box.panel(child): surface, frame, radius and padding of the theme."),
				row(Button.primary("Save", () -> {}), Button.danger("Delete", () -> {}),
						Button.create("Cancel", () -> {}), Button.icon("settings", () -> {}))));
		card.expand(true, false).fill(true, false);
		return section("Templates: Label styles and a Panel card", Label.title("Label.title"),
				Label.heading("Label.heading"), new Label("The body text"), Label.muted("Label.muted"), card);
	}

	private static FieldSet buttons() {
		final Button override = Button.create("App color");
		override.background(new Color(0x7C, 0x3A, 0xED, 0xFF)).borderColor(new Color(0x7C, 0x3A, 0xED, 0xFF));
		((Label) override.getSubWidget()).setPropertyTextColor(Color.WHITE);
		final Button cta = Button.create("App style");
		cta.setPropertyStyle("Gallery.cta");
		return section("Buttons: variants, disabled, checked, application values",
				variants(false), variants(true), row(Button.create("Checked").checked(true), override, cta), toolbar());
	}

	private static Sizer variants(final boolean disabled) {
		return row(variant("Default", ButtonVariant.DEFAULT, disabled), variant("Primary", ButtonVariant.PRIMARY, disabled),
				variant("Secondary", ButtonVariant.SECONDARY, disabled), variant("Flat", ButtonVariant.FLAT, disabled),
				variant("Danger", ButtonVariant.DANGER, disabled));
	}

	/**
	 * Icon buttons like eMapFactory's toolbar: 30 x 30 around a 24 px icon
	 * (the compact style Button.icon), painted by the application; their icons
	 * stay readable on it. The last one keeps the theme's background.
	 */
	private static Sizer toolbar() {
		final Sizer bar = Sizer.horizontal();
		final String[] icons = { "home", "edit", "search", "settings", "save" };
		for (int iii = 0; iii < icons.length; iii++) {
			final Button button = Button.icon(icons[iii], () -> {});
			((Icon) button.getSubWidget()).setPropertyIconSize(new Dimension2f(new Vector2f(24, 24)));
			button.setPropertyMaxSize(new Dimension2f(new Vector2f(30, 30)));
			if (iii < icons.length - 1) {
				button.setPropertyColor(iii == 1 ? ThemeGallery.TOOLBAR_SELECTED : ThemeGallery.TOOLBAR_GREY);
			}
			bar.add(button);
		}
		return bar.gap(3).expand(false, false).fill(false, false).gravity(Gravity.LEFT);
	}

	private static Button variant(final String text, final ButtonVariant variant, final boolean disabled) {
		final Button button = Button.create(disabled ? text + " (off)" : text).variant(variant);
		button.setPropertyDisabled(disabled);
		return button;
	}

	private static FieldSet choices() {
		final CheckBox disabled = CheckBox.create("Disabled, checked").checked(true);
		disabled.setPropertyDisabled(true);
		final RadioGroup radios = RadioGroup.horizontal().addRadio("Small").addRadio("Medium").addRadio("Large")
				.selectedIndex(1);
		final RadioGroup radiosOff = RadioGroup.horizontal().addRadio("Off A").addRadio("Off B").selectedIndex(0);
		radiosOff.setPropertyDisabled(true);
		// Aligned like the check boxes above (a group is centered by default).
		radios.gap(12).gravity(Gravity.LEFT).expand(true, false).fill(true, true);
		radiosOff.gap(12).gravity(Gravity.LEFT).expand(true, false).fill(true, true);
		return section("Choices",
				row(CheckBox.create("Unchecked"), CheckBox.create("Checked").checked(true), disabled),
				radios, radiosOff);
	}

	private static FieldSet inputs() {
		final Entry disabled = Entry.create().value("Disabled entry");
		disabled.setPropertyDisabled(true);
		final Entry entry = Entry.create().placeholder("<i>Type here...</i>");
		final Entry filled = Entry.create().value("Some text");
		for (final Entry one : new Entry[] { entry, filled, disabled }) {
			one.expand(true, false).fill(true, false);
		}
		final Select select = Select.create("Red", "Green", "Blue").selectedIndex(1);
		final Select empty = Select.create("One", "Two").placeholder("Choose...");
		return section("Text and numbers", row(entry, filled), row(disabled, NumberInput.create().range(0, 99).value(42)),
				row(select, empty));
	}

	private static FieldSet values() {
		final Slider slider = Slider.create().range(0, 100).value(40).step(1.0f).markers(25f, 50f, 75f);
		final Slider sliderOff = Slider.create().range(0, 100).value(70).step(1.0f);
		sliderOff.setPropertyDisabled(true);
		final ProgressBar progress = ProgressBar.create().value(0.65f);
		progress.setPropertyMinSize(new Dimension2f(new Vector2f(200, 22), Distance.PIXEL));
		for (final Widget one : new Widget[] { slider, sliderOff, progress }) {
			one.expand(true, false).fill(true, false);
		}
		return section("Values", slider, sliderOff, progress);
	}

	private static FieldSet texts() {
		return section("Labels", new Label("A label in the text color, with <b>bold</b> and <i>italic</i>."),
				Label.muted("A muted label (style Label.muted)"),
				new Label("Markup colors win: <font color=\"#C62828\">red</font>."));
	}

	private FieldSet overlays() {
		final Button dialog = Button.create("Open a dialog", this::openDialog);
		final Button toast = Button.create("Show toasts", () -> {
			getNotification().info("Information", "The theme colors the toasts.");
			getNotification().warning("Warning", "An accent icon tells the kind.");
			getNotification().error("Error", "The text stays on the surface.");
		});
		return section("Overlays", row(dialog, toast));
	}

	private void openDialog() {
		final Dialog dialog = Dialog.create().title("A themed dialog")
				.content(new Label("Header, content and footer follow the theme."))
				.dialogSizePercent(44, 28);
		// Buttons of their own width, at the right end of the footer, the main action last.
		final Button cancel = Button.create("Cancel", this::popUpWidgetPop).variant(ButtonVariant.SECONDARY);
		final Button ok = Button.primary("OK", this::popUpWidgetPop);
		for (final Button one : new Button[] { cancel, ok }) {
			one.expand(false, false).fill(false, true);
			one.setPropertyMinSize(new Dimension2f(new Vector2f(88, 0), Distance.PIXEL));
		}
		dialog.footer(cancel).footer(ok);
		popUpWidgetPush(dialog);
	}

	private static FieldSet lists() {
		final TreeNode<String> root = new TreeNode<>("root", "Project");
		final TreeNode<String> src = new TreeNode<>("src", "src");
		src.addChild(new TreeNode<>("a", "Main.java", true));
		src.addChild(new TreeNode<>("b", "Theme.java", true));
		src.setExpanded(true);
		root.addChild(src);
		root.addChild(new TreeNode<>("c", "README.md", true));
		root.setExpanded(true);
		final TreeView tree = TreeView.create().rootNode(root).showRoot(false).showHeaders(true)
				.column("Name", 220, TreeView.defaultLabelRenderer());
		tree.setPropertyExpand(Vector2b.TRUE);
		tree.setPropertyFill(Vector2b.TRUE);
		final SplitPane split = SplitPane.horizontal();
		split.setPropertySplitPosition(0.6f);
		split.setFirstWidget(tree);
		split.setSecondWidget(new Label("Split pane"));
		split.setPropertyExpand(Vector2b.TRUE);
		split.setPropertyFill(Vector2b.TRUE);
		split.setPropertyMinSize(new Dimension2f(new Vector2f(360, 120), Distance.PIXEL));
		return section("Tree and split pane", split);
	}

	private static MenuBar menuBar() {
		return MenuBar.create()
				.menu("File", () -> MenuPopup.create()
						.item("New", null, "ctrl+n", () -> {})
						.item("Open", null, "ctrl+o", () -> {})
						.separator()
						.disabledItem("Recent"))
				.menu("Edit", () -> MenuPopup.create()
						.item("Undo", null, "ctrl+z", () -> {})
						.item("Redo", null, "ctrl+shift+z", () -> {}));
	}

	// ------------------------------------------------------------------ layout helpers

	private static FieldSet section(final String title, final Widget... content) {
		final FieldSet set = FieldSet.create(title);
		// One column aligned to the left, with room between the rows (a FieldSet stacks its content with no gap).
		set.add(stack(content));
		set.expand(true, false).fill(true, true);
		return set;
	}

	private static Sizer row(final Widget... widgets) {
		return Sizer.horizontal(widgets).gap(8).expand(true, false).fill(true, true).gravity(Gravity.LEFT);
	}

	/** Widgets one under the other, aligned to the left (a vertical sizer centers its children). */
	private static Sizer stack(final Widget... widgets) {
		return Sizer.vertical(widgets).gap(8).expand(true, false).fill(true, true).gravity(Gravity.TOP_LEFT);
	}

	private static Sizer column(final Widget... widgets) {
		return Sizer.vertical(widgets).gap(12).expand(true, false).fill(true, true).gravity(Gravity.TOP);
	}
}
