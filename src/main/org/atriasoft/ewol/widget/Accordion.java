package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;

/**
 * Sections stacked, each a header and a content that opens under it: the settings of an application, an FAQ, the
 * filters of a list.
 *
 * <pre>{@code
 * final Accordion accordion = Accordion.create()
 *         .section("General", generalPage)
 *         .section("Audio", "volume-up", audioPage)
 *         .section("Advanced", advancedPage)
 *         .onToggle((index, open) -> save(index, open));
 * accordion.setOpen(0, true);          // from the code: no TOGGLE
 * }</pre>
 *
 * <p>One section is open at a time: opening one closes the one open. {@link #multiple(boolean)} lets several stay
 * open. By default the open section can be closed again; {@link #allowAllClosed(boolean) allowAllClosed(false)} keeps
 * one section open (the user cannot close the last one). The header shows a chevron that turns toward the content when
 * the section is open. A header is a text, or a {@code _T{key}} that follows the language, and an icon when the
 * section is added with one. With the theme animations on, the content opens and closes by sliding its height (the
 * {@code slide-animation} of the {@code Accordion} style).</p>
 *
 * <p>Keyboard: each header is a tab stop. Enter and Space open or close its section, Up and Down go to the header
 * before and after it, Home and End to the first and the last (a disabled section is skipped). A closed content is
 * hidden: its widgets are no tab stop. When a section closes while the focus is in its content, the focus goes to its
 * header.</p>
 *
 * <p>Event (the user's action only, a setter never emits): {@link #TOGGLE} ({@link #onToggle}), the index of the
 * section and whether it is open now. The user opening a section in the one-at-a-time mode emits one event for the
 * section that closes, then one for the section that opens. Its look: the styles {@code Accordion} (the frame, and the
 * {@code slide-animation}), {@code Accordion.header} (a button style: its "checked" state is the open section) and
 * {@code Accordion.body} (the frame around a content).</p>
 */
public final class Accordion extends CompoundWidget {
	/** The user opened or closed a section (a click, Enter, Space; never a setter): its index and whether it is open now. */
	public static final WidgetEvent<Toggle> TOGGLE = WidgetEvent.of(Accordion.class, "TOGGLE");
	/** The style of a header (a button style: its "checked" state is the open section). */
	public static final String HEADER_STYLE = "Accordion.header";
	private static final float DEFAULT_HEADER_GAP = 8.0f;
	/** The style of the frame around the content of a section. */
	public static final String BODY_STYLE = "Accordion.body";
	/** The icon of the chevron of a closed section. */
	private static final String CLOSED_ICON = "chevron-right";
	/** The icon of the chevron of an open section. */
	private static final String OPEN_ICON = "chevron-down";

	/**
	 * What the user did to a section.
	 * @param index the index of the section
	 * @param open true when the section is open now, false when it closed
	 */
	public record Toggle(int index, boolean open) {
	}

	/** A section: its header (a button of a lead icon, the title and the chevron) and its body. */
	private final class Section {
		final Button header;
		/** The line of the header: its gap comes from the {@code Accordion.header} style. */
		final Row line = Row.create().gap(headerGap());
		final Icon chevron = Icon.create(CLOSED_ICON);
		final AccordionBody body;
		Tween tween;
		boolean open = false;

		Section(final String title, final String iconName, final Widget content) {
			final Row line = this.line;
			if (iconName != null) {
				line.add(Icon.create(iconName).secondaryTint(Color.NONE));
			}
			final Label label = Label.create(title);
			label.grow();
			line.add(label);
			this.chevron.setSecondaryTint(Color.NONE);
			line.add(this.chevron);
			this.header = new Button();
			this.header.setStyleName(HEADER_STYLE);
			this.header.setContent(line);
			final Box frame = new Box(content) {
				/** A content that does not fill the width sits at the top left, like a text in a panel. */
				@Override
				protected Alignment getDefaultChildAlign() {
					return Alignment.TOP_LEFT;
				}
			};
			frame.setStyleName(BODY_STYLE);
			frame.stretch();
			this.body = new AccordionBody(frame);
			this.tween = new Tween(Accordion.this, 0.0f, () -> this.body.setFraction(this.tween.get()));
		}
	}

	/** @return the gap of the line of a header, from the {@code gap} key of the {@code Accordion.header} style */
	private static float headerGap() {
		return ThemeManager.style(HEADER_STYLE).number("gap", StyleState.NORMAL, DEFAULT_HEADER_GAP);
	}

	private final Column main = Column.create();
	private final List<Section> sections = new ArrayList<>();
	private boolean propertyMultiple = false;
	private boolean propertyAllowAllClosed = true;

	@Override
	protected void onThemeOrTextsChange() {
		// the gap of the headers follows the theme
		final float gap = headerGap();
		for (final Section section : this.sections) {
			section.line.setGap(gap);
		}
	}

	/**
	 * An empty accordion: add its sections with {@link #section(String, Widget)}.
	 */
	public Accordion() {
		this.main.stretch();
		setPart(this.main);
		this.propertyStretch = true;
	}

