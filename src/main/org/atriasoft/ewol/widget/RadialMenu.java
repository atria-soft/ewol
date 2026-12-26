/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.internal.OverlayMotion;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;

/**
 * A ring of choices around the pointer, for a game or a tool that wants its actions one gesture away: a right click, a
 * held key, a gamepad stick. It is a pop-up of the window, above the content, with the theme's dim behind it.
 * <pre>{@code
 * final RadialMenu ring = RadialMenu.create(
 *         RadialItem.of("Attack", "edit").shortcut('a'),
 *         RadialItem.of("Heal", "plus"),
 *         RadialItem.of("Spells", "settings").sub(RadialItem.of("Fire"), RadialItem.of("Ice")),
 *         RadialItem.of("Drop", "delete").disabled(true))
 *         .onSelect(item -> perform(item.getLabel()));
 * ring.open(window, mouse.x(), mouse.y());                     // click mode: click a slice, the centre or Escape cancels
 * ring.selectOnRelease(true).releaseKey('q').open(window, x, y);   // hold mode: aim, release to choose
 * }</pre>
 *
 * <p><b>Items</b>: 2 to 12 {@link RadialItem}, placed evenly round the ring, the first at the top, then clockwise (the
 * compass of {@link AngleSlider}). An item has an icon, a short label, a shortcut key shown with the label, and may open
 * a sub-ring (one level) in place of the ring. A disabled item is drawn dimmed, cannot be chosen, and the keys pass over
 * it.</p>
 *
 * <p><b>Geometry</b>: the ring has an inner radius (the dead zone, which shows the label of the item under the pointer
 * and what a click there does) and an outer radius. It is centered on the point of {@link #open(Window, float, float)}
 * and shifted to stay whole inside the window. The radii, the gap between slices, the colors, the icon size come from the
 * theme ({@code RadialMenu} style, see THEMES.md).</p>
 *
 * <p><b>Click mode</b> (the default): the pointer hovers a slice, a click chooses it; a click in the dead zone goes
 * back one level (and cancels at the first level), a click outside the ring cancels, so does Escape.
 * <b>Hold mode</b> ({@link #selectOnRelease(boolean)}): the ring opens while a button or a key is held, the direction of
 * the pointer from the centre picks the slice, even far beyond the outer radius, and the release chooses it; a release in
 * the dead zone cancels. The release is told by the menu when it is the pointer's button released over it
 * ({@code up}) or the {@link #releaseKey(char) release key}; an application whose widget got the press calls
 * {@link #release()} itself, and {@link #pointAt(Vector2f)} for the moves it sees. After a release that opened a
 * sub-ring, the ring goes on in click mode. The hold ends on the up of the release key and on nothing else: the
 * repeated downs of a held key ({@code repeat}) are ignored.</p>
 *
 * <p><b>Keyboard</b> (the pop-up keeps the focus, so the focus stays in the ring): Left and Up go to the previous slice
 * (counter-clockwise), Right and Down to the next (clockwise), Tab and Shift+Tab the same; Enter chooses the highlighted
 * slice; the digits 1 to 9 choose the slice of that rank; the shortcut key of an item chooses it; Backspace goes back one
 * level (and cancels at the first). <b>Gamepad</b>: {@link #aim(double, double)} with a stick, {@link #confirm()} and
 * {@link #back()} for the buttons.</p>
 *
 * <p><b>Events</b>, for the user only: {@link #SELECT} ({@link #onSelect}) with the chosen item, {@link #CANCEL}
 * ({@link #onCancel}), {@link #HOVER} ({@link #onHover}) when the pointer, the keys or the stick move onto an item.
 * Choosing an item that opens a sub-ring is not a choice: nothing is emitted. {@link #open}, {@link #close()},
 * {@link #cancel()}, {@link #items}, {@link #highlight(int)} and the other setters never emit.</p>
 *
 * <p>The pop-up fades and scales in (and fades out) when the theme's animations are on, and shows at once when not.</p>
 */
