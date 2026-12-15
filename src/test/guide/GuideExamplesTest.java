package guide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.awt.Rectangle;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Avatar;
import org.atriasoft.ewol.widget.AvatarGroup;
import org.atriasoft.ewol.widget.Badge;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Calendar;
import org.atriasoft.ewol.widget.DateInput;
import org.atriasoft.ewol.widget.DatePicker;
import org.atriasoft.ewol.widget.ButtonGroup;
import org.atriasoft.ewol.widget.Carousel;
import org.atriasoft.ewol.widget.Chip;
import org.atriasoft.ewol.widget.code.CodeBlock;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Image;
import org.atriasoft.ewol.widget.KeyField;
import org.atriasoft.ewol.widget.FileUpload;
import org.atriasoft.ewol.widget.FloatingPanel;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Drawer;
import org.atriasoft.ewol.widget.Sidebar;
import org.atriasoft.ewol.widget.SidebarItem;
import org.atriasoft.ewol.widget.ListView;
import org.atriasoft.ewol.widget.MultiSelect;
import org.atriasoft.ewol.widget.TagsInput;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.PinInput;
import org.atriasoft.ewol.widget.RadialMenu;
import org.atriasoft.ewol.widget.Rating;
import org.atriasoft.ewol.widget.Resizable;
import org.atriasoft.ewol.widget.SkeletonLoader;
import org.atriasoft.ewol.widget.SortDirection;
import org.atriasoft.ewol.widget.StatusBar;
import org.atriasoft.ewol.widget.Table;
import org.atriasoft.ewol.widget.TabView;
import org.atriasoft.ewol.widget.Toolbar;
import org.atriasoft.ewol.widget.AngleSlider;
import org.atriasoft.ewol.widget.ProgressBar;
import org.atriasoft.ewol.widget.ProgressCircle;
import org.atriasoft.ewol.widget.Timer;
import org.atriasoft.ewol.widget.RelativeTimeLabel;
import org.atriasoft.ewol.widget.Switch;
import org.atriasoft.ewol.widget.Spinner;
import org.atriasoft.ewol.widget.SwitchMark;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.Timeline;
import org.atriasoft.ewol.widget.TimelineTone;
import org.atriasoft.ewol.widget.TextArea;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.menu.Menu;
import org.atriasoft.ewol.widget.meta.FileChooser;
import org.atriasoft.ewol.widget.meta.PopoverTrigger;
import org.atriasoft.ewol.widget.meta.TooltipManager;
import org.atriasoft.ewol.widget.chart.Chart;
import org.atriasoft.ewol.widget.media.ImageCropper;
import org.atriasoft.ewol.widget.media.SignaturePad;
import org.atriasoft.ewol.widget.qr.QrCode;
import org.atriasoft.gale.Gale;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.context.GaleContext;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The guide ({@code doc/GUIDE.md}) and its examples: each block of Java code of the guide is a file of this folder,
 * included word for word (its {@code package} line aside), so an example that no longer compiles breaks the build of
 * the tests, and a guide that no longer shows its file fails here. Each example then runs without a screen: its window
 * is shown and laid out (no widget without room), and the actions the guide describes are done.
 *
 * <p>After a change of an example, {@code -Dewol.guide.update=true} writes the files back into the guide.</p>
 */
class GuideExamplesTest {
	private static final Path GUIDE = Path.of("doc/GUIDE.md");
	private static final Path EXAMPLES = Path.of("src/test/guide");
	/** A block of the guide: the marker that names its file, then the fenced code. */
	private static final Pattern BLOCK = Pattern.compile(
			"<!-- example: ([A-Za-z]+\\.java) -->\\n```java\\n(.*?)```\\n", Pattern.DOTALL);
	private static final Pattern FENCE = Pattern.compile("```java\\n");
	/** The files of this folder that are no example of the guide. */
	private static final List<String> NOT_IN_GUIDE = List.of("GuideExamplesTest.java", "ReferenceTest.java");

	/** The application of the resources before a test: an example that sets its own gives it back after. */
	private Class<?> savedApplication;
	private String savedApplicationBase;

	@BeforeEach
	void rememberTheApplication() {
		this.savedApplication = Uri.getApplicationClass();
		this.savedApplicationBase = Uri.getApplicationBasePath();
	}

	@AfterEach
	void restoreTheApplication() {
		Uri.setApplication(this.savedApplication, this.savedApplicationBase);
	}

	@AfterAll
	static void restore() {
		ETranslate.setLanguage(null);
		ThemeManager.set(Theme.LIGHT);
		ETranslate.removePath("guide");
	}

	/** The code of an example as the guide shows it: the file without its package line. */
	private static String shown(final Path file) throws IOException {
		final String text = Files.readString(file, StandardCharsets.UTF_8);
		return text.replaceFirst("\\Apackage guide;\\n\\n", "");
	}

	@Test
	void everyBlockOfTheGuideIsAnExampleWordForWord() throws IOException {
		final String guide = Files.readString(GUIDE, StandardCharsets.UTF_8);
		final Matcher fences = FENCE.matcher(guide);
		int fenceCount = 0;
		while (fences.find()) {
			fenceCount++;
		}
		final Matcher blocks = BLOCK.matcher(guide);
		final StringBuilder updated = new StringBuilder();
		final TreeSet<String> included = new TreeSet<>();
		final List<String> problems = new ArrayList<>();
		int last = 0;
		while (blocks.find()) {
			final String name = blocks.group(1);
			included.add(name);
			final Path file = EXAMPLES.resolve(name);
			if (!Files.exists(file)) {
				problems.add("the guide includes " + name + ", which is not in " + EXAMPLES);
				continue;
			}
			final String code = shown(file);
			if (!code.equals(blocks.group(2))) {
				problems.add("the block of " + name + " is not the file " + file);
			}
			updated.append(guide, last, blocks.start(2)).append(code);
			last = blocks.end(2);
		}
		updated.append(guide.substring(last));
		if (fenceCount != countBlocks(guide)) {
			problems.add((fenceCount - countBlocks(guide)) + " block(s) of Java in the guide have no "
					+ "<!-- example: File.java --> marker: an example of the guide is a file of " + EXAMPLES);
		}
		try (Stream<Path> files = Files.list(EXAMPLES)) {
			for (final Path file : files.toList()) {
				final String name = file.getFileName().toString();
				if (name.endsWith(".java") && !NOT_IN_GUIDE.contains(name) && !included.contains(name)) {
					problems.add(name + " is in " + EXAMPLES + " but not in the guide");
				}
			}
		}
		if (Boolean.getBoolean("ewol.guide.update")) {
			Files.writeString(GUIDE, updated.toString(), StandardCharsets.UTF_8);
			return;
		}
		if (!problems.isEmpty()) {
			fail(String.join("\n", problems) + "\n(-Dewol.guide.update=true writes the files into the guide)");
		}
	}

	private static int countBlocks(final String guide) {
		final Matcher blocks = BLOCK.matcher(guide);
		int count = 0;
		while (blocks.find()) {
			count++;
		}
		return count;
	}

