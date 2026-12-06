package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.menu.Menu;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;

/**
 * The path that leads to the place the user is in: Home / Projects / Atlas / Reports. Each item but the last one is a
 * link that goes back to it.
 *
 * <pre>{@code
 * final Breadcrumb path = Breadcrumb.create()
 *         .onSelect(index -> open(index));
 * path.setItems(List.of(Breadcrumb.Item.of("Home", "home"), Breadcrumb.Item.of("Projects"), Breadcrumb.Item.of("Atlas")));
 * }</pre>
 *
 * <p>The last item is the place of the user: it is not a link. The items are separated by the separator of the theme
 * (the {@code separator-text} key of the {@code Breadcrumb} style: {@code "chevron"} draws a chevron, any other text, such
 * as {@code "/"}, is drawn as it is). When the items do not fit in the width, the middle ones go behind a "..." button
 * that opens a menu of them: the first item, the button and as many of the last items as fit stay (the last one
 * always). The widget can be narrower than its items for that reason.</p>
 *
 * <p>Keyboard: the links and the button are tab stops; Left and Right go to the one before and after, Home and End to
 * the first and the last; Enter and Space follow a link.</p>
 *
 * <p>Event (the user's action only, {@link #setItems(List)} never emits): {@link #SELECT} ({@link #onSelect}), the
 * index of the item chosen, a link or an item of the menu. Its look: the styles {@code Breadcrumb} (the line and the
 * {@code separator-text}), {@code Breadcrumb.item} (a link: a button style, and the {@code gap} between its icon and
 * its text), {@code Breadcrumb.current} (the last item) and
 * {@code Breadcrumb.separator} (the text of a separator that is a text).</p>
 */
public final class Breadcrumb extends CompoundWidget {
	/** The user chose an item (a link, an item of the menu of the hidden ones; never a setter): its index. */
	public static final WidgetEvent<Integer> SELECT = WidgetEvent.of(Breadcrumb.class, "SELECT");
	/** The style of a link. */
	public static final String ITEM_STYLE = "Breadcrumb.item";
	/** The style of the last item, the place of the user. */
	public static final String CURRENT_STYLE = "Breadcrumb.current";
	/** The style of a separator that is a text. */
	public static final String SEPARATOR_STYLE = "Breadcrumb.separator";
	/** The value of the {@code separator} key that draws a chevron. */
	private static final String CHEVRON = "chevron";
	/** The key of the style {@code Breadcrumb} that says what separates the items. */
	private static final String SEPARATOR_KEY = "separator-text";
	private static final float DEFAULT_GAP = 6.0f;

	/**
	 * An item of a breadcrumb.
	 * @param label the text: a plain text or a {@code _T{key}}
	 * @param icon the icon before the text, null for none
	 * @param value an object of the application that goes with the item, null for none
	 */
	public record Item(String label, String icon, Object value) {
		/**
		 * An item with a text.
		 * @param label the text
		 * @return the item
		 */
		public static Item of(final String label) {
			return new Item(label, null, null);
		}

		/**
		 * An item with an icon and a text.
		 * @param label the text
		 * @param icon the icon before the text
		 * @return the item
		 */
		public static Item of(final String label, final String icon) {
			return new Item(label, icon, null);
		}

		/**
		 * An item with a text and an object of the application.
		 * @param label the text
		 * @param value the object
		 * @return the item
		 */
		public static Item withValue(final String label, final Object value) {
			return new Item(label, null, value);
		}
	}

	private final List<Item> items = new ArrayList<>();
	private final List<Button> buttons = new ArrayList<>();
	private final Button more = new Button();
	private final BreadcrumbRow row;

	/**
	 * An empty breadcrumb: give it its items with {@link #setItems(List)}.
	 */
	public Breadcrumb() {
		this.more.setText("…");
		this.more.setStyleName(ITEM_STYLE);
		this.more.setTooltip("_T{ewol.breadcrumb.more}");
		this.more.onClick(this::showHidden);
		this.row = new BreadcrumbRow(this.more, makeSeparator());
		setPart(this.row);
		this.propertyStretch = true;
	}

	/**
	 * Create an empty breadcrumb.
	 * @return a new Breadcrumb
	 */
	public static Breadcrumb create() {
		return new Breadcrumb();
	}

	// ========================================================================
	// Items
	// ========================================================================

	/**
	 * Give the items, the first one the root and the last one the place of the user. No event.
	 * @param newItems the items
	 */
	public void setItems(final List<Item> newItems) {
		this.items.clear();
		if (newItems != null) {
			this.items.addAll(newItems);
		}
		rebuild();
	}

	/**
	 * Give the items, the first one the root and the last one the place of the user. No event.
	 * @param newItems the items
	 * @return this breadcrumb for chaining
	 */
	public Breadcrumb items(final List<Item> newItems) {
		setItems(newItems);
		return this;
	}

	/** @return a copy of the items */
	public List<Item> getItems() {
		return List.copyOf(this.items);
	}

	/** @return the number of items that are behind the "..." button as of the last layout (0 when they all show) */
	public int getCollapsedCount() {
		return this.row.getHiddenTo() - this.row.getHiddenFrom();
	}

	@Override
	protected void onThemeOrTextsChange() {
		// the separators and the gaps follow the theme: a chevron, a slash
		rebuild();
	}