public final class RadialMenu extends Popup {
	/** The user chose an item (a leaf: not one that opens a sub-ring): the item. The menu is closed already. */
	public static final WidgetEvent<RadialItem> SELECT = WidgetEvent.of(RadialMenu.class, "SELECT");
	/** The user cancelled (Escape, a click in the dead zone or outside, a release in the dead zone). Closed already. */
	public static final WidgetEvent<Void> CANCEL = WidgetEvent.of(RadialMenu.class, "CANCEL");
	/** The pointer, the keys or the stick of the user moved onto an enabled item: the item. */
	public static final WidgetEvent<RadialItem> HOVER = WidgetEvent.of(RadialMenu.class, "HOVER");

	/** The fewest items of a ring. */
	public static final int MIN_ITEMS = 2;
	/** The most items of a ring. */
	public static final int MAX_ITEMS = 12;
	/** A stick pushed less than this (of a full push of 1) points at no item: the center. */
	public static final double STICK_DEAD_ZONE = 0.25;

	/** The style of the menu (the dim behind it, the animations, the keys of the ring). */
	public static final String STYLE_NAME = "RadialMenu";

	private static final float DEFAULT_INNER_RADIUS = 56.0f;
	private static final float DEFAULT_OUTER_RADIUS = 150.0f;
	private static final float DEFAULT_EDGE_MARGIN = 8.0f;

	private final RadialRing ring;
	private final List<RadialItem> items = new ArrayList<>();
	/** The items that opened the sub-rings we are in (one level at most), the last one is the open one. */
	private final Deque<RadialItem> path = new ArrayDeque<>();
	private int highlighted = -1;
	private boolean selectOnRelease = false;
	/** The button or the key is still held: the release chooses. Reset at each opening. */
	private boolean held = false;
	private char releaseKey = 0;
	/** A release just ended a hold: the click the context makes of it must not choose a second time. */
	private boolean releaseSwallowsClick = false;
	/** A cancel action was set: Escape runs it instead of cancelling the menu. */
	private boolean customCancel = false;
	private Vector2f anchor = Vector2f.ZERO;
	private Vector2f center = Vector2f.ZERO;

	/** A menu with no item: give it {@link #items(RadialItem...)} before {@link #open}. */
	public RadialMenu() {
		setStyleName(STYLE_NAME);
		// the veil fills the window; the ring sits at the point asked for
		setStretch(true);
		setFocusable(true);
		setMaxClickCount(1);
		this.ring = new RadialRing(this);
		setContent(this.ring);
		OverlayMotion.setFrame(this, this.ring);
	}

	/**
	 * The ring is the content of the menu and cannot be replaced.
	 * @param newWidget not accepted (except the ring itself, which the constructor puts)
	 * @throws IllegalArgumentException always: the content of a radial menu is its ring
	 */
	@Override
	public void setContent(final Widget newWidget) {
		if (this.ring != null && newWidget != this.ring) {
			throw new IllegalArgumentException("RadialMenu.setContent(...): the content of a radial menu is its ring, give the "
					+ "menu items instead");
		}
		super.setContent(newWidget);
	}

	/**
	 * The ring is the content of the menu and cannot be taken out.
	 * @throws UnsupportedOperationException always
	 */
	@Override
	public void clearContent() {
		throw new UnsupportedOperationException("RadialMenu.clearContent(): the content of a radial menu is its ring");
	}

	/**
	 * Create a menu with no item yet: give it {@link #items(RadialItem...)} before {@link #open}.
	 * @return a new menu
	 */
	public static RadialMenu create() {
		return new RadialMenu();
	}

	/**
	 * Create a menu.
	 * @param items from 2 to 12 items, the first at the top, then clockwise
	 * @return a new menu
	 * @throws IllegalArgumentException when the count is not in 2 to 12
	 */
	public static RadialMenu create(final RadialItem... items) {
		final RadialMenu menu = new RadialMenu();
		if (items != null && items.length > 0) {
			menu.setItems(Arrays.asList(items));
		}
		return menu;
	}

	// ========================================================================
	// The maths: pure, no drawing
	// ========================================================================

	/**
	 * The angle of the center of a slice, as a compass gives it.
	 * @param index the rank of the item (0 is the first, at the top)
	 * @param count the number of items of the ring
	 * @return degrees clockwise from the top, 0 (included) to 360 (excluded)
	 */
	public static double itemAngle(final int index, final int count) {
		return index * 360.0 / count;
	}