	@Test
	void theDependencyOfTheGuideIsTheVersionOfEwol() throws IOException {
		final String pom = Files.readString(Path.of("pom.xml"), StandardCharsets.UTF_8);
		final Matcher version = Pattern.compile("<artifactId>ewol</artifactId>\\s*<version>([^<]+)</version>").matcher(pom);
		assertTrue(version.find(), "the version of ewol in pom.xml");
		final String guide = Files.readString(GUIDE, StandardCharsets.UTF_8);
		assertTrue(Pattern.compile("<groupId>org\\.atriasoft</groupId>\\s*<artifactId>ewol</artifactId>\\s*<version>"
				+ Pattern.quote(version.group(1)) + "</version>").matcher(guide).find(),
				"the guide gives the dependency org.atriasoft:ewol:" + version.group(1));
	}

	@Test
	void hello() {
		final HeadlessUi ui = HeadlessUi.show(Hello::window);
		ui.click(ui.button("Click me"));
		ui.find(Label.class, label -> label.getText().equals("Clicked!"));
	}

	@Test
	void layout() {
		final HeadlessUi ui = HeadlessUi.show(Layout::window);
		final ListView<?> list = ui.find(ListView.class);
		// the list takes the free height, the half-width field half of the width
		assertTrue(list.getSize().y() > 200, "the list grows: " + list.getSize());
		final TextField half = ui.find(TextField.class, field -> "Half of the width".equals(field.getPlaceholder()));
		assertEquals(ui.getWindow().getSize().x() / 2 - 12, half.getSize().x(), 2.0f);
	}

	@Test
	void containers() {
		HeadlessUi.show(Containers::window);
	}

	@Test
	void cursors() {
		final HeadlessUi ui = HeadlessUi.show(Cursors::window);
		final Button open = ui.button("Open");
		ui.pointerMove(new Vector2f(open.getOrigin().x() + 2, open.getOrigin().y() + 2));
		assertEquals(Cursor.pointer, ui.cursor());
		final TextField name = ui.find(TextField.class);
		ui.pointerMove(new Vector2f(name.getOrigin().x() + 2, name.getOrigin().y() + 2));
		assertEquals(Cursor.text, ui.cursor());
		ui.pointerMove(new Vector2f(2, 2));
		assertEquals(Cursor.arrow, ui.cursor());
	}

	@Test
	void resizablePanes() {
		final HeadlessUi ui = HeadlessUi.show(ResizablePanes::window);
		final Resizable notes = ui.find(Resizable.class, box -> box.getEdges().size() == 4);
		final float right = notes.getOrigin().x() + notes.getSize().x();
		final float middle = notes.getOrigin().y() + notes.getSize().y() / 2;
		ui.drag(new Vector2f(right - 2, middle), new Vector2f(right + 48, middle));
		assertEquals(450.0f, notes.getWidth(), 1.0f);
		ui.find(Label.class, label -> label.getText().equals("450 x 160"));
	}

	@Test
	void pages() {
		final HeadlessUi ui = HeadlessUi.show(Pages::window);
		ui.click(ui.button("Audio"));
		ui.find(Label.class, label -> label.getText().equals("Volume"));
		ui.find(Label.class, label -> label.getText().equals("Page 2"));
		ui.press("right");
		ui.find(Label.class, label -> label.getText().equals("Page 3"));
		final Carousel tips = ui.find(Carousel.class);
		tips.select(2);
		ui.frame();
		ui.find(Label.class, label -> label.getText().equals("Tip: the arrow keys move a focused carousel"));
	}

	@Test
	void tabsOnTheSide() {
		final HeadlessUi ui = HeadlessUi.show(TabsOnTheSide::window);
		ui.click(ui.button("Notes.txt"));
		ui.find(Label.class, label -> label.getText().equals("Things to do"));
		ui.click(ui.find(Button.class, button -> "New file".equals(button.getTooltip())));
		ui.find(Label.class, label -> label.getText().equals("An empty file"));
		final TabView files = ui.find(TabView.class);
		assertEquals(4, files.getTabCount());
		ui.middleClick(ui.button("Notes.txt"));
		assertEquals(3, files.getTabCount());
		ui.find(Label.class, label -> label.getText().equals("Closed Notes.txt"));
	}

	/** The x, in pixels of the screen, of the middle of a column of a table that is not scrolled sideways. */
	private static float columnMiddle(final Table<?> table, final int column) {
		float left = table.getOrigin().x();
		for (int index = 0; index < column; index++) {
			left += table.getColumnWidth(index) * Ewol.getUiScale();
		}
		return left + table.getColumnWidth(column) * Ewol.getUiScale() / 2.0f;
	}

	@Test
	void editableTable() {
		final HeadlessUi ui = HeadlessUi.show(EditableTable::window);
		final Table<?> table = ui.find(Table.class);
		// the middle of each column, from the widths the table gives (the example holds none)
		final float titleX = columnMiddle(table, 0);
		final float hoursX = columnMiddle(table, 1);
		final float doneX = columnMiddle(table, 3);
		// the first row: the first point below the header where a click chooses a row
		float y = table.getOrigin().y() + table.getSize().y() - 2.0f;
		float rowY = y;
		while (table.getSelectedRow() == null && y > table.getOrigin().y()) {
			rowY = y;
			ui.click(new Vector2f(titleX, rowY));
			y -= 3.0f;
		}
		assertTrue(table.getSelectedRow() != null, "a row was found under the header");
		// a double click on the title opens its editor, Enter writes it and tells the edit
		ui.doubleClick(new Vector2f(titleX, rowY));
		assertTrue(table.isEditing());
		ui.press("ctrl+a");
		ui.type("Ship the guide");
		ui.press("enter");
		assertFalse(table.isEditing());
		ui.find(Label.class, label -> label.getText().equals("Column 0: Write the guide -> Ship the guide"));
		// a check cell toggles on a click, with no editor
		ui.click(new Vector2f(doneX, rowY));
		assertFalse(table.isEditing());
		ui.find(Label.class, label -> label.getText().equals("Column 3: no -> yes"));
		// a number out of its range is moved into it
		ui.doubleClick(new Vector2f(hoursX, rowY));
		assertTrue(table.isEditing());
		ui.press("ctrl+a");
		ui.type("500");
		ui.press("enter");
		assertFalse(table.isEditing());
		ui.find(Label.class, label -> label.getText().equals("Column 1: 3.0 -> 100.0"));
	}

	@Test
	void inputs() {
		final HeadlessUi ui = HeadlessUi.show(Inputs::window);
		final TextField name = ui.find(TextField.class);
		ui.click(name).type("Ann");
		ui.find(Label.class, label -> label.getText().equals("Typing: Ann"));
		ui.press("enter");
		ui.find(Label.class, label -> label.getText().equals("Hello Ann"));
		ui.click(ui.button("Reset"));
		assertEquals("", name.getText());
		// the setter did not emit: the status still says hello
		ui.find(Label.class, label -> label.getText().equals("Hello Ann"));
	}

	@Test
	void codeBlocks() {
		final HeadlessUi ui = HeadlessUi.show(CodeBlocks::window);
		final CodeBlock java = ui.findById(CodeBlock.class, "java");
		assertEquals(List.of(3), java.getHighlight());
		assertEquals("java", java.getLanguage());
		assertFalse(ui.findById(CodeBlock.class, "recipe").getLineNumbers());
		java.copyAll();
		assertEquals("Nothing copied yet", ui.findById(Label.class, "status").getText(), "the application's copy is no event");
		ui.checkLayout();
	}

