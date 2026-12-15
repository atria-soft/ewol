package sample.atriasoft.ewol;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import org.atriasoft.etranslate.Formats;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.CellEditor;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.SortDirection;
import org.atriasoft.ewol.widget.StatusBar;
import org.atriasoft.ewol.widget.Table;
import org.atriasoft.ewol.widget.TableColumn;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Toolbar;
import org.atriasoft.ewol.widget.Widget;

/**
 * The editor: a {@link Toolbar} whose width a slider changes (what does not fit goes to the {@code >>} menu), a
 * {@link Table} of 10,000 generated files (sort, resize, select, activate) and a {@link StatusBar} that tells the
 * selection and the sort.
 */
final class ShowcaseEditorPage extends ShowcasePage {
	private static final int ROWS = 10_000;
	private static final String[] TYPES = { "text", "image", "audio", "archive", "code" };
	private static final String[] EXTENSIONS = { "txt", "png", "ogg", "zip", "java" };

	/** A generated file: a name, the number of its kind, a size and the time of its last change. */
	record Entry(String name, int kind, long size, Instant modified) {}

	private final List<Entry> all = generate();
	/** The widgets are made again by each {@link #fill}: a page is built anew each time it is shown. */
	private StatusBar status;
	private Table<Entry> table;
	private int created = 0;

	private static List<Entry> generate() {
		final Random random = new Random(42);
		final Instant now = Instant.now();
		final List<Entry> list = new ArrayList<>(ROWS);
		for (int iii = 0; iii < ROWS; iii++) {
			final int kind = random.nextInt(TYPES.length);
			final long size = (long) Math.pow(10.0, 2.0 + random.nextDouble() * 6.5);
			final long age = (long) Math.pow(10.0, 2.0 + random.nextDouble() * 7.2);
			list.add(new Entry(String.format("%s-%05d.%s", TYPES[kind], random.nextInt(100_000), EXTENSIONS[kind]), kind, size,
					now.minusSeconds(age)));
		}
		return list;
	}

	@Override
	void fill(final List<Widget> sections) {
		this.status = StatusBar.create();
		this.table = Table.<Entry>create().multiSelect(true).rows(this.all).stretch().height(260)
				.column(TableColumn.<Entry>of(tr("showcase.editor.col.name"), Entry::name).width(190)
						.comparator(Comparator.comparing(Entry::name)))
				.column(TableColumn.<Entry>of(tr("showcase.editor.col.type"), entry -> tr("showcase.editor.type." + TYPES[entry.kind()]))
						.width(100).comparator(Comparator.comparingInt(Entry::kind)))
				.column(TableColumn.<Entry>of(tr("showcase.editor.col.size"), entry -> Formats.bytes(entry.size()))
						.width(100).align(Alignment.RIGHT).comparator(Comparator.comparingLong(Entry::size)))
				.column(TableColumn.<Entry>of(tr("showcase.editor.col.modified"), entry -> Formats.relative(entry.modified()))
						.flex().comparator(Comparator.comparing(Entry::modified).reversed()));
		this.table.onSelectionChange(rows -> updateSelection())
				.onSortChange(change -> updateSort())
				.onActivate(entry -> info(tr("showcase.editor.opened"), entry.name()));
		this.table.shortcut("ctrl+n", this::create).shortcut("delete", this::remove);
		this.status.flexSection("selection", "").rightSection("rows", "").rightSection("sort", "");
		updateSelection();
		updateSort();

		final Toolbar tools = Toolbar.horizontal().align(Alignment.LEFT)
				.button("new", "add", tr("showcase.editor.new"), "ctrl+n", this::create)
				.button("open", "folder-open", tr("showcase.editor.open"), "ctrl+o", () -> info(tr("showcase.editor.open"), ""))
				.button("save", "save", tr("showcase.editor.save"), "ctrl+s", () -> info(tr("showcase.editor.save"), ""))
				.separator()
				.button("delete", "delete", tr("showcase.editor.delete"), "delete", this::remove)
				.button("clear", "cancel", tr("showcase.editor.clear"), () -> {
					this.table.clearSelection();
					updateSelection();
				})
				.separator()
				.toggle("zebra", "view-sidebar", tr("showcase.editor.zebra"), null, true, this.table::setZebra)
				.toggle("hover", "eye", tr("showcase.editor.hover"), null, true, this.table::setHover)
				.spacer()
				.widget(TextField.create().placeholder(tr("showcase.editor.filter")).minWidth(140)
						.onChange(text -> filter(text)));
		tools.width(900);
		final Label widthText = Label.muted(tr("showcase.editor.width", 900));
		final Slider width = Slider.create().range(160, 900).step(10).value(900).minWidth(240).onChange(value -> {
			tools.width(value.floatValue());
			widthText.setText(tr("showcase.editor.width", value.intValue()));
		});
		sections.add(section(tr("showcase.editor.title"), row(Label.create(tr("showcase.editor.narrow")), width, widthText),
				tools, this.table, this.status.stretch(), Label.muted(tr("showcase.editor.note", Formats.number(ROWS)))));
		fillEditable(sections);
	}