	/**
	 * The slice an angle falls in. The slice of the item 0 is centered on the top, so it covers half a slice on each
	 * side of it.
	 * @param compass the angle in degrees clockwise from the top (any value: it is wrapped)
	 * @param count the number of items of the ring
	 * @return the rank of the item, 0 to {@code count - 1}; -1 when the ring has no item ({@code count} below 1)
	 */
	public static int itemAtAngle(final double compass, final int count) {
		if (count < 1) {
			return -1;
		}
		final double width = 360.0 / count;
		double wrapped = compass % 360.0;
		if (wrapped < 0.0) {
			wrapped += 360.0;
		}
		return (int) Math.round(wrapped / width) % count;
	}

	/**
	 * The slice under a point of the ring.
	 * @param dx the offset to the right of the center
	 * @param dy the offset above the center (the y of ewol grows up)
	 * @param count the number of items of the ring
	 * @param inner the inner radius: nearer than this is the dead zone
	 * @param outer the outer radius
	 * @param unbounded true to ignore the outer radius (hold mode: the direction alone picks the slice)
	 * @return the rank of the item, -1 in the dead zone, and beyond the outer radius unless {@code unbounded}
	 */
	public static int itemAt(final double dx, final double dy, final int count, final double inner, final double outer,
			final boolean unbounded) {
		final double distance = Math.hypot(dx, dy);
		if (distance < inner || !unbounded && distance > outer) {
			return -1;
		}
		return itemAtAngle(AngleSlider.compassAngle(dx, dy), count);
	}

	/**
	 * Where a ring is centered along one axis so that it stays whole in the window.
	 * @param wanted the point asked for
	 * @param low the low edge of the window on that axis
	 * @param high the high edge of the window on that axis
	 * @param half the half size of the ring (its outer radius and the margin)
	 * @return the center: the point asked for, shifted to keep {@code half} to both edges; the middle of the window
	 *         when the ring is larger than it
	 */
	public static float clampCenter(final float wanted, final float low, final float high, final float half) {
		if (high - low < 2.0f * half) {
			return (low + high) * 0.5f;
		}
		return Math.max(low + half, Math.min(high - half, wanted));
	}

	// ========================================================================
	// The items and the mode
	// ========================================================================

	/**
	 * Set the items of the ring (silent). An open menu goes back to its first level.
	 * @param newItems from 2 to 12 items, the first at the top, then clockwise
	 * @throws IllegalArgumentException when the count is not in 2 to 12, or an item is null
	 */
	public void setItems(final List<RadialItem> newItems) {
		if (newItems == null || newItems.size() < MIN_ITEMS || newItems.size() > MAX_ITEMS) {
			throw new IllegalArgumentException("RadialMenu.setItems(...): a ring holds " + MIN_ITEMS + " to " + MAX_ITEMS
					+ " items, got " + (newItems == null ? "null" : String.valueOf(newItems.size())));
		}
		for (final RadialItem it : newItems) {
			if (it == null) {
				throw new IllegalArgumentException("RadialMenu.setItems(...): an item is null");
			}
		}
		this.items.clear();
		this.items.addAll(newItems);
		this.path.clear();
		this.highlighted = -1;
		this.ring.requestRedraw();
	}

	/**
	 * Fluent method to set the items of the ring.
	 * @param newItems from 2 to 12 items, the first at the top, then clockwise
	 * @return this menu for chaining
	 */
	public RadialMenu items(final RadialItem... newItems) {
		setItems(newItems == null ? List.of() : Arrays.asList(newItems));
		return this;
	}

	/** @return the items of the first level */
	public List<RadialItem> getItems() {
		return Collections.unmodifiableList(this.items);
	}

	/** @return the items of the ring that is shown: the first level, or the sub-ring that is open */
	public List<RadialItem> getCurrentItems() {
		return this.path.isEmpty() ? Collections.unmodifiableList(this.items) : this.path.peek().getChildren();
	}

	/** @return how deep the ring is: 0 for the first level, 1 in a sub-ring */
	public int getLevel() {
		return this.path.size();
	}