	@Test
	void notes() {
		final HeadlessUi ui = HeadlessUi.show(Notes::window);
		final Label status = ui.findById(Label.class, "status");
		final TextArea notes = ui.findById(TextArea.class, "notes");
		ui.click(notes).type("first\nsecond");
		assertEquals("first\nsecond", notes.getText());
		assertEquals("12 characters", status.getText());
		ui.press("ctrl+enter");
		assertEquals("Saved 2 lines", status.getText());
		ui.press("tab");
		final TextArea log = ui.findById(TextArea.class, "log");
		assertSame(log, ui.getFocusedWidget(), "Tab goes on to the next area");
		ui.type("x");
		assertTrue(log.getText().startsWith("12:00"), "read only");
		ui.click(ui.button("Clear"));
		assertEquals("", notes.getText());
		assertEquals("0 characters", status.getText());
		ui.checkLayout();
	}

	@Test
	void keyBindings() {
		final HeadlessUi ui = HeadlessUi.show(KeyBindings::window);
		final Label summary = ui.findById(Label.class, "summary");
		assertEquals("Music on | w s space mouse-left", summary.getText());
		ui.click(ui.find(SwitchMark.class));
		assertEquals("Music off | w s space mouse-left", summary.getText());
		final KeyField back = ui.findById(KeyField.class, "key-back");
		ui.click(back).press("w");
		assertTrue(back.isCapturing(), "W is Forward's: refused, the field waits on");
		ui.find(Label.class, label -> label.getText().equals("Already used by Forward"));
		ui.press("x");
		assertEquals("Music off | w x space mouse-left", summary.getText());
		final KeyField jump = ui.findById(KeyField.class, "key-jump");
		ui.click(jump);
		ui.click(jump);                                     // a click while it waits: the left button, Attack's
		assertTrue(jump.isCapturing());
		ui.press("ctrl+space");
		assertEquals("Music off | w x ctrl+space mouse-left", summary.getText());
		ui.click(ui.button("Reset keys"));
		assertEquals("Music off | w s space mouse-left", summary.getText());
		ui.checkLayout();
	}

	/** A key of the keyboard as gale gives it, the modifiers it holds included. */
	private static void key(final HeadlessUi ui, final KeySpecial special, final KeyKeyboard type, final Character value,
			final KeyStatus status) {
		Ewol.getContext().onKeyboard(special, type, value, status);
		ui.frame();
	}

	@Test
	void gameControls() {
		final HeadlessUi ui = HeadlessUi.show(GameControls::window);
		final Label state = ui.findById(Label.class, "state");
		assertEquals("standing", state.getText());
		final KeySpecial shift = new KeySpecial();
		shift.setShiftLeft(true);
		key(ui, shift, KeyKeyboard.SHIFT_LEFT, null, KeyStatus.down);
		key(ui, shift, KeyKeyboard.CHARACTER, 'W', KeyStatus.down);
		assertEquals("forward + run", state.getText(), "w walks while Shift is held");
		key(ui, new KeySpecial(), KeyKeyboard.SHIFT_LEFT, null, KeyStatus.up);
		assertEquals("forward", state.getText());
		key(ui, new KeySpecial(), KeyKeyboard.CHARACTER, 'W', KeyStatus.up);
		assertEquals("standing", state.getText(), "its release is seen, Shift let go first");
		key(ui, new KeySpecial(), KeyKeyboard.CHARACTER, 'm', KeyStatus.down);
		assertEquals("standing", state.getText(), "M alone is no Ctrl+M");
		final KeySpecial ctrl = new KeySpecial();
		ctrl.setCtrlLeft(true);
		key(ui, ctrl, KeyKeyboard.CHARACTER, 'm', KeyStatus.down);
		assertEquals("map", state.getText());
		key(ui, new KeySpecial(), KeyKeyboard.CHARACTER, 'm', KeyStatus.up);
		assertEquals("standing", state.getText());
	}

	@Test
	void lists() {
		final HeadlessUi ui = HeadlessUi.show(Lists::window);
		@SuppressWarnings("unchecked")
		final ListView<Lists.City> cities = ui.find(ListView.class);
		assertEquals(5, cities.getItemCount());
		ui.click(ui.find(TextField.class)).type("r");
		assertEquals(List.of("Paris", "Berlin", "Hamburg", "Rome"), cities.getItems().stream().map(Lists.City::name).toList());
		ui.click(cities).press("down");                   // the first row
		ui.find(Label.class, label -> label.getText().endsWith(" is in Germany") || label.getText().endsWith(" is in France")
				|| label.getText().endsWith(" is in Italy"));
	}

	@Test
	void tables() {
		final HeadlessUi ui = HeadlessUi.show(Tables::window);
		@SuppressWarnings("unchecked")
		final Table<Tables.Entry> table = ui.find(Table.class);
		final StatusBar status = ui.find(StatusBar.class);
		final Toolbar tools = ui.find(Toolbar.class);
		assertEquals(2000, table.getRowCount());
		assertEquals("No selection", status.getText("selection"));
		final float top = table.getOrigin().y() + table.getSize().y();
		final Vector2f name = new Vector2f(table.getOrigin().x() + 40, top - 6);
		ui.click(name);                                       // the header of the first column
		assertEquals(SortDirection.ASCENDING, table.getSortDirection());
		assertEquals("Sorted on column 0", status.getText("sort"));
		ui.click(new Vector2f(table.getOrigin().x() + 40, top - 50));
		assertEquals("1 selected", status.getText("selection"));
		ui.click(tools.getItemWidget("clear"));
		assertEquals("No selection", status.getText("selection"));
		assertTrue(table.getSelectedRows().isEmpty());
		assertTrue(tools.isToggled("zebra"));
		ui.click(tools.getItemWidget("zebra"));
		assertFalse(tools.isToggled("zebra"));
	}

	@Test
	void dragAndDrop() {
		final boolean animations = ThemeManager.isAnimations();
		ThemeManager.setAnimations(false);
		try {
			final HeadlessUi ui = HeadlessUi.show(DragAndDrop::window);
			@SuppressWarnings("unchecked")
			final ListView<String> todo = ui.find(ListView.class, list -> ((ListView<?>) list).getItems().contains("Write"));
			@SuppressWarnings("unchecked")
			final ListView<String> done = ui.find(ListView.class, list -> ((ListView<?>) list).getItems().contains("Plan"));
			// a task moves from a list to the other: the lists change their items, onMove tells the status
			ui.drag(WidgetInternals.rowClickPoint(todo, "Test"), WidgetInternals.rowClickPoint(done, "Plan"));
			assertEquals(List.of("Write", "Ship"), todo.getItems());
			assertEquals(2, done.getItemCount());
			assertTrue(done.getItems().contains("Test"));
			assertTrue(ui.find(Label.class, label -> label.getText().startsWith("Moved Test")) != null);
			// Ctrl held at the release copies it
			final Vector2f from = WidgetInternals.rowClickPoint(todo, "Write");
			final Vector2f to = WidgetInternals.rowClickPoint(done, "Plan");
			ui.pointerMove(from).pointerDown(from).pointerDrag(to).pointerUpWithCtrl(to);
			assertEquals(List.of("Write", "Ship"), todo.getItems());
			assertEquals(3, done.getItemCount());
			// the text of the note goes to the inbox
			final Label note = ui.find(Label.class, label -> label.getText().equals("Drag this note"));
			final Label inbox = ui.find(Label.class, label -> label.getText().equals("Drop text here"));
			final Vector2f inboxCenter = new Vector2f(inbox.getOrigin().x() + inbox.getSize().x() * 0.5f,
					inbox.getOrigin().y() + inbox.getSize().y() * 0.5f);
			ui.drag(new Vector2f(note.getOrigin().x() + note.getSize().x() * 0.5f,
					note.getOrigin().y() + note.getSize().y() * 0.5f), inboxCenter);
			assertEquals("Buy bread", inbox.getText());
			// files of the file manager reach the same target
			assertTrue(ui.dropFiles(inboxCenter, List.of(Path.of("/tmp/a"), Path.of("/tmp/b"))));
			assertEquals("2 files", inbox.getText());
		} finally {
			ThemeManager.setAnimations(animations);
		}
	}