	/** The widgets of the line, built again from the items (the separators too, the one before "…" included). */
	private void rebuild() {
		this.buttons.clear();
		final List<Widget> separators = new ArrayList<>();
		final int last = this.items.size() - 1;
		for (int iii = 0; iii <= last; iii++) {
			final Item item = this.items.get(iii);
			final Button button = makeButton(item, iii == last);
			final int index = iii;
			if (iii != last) {
				button.onClick(() -> emit(SELECT, index));
			}
			this.buttons.add(button);
			separators.add(makeSeparator());
		}
		this.row.setParts(this.buttons, separators, makeSeparator());
		requestLayout();
	}

	private static Button makeButton(final Item item, final boolean current) {
		final String label = item.label() == null ? "" : item.label();
		final Button button;
		if (item.icon() == null) {
			button = Button.create(label);
		} else {
			final Row line = Row.create().gap(ThemeManager.style(ITEM_STYLE).number("gap", StyleState.NORMAL, DEFAULT_GAP));
			line.add(Icon.create(item.icon()).secondaryTint(Color.NONE), Label.create(label));
			button = new Button();
			button.setContent(line);
		}
		if (current) {
			button.setStyleName(CURRENT_STYLE);
			button.setFocusable(false);
			button.setTabStop(false);
		} else {
			button.setStyleName(ITEM_STYLE);
		}
		return button;
	}

	/** A separator of the theme: a chevron, or the text of the {@code separator-text} key. */
	private Widget makeSeparator() {
		final String text = getStyle().text(SEPARATOR_KEY, StyleState.NORMAL, CHEVRON);
		if (CHEVRON.equals(text)) {
			return Icon.create("chevron-right").secondaryTint(Color.NONE);
		}
		final Label label = Label.create(text);
		label.setStyleName(SEPARATOR_STYLE);
		return label;
	}

	/** The menu of the items that the "..." button hides. */
	private void showHidden() {
		final int from = this.row.getHiddenFrom();
		final int to = this.row.getHiddenTo();
		if (to <= from) {
			return;
		}
		final Menu menu = Menu.create();
		for (int iii = from; iii < to; iii++) {
			final int index = iii;
			final Item item = this.items.get(iii);
			menu.item(item.label() == null ? "" : item.label(), item.icon(), () -> emit(SELECT, index));
		}
		menu.anchorBelow(this.more).show();
	}

	// ========================================================================
	// Keyboard
	// ========================================================================

	/** The widgets the keys reach, from left to right: the links that show and the "..." button. */
	private List<Widget> reachable() {
		final List<Widget> out = new ArrayList<>();
		final int last = this.buttons.size() - 1;
		for (int iii = 0; iii < last; iii++) {
			final Button button = this.buttons.get(iii);
			if (button.isVisible()) {
				out.add(button);
			}
			if (iii == 0 && this.more.isVisible()) {
				out.add(this.more);
			}
		}
		return out;
	}

	/**
	 * Left and Right go to the link before and after the one that has the focus, Home and End to the first and the
	 * last; Space follows the link (Enter does it by itself, a link being a button).
	 */
	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down) {
			return super.onEventEntry(event);
		}
		final KeySpecial special = event.specialKey();
		if (special != null && (special.getCtrl() || special.getAlt() || special.getMeta())) {
			return super.onEventEntry(event);
		}
		final List<Widget> reach = reachable();
		final int index = reach.indexOf(getWidgetManager().focusGet());
		if (index < 0) {
			return super.onEventEntry(event);
		}
		if (event.type() == KeyKeyboard.CHARACTER && event.getChar() != null && event.getChar() == ' ') {
			if (!event.repeat() && reach.get(index) instanceof final Button button) {
				button.activate();
			}
			return true;
		}
		final int target = switch (event.type()) {
			case LEFT -> Math.max(0, index - 1);
			case RIGHT -> Math.min(reach.size() - 1, index + 1);
			case START -> 0;
			case END -> reach.size() - 1;
			default -> -1;
		};
		if (target < 0) {
			return super.onEventEntry(event);
		}
		reach.get(target).requestFocus(FocusCause.KEYBOARD);
		return true;
	}

	// ========================================================================
	// Events
	// ========================================================================

	/**
	 * Add a listener of {@link #SELECT}, called when the user chooses an item, with its index.
	 * @param listener the listener (not null)
	 * @return this breadcrumb for chaining
	 */
	public Breadcrumb onSelect(final IntConsumer listener) {
		subscribe(SELECT, listener == null ? null : (final Integer index) -> listener.accept(index));
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public Breadcrumb onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Breadcrumb onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Breadcrumb id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Breadcrumb tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Breadcrumb tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Breadcrumb shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Breadcrumb visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Breadcrumb grow() {
		super.grow();
		return this;
	}

	@Override
	public Breadcrumb grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Breadcrumb stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Breadcrumb stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Breadcrumb align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Breadcrumb minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Breadcrumb minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Breadcrumb minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Breadcrumb maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Breadcrumb maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Breadcrumb maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Breadcrumb width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Breadcrumb height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Breadcrumb widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Breadcrumb heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Breadcrumb clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Breadcrumb clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Breadcrumb focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Breadcrumb tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Breadcrumb style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Breadcrumb disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Breadcrumb cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