	/** @return the item whose sub-ring is open, null at the first level */
	public RadialItem getCurrentParent() {
		return this.path.peek();
	}

	/**
	 * Set whether the ring is chosen on release (hold mode) rather than on click.
	 * @param value true to choose on the release of the button or key that is held, false to click
	 */
	public void setSelectOnRelease(final boolean value) {
		this.selectOnRelease = value;
	}

	/** @return whether the ring is chosen on release (hold mode) */
	public boolean isSelectOnRelease() {
		return this.selectOnRelease;
	}

	/**
	 * Fluent method to set the hold mode: aim by the direction of the pointer from the center, even far beyond the
	 * outer radius, release to choose, release in the dead zone to cancel.
	 * @param value true for the hold mode
	 * @return this menu for chaining
	 */
	public RadialMenu selectOnRelease(final boolean value) {
		setSelectOnRelease(value);
		return this;
	}

	/**
	 * Set the key whose release ends the hold mode: the menu opens on the press of that key, and its release (told to
	 * the menu, which has the focus) chooses or cancels.
	 * @param key the character, 0 for none (the case does not matter)
	 */
	public void setReleaseKey(final char key) {
		this.releaseKey = key;
	}

	/** @return the key whose release ends the hold mode, 0 for none */
	public char getReleaseKey() {
		return this.releaseKey;
	}

	/**
	 * Fluent method to set the key whose release ends the hold mode.
	 * @param key the character, 0 for none
	 * @return this menu for chaining
	 */
	public RadialMenu releaseKey(final char key) {
		setReleaseKey(key);
		return this;
	}

	// ========================================================================
	// Open, close
	// ========================================================================

	/**
	 * Open the ring around a point of the window, silent. It goes back to its first level, with no highlight. Open
	 * again while shown, it moves to the new point.
	 * @param window the window to open over
	 * @param x the x of the point, in pixels of the window (the origin at the bottom left, as the events give it)
	 * @param y the y of the point
	 * @return this menu for chaining
	 * @throws IllegalStateException when the menu has no items yet, or is shown over another window
	 */
	public RadialMenu open(final Window window, final float x, final float y) {
		if (this.items.size() < MIN_ITEMS) {
			throw new IllegalStateException("RadialMenu.open(...): give the menu " + MIN_ITEMS + " to " + MAX_ITEMS
					+ " items first");
		}
		final Window shown = getShownWindow();
		if (shown != null && shown != window) {
			throw new IllegalStateException("RadialMenu.open(...): the menu is shown over another window: close() it first");
		}
		this.anchor = new Vector2f(x, y);
		this.center = this.anchor;
		this.path.clear();
		this.highlighted = -1;
		this.held = this.selectOnRelease;
		this.releaseSwallowsClick = false;
		this.ring.requestRedraw();
		if (isShowing()) {
			requestLayout();
			return this;
		}
		show(window);
		return this;
	}

	/**
	 * Open the ring around a point of the window, silent.
	 * @param window the window to open over
	 * @param point the point, in pixels of the window
	 * @return this menu for chaining
	 */
	public RadialMenu open(final Window window, final Vector2f point) {
		return open(window, point.x(), point.y());
	}

	@Override
	protected void onClosing(final CloseResult result) {
		this.held = false;
		this.path.clear();
		this.highlighted = -1;
	}

	/** The user gives up: closed, then {@link #CANCEL}. */
	private void userCancel() {
		if (!isShowing()) {
			return;
		}
		close(CloseResult.CANCELLED);
		emit(CANCEL);
	}

	/** The user chose a leaf: closed, then {@link #SELECT}. */
	private void choose(final RadialItem item) {
		if (!isShowing()) {
			return;
		}
		close(CloseResult.CONFIRMED);
		emit(SELECT, item);
	}

	/**
	 * Escape: the {@link #cancelAction(Runnable) cancel action} runs when one is set (as for every pop-up), else the
	 * user gives up, from any level: closed, then {@link #CANCEL}. {@link #cancel()}, called by the application, stays
	 * silent.
	 */
	@Override
	protected boolean onEscape() {
		if (this.customCancel) {
			cancel();
		} else {
			userCancel();
		}
		return true;
	}