	@Test
	void uploads(@TempDir final Path folder) throws IOException {
		final HeadlessUi ui = HeadlessUi.show(Uploads::window);
		final FileUpload upload = ui.find(FileUpload.class);
		final Label status = ui.find(Label.class, label -> "status".equals(label.getId()));
		final Path photo = Files.write(folder.resolve("photo.png"), new byte[10]);
		final Path notes = Files.write(folder.resolve("notes.txt"), new byte[10]);
		final Widget zone = (Widget) upload.findById(FileUpload.ZONE_ID);
		final Vector2f center = new Vector2f(zone.getOrigin().x() + zone.getSize().x() * 0.5f,
				zone.getOrigin().y() + zone.getSize().y() * 0.5f);
		ui.dropFiles(center, List.of(photo, notes));
		assertEquals(List.of(photo), upload.getFiles());
		assertEquals(FileUpload.Reason.TYPE, upload.getRejections().get(0).reason());
		assertEquals("1 file(s) refused: TYPE", status.getText());
		// a setter emits nothing
		upload.setFiles(List.of());
		assertEquals("1 file(s) refused: TYPE", status.getText());
	}

	@Test
	void floatingPanels() {
		final HeadlessUi ui = HeadlessUi.show(FloatingPanels::window);
		final Label state = ui.find(Label.class, label -> "state".equals(label.getId()));
		ui.click(ui.button("Show the panel"));
		assertEquals(1, ui.getWindow().getFloatingPanels().size());
		final FloatingPanel panel = ui.getWindow().getFloatingPanels().get(0);
		ui.click((Widget) panel.findById(FloatingPanel.MINIMISE_ID));
		assertTrue(panel.isMinimised());
		assertEquals("Minimised", state.getText());
		ui.click((Widget) panel.findById(FloatingPanel.CLOSE_ID));
		assertTrue(ui.getWindow().getFloatingPanels().isEmpty());
		assertEquals("The panel is closed", state.getText());
	}

	@Test
	void theSelectionOfAFilteredListFollowsItsItem() {
		final HeadlessUi ui = HeadlessUi.show(Lists::window);
		@SuppressWarnings("unchecked")
		final ListView<Lists.City> cities = ui.find(ListView.class);
		final TextField filter = ui.find(TextField.class);
		final Lists.City hamburg = Lists.CITIES.get(3);
		ui.select(cities, hamburg);
		assertEquals(3, cities.getSelectedIndex());
		// the filter takes Lyon out, above Hamburg: the row of Hamburg is the third now, and it is still the selected one
		ui.click(filter).type("r");
		assertEquals(List.of("Paris", "Berlin", "Hamburg", "Rome"), cities.getItems().stream().map(Lists.City::name).toList());
		assertEquals(2, cities.getSelectedIndex(), "the selection moved with its item");
		assertEquals(hamburg, cities.getSelectedItem());
		// a setter emits nothing: the status still reads what the click said
		ui.find(Label.class, label -> label.getText().equals("Hamburg is in Germany"));
		// an item the filter takes out is no longer selected
		ui.type("o");
		assertEquals(List.of("Rome"), cities.getItems().stream().map(Lists.City::name).toList());
		assertEquals(-1, cities.getSelectedIndex(), "Hamburg is not in the list: nothing is selected");
		ui.find(Label.class, label -> label.getText().equals("Select a city"));
	}

	@Test
	void dialogs() {
		final HeadlessUi ui = HeadlessUi.show(Dialogs::window);
		ui.click(ui.button("Delete"));
		assertEquals(1, ui.getWindow().getPopupCount());
		ui.checkLayout();
		ui.click(ui.find(Dialog.class).getPrimaryButton());
		assertEquals(0, ui.getWindow().getPopupCount());
		assertTrue(ui.getWindow().notifications().hasActiveToasts(), "the toast of the deletion");
		ui.click(ui.button("Rename"));
		// the field of the prompt: find looks in the pop-up on top first
		ui.find(TextField.class).setText("");
		ui.press("enter");
		assertEquals(1, ui.getWindow().getPopupCount(), "an empty name keeps the prompt open");
		ui.type("hill").press("enter");
		assertEquals(0, ui.getWindow().getPopupCount());
		ui.find(Label.class, label -> label.getText().equals("hill"));
		ui.click(ui.button("Settings"));
		ui.checkLayout();
		ui.press("escape");
		assertEquals(0, ui.getWindow().getPopupCount());
		ui.click(ui.button("Open"));
		ui.find(FileChooser.class);
		ui.press("escape");
		assertEquals(0, ui.getWindow().getPopupCount());
	}

	@Test
	void dialogPlacements() {
		final HeadlessUi ui = HeadlessUi.show(DialogPlacements::window);
		final float scale = Ewol.getUiScale();
		final float w = 640 * scale;
		final float h = 400 * scale;
		ui.click(ui.button("Bottom right"));
		final Dialog corner = ui.find(Dialog.class);
		ui.checkLayout();
		final TestAccess.Rectangle2f frame = TestAccess.frameOf(corner);
		assertEquals(w - 20 * scale, frame.right(), 1.5f, "20 px from the right edge");
		assertEquals(20 * scale, frame.bottom(), 1.5f, "20 px from the bottom edge");
		assertEquals(0.8f * h, frame.size().y(), 1.5f, "80 % of the height");
		ui.resize(800, 500);
		final TestAccess.Rectangle2f resized = TestAccess.frameOf(corner);
		assertEquals(800 * scale - 20 * scale, resized.right(), 1.5f, "the margin holds after a resize");
		assertEquals(0.8f * 500 * scale, resized.size().y(), 1.5f, "the percent follows the window");
		ui.press("escape");
		assertEquals(0, ui.getWindow().getPopupCount());
		ui.click(ui.button("Top bar"));
		final TestAccess.Rectangle2f bar = TestAccess.frameOf(ui.find(Dialog.class));
		assertEquals(500 * scale - 8 * scale, bar.top(), 1.5f, "8 px under the top edge");
		assertEquals(800 * scale - 16 * scale, bar.size().x(), 1.5f, "the full width less the margins");
		ui.press("escape");
		ui.click(ui.button("Centered"));
		final TestAccess.Rectangle2f centered = TestAccess.frameOf(ui.find(Dialog.class));
		assertEquals(centered.left(), 800 * scale - centered.right(), 1.5f, "centered");
		ui.press("escape");
	}