	/**
	 * Create an empty accordion.
	 * @return a new Accordion
	 */
	public static Accordion create() {
		return new Accordion();
	}

	// ========================================================================
	// Sections
	// ========================================================================

	/**
	 * Add a section at the end, closed.
	 * @param title the text of the header: a plain text or a {@code _T{key}}
	 * @param content the content, shown under the header when the section is open
	 * @return this accordion for chaining
	 */
	public Accordion section(final String title, final Widget content) {
		addSection(title, null, content);
		return this;
	}

	/**
	 * Add a section at the end, closed, its header with an icon.
	 * @param title the text of the header: a plain text or a {@code _T{key}}
	 * @param iconName the icon before the title (an icon of the theme, see {@link Icon#create(String)})
	 * @param content the content, shown under the header when the section is open
	 * @return this accordion for chaining
	 */
	public Accordion section(final String title, final String iconName, final Widget content) {
		addSection(title, iconName, content);
		return this;
	}

	/**
	 * Add a section at the end, closed.
	 * @param title the text of the header: a plain text or a {@code _T{key}}
	 * @param content the content, shown under the header when the section is open
	 */
	public void addSection(final String title, final Widget content) {
		addSection(title, null, content);
	}

	/**
	 * Add a section at the end, closed, its header with an icon. When the accordion keeps one section open
	 * ({@link #setAllowAllClosed(boolean)}) and none is open yet, the first one opens.
	 * @param title the text of the header: a plain text or a {@code _T{key}}
	 * @param iconName the icon before the title (an icon of the theme), null for none
	 * @param content the content, shown under the header when the section is open
	 */
	public void addSection(final String title, final String iconName, final Widget content) {
		if (content == null) {
			throw new IllegalArgumentException("Accordion.section(\"" + title + "\", null): give the content the section opens");
		}
		final Section section = new Section(title == null ? "" : title, iconName, content);
		section.header.onClick(() -> toggleByUser(section));
		section.header.stretch();
		this.sections.add(section);
		this.main.add(section.header, section.body);
		keepOneOpen();
	}

	/** @return the number of sections */
	public int getSectionCount() {
		return this.sections.size();
	}

	/**
	 * @param index the index of a section
	 * @return true when the section is open
	 */
	public boolean isOpen(final int index) {
		return sectionAt(index).open;
	}

	/**
	 * Open or close a section from the code, with no event. In the one-at-a-time mode, opening a section closes the
	 * others. A section that cannot close (the last one open, when the accordion keeps one open) stays open.
	 * @param index the index of the section
	 * @param open true to open it, false to close it
	 */
	public void setOpen(final int index, final boolean open) {
		final Section section = sectionAt(index);
		if (!open && section.open && !this.propertyAllowAllClosed && openCount() <= 1) {
			return;
		}
		apply(section, open, false);
	}

	/**
	 * Disable a section: its header takes no click and no key, and its state does not change by the user.
	 * @param index the index of the section
	 * @param disabled true to disable it
	 */
	public void setSectionDisabled(final int index, final boolean disabled) {
		sectionAt(index).header.setDisabled(disabled);
	}

	/**
	 * @param index the index of a section
	 * @return true when the section is disabled
	 */
	public boolean isSectionDisabled(final int index) {
		return sectionAt(index).header.isDisabled();
	}

	/**
	 * Let several sections stay open together. Turning it off leaves the first section open, and closes the others.
	 * @param multiple true for several sections open
	 */
	public void setMultiple(final boolean multiple) {
		if (this.propertyMultiple == multiple) {
			return;
		}
		this.propertyMultiple = multiple;
		if (!multiple) {
			boolean seen = false;
			for (final Section section : this.sections) {
				if (section.open && seen) {
					apply(section, false, false);
				}
				seen |= section.open;
			}
		}
	}

	/** @return true when several sections can stay open together */
	public boolean isMultiple() {
		return this.propertyMultiple;
	}

	/**
	 * Let the user close every section (true, the default), or keep one open: the open section cannot be closed, only
	 * replaced by another one. Turning it off opens the first section when none is open.
	 * @param allow true to let every section be closed
	 */
	public void setAllowAllClosed(final boolean allow) {
		this.propertyAllowAllClosed = allow;
		keepOneOpen();
	}

	/** @return true when every section can be closed */
	public boolean isAllowAllClosed() {
		return this.propertyAllowAllClosed;
	}

	/**
	 * Let several sections stay open together.
	 * @param multiple true for several sections open
	 * @return this accordion for chaining
	 */
	public Accordion multiple(final boolean multiple) {
		setMultiple(multiple);
		return this;
	}

	/**
	 * Let the user close every section (true, the default), or keep one open.
	 * @param allow true to let every section be closed
	 * @return this accordion for chaining
	 */
	public Accordion allowAllClosed(final boolean allow) {
		setAllowAllClosed(allow);
		return this;
	}