	@Override
	public void setCancelAction(final Runnable action) {
		super.setCancelAction(action);
		this.customCancel = action != null;
	}

	// ========================================================================
	// The highlight and the actions of the user
	// ========================================================================

	/** @return the rank of the highlighted slice of the ring that is shown, -1 for none (the dead zone) */
	public int getHighlightedIndex() {
		return this.highlighted;
	}

	/** @return the highlighted item, null for none */
	public RadialItem getHighlightedItem() {
		final List<RadialItem> current = getCurrentItems();
		return this.highlighted >= 0 && this.highlighted < current.size() ? current.get(this.highlighted) : null;
	}

	/**
	 * Highlight a slice, silent (no {@link #HOVER}). A disabled item or a rank out of the ring leaves none.
	 * @param index the rank, -1 for none
	 */
	public void setHighlightedIndex(final int index) {
		setHighlight(index, false);
	}

	/**
	 * Fluent method to highlight a slice, silent.
	 * @param index the rank, -1 for none
	 * @return this menu for chaining
	 */
	public RadialMenu highlight(final int index) {
		setHighlight(index, false);
		return this;
	}

	private void setHighlight(final int wanted, final boolean byUser) {
		final List<RadialItem> current = getCurrentItems();
		final int index = wanted >= 0 && wanted < current.size() && !current.get(wanted).isDisabled() ? wanted : -1;
		if (index == this.highlighted) {
			return;
		}
		this.highlighted = index;
		this.ring.requestRedraw();
		if (byUser && index >= 0) {
			emit(HOVER, current.get(index));
		}
	}

	/** Move the highlight to the next enabled slice, in a direction (+1 clockwise, -1 counter-clockwise), round the ring. */
	private void step(final int direction) {
		final List<RadialItem> current = getCurrentItems();
		final int count = current.size();
		final int base = this.highlighted < 0 ? (direction > 0 ? -1 : count) : this.highlighted;
		for (int distance = 1; distance <= count; distance++) {
			final int candidate = Math.floorMod(base + direction * distance, count);
			if (!current.get(candidate).isDisabled()) {
				setHighlight(candidate, true);
				return;
			}
		}
	}

	/** Choose the slice: a leaf is a choice, an item with a sub-ring opens it. */
	private void activate(final int index) {
		final List<RadialItem> current = getCurrentItems();
		if (index < 0 || index >= current.size() || current.get(index).isDisabled()) {
			return;
		}
		final RadialItem item = current.get(index);
		// a hold ends with its first release: the sub-ring that follows is clicked
		this.held = false;
		if (item.hasChildren() && this.path.isEmpty()) {
			this.path.push(item);
			this.highlighted = -1;
			this.ring.requestRedraw();
			return;
		}
		choose(item);
	}

	/**
	 * The stick of a gamepad (or any direction) points at a slice, as the pointer does: it is a move of the user, so
	 * {@link #HOVER} is emitted when the slice changes.
	 * @param dx the push to the right (-1 to 1)
	 * @param dy the push up (-1 to 1, as the y of ewol grows up: a stick that reports down as positive is negated by the
	 *        caller)
	 */
	public void aim(final double dx, final double dy) {
		if (!isShowing() || getCurrentItems().isEmpty()) {
			return;
		}
		if (Math.hypot(dx, dy) < STICK_DEAD_ZONE) {
			setHighlight(-1, true);
			return;
		}
		setHighlight(itemAtAngle(AngleSlider.compassAngle(dx, dy), getCurrentItems().size()), true);
	}

	/**
	 * The pointer is at a point of the window: the slice under it is highlighted (in hold mode by the direction alone,
	 * the dead zone and the distance aside). The menu does it for the moves it receives; an application whose widget
	 * holds the button (a drag) forwards the position here.
	 * @param windowPos the pointer, in pixels of the window
	 */
	public void pointAt(final Vector2f windowPos) {
		final List<RadialItem> current = getCurrentItems();
		if (!isShowing() || current.isEmpty()) {
			return;
		}
		final int index = itemAt(windowPos.x() - this.center.x(), windowPos.y() - this.center.y(), current.size(),
				getInnerRadiusPx(), getOuterRadiusPx(), this.held);
		setHighlight(index, true);
	}