	@Test
	void enterPressesThePrimaryButtonOfADialogAndEscapeCancelsIt() {
		final HeadlessUi ui = HeadlessUi.show(Dialogs::window);
		ui.click(ui.button("Settings"));
		assertEquals(1, ui.getWindow().getPopupCount());
		assertFalse(ui.getWindow().notifications().hasActiveToasts(), "nothing was saved yet");
		// the focus is in the field of the form, as for a user who opens the dialog and presses Enter
		ui.press("enter");
		assertEquals(0, ui.getWindow().getPopupCount(), "Enter pressed Save, which closed the dialog");
		assertTrue(ui.getWindow().notifications().hasActiveToasts(), "Save ran: the toast of the guide's example");
		// Escape cancels: the action of Save does not run
		final HeadlessUi cancelled = HeadlessUi.show(Dialogs::window);
		cancelled.click(cancelled.button("Settings"));
		cancelled.press("escape");
		assertEquals(0, cancelled.getWindow().getPopupCount());
		assertFalse(cancelled.getWindow().notifications().hasActiveToasts(), "Escape saved nothing");
	}

	@Test
	void menus() {
		final HeadlessUi ui = HeadlessUi.show(Menus::window);
		ui.press("ctrl+s");
		ui.find(Label.class, label -> label.getText().equals("Saved"));
		ui.press("ctrl+e");
		ui.find(Label.class, label -> label.getText().equals("Exported"));
		ui.click(ui.button("File"));
		ui.selectMenuItem("New");
		ui.find(Label.class, label -> label.getText().equals("New"));
		ui.press("F5");
		ui.find(Label.class, label -> label.getText().equals("Refreshed"));
		ui.click(ui.button("More"));
		ui.selectMenuItem("Rename");
		ui.find(Label.class, label -> label.getText().equals("Rename"));
		assertTrue(ui.findAll(Menu.class).isEmpty(), "an item closes its menu");
	}

	@Test
	void theTitleAndTheSizeOfTheWindowFollowTheCode() {
		final HeadlessUi ui = HeadlessUi.show(WindowSettings::window);
		assertEquals("Report", ui.getWindow().getTitle());
		assertEquals("Report", Ewol.getContext().getTitle(), "the title of the system window");
		assertEquals(640, ui.getWindow().getSize().x(), 0.5f);
		assertEquals(400, ui.getWindow().getSize().y(), 0.5f);
		final TextField notes = ui.find(TextField.class);
		assertEquals(640 - 24, notes.getSize().x(), 2.0f, "the field takes the width of the window, less its padding");
		ui.click(ui.button("Save"));
		assertEquals("Report (saved)", ui.getWindow().getTitle());
		assertEquals("Report (saved)", Ewol.getContext().getTitle());
		ui.find(Label.class, label -> label.getText().equals("Saved"));
		// resized by the code: the window is laid out again, the field follows
		ui.click(ui.button("Wider"));
		assertEquals(new Vector2f(900, 500), Ewol.getContext().getSize());
		assertEquals(900, ui.getWindow().getSize().x(), 0.5f);
		assertEquals(500, ui.getWindow().getSize().y(), 0.5f);
		assertEquals(900 - 24, notes.getSize().x(), 2.0f, "the field follows the window");
		ui.checkLayout();
	}

	@Test
	void closingTheWindowAsksFirstWhenSomethingIsNotSaved() {
		final Closing application = new Closing();
		final HeadlessUi ui = HeadlessUi.show(application.window());
		final GaleContext gale = Gale.getContext();
		// the exit code tells whether exit was called: a sentinel first, exit(0) overwrites it
		gale.stop(99);
		application.onKillDemand(Ewol.getContext());
		assertEquals(1, ui.getWindow().getPopupCount(), "unsaved: the application asks");
		assertEquals(99, gale.getExitCode(), "and does not exit");
		ui.press("escape");
		assertEquals(0, ui.getWindow().getPopupCount());
		assertEquals(99, gale.getExitCode(), "Escape keeps the application open");
		application.onKillDemand(Ewol.getContext());
		ui.click(ui.find(Dialog.class).getPrimaryButton());
		assertEquals(0, gale.getExitCode(), "Quit exits");
		// saved: no question
		gale.stop(99);
		ui.click(ui.button("Save"));
		application.onKillDemand(Ewol.getContext());
		assertEquals(0, ui.getWindow().getPopupCount(), "saved: no dialog");
		assertEquals(0, gale.getExitCode(), "saved: it exits at once");
	}

	@Test
	void popovers() {
		final HeadlessUi ui = HeadlessUi.show(Popovers::window);
		final Button save = ui.find(Button.class);
		final TooltipManager tooltips = ui.getWindow().getTooltipManager();
		assertFalse(tooltips.isShown(), "no tooltip before the pointer rests on the button");
		ui.hover(save);
		assertTrue(tooltips.isPending(), "the delay of the tooltip runs");
		ui.waitFor(Duration.ofMillis((long) (TooltipManager.SHOW_DELAY_SECONDS * 1000) + 300));
		assertTrue(tooltips.isShown(), "the tooltip shows after its delay");
		assertSame(save, tooltips.getOwner());
		assertEquals("Save the map (Ctrl+S)", ((Label) tooltips.getFrame().getContent()).getText());
		// the popover of the trigger: its content shows while the pointer is over the trigger
		final PopoverTrigger help = ui.find(PopoverTrigger.class);
		assertTrue(ui.findAll(Label.class).stream().noneMatch(label -> label.getText().equals("The number the map is generated from.")));
		ui.hover(help);
		ui.waitFor(Duration.ofMillis((long) (help.getHoverDelaySeconds() * 1000) + 300));
		ui.find(Label.class, label -> label.getText().equals("The number the map is generated from."));
		ui.find(Label.class, label -> label.getText().equals("Seed"));
	}

	@Test
	void loading() {
		final HeadlessUi ui = HeadlessUi.show(Loading::window);
		ui.click(ui.button("Load"));
		@SuppressWarnings("unchecked")
		final ListView<String> items = ui.find(ListView.class);
		ui.waitUntil(() -> items.getItemCount() == 20, Duration.ofSeconds(10));
		assertTrue(ui.getWindow().notifications().hasActiveToasts(), "the toast of the end");
		ui.waitFor(Duration.ofMillis(1100));
		assertFalse(ui.find(Label.class, label -> label.getText().matches("\\d\\d:\\d\\d:\\d\\d")).getText().isEmpty());
	}

	@Test
	void theming() {
		final HeadlessUi ui = HeadlessUi.show(Theming::window);
		ui.click(ui.button("Dark"));
		assertEquals(Theme.DARK, ThemeManager.getBase().getName());
		ui.click(ui.button("Light"));
		assertEquals(Theme.LIGHT, ThemeManager.getBase().getName());
		assertEquals("Button.success", ui.button("Confirm").getStyleName());
	}

	@Test
	void themePack() {
		Uri.setApplication(ThemePack.class, "guide/");
		try {
			final HeadlessUi ui = HeadlessUi.show(ThemePack::window);
			ui.click(ui.button("Medieval"));
			assertEquals("medieval", ThemeManager.getBase().getName());
			assertTrue(ThemeManager.getBase().validate().isEmpty(), "the pack is clean");
			assertEquals("DATA", ThemeManager.getBase().getFolder().getGroup(), "its files are resources, not files on the disk");
			ui.click(ui.button("Light"));
			assertEquals(Theme.LIGHT, ThemeManager.getBase().getName());
		} finally {
			ThemeManager.set(Theme.LIGHT);
		}
	}

	@Test
	void motionSound() {
		final List<String> played = new ArrayList<>();
		ThemeManager.setSoundPlayer(sound -> played.add(sound.toString()));
		try {
			final HeadlessUi ui = HeadlessUi.show(MotionSound::window);
			ui.hover(ui.button("Chime"));
			assertEquals(1, played.size(), "the hover sound: " + played);
			ui.click(ui.button("Chime"));
			assertTrue(played.get(played.size() - 1).endsWith("click.wav"), "the click sound: " + played);
			ui.click(ui.button("OK"));
		} finally {
			ThemeManager.setSoundPlayer(null);
			ThemeManager.removeStyle("Button.chime");
		}
	}