	private Section sectionAt(final int index) {
		if (index < 0 || index >= this.sections.size()) {
			throw new IndexOutOfBoundsException("Accordion section " + index + " of " + this.sections.size());
		}
		return this.sections.get(index);
	}

	private int openCount() {
		int count = 0;
		for (final Section section : this.sections) {
			if (section.open) {
				count++;
			}
		}
		return count;
	}

	/** An accordion that keeps one section open has one: the first enabled one, when none is open. */
	private void keepOneOpen() {
		if (this.propertyAllowAllClosed || this.sections.isEmpty() || openCount() > 0) {
			return;
		}
		for (final Section section : this.sections) {
			if (!section.header.isDisabled()) {
				apply(section, true, false);
				return;
			}
		}
	}

	// ========================================================================
	// Opening and closing
	// ========================================================================

	/** Open or close a section, the others closing when only one stays open; the event is the user's. */
	private void apply(final Section section, final boolean open, final boolean user) {
		if (section.open == open) {
			return;
		}
		if (open && !this.propertyMultiple) {
			for (final Section other : this.sections) {
				if (other != section && other.open) {
					apply(other, false, user);
				}
			}
		}
		section.open = open;
		section.chevron.setIcon(open ? OPEN_ICON : CLOSED_ICON);
		section.header.setChecked(open);
		if (!open) {
			// a focus left in a content that closes goes to its header: never on a widget the user cannot see
			final Widget focused = getWidgetManager().focusGet();
			if (focused != null && section.body.holds(focused)) {
				section.header.requestFocus(FocusCause.KEYBOARD);
			}
		}
		section.tween.go(open ? 1.0f : 0.0f);
		if (user) {
			emit(TOGGLE, new Toggle(this.sections.indexOf(section), open));
		}
	}

	private void toggleByUser(final Section section) {
		if (section.header.isDisabled()) {
			return;
		}
		final boolean open = !section.open;
		if (!open && !this.propertyAllowAllClosed && openCount() <= 1) {
			return;
		}
		apply(section, open, true);
	}

	// ========================================================================
	// Keyboard
	// ========================================================================

	/**
	 * Space opens or closes the section of the focused header (Enter does it by itself, a header being a button); Up
	 * and Down go to the header before and after, Home and End to the first and the last.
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
		final Widget focused = getWidgetManager().focusGet();
		int index = -1;
		for (int iii = 0; iii < this.sections.size(); iii++) {
			if (this.sections.get(iii).header == focused) {
				index = iii;
			}
		}
		if (index < 0) {
			return super.onEventEntry(event);
		}
		if (event.type() == KeyKeyboard.CHARACTER && event.getChar() != null && event.getChar() == ' ') {
			if (!event.repeat()) {
				toggleByUser(this.sections.get(index));
			}
			return true;
		}
		final int target = switch (event.type()) {
			case UP -> nextEnabled(index, -1);
			case DOWN -> nextEnabled(index, 1);
			case START -> nextEnabled(-1, 1);
			case END -> nextEnabled(this.sections.size(), -1);
			default -> -2;
		};
		if (target == -2) {
			return super.onEventEntry(event);
		}
		if (target >= 0) {
			this.sections.get(target).header.requestFocus(FocusCause.KEYBOARD);
		}
		return true;
	}

	/** The next header the keys reach (enabled), from an index by a step; -1 when there is none. */
	private int nextEnabled(final int from, final int step) {
		for (int iii = from + step; iii >= 0 && iii < this.sections.size(); iii += step) {
			if (!this.sections.get(iii).header.isDisabled()) {
				return iii;
			}
		}
		return -1;
	}

	// ========================================================================
	// Events
	// ========================================================================

	/**
	 * Add a listener of {@link #TOGGLE}, called when the user opens or closes a section.
	 * @param listener called with the {@link Toggle} (not null)
	 * @return this accordion for chaining
	 */
	public Accordion onToggle(final Consumer<Toggle> listener) {
		subscribe(TOGGLE, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #TOGGLE}, called when the user opens or closes a section, with its index and whether
	 * it is open now. The two forms of {@code onToggle} are told apart by the number of parameters of the lambda.
	 * @param listener called with the index and the state (not null)
	 * @return this accordion for chaining
	 */
	public Accordion onToggle(final BiConsumer<Integer, Boolean> listener) {
		subscribe(TOGGLE, listener == null ? null : (final Toggle toggle) -> listener.accept(toggle.index(), toggle.open()));
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public Accordion onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Accordion onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Accordion id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Accordion tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Accordion tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Accordion shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Accordion visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Accordion grow() {
		super.grow();
		return this;
	}

	@Override
	public Accordion grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Accordion stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Accordion stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Accordion align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Accordion minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Accordion minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Accordion minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Accordion maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Accordion maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Accordion maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Accordion width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Accordion height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Accordion widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Accordion heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Accordion clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Accordion clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Accordion focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Accordion tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Accordion style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Accordion disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Accordion cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