	/**
	 * Choose the highlighted slice, as Enter does (a button of a gamepad). Nothing when none is highlighted.
	 */
	public void confirm() {
		if (isShowing() && this.highlighted >= 0) {
			activate(this.highlighted);
		}
	}

	/**
	 * Go back one level, as Backspace does; at the first level, cancel ({@link #CANCEL}).
	 */
	public void back() {
		if (!isShowing()) {
			return;
		}
		if (this.path.isEmpty()) {
			userCancel();
			return;
		}
		final RadialItem parent = this.path.pop();
		this.held = false;
		this.highlighted = -1;
		setHighlight(this.items.indexOf(parent), false);
		this.ring.requestRedraw();
	}

	/**
	 * The button or the key that held the ring is released (hold mode): the highlighted slice is chosen, or the menu is
	 * cancelled when none is (the pointer is in the dead zone, or on a disabled slice). The menu calls it itself for the
	 * release of the pointer's button over it and of the {@link #releaseKey(char) release key}. Nothing in click mode,
	 * or once the hold is over.
	 */
	public void release() {
		if (!isShowing() || !this.held) {
			return;
		}
		if (this.highlighted < 0) {
			this.held = false;
			userCancel();
			return;
		}
		activate(this.highlighted);
	}

	/** A click (click mode): a slice, the dead zone (back), or outside the ring (cancel). */
	private void clickAt(final Vector2f windowPos) {
		final List<RadialItem> current = getCurrentItems();
		final double dx = windowPos.x() - this.center.x();
		final double dy = windowPos.y() - this.center.y();
		final double distance = Math.hypot(dx, dy);
		if (distance < getInnerRadiusPx() || current.isEmpty()) {
			// a ring with no item (its sub-ring was emptied while open) has nothing to choose: back one level
			back();
			return;
		}
		final int index = itemAt(dx, dy, current.size(), getInnerRadiusPx(), getOuterRadiusPx(), false);
		if (index < 0) {
			userCancel();
			return;
		}
		activate(index);
	}

	// ========================================================================
	// Input
	// ========================================================================