	/** A row of the editable table: written by the editors of its cells. */
	private static final class Item {
		private String name;
		private double quantity;
		private String kind;
		private boolean done;

		Item(final String name, final double quantity, final String kind, final boolean done) {
			this.name = name;
			this.quantity = quantity;
			this.kind = kind;
			this.done = done;
		}
	}

	/** The section of the editable table: a text, a number, a choice and a check mark, and the log of what the user edited. */
	private void fillEditable(final List<Widget> sections) {
		final List<Item> items = new ArrayList<>(List.of(new Item("Apple", 12, "fruit", false), new Item("Hammer", 2, "tool", true),
				new Item("Atlas", 1, "book", false), new Item("Pear", 7, "fruit", true), new Item("Saw", 1, "tool", false)));
		final List<String> kinds = List.of("fruit", "tool", "book");
		final Label log = Label.muted(tr("showcase.editor.edit.none"));
		final List<String> lines = new ArrayList<>();
		final Table<Item> editable = Table.<Item>create().editable(true).rows(items).stretch().height(170)
				.column(TableColumn.<Item>of(tr("showcase.editor.edit.col.name"), item -> item.name).width(180)
						.comparator(Comparator.comparing((final Item item) -> item.name))
						.editor(CellEditor.<Item>text((item, text) -> item.name = text)
								.validate(text -> text.isBlank() ? tr("showcase.editor.edit.blank") : null)))
				.column(TableColumn.<Item>of(tr("showcase.editor.edit.col.qty"), item -> String.valueOf((int) item.quantity)).width(100)
						.align(Alignment.RIGHT).comparator(Comparator.comparingDouble((final Item item) -> item.quantity))
						.editor(CellEditor.<Item>number(item -> item.quantity, (item, value) -> item.quantity = value).range(0, 999).decimals(0)))
				.column(TableColumn.<Item>of(tr("showcase.editor.edit.col.kind"), item -> tr("showcase.editor.edit.kind." + item.kind))
						.width(120)
						.editor(CellEditor.<Item, String>choice(kinds, item -> item.kind, kind -> tr("showcase.editor.edit.kind." + kind),
								(item, kind) -> item.kind = kind)))
				.column(TableColumn.<Item>of(tr("showcase.editor.edit.col.done"), item -> item.done ? "1" : "0").width(70)
						.editor(CellEditor.<Item>bool(item -> item.done, (item, value) -> item.done = value)));
		editable.onCellEdit(edit -> {
			lines.add(0, tr("showcase.editor.edit.log", edit.column(), edit.oldText(), edit.newText()));
			while (lines.size() > 4) {
				lines.remove(lines.size() - 1);
			}
			log.setText(String.join("\n", lines));
		});
		sections.add(section(tr("showcase.editor.edit.title"), Label.muted(tr("showcase.editor.edit.help")), editable, log));
	}

	private void filter(final String text) {
		final String needle = text.strip().toLowerCase(Locale.ROOT);
		final List<Entry> shown = needle.isEmpty() ? this.all
				: this.all.stream().filter(entry -> entry.name().contains(needle)).toList();
		this.table.setRows(shown);
		updateSelection();
	}

	private void create() {
		this.created++;
		final Entry entry = new Entry(String.format("new-%03d.txt", this.created), 0, 0L, Instant.now());
		this.all.add(0, entry);
		this.table.addRow(entry);
		this.table.setSelectedRows(List.of(entry));
		this.table.scrollToRow(entry);
		updateSelection();
	}

	private void remove() {
		final List<Entry> chosen = new ArrayList<>(this.table.getSelectedRows());
		for (final Entry entry : chosen) {
			this.all.remove(entry);
			this.table.removeRow(entry);
		}
		updateSelection();
	}

	private void updateSelection() {
		this.status.setText("selection", tr("showcase.editor.status.selected", this.table.getSelectedRows().size()));
		this.status.setText("rows", tr("showcase.editor.status.rows", Formats.number(this.table.getRowCount())));
	}

	private void updateSort() {
		if (this.table.getSortDirection() == SortDirection.NONE) {
			this.status.setText("sort", tr("showcase.editor.status.unsorted"));
			return;
		}
		final String[] names = { "name", "type", "size", "modified" };
		final String direction = this.table.getSortDirection() == SortDirection.ASCENDING ? "up" : "down";
		this.status.setText("sort", tr("showcase.editor.status.sorted", tr("showcase.editor.col." + names[this.table.getSortColumn()]),
				tr("showcase.editor.dir." + direction)));
	}
}
