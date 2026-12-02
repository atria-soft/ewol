package sample.atriasoft.ewol;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.LogManager;

import org.atriasoft.esignal.Connection;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Configs;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.DimensionInsets;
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

	private final Label themeName = new Label("");
	private final Button switchButton = Button.createLabelButton("Switch theme");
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

		this.switchButton.setPropertyVariant(ButtonVariant.PRIMARY);
		this.switchButton.setPropertyExpand(Vector2b.FALSE);
		this.switchButton.setPropertyFill(Vector2b.FALSE);
		this.connections.add(this.switchButton.signalClick.connect(() -> ThemeManager.set(
				Theme.DARK.equals(ThemeManager.get().getName()) ? Theme.LIGHT : Theme.DARK)));
		this.connections.add(ThemeManager.signalThemeChanged.connect(theme -> showThemeName()));
		showThemeName();

		final MenuBar menu = menuBar();
		menu.setPropertyExpand(Vector2b.FALSE);
		final Sizer header = row(this.switchButton, this.themeName, expandingSpace(), menu);

		final Sizer left = column(buttons(), choices(), inputs());
		final Sizer right = column(values(), texts(), overlays(), lists());
		final Sizer columns = row(left, right);
		columns.setPropertyLockExpand(Vector2b.FALSE);

		final ScrollView scroll = ScrollView.create().content(columns);
		scroll.setPropertyExpand(Vector2b.TRUE);
		scroll.setPropertyFill(Vector2b.TRUE);

		final Sizer page = Sizer.vertical().add(header).add(scroll);
		page.setPropertyExpand(Vector2b.TRUE);
		page.setPropertyFill(Vector2b.TRUE);
		page.setPropertyBorderSize(new Dimension2f(new Vector2f(8, 8), Distance.PIXEL));
		setSubWidget(page);
	}

	private void showThemeName() {
		this.themeName.setPropertyValue("  Theme: <b>" + ThemeManager.get().getName() + "</b>");
	}

	// ------------------------------------------------------------------ sections

	private static FieldSet buttons() {
		final Button override = Button.createLabelButton("App color");
		override.setPropertyColor(new Color(0x7C, 0x3A, 0xED, 0xFF));
		override.setPropertyBorderColor(new Color(0x7C, 0x3A, 0xED, 0xFF));
		((Label) override.getSubWidget()).setPropertyTextColor(Color.WHITE);
		final Button cta = Button.createLabelButton("App style");
		cta.setPropertyStyle("Gallery.cta");
		return section("Buttons: variants, disabled, checked, application values",
				row(variant("Default", ButtonVariant.DEFAULT, false), variant("Primary", ButtonVariant.PRIMARY, false),
						variant("Secondary", ButtonVariant.SECONDARY, false), variant("Flat", ButtonVariant.FLAT, false),
						variant("Danger", ButtonVariant.DANGER, false)),
				row(variant("Default", ButtonVariant.DEFAULT, true), variant("Primary", ButtonVariant.PRIMARY, true),
						variant("Secondary", ButtonVariant.SECONDARY, true), variant("Flat", ButtonVariant.FLAT, true),
						variant("Danger", ButtonVariant.DANGER, true)),
				row(Button.createLabelButton("Checked").checked(true), override, cta), toolbar());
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
			final Icon icon = new Icon();
			icon.setPropertySource(new Uri("THEME", "icon/" + icons[iii] + ".svg", "ewol"));
			icon.setPropertyIconSize(new Dimension2f(new Vector2f(24, 24)));
			final Button button = Button.create();
			button.setPropertyMaxSize(new Dimension2f(new Vector2f(30, 30)));
			button.setSubWidget(icon);
			if (iii < icons.length - 1) {
				button.setPropertyColor(iii == 1 ? ThemeGallery.TOOLBAR_SELECTED : ThemeGallery.TOOLBAR_GREY);
			}
			bar.add(button);
		}
		bar.setPropertyExpand(Vector2b.FALSE);
		bar.setPropertyFill(Vector2b.FALSE);
		bar.setPropertyGravity(Gravity.LEFT);
		return bar;
	}

	private static Button variant(final String text, final ButtonVariant variant, final boolean disabled) {
		final Button button = Button.createLabelButton(disabled ? text + " (off)" : text).variant(variant);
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
		radios.setPropertyGravity(Gravity.LEFT);
		radiosOff.setPropertyGravity(Gravity.LEFT);
		return section("Choices",
				row(CheckBox.create("Unchecked"), CheckBox.create("Checked").checked(true), disabled),
				radios, radiosOff);
	}

	private static FieldSet inputs() {
		final Entry disabled = Entry.create().value("Disabled entry");
		disabled.setPropertyDisabled(true);
		final Entry entry = Entry.create().placeholder("<i>Type here...</i>");
		entry.setPropertyExpand(Vector2b.TRUE_FALSE);
		entry.setPropertyFill(Vector2b.TRUE);
		final Entry filled = Entry.create().value("Some text");
		filled.setPropertyExpand(Vector2b.TRUE_FALSE);
		filled.setPropertyFill(Vector2b.TRUE);
		disabled.setPropertyExpand(Vector2b.TRUE_FALSE);
		disabled.setPropertyFill(Vector2b.TRUE);
		final Select select = Select.create("Red", "Green", "Blue").selectedIndex(1);
		final Select empty = Select.create("One", "Two").placeholder("Choose...");
		return section("Text and numbers", row(entry, filled), row(disabled, NumberInput.create().range(0, 99).value(42)),
				row(select, empty));
	}

	private static FieldSet values() {
		final Slider slider = Slider.create().range(0, 100).value(40).step(1.0f).markers(25f, 50f, 75f);
		slider.setPropertyExpand(Vector2b.TRUE_FALSE);
		slider.setPropertyFill(Vector2b.TRUE);
		final Slider sliderOff = Slider.create().range(0, 100).value(70).step(1.0f);
		sliderOff.setPropertyDisabled(true);
		sliderOff.setPropertyExpand(Vector2b.TRUE_FALSE);
		sliderOff.setPropertyFill(Vector2b.TRUE);
		final ProgressBar progress = ProgressBar.create().value(0.65f);
		progress.setPropertyExpand(Vector2b.TRUE_FALSE);
		progress.setPropertyFill(Vector2b.TRUE);
		progress.setPropertyMinSize(new Dimension2f(new Vector2f(200, 22), Distance.PIXEL));
		return section("Values", slider, sliderOff, progress);
	}

	private static FieldSet texts() {
		final Label muted = new Label("A muted label (style Label.muted)");
		muted.setPropertyStyle("Label.muted");
		return section("Labels", new Label("A label in the text color, with <b>bold</b> and <i>italic</i>."), muted,
				new Label("Markup colors win: <font color=\"#C62828\">red</font>."));
	}

	private FieldSet overlays() {
		final Button dialog = Button.createLabelButton("Open a dialog");
		this.connections.add(dialog.signalClick.connect(this::openDialog));
		final Button toast = Button.createLabelButton("Show toasts");
		this.connections.add(toast.signalClick.connect(() -> {
			getNotification().info("Information", "The theme colors the toasts.");
			getNotification().warning("Warning", "Text stays readable on each.");
			getNotification().error("Error", "White on red, 5.6:1.");
		}));
		return section("Overlays", row(dialog, toast));
	}

	private void openDialog() {
		final Dialog dialog = Dialog.create().title("A themed dialog")
				.content(new Label("Header, content and footer follow the theme."))
				.dialogSizePercent(50, 40);
		final Button ok = Button.createLabelButton("OK").variant(ButtonVariant.PRIMARY);
		this.connections.add(ok.signalClick.connect(this::popUpWidgetPop));
		final Button cancel = Button.createLabelButton("Cancel").variant(ButtonVariant.SECONDARY);
		this.connections.add(cancel.signalClick.connect(this::popUpWidgetPop));
		dialog.footer(ok).footer(cancel);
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
		for (final Widget widget : content) {
			set.add(widget);
		}
		set.setPropertyExpand(Vector2b.TRUE_FALSE);
		set.setPropertyFill(Vector2b.TRUE);
		return set;
	}

	private static Sizer row(final Widget... widgets) {
		final Sizer row = Sizer.horizontal();
		for (final Widget widget : widgets) {
			if (widget instanceof final Button button) {
				// room around the buttons of a row (an application value: the theme's margin is 0)
				button.setPropertyMargin(new DimensionInsets(3));
			}
			row.add(widget);
		}
		row.setPropertyExpand(Vector2b.TRUE_FALSE);
		row.setPropertyFill(Vector2b.TRUE);
		row.setPropertyGravity(Gravity.LEFT);
		return row;
	}

	private static Sizer column(final Widget... widgets) {
		final Sizer column = Sizer.vertical();
		for (final Widget widget : widgets) {
			column.add(widget);
		}
		column.setPropertyExpand(Vector2b.TRUE_FALSE);
		column.setPropertyFill(Vector2b.TRUE);
		column.setPropertyGravity(Gravity.TOP);
		return column;
	}

	private static Spacer expandingSpace() {
		final Spacer spacer = new Spacer();
		spacer.setPropertyExpand(Vector2b.TRUE_FALSE);
		return spacer;
	}
}