	/** The pop-up takes all the pointer: a position outside of the ring is the menu's too. */
	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		return this.propertyHide ? null : this;
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		if (!isShowing()) {
			return false;
		}
		final KeyStatus status = event.status();
		if (status == KeyStatus.move) {
			pointAt(event.pos());
			return true;
		}
		if (status == KeyStatus.down) {
			this.releaseSwallowsClick = false;
			pointAt(event.pos());
			return true;
		}
		if (status == KeyStatus.up) {
			// the release of a button (the inputs 1 to 3) ends a hold; gale reports a wheel notch as the inputs 4 and 5
			// with the status up: it is not a release. The click that follows is not a second choice.
			if (this.held && event.inputId() >= 1 && event.inputId() <= 3) {
				pointAt(event.pos());
				this.releaseSwallowsClick = true;
				release();
			}
			return true;
		}
		if (status == KeyStatus.pressSingle && event.inputId() == 1) {
			if (this.releaseSwallowsClick) {
				this.releaseSwallowsClick = false;
			} else if (!this.held) {
				clickAt(event.pos());
			}
		}
		return true;
	}

	private boolean isReleaseKey(final Character typed) {
		return this.releaseKey != 0 && typed != null && Character.toLowerCase(typed) == Character.toLowerCase(this.releaseKey);
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (!isShowing()) {
			return false;
		}
		final Character typed = event.type() == KeyKeyboard.CHARACTER ? event.getChar() : null;
		// the key that holds the ring: its repeated downs are nothing, its up ends the hold. Outside a hold (click mode,
		// or once the hold is over) it is a key like any other: a shortcut or a digit can be it.
		if (this.held && isReleaseKey(typed)) {
			if (event.status() == KeyStatus.up) {
				release();
			}
			return true;
		}
		if (event.status() != KeyStatus.down) {
			return false;
		}
		switch (event.type()) {
		case LEFT:
		case UP:
			step(-1);
			return true;
		case RIGHT:
		case DOWN:
			step(1);
			return true;
		case CHARACTER:
			return typed != null && onCharacter(event, typed);
		default:
			return false;
		}
	}

	private boolean onCharacter(final EventEntry event, final char typed) {
		if (typed == '\t') {
			final KeySpecial special = event.specialKey();
			step(special != null && special.getShift() ? -1 : 1);
			return true;
		}
		if (event.repeat()) {
			return true;
		}
		if (event.isEnter()) {
			confirm();
			return true;
		}
		if (typed == 0x08) {
			back();
			return true;
		}
		final List<RadialItem> current = getCurrentItems();
		for (int iii = 0; iii < current.size(); iii++) {
			final char shortcut = current.get(iii).getShortcut();
			if (shortcut != 0 && Character.toLowerCase(shortcut) == Character.toLowerCase(typed)) {
				setHighlight(iii, true);
				activate(iii);
				return true;
			}
		}
		if (typed >= '1' && typed <= '9' && typed - '1' < current.size()) {
			setHighlight(typed - '1', true);
			activate(typed - '1');
			return true;
		}
		return false;
	}

	// ========================================================================
	// Layout and theme
	// ========================================================================

	/** @return the inner radius (the dead zone) in pixels, from the theme */
	public float getInnerRadiusPx() {
		return Math.round(px(getStyle().number("inner-radius", StyleState.NORMAL, DEFAULT_INNER_RADIUS)));
	}

	/** @return the outer radius in pixels, from the theme */
	public float getOuterRadiusPx() {
		return Math.round(px(getStyle().number("outer-radius", StyleState.NORMAL, DEFAULT_OUTER_RADIUS)));
	}

	/** @return the room kept between the outer radius and the edge of the window, in pixels, from the theme */
	public float getEdgeMarginPx() {
		return Math.round(px(getStyle().number("edge-margin", StyleState.NORMAL, DEFAULT_EDGE_MARGIN)));
	}

	/**
	 * Where the ring is centered once laid out: the point of {@link #open}, shifted to stay inside the window.
	 * @return the center, in pixels of the window
	 */
	public Vector2f getRingCenter() {
		return this.center;
	}

	/** The text of a slice: the label, and the shortcut key after it. */
	String labelOf(final RadialItem item) {
		final char shortcut = item.getShortcut();
		return shortcut == 0 ? item.getLabel() : item.getLabel() + " (" + Character.toString(shortcut).toUpperCase(Locale.ROOT) + ")";
	}

	/** The big text of the dead zone: the item under the pointer, else the parent of the sub-ring, else nothing. */
	String centerTitle() {
		final RadialItem item = getHighlightedItem();
		if (item != null) {
			return item.getLabel();
		}
		return this.path.isEmpty() ? "" : this.path.peek().getLabel();
	}

	/** The small text of the dead zone: what a click there does (nothing while a slice is aimed in hold mode). */
	String centerHint() {
		if (this.held && this.highlighted >= 0) {
			return "";
		}
		if (!this.path.isEmpty()) {
			return ETranslate.tr("ewol.radial.back");
		}
		return ETranslate.tr(this.held ? "ewol.radial.release" : "ewol.radial.cancel");
	}

	@Override
	protected void onLayout() {
		super.onLayout();
		if (this.propertyHide) {
			return;
		}
		final float half = getOuterRadiusPx() + getEdgeMarginPx();
		final Vector2f start = this.insidePositionStart;
		final Vector2f stop = this.insidePositionStop;
		this.center = new Vector2f(clampCenter(this.anchor.x(), start.x(), stop.x(), half),
				clampCenter(this.anchor.y(), start.y(), stop.y(), half));
		this.ring.setOrigin(new Vector2f(this.center.x() - half, this.center.y() - half));
		this.ring.setSize(new Vector2f(half * 2.0f, half * 2.0f));
		LayoutPass.place(this.ring);
		this.ring.requestRedraw();
	}

	@Override
	protected void onThemeChange() {
		this.ring.requestRedraw();
		requestLayout();
	}

	/** The pop-up is the veil: the ring is its frame. */
	@Override
	protected boolean isInsideFrame(final Vector2f pos) {
		final Vector2f start = this.ring.getOrigin();
		final Vector2f stop = start.add(this.ring.getSize());
		return pos.x() >= start.x() && pos.x() < stop.x() && pos.y() >= start.y() && pos.y() < stop.y();
	}

	@Override
	float extentIn(final float slot, final boolean horizontal, final boolean fill) {
		return slot;
	}

	@Override
	boolean isOwnFrame() {
		return false;
	}

	@Override
	Widget frameWidget() {
		return this.ring;
	}

	// ========================================================================
	// Events
	// ========================================================================

	/**
	 * Listen to the choice of the user.
	 * @param listener called with the chosen item, once the menu is closed
	 * @return this menu for chaining
	 */
	public RadialMenu onSelect(final Consumer<RadialItem> listener) {
		subscribe(SELECT, listener);
		return this;
	}

	/**
	 * Listen to the user giving up (Escape, the dead zone, outside the ring).
	 * @param listener called once the menu is closed
	 * @return this menu for chaining
	 */
	public RadialMenu onCancel(final Runnable listener) {
		subscribe(CANCEL, listener);
		return this;
	}

	/**
	 * Listen to the user moving onto an item.
	 * @param listener called with the item, when it changes
	 * @return this menu for chaining
	 */
	public RadialMenu onHover(final Consumer<RadialItem> listener) {
		subscribe(HOVER, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Popup
	@Override
	public RadialMenu placement(final Alignment placement) {
		super.placement(placement);
		return this;
	}

	@Override
	public RadialMenu windowMargin(final float margin) {
		super.windowMargin(margin);
		return this;
	}

	@Override
	public RadialMenu windowMargin(final float vertical, final float horizontal) {
		super.windowMargin(vertical, horizontal);
		return this;
	}

	@Override
	public RadialMenu windowMargin(final float top, final float right, final float bottom, final float left) {
		super.windowMargin(top, right, bottom, left);
		return this;
	}

	@Override
	public RadialMenu size(final float width, final float height) {
		super.size(width, height);
		return this;
	}

	@Override
	public RadialMenu sizePercent(final float widthPercent, final float heightPercent) {
		super.sizePercent(widthPercent, heightPercent);
		return this;
	}

	@Override
	public RadialMenu show() {
		super.show();
		return this;
	}

	@Override
	public RadialMenu show(final Window window) {
		super.show(window);
		return this;
	}

	@Override
	public RadialMenu onClose(final Consumer<CloseResult> listener) {
		super.onClose(listener);
		return this;
	}

	@Override
	public RadialMenu cancelAction(final Runnable action) {
		super.cancelAction(action);
		return this;
	}

	@Override
	public RadialMenu closeOnOutsideClick(final boolean closeOnOutside) {
		super.closeOnOutsideClick(closeOnOutside);
		return this;
	}

	@Override
	public RadialMenu content(final Widget widget) {
		super.content(widget);
		return this;
	}

	// from AbstractBox
	@Override
	public RadialMenu borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public RadialMenu borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public RadialMenu background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public RadialMenu transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public RadialMenu border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public RadialMenu cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public RadialMenu padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public RadialMenu padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public RadialMenu padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public RadialMenu margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public RadialMenu margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public RadialMenu margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public RadialMenu onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public RadialMenu onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public RadialMenu id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public RadialMenu tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public RadialMenu tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public RadialMenu shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public RadialMenu visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public RadialMenu grow() {
		super.grow();
		return this;
	}

	@Override
	public RadialMenu grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public RadialMenu stretch() {
		super.stretch();
		return this;
	}

	@Override
	public RadialMenu stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public RadialMenu align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public RadialMenu minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public RadialMenu minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public RadialMenu minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public RadialMenu maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public RadialMenu maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public RadialMenu maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public RadialMenu width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public RadialMenu height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public RadialMenu widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public RadialMenu heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public RadialMenu clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public RadialMenu clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public RadialMenu focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public RadialMenu tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public RadialMenu style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public RadialMenu disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public RadialMenu cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