	@Test
	void texts() {
		final HeadlessUi ui = HeadlessUi.show(Texts::window);
		ui.find(Label.class, label -> label.getText().equals("Bob <admin>") && !label.isMarkup());
	}

	@Test
	void pictures() {
		Uri.setApplication(Pictures.class, "guide/");
		final HeadlessUi ui = HeadlessUi.show(Pictures::window);
		final Image photo = ui.find(Image.class);
		assertEquals(160, photo.getSize().x(), 0.5f);
		assertEquals(2, ui.findAll(Image.class).size(), "the photo and the SVG");
		// really loaded: an image of the same files, at no size of its own, is as large as the files (the photo is 300 x 225)
		final Image whole = Image.create(photo.getSource());
		WidgetInternals.measure(whole);
		assertEquals(new Vector2f(300, 225), whole.getMeasuredMinSize(), "the pixels of photo.png");
		final Image logo = ui.findAll(Image.class).get(1);
		final Image logoWhole = Image.create(logo.getSource());
		WidgetInternals.measure(logoWhole);
		assertTrue(logoWhole.getMeasuredMinSize().x() > 0 && logoWhole.getMeasuredMinSize().y() > 0,
				"logo.svg has a size: " + logoWhole.getMeasuredMinSize());
		// and the test sees a missing file: it throws
		assertThrows(IllegalArgumentException.class, () -> Image.create(new Uri("DATA", "missing.png")), "a file that is not there");
	}

	@Test
	void translations() {
		Uri.setApplication(Translations.class, "guide/");
		ETranslate.addPath("guide", new Uri("TRANSLATE", "guide"));
		ETranslate.setLanguage("EN");
		HeadlessUi.start();
		final Window window = Translations.window();
		assertEquals("Translations", window.getTitle());
		final HeadlessUi ui = HeadlessUi.show(window);
		ui.button("Quit");                                  // throws when the button does not read the translation of guide.quit
		// getText() is what the code gave (the marker), getDisplayedText() what the user reads
		assertEquals(List.of("Hello", "3 files", "Quit"),
				ui.findAll(Label.class).stream().map(Label::getDisplayedText).toList().subList(0, 3));
		assertEquals("_T{guide.hello}", ui.findAll(Label.class).get(0).getText());
		final float englishWidth = ui.findAll(Label.class).get(0).getSize().x();
		// the language changes on the live window: the markers follow by themselves, the listeners write the rest
		ui.click(ui.button("Français"));
		assertEquals("FR", ETranslate.getLanguage());
		assertEquals("Traductions", window.getTitle());
		assertEquals(List.of("Bonjour", "3 fichiers", "Quitter"),
				ui.findAll(Label.class).stream().map(Label::getDisplayedText).toList().subList(0, 3));
		ui.button("Quitter");
		assertTrue(ui.findAll(Label.class).get(0).getSize().x() > englishWidth, "laid out again: Bonjour is wider than Hello");
		ui.checkLayout();
		// and back
		ui.click(ui.button("English"));
		assertEquals("Translations", window.getTitle());
		assertEquals(List.of("Hello", "3 files", "Quit"),
				ui.findAll(Label.class).stream().map(Label::getDisplayedText).toList().subList(0, 3));
	}

	@Test
	void customWidgets() {
		final HeadlessUi ui = HeadlessUi.show(CustomWidgets::window);
		final CustomWidgets.Gauge gauge = ui.find(CustomWidgets.Gauge.class);
		final List<Double> changes = new ArrayList<>();
		gauge.subscribe(CustomWidgets.Gauge.CHANGE, changes::add);
		gauge.value(0.1);
		assertEquals(List.of(), changes, "a setter never emits");
		ui.click(gauge);
		assertEquals(1, changes.size());
		assertEquals(0.5, gauge.getValue(), 0.02);
		ui.find(Label.class, label -> label.getText().equals("50 %"));
	}

	@Test
	void smallWidgets() {
		final HeadlessUi ui = HeadlessUi.show(SmallWidgets::window);
		final Badge unread = ui.findById(Badge.class, "unread");
		assertEquals("99+", unread.getText());
		final Label status = ui.findById(Label.class, "status");
		final Chip java = ui.find(Chip.class, chip -> "Java".equals(chip.getText()));
		ui.click(java);
		assertTrue(java.isChecked(), "a click selects a selectable chip");
		ui.press("delete");
		assertEquals("Java removed", status.getText());
		assertEquals(2, ui.findAll(Chip.class).size(), "the application took the chip out");
		final Rating rating = ui.findById(Rating.class, "rating");
		rating.requestFocus();
		ui.frame();
		ui.press("right");
		assertEquals(0.5, rating.getValue(), "half stars: a key moves by half a star");
		ui.find(Label.class, label -> label.getText().equals("Score: 0.5"));
		rating.setValue(4);                                  // a setter never emits
		ui.find(Label.class, label -> label.getText().equals("Score: 0.5"));
		ui.click(ui.button("Inbox"));                        // the badge over the button lets the click through
		assertFalse(unread.isVisible(), "hidden at zero");
		assertTrue(ui.findById(Spinner.class, "busy").getText().startsWith("Loading"));
		ui.checkLayout();
	}

	@Test
	void progressAndDials() {
		final HeadlessUi ui = HeadlessUi.show(ProgressAndDials::window);
		final AngleSlider dial = ui.findById(AngleSlider.class, "dial");
		final Label heading = ui.findById(Label.class, "heading");
		dial.requestFocus();
		ui.frame();
		ui.press("right");
		assertEquals(15.0, dial.getValue(), 1e-6, "an arrow moves by the step");
		assertEquals("Heading: 15°", heading.getText());
		dial.setValue(90);                                   // a setter never emits
		assertEquals("Heading: 15°", heading.getText());
		final ProgressBar download = ui.findById(ProgressBar.class, "download");
		assertEquals("25%", download.getLabelText());
		assertTrue(ui.findById(ProgressBar.class, "waiting").isIndeterminate());
		assertEquals("40%", ui.findById(ProgressCircle.class, "level").getLabelText());
		final Timer countdown = ui.findById(Timer.class, "countdown");
		assertEquals("01:30", countdown.getText());
		assertEquals("00:00.0", ui.findById(Timer.class, "stopwatch").getText());
		ui.checkLayout();
	}

	@Test
	void radialChoices() {
		final HeadlessUi ui = HeadlessUi.show(RadialChoices::window);
		final Label status = ui.findById(Label.class, "status");
		ui.click(ui.findById(Button.class, "open"));
		final RadialMenu ring = ui.find(RadialMenu.class);
		assertTrue(ring.isShowing());
		ui.press("3");                                       // Spells opens its ring in place
		assertEquals(1, ring.getLevel());
		assertEquals("Nothing chosen", status.getText(), "opening a sub-ring is no choice");
		ui.press("2");
		assertEquals("Chose Ice", status.getText());
		assertFalse(ring.isShowing());
		ui.click(ui.findById(Button.class, "open"));
		ui.press("4");                                       // Drop is disabled
		assertTrue(ring.isShowing());
		ui.press("escape");
		assertEquals("Cancelled", status.getText());
		ui.checkLayout();
	}

