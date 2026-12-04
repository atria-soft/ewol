package sample.atriasoft.ewol;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.SingleContainer;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.LinearLayout.DisplayMode;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.SplitPane;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.menu.Menu;
import org.atriasoft.ewol.widget.menu.MenuBar;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class BasicWindow extends Window {
	private static final Logger LOGGER = LoggerFactory.getLogger(BasicWindow.class);
	private static final int MAX_LOG_LINES = 100;

	// Category display order
	private static final List<String> CATEGORY_ORDER = List.of("Basic", "Layout", "Data", "Dialog", "Overlay");

	private final List<TestWidgetInterface> testedElement = new ArrayList<>();
	private SingleContainer container = null;
	private ModelWidget currentModelWidget = null;

	// Log panel components
	private LinearLayout logContent;
	private ScrollView logScrollView;
	private final List<String> logLines = new ArrayList<>();

	// Grouped tests by category
	private final Map<String, List<TestWidgetInterface>> categorizedTests = new LinkedHashMap<>();


	public BasicWindow() {
		// Register all test widgets
		this.testedElement.add(new TestWidgetIcon());
		this.testedElement.add(new TestWidgetSelect());
		this.testedElement.add(new TestWidgetSlider());
		this.testedElement.add(new TestWidgetSliderShowcase());
		this.testedElement.add(new TestWidgetFileChooser());
		this.testedElement.add(new TestWidgetColorPicker());
		this.testedElement.add(new TestWidgetDialog());
		this.testedElement.add(new TestWidgetTreeView());
		this.testedElement.add(new TestWidgetScrollView());
		this.testedElement.add(new TestWidgetSplitPane());
		this.testedElement.add(new TestWidgetTextField());
		this.testedElement.add(new TestWidgetBox());
		this.testedElement.add(new TestWidgetButton());
		this.testedElement.add(new TestWidgetButtonToggle());
		this.testedElement.add(new TestWidgetCheckBox());
		this.testedElement.add(new TestWidgetRadioButton());
		this.testedElement.add(new TestWidgetRadioButtonWidget());
		this.testedElement.add(new TestWidgetSection());
		this.testedElement.add(new TestWidgetSectionCheckable());
		this.testedElement.add(new TestWidgetSectionCollapsed());
		this.testedElement.add(new TestWidgetImage());
		this.testedElement.add(new TestWidgetLabel());
		this.testedElement.add(new TestWidgetTextRendering());
		this.testedElement.add(new TestWidgetToast());
		this.testedElement.add(new TestWidgetPopover());
		this.testedElement.add(new TestWidgetMenuBar());
		this.testedElement.add(new TestWidgetContextMenu());

		// Group by category (preserve order)
		for (final String category : CATEGORY_ORDER) {
			this.categorizedTests.put(category, new ArrayList<>());
		}
		for (final TestWidgetInterface test : this.testedElement) {
			final String category = test.getCategory();
			this.categorizedTests.computeIfAbsent(category, k -> new ArrayList<>()).add(test);
		}

		// Build UI
		final LinearLayout sizerMain = new LinearLayout(DisplayMode.VERTICAL);
		setSubWidget(sizerMain);

		// MenuBar
		sizerMain.add(buildMenuBar());

		// Main content container
		this.container = new SingleContainer();
		this.container.setGrow(1);
		this.container.setStretch(true);
		sizerMain.add(this.container);

		// Show landing page
		showLandingPage();
	}

	// ========================================================================
	// MenuBar
	// ========================================================================

	private MenuBar buildMenuBar() {
		final MenuBar menuBar = MenuBar.create();
		// File menu with Quit
		menuBar.menu("File", () -> Menu.create()
				.item("Home", "home", () -> showLandingPage())
				.separator()
				.item("Quit", "close", "alt+F4", () -> Ewol.getContext().exit(0)));

		// One menu per category
		for (final Map.Entry<String, List<TestWidgetInterface>> entry : this.categorizedTests.entrySet()) {
			final String category = entry.getKey();
			final List<TestWidgetInterface> tests = entry.getValue();
			if (tests.isEmpty()) {
				continue;
			}
			menuBar.menu(category, () -> {
				final Menu popup = Menu.create();
				for (final TestWidgetInterface test : tests) {
					final TestWidgetInterface capturedTest = test;
					popup.item(test.getTitle(), () -> showTest(capturedTest));
				}
				return popup;
			});
		}

		return menuBar;
	}

	// ========================================================================
	// Landing Page
	// ========================================================================

	public void showLandingPage() {
		setTitle("ewol Widget Gallery");
		clearLog();

		final LinearLayout landingContent = new LinearLayout(DisplayMode.VERTICAL);

		// Title
		final Label titleLabel = new Label("").markup("<b>ewol Widget Gallery</b>");
		titleLabel.setFontSize(20);
		titleLabel.setAlign(Alignment.CENTER);
		landingContent.add(titleLabel);

		// Spacer after title
		final Spacer titleSpacer = new Spacer();
		titleSpacer.minSize(0, 16);
		landingContent.add(titleSpacer);

		// For each category, add a section
		for (final Map.Entry<String, List<TestWidgetInterface>> entry : this.categorizedTests.entrySet()) {
			final String category = entry.getKey();
			final List<TestWidgetInterface> tests = entry.getValue();
			if (tests.isEmpty()) {
				continue;
			}

			// Category title
			final Label categoryLabel = new Label("").markup("<b>" + category + "</b>");
			categoryLabel.setFontSize(16);
			categoryLabel.setAlign(Alignment.LEFT);
			landingContent.add(categoryLabel);

			// Separator line
			final Spacer separator = new Spacer();
			separator.minSize(0, 1);
			separator.setStretch(true);
			separator.setBackground(new Color(0xC0, 0xC0, 0xC0, 0xFF));
			landingContent.add(separator);

			// Spacer after separator
			final Spacer sepSpacer = new Spacer();
			sepSpacer.minSize(0, 4);
			landingContent.add(sepSpacer);

			// One row per test widget: button + description
			for (final TestWidgetInterface test : tests) {
				final TestWidgetInterface capturedTest = test;

				final LinearLayout row = new LinearLayout(DisplayMode.HORIZONTAL);
				row.setAlign(Alignment.LEFT);
				landingContent.add(row);

				final Button btn = Button.createLabelButton(test.getTitle());
				btn.minSize(150, 0);
				btn.onClick(() -> showTest(capturedTest));
				row.add(btn);

				final String description = test.getDescription();
				if (!description.isEmpty()) {
					final Label descLabel = new Label("").markup("<font color=\"#808080\">" + description + "</font>");
					descLabel.setGrow(1);
					descLabel.setAlign(Alignment.LEFT);
					row.add(descLabel);
				}
			}

			// Spacer between categories
			final Spacer catSpacer = new Spacer();
			catSpacer.minSize(0, 16);
			landingContent.add(catSpacer);
		}

		// Wrap in ScrollView (vertical only)
		final ScrollView scrollView = ScrollView.create()
				.content(landingContent)
				.showVertical(true)
				.showHorizontal(false);

		this.container.setContent(scrollView);
	}

	// ========================================================================
	// Test Widget Display
	// ========================================================================

	public void showTest(final TestWidgetInterface test) {
		LOGGER.info("Show test: {}", test.getTitle());
		setTitle(test.getTitle());
		clearLog();

		// SplitPane: test widget (top) + log panel (bottom)
		final SplitPane splitPane = SplitPane.vertical()
				.splitPosition(0.25f)
				.minSizes(100.0f, 50.0f);

		// Test widget area
		final SingleContainer testContainer = new SingleContainer();
		testContainer.setStretch(true);
		splitPane.second(testContainer);

		// Log panel
		final LinearLayout logPanel = createLogPanel();
		splitPane.first(logPanel);

		// Create ModelWidget
		this.currentModelWidget = new ModelWidget(test, this::addLogEntry);
		testContainer.setContent(this.currentModelWidget);

		this.container.setContent(splitPane);
	}

	// ========================================================================
	// Log Panel
	// ========================================================================

	/**
	 * Creates the log panel for the split pane.
	 * @return the log panel widget
	 */
	private LinearLayout createLogPanel() {
		final LinearLayout logPanel = new LinearLayout(DisplayMode.VERTICAL);

		// Header with title and clear button
		final LinearLayout header = new LinearLayout(DisplayMode.HORIZONTAL);
		logPanel.add(header);

		final Label titleLabel = new Label("").markup("<b>Signal Events Log:</b>");
		titleLabel.setGrow(1);
		titleLabel.setAlign(Alignment.LEFT);
		header.add(titleLabel);

		final Button clearButton = Button.createLabelButton("Clear");
		header.add(clearButton);
		clearButton.onClick(this::clearLog);

		// Log content area
		this.logContent = new LinearLayout(DisplayMode.VERTICAL);
		this.logContent.setAlign(Alignment.TOP_LEFT);

		this.logScrollView = ScrollView.create()
				.content(this.logContent)
				.showVertical(true)
				.showHorizontal(false);
		logPanel.add(this.logScrollView);

		return logPanel;
	}

	/**
	 * Clears all log entries.
	 */
	public void clearLog() {
		this.logLines.clear();
		if (this.logContent != null) {
			this.logContent.clear();
		}
	}

	/**
	 * Adds a log entry to the log panel.
	 */
	public void addLogEntry(final String message) {
		if (this.logContent == null || this.logScrollView == null) {
			return;
		}

		this.logLines.add(message);

		while (this.logLines.size() > MAX_LOG_LINES) {
			this.logLines.remove(0);
		}

		final Label logLabel = new Label("").markup(message);
		logLabel.setStretch(true);
		logLabel.setAlign(Alignment.LEFT);
		this.logContent.add(logLabel);

		final List<?> widgets = this.logContent.getChildren();
		if (widgets != null && widgets.size() > MAX_LOG_LINES) {
			this.logContent.remove(this.logContent.getChildren().get(0));
		}

		this.logScrollView.scrollToBottom();
	}
}