	@Test
	void formatting() {
		ETranslate.setLanguage("EN");
		try {
			final HeadlessUi ui = HeadlessUi.show(Formatting::window);
			assertEquals("1.5 MB / 1.5 MiB", ui.findById(Label.class, "size").getText());
			assertEquals("1 h 05 min / 2:05:09 / 3 days", ui.findById(Label.class, "elapsed").getText().replace(' ', ' '));
			assertEquals("red, green, and blue", ui.findById(Label.class, "items").getText());
			assertEquals("3 minutes ago", ui.findById(RelativeTimeLabel.class, "sent").getText());
			ETranslate.setLanguage("FR");
			ui.frame();
			assertEquals("1,5 Mo / 1,5 Mio", ui.findById(Label.class, "size").getText());
			assertEquals("red, green et blue", ui.findById(Label.class, "items").getText());
			assertEquals("il y a 3 minutes", ui.findById(RelativeTimeLabel.class, "sent").getText());
			ui.checkLayout();
		} finally {
			ETranslate.setLanguage(null);
		}
	}

	@Test
	void focusScopes() {
		final HeadlessUi ui = HeadlessUi.show(FocusScopes::window);
		final Switch trap = ui.findById(Switch.class, "trap");
		final TextField before = ui.findById(TextField.class, "before");
		final TextField email = ui.findById(TextField.class, "email");
		before.requestFocus();
		ui.click(trap);
		assertSame(email, ui.getFocusedWidget(), "the focus went to the field chosen");
		ui.press("tab");
		ui.press("tab");
		assertSame(ui.findById(TextField.class, "name"), ui.getFocusedWidget(), "Tab goes round in the form");
		ui.checkLayout();
	}

	@Test
	void navigation() {
		final HeadlessUi ui = HeadlessUi.show(Navigation::window);
		final Sidebar sidebar = ui.findById(Sidebar.class, "sidebar");
		final Label page = ui.findById(Label.class, "page");
		assertEquals("home", sidebar.getActive(), "setActive emitted nothing");
		assertEquals("Home", page.getText());
		ui.click(ui.find(SidebarItem.class, item -> "Projects".equals(item.getLabel())).getRow());   // unfolds the folder
		ui.click(ui.find(SidebarItem.class, item -> "Ewol".equals(item.getLabel())).getRow());
		assertEquals("ewol", page.getText(), "a click chooses an item");
		assertEquals("ewol", sidebar.getActive());
		ui.click(ui.findById(Button.class, "trigger"));
		assertTrue(sidebar.isCollapsed(), "the trigger folds the sidebar to a rail");
		ui.press("ctrl+b");
		assertFalse(sidebar.isCollapsed(), "Ctrl+B toggles it");
		final HeadlessUi drawerUi = HeadlessUi.show(Navigation::drawerWindow);
		final Drawer drawer = drawerUi.findById(Drawer.class, "drawer");
		assertFalse(drawer.isOpen());
		drawerUi.click(drawerUi.findById(Button.class, "filters"));
		assertTrue(drawer.isOpen(), "the hamburger opens it");
		drawerUi.press("escape");
		assertFalse(drawer.isOpen(), "Escape closes it");
		drawerUi.checkLayout();
	}

	@Test
	void multiChoice() {
		final HeadlessUi ui = HeadlessUi.show(MultiChoice::window);
		final MultiSelect<String> skills = ui.findById(MultiSelect.class, "skills");
		final Label status = ui.findById(Label.class, "status");
		assertEquals(List.of("java"), skills.getChosen());
		assertEquals("Nothing chosen", status.getText(), "a setter never emits");
		ui.toggle(skills, "rust");
		ui.toggle(skills, "sql");
		assertEquals("java, rust, sql", status.getText());
		ui.toggle(skills, "nosql");
		assertEquals(List.of("java", "rust", "sql"), skills.getChosen(), "three at most");
		skills.closeList();
		ui.frame();
		skills.requestFocus();
		ui.frame();
		ui.press("backspace");
		assertEquals("java, rust", status.getText());
		ui.checkLayout();
	}

	@Test
	void tagLabels() {
		final HeadlessUi ui = HeadlessUi.show(TagLabels::window);
		final TagsInput labels = ui.findById(TagsInput.class, "labels");
		final Label status = ui.findById(Label.class, "status");
		final Label refused = ui.findById(Label.class, "refused");
		assertEquals(List.of("bug"), labels.getTags());
		assertEquals("No label", status.getText(), "a setter never emits");
		labels.requestFocus();
		ui.frame();
		ui.type("ui,docs,");
		assertEquals("bug, ui, docs", status.getText());
		ui.type("UI");
		ui.press("enter");
		assertTrue(refused.getText().contains("UI"), "a duplicate is told");
		ui.type("x");
		ui.press("escape");
		ui.press("escape");
		ui.type("a very long label indeed");
		ui.press("enter");
		assertEquals("16 characters at most", refused.getText());
		ui.checkLayout();
	}

	@Test
	void timelineHistory() {
		final HeadlessUi ui = HeadlessUi.show(TimelineHistory::window);
		final Timeline history = ui.findById(Timeline.class, "history");
		final Label status = ui.findById(Label.class, "status");
		assertEquals(3, history.getItemCount());
		assertEquals("Delivery", history.getPending());
		assertEquals(TimelineTone.DANGER, history.getItem(2).getTone());
		assertEquals("Choose an event", status.getText());
		final Label packed = ui.find(Label.class, (final Label label) -> "Packed".equals(label.getText()));
		ui.click(new Vector2f(packed.getOrigin().x() + packed.getSize().x() / 2.0f, packed.getOrigin().y() + packed.getSize().y() / 2.0f));
		assertEquals("Event 2", status.getText());
		history.requestFocus();
		ui.frame();
		ui.press("end");
		ui.press("enter");
		assertEquals("Event 3", status.getText(), "the pending item is not one of the events");
		ui.checkLayout();
	}

	@Test
	void onboardingTour() {
		final HeadlessUi ui = HeadlessUi.show(OnboardingTour::window);
		final Label status = ui.findById(Label.class, "status");
		assertEquals("Not started", status.getText());
		ui.click(ui.findById(Button.class, "start"));
		ui.frame();
		ui.press("right");
		assertEquals("Step 2", status.getText());
		ui.press("right");
		ui.frame();
		assertEquals("Step 3", status.getText());
		ui.click(ui.findById(Button.class, "ewol-tour-next"));
		ui.frame();
		assertEquals("Finished", status.getText());
		ui.click(ui.findById(Button.class, "start"));
		ui.frame();
		ui.press("escape");
		assertEquals("Left at step 1", status.getText());
		ui.checkLayout();
	}

	@Test
	void dates() {
		final HeadlessUi ui = HeadlessUi.show(Dates::window);
		final Label status = ui.findById(Label.class, "status");
		final Calendar planning = ui.findById(Calendar.class, "planning");
		assertEquals(LocalDate.of(2026, 12, 8), planning.getDate());
		ui.click(planning.getDayWidget(LocalDate.of(2026, 12, 9)));
		assertEquals("Planning 2026-12-09", status.getText());
		ui.click(planning.getDayWidget(LocalDate.of(2026, 12, 12)));          // a Saturday: forbidden
		assertEquals("Planning 2026-12-09", status.getText());
		planning.setDate(LocalDate.of(2026, 12, 10));                         // a setter never emits
		assertEquals("Planning 2026-12-09", status.getText());
		final Calendar stay = ui.findById(Calendar.class, "stay");
		ui.click(stay.getDayWidget(LocalDate.of(2026, 12, 14)));
		ui.click(stay.getDayWidget(LocalDate.of(2026, 12, 18)));
		assertEquals("Stay 2026-12-14 to 2026-12-18", status.getText());
		final DateInput arrival = ui.findById(DateInput.class, "arrival");
		ui.click(arrival);
		ui.type("12122026");
		assertEquals("Arrival 2026-12-12", status.getText());
		final DatePicker birthday = ui.findById(DatePicker.class, "birthday");
		birthday.open();
		final Calendar popover = ui.find(Calendar.class, calendar -> calendar != planning && calendar != stay);
		popover.showMonth(YearMonth.of(2026, 11));
		ui.frame();
		ui.click(popover.getDayWidget(LocalDate.of(2026, 11, 20)));
		assertEquals("Birthday 2026-11-20", status.getText());
		assertFalse(birthday.isOpen());
		ui.checkLayout();
	}

	@Test
	void groupedWidgets() {
		final HeadlessUi ui = HeadlessUi.show(GroupedWidgets::window);
		final Label status = ui.findById(Label.class, "status");
		final AvatarGroup team = ui.findById(AvatarGroup.class, "team");
		assertEquals("+1", team.getMoreAvatar().getInitials());
		assertEquals("AL", ui.findById(Avatar.class, "ada").getInitials());
		final ButtonGroup view = ui.findById(ButtonGroup.class, "view");
		assertEquals(1, view.getSelectedIndex());
		ui.click(view.getButton(2));
		assertEquals(2, view.getSelectedIndex());
		ui.find(Label.class, label -> label.getText().equals("View 2"));
		view.setSelectedIndex(0);                                 // a setter never emits
		ui.find(Label.class, label -> label.getText().equals("View 2"));
		final ButtonGroup style = ui.findById(ButtonGroup.class, "style");
		ui.click(style.getButton(0));
		ui.click(style.getButton(1));
		assertEquals(2, style.getSelectedIndices().size());
		final PinInput code = ui.findById(PinInput.class, "code");
		ui.click(code);
		ui.type("1234");
		assertEquals("1234", code.getValue());
		assertEquals("Code 1234", status.getText());
		final NumberField weight = ui.findById(NumberField.class, "weight");
		ui.click(weight);
		assertTrue(weight.isEntryFocused());
		final SkeletonLoader card = ui.findById(SkeletonLoader.class, "card");
		assertFalse(card.isReady());
		ui.click(ui.button("Loaded"));
		assertTrue(card.isReady());
		ui.find(Label.class, label -> label.getText().startsWith("Ada Lovelace, "));
		ui.checkLayout();
	}

	@Test
	void charts() {
		final HeadlessUi ui = HeadlessUi.show(Charts::window);
		final Label status = ui.findById(Label.class, "status");
		final Chart bars = ui.findById(Chart.class, "bars");
		ui.click(ui.findById(ButtonGroup.class, "layout").getButton(1));
		assertTrue(bars.isStacked());
		ui.pointerMove(bars.getPointPosition(2));
		assertEquals(2, bars.getPoint());
		assertEquals(List.of("North: 9", "South: -4", "Target: 18"), bars.getCrosshairValues());
		ui.pointerDown(bars.getPointPosition(3));
		ui.pointerUp(bars.getPointPosition(3));
		assertEquals("Month Apr", status.getText());
		ui.pointerDown(bars.getLegendItemPosition(1));
		ui.pointerUp(bars.getLegendItemPosition(1));
		assertEquals("South hidden", status.getText());
		final Chart speed = ui.findById(Chart.class, "speed");
		ui.pointerMove(speed.getPointPosition(4));
		assertEquals("Point 4", status.getText());
		assertEquals(List.of("Speed: 38 km/h"), speed.getCrosshairValues());
		ui.checkLayout();
	}

	@Test
	void media() {
		final HeadlessUi ui = HeadlessUi.show(Media::window);
		final Label status = ui.findById(Label.class, "status");
		final ImageCropper cropper = ui.findById(ImageCropper.class, "cropper");
		final SignaturePad pad = ui.findById(SignaturePad.class, "pad");
		assertEquals(new Rectangle(0, 0, 400, 240), cropper.getCrop());
		ui.click(ui.findById(ButtonGroup.class, "ratio").getButton(1));
		assertEquals(1.0, cropper.getAspectRatio(), 1e-9);
		assertEquals(240, cropper.getCrop().width);
		ui.click(ui.findById(Button.class, "rotate"));
		assertEquals(240, cropper.getImage().getWidth());
		assertEquals(400, cropper.getImage().getHeight());
		ui.click(ui.findById(Button.class, "export"));
		assertEquals("Nothing signed", status.getText());
		final Vector2f from = new Vector2f(pad.getOrigin().x() + 60, pad.getOrigin().y() + 60);
		ui.pointerDown(from);
		ui.pointerDrag(new Vector2f(from.x() + 40, from.y() + 20));
		ui.pointerDrag(new Vector2f(from.x() + 90, from.y() - 10));
		ui.pointerUp(new Vector2f(from.x() + 90, from.y() - 10));
		assertEquals("Stroke of 3 points", status.getText());
		assertFalse(pad.isEmpty());
		ui.click(ui.findById(Button.class, "export"));
		assertTrue(status.getText().startsWith("Signature "));
		ui.click(ui.findById(Button.class, "undo"));
		assertTrue(pad.isEmpty());
		ui.checkLayout();
	}

	@Test
	void qrCodes() {
		final HeadlessUi ui = HeadlessUi.show(QrCodes::window);
		final QrCode code = ui.findById(QrCode.class, "code");
		final Label info = ui.findById(Label.class, "info");
		assertEquals("Version 4, 33 x 33, level HIGH", info.getText(), "the level raised while the data fits");
		assertTrue(code.getSize().x() > 33 * 3, "the code grows with the room");
		final TextField text = ui.findById(TextField.class, "text");
		ui.clear(text);
		ui.type("HELLO");
		assertEquals("HELLO", code.getText());
		assertEquals("Version 1, 21 x 21, level HIGH", info.getText());
		code.setText("x".repeat(1700));
		assertNull(code.getMatrix(), "more than version 40 holds at level QUARTILE");
		assertEquals("Too long", QrCodes.describe(code.getMatrix()));
		ui.frame();
		ui.checkLayout();
	}

	@Test
	void themedWidget() {
		try {
			final HeadlessUi ui = HeadlessUi.show(ThemedWidget::window);
			final ThemedWidget.Swatch swatch = ui.find(ThemedWidget.Swatch.class);
			assertEquals("Swatch", swatch.getStyle().getName());
			final Color base = swatch.getSwatchColor();
			assertEquals(ThemeManager.color("primary", null), base);
			ui.hover(swatch);
			assertTrue(swatch.isHovered());
			final Color hovered = swatch.getSwatchColor();
			assertFalse(base.equals(hovered), "the hover color of the style");
			ui.hover(ui.find(Label.class));
			assertEquals(base, swatch.getSwatchColor());
			// another theme: the same style, resolved against its palette
			ThemeManager.set("dark");
			assertEquals(ThemeManager.color("primary", null), swatch.getSwatchColor());
		} finally {
			ThemeManager.removeStyle("Swatch");
			ThemeManager.set("light");
		}
	}
}
