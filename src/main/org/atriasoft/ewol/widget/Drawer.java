/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;

/**
 * A panel that slides in from one side: a menu, a form, a list of filters.
 * <pre>{@code
 * final Drawer drawer = new Drawer().side(DrawerSide.LEFT).panel(menu).content(page);
 * drawer.onOpen(() -> LOGGER.info("opened"));
 * final Button burger = drawer.hamburger();          // the button that opens it (the Material "menu" icon)
 * }</pre>
 *
 * <p>Two modes ({@link DrawerMode}): {@code OVER} (the default) puts the panel over the window, which is dimmed and
 * holds the keyboard (Tab stays in the panel); Escape, a click on the dimmed part and the close button close it, and
 * the focus goes back to the widget that had it. {@code PUSH} puts the panel beside the content, which gives it room
 * and stays usable; Escape closes it from inside the panel, and the focus goes back too.</p>
 *
 * <p>The slide follows the motion setting: the {@code slide-animation} of the {@code Drawer} and {@code Drawer.veil}
 * styles, instant when the animations are off. The length of the panel is the {@code size} of the {@code Drawer}
 * style (a number of logical pixels), or {@link #setPanelSize(float)}, or a fraction of the window
 * ({@link #setPanelFraction(float)}); it never passes the window.</p>
 *
 * <p>Events are the user's: {@link #onOpen(Runnable)} and {@link #onClose(Runnable)} fire when the user opens (the
 * {@link #hamburger() hamburger}) or closes (Escape, the backdrop, the close button) the drawer. {@link #setOpen}
 * and the other setters emit nothing.</p>
 */
public final class Drawer extends CompoundWidget {
	/** The user opened the drawer. */
	public static final WidgetEvent<Void> OPEN = WidgetEvent.of(Drawer.class, "OPEN");
	/** The user closed the drawer. */
	public static final WidgetEvent<Void> CLOSE = WidgetEvent.of(Drawer.class, "CLOSE");
	/** The default length of the panel, in logical pixels, when the theme says none. */
	public static final float DEFAULT_SIZE = 320.0f;

	private final DrawerLayout layout;
	private final Box frame;
	private final Box panelHolder;
	private final Button closeButton;
	private final Tween pushTween;
	/** The push panel slides out: it leaves the layout when the slide ends. */
	private boolean closingPush = false;
	private DrawerOverlay overlay = null;
	private KeyHook keyHook = null;
	private DrawerSide side = DrawerSide.LEFT;
	private DrawerMode mode = DrawerMode.OVER;
	private boolean open = false;
	private boolean closeOnBackdrop = true;
	private boolean showCloseButton = true;
	private float size = -1.0f;
	private float sizeFraction = -1.0f;
	/** The window shows the overlay because of a call of this drawer: its close listener tells nothing. */
	private boolean programmatic = false;
	/** The widget that had the focus when the push panel opened. */
	private Widget focusBefore = null;

	/** A closed drawer from the left, over the content, with nothing in it. */
	public Drawer() {
		this.propertyStretch = true;
		this.layout = new DrawerLayout(new DrawerLayout.Metrics() {
			@Override
			public DrawerSide side() {
				return Drawer.this.side;
			}

			@Override
			public float length(final float whole) {
				return pushLengthPx(whole);
			}
		});
		setPart(this.layout);
		this.panelHolder = new Box();
		this.panelHolder.setGrow(1.0f);
		this.panelHolder.setStretch(true);
		this.panelHolder.setStyleName("Drawer.content");
		this.closeButton = new Button();
		this.closeButton.setStyleName("Drawer.close");
		final Icon closeIcon = Icon.create("close");
		closeIcon.setIconSize(16);
		this.closeButton.setContent(closeIcon);
		this.closeButton.setTooltip("_T{ewol.drawer.close}");
		this.closeButton.onClick(() -> change(false, true));
		final LinearLayout column = new LinearLayout(LinearLayout.DisplayMode.VERTICAL);
		column.setStretch(true);
		final LinearLayout bar = new LinearLayout(LinearLayout.DisplayMode.HORIZONTAL);
		bar.setAlign(Alignment.RIGHT);
		bar.add(this.closeButton);
		column.add(bar, this.panelHolder);
		this.frame = new Box(column);
		this.frame.setStyleName("Drawer.panel");
		this.frame.setStretch(true);
		this.frame.shortcut("escape", () -> change(false, true));
		this.pushTween = new Tween(this, 1.0f, this::pushStep);
	}

	/** One step of the push slide: the panel leaves the layout when a closing slide reaches its end. */
	private void pushStep() {
		this.layout.requestLayout();
		if (this.closingPush && this.pushTween.get() <= 0.0f) {
			this.closingPush = false;
			this.layout.hidePanel();
		}
	}

	// ========================================================================
	// Content and panel
	// ========================================================================

	/** @return what the drawer opens over or beside, null when none */
	public Widget getContent() {
		return this.layout.getContentWidget();
	}

	/**
	 * Give the page the drawer opens over or beside.
	 * @param content the widget (null for none)
	 */
	public void setContent(final Widget content) {
		this.layout.setContentWidget(content);
	}

	/** @return what is in the panel, null when none */
	public Widget getPanel() {
		return this.panelHolder.getContent();
	}

	/**
	 * Give what the panel shows.
	 * @param panel the widget (null for none)
	 */
	public void setPanel(final Widget panel) {
		if (panel == null) {
			this.panelHolder.clearContent();
		} else {
			this.panelHolder.setContent(panel);
		}
	}

	// ========================================================================
	// Side, mode, size
	// ========================================================================

	/** @return the edge the panel comes from */
	public DrawerSide getSide() {
		return this.side;
	}

	/**
	 * Choose the edge the panel comes from.
	 * @param side the edge (not null)
	 */
	public void setSide(final DrawerSide side) {
		if (side == null) {
			throw new IllegalArgumentException("Drawer.setSide(null)");
		}
		if (this.side == side) {
			return;
		}
		this.side = side;
		if (this.overlay != null) {
			this.overlay.applySide();
		}
		this.layout.requestLayout();
	}

	/** @return over the content, or pushing it aside */
	public DrawerMode getMode() {
		return this.mode;
	}

	/**
	 * Choose how it sits with the content. An open drawer changes mode in place.
	 * @param mode the mode (not null)
	 */
	public void setMode(final DrawerMode mode) {
		if (mode == null) {
			throw new IllegalArgumentException("Drawer.setMode(null)");
		}
		if (this.mode == mode) {
			return;
		}
		final boolean wasOpen = this.open;
		if (this.closingPush) {
			// a panel still sliding out leaves at once
			this.pushTween.jump(0.0f);
		}
		if (wasOpen) {
			apply(false, true);
		}
		this.mode = mode;
		if (wasOpen) {
			apply(true, true);
		}
	}

	/** @return the fixed length asked for, in logical pixels, negative when the theme or the fraction decides */
	public float getPanelSize() {
		return this.size;
	}

	/**
	 * Fix the length of the panel (its width for left and right, its height for top and bottom).
	 * @param size logical pixels, zero or negative to follow the theme ({@code size} of the {@code Drawer} style)
	 */
	public void setPanelSize(final float size) {
		this.size = size;
		this.sizeFraction = -1.0f;
		this.layout.requestLayout();
	}

	/** @return the fraction of the window asked for, negative when none */
	public float getPanelFraction() {
		return this.sizeFraction;
	}

	/**
	 * Give the panel a fraction of the window along its axis.
	 * @param fraction 0 (excluded) to 1; zero or negative to follow the theme
	 */
	public void setPanelFraction(final float fraction) {
		this.sizeFraction = Math.min(1.0f, fraction);
		if (fraction <= 0.0f) {
			// back to the theme: an earlier fixed size does not stay
			this.size = -1.0f;
		}
		this.layout.requestLayout();
	}

	/** @return whether a click on the dimmed part closes the over mode */
	public boolean isCloseOnBackdrop() {
		return this.closeOnBackdrop;
	}

	/** A key offered to the drawer while it is over the page, where the shortcuts of the window do not reach. */
	interface KeyHook {
		boolean offer(KeySpecial special, Character unicodeValue, KeyKeyboard kbMove, boolean isDown);
	}

	/** @param hook who is offered the keys pressed while the over panel is open, null for none */
	void setKeyHook(final KeyHook hook) {
		this.keyHook = hook;
	}

	/** @return true when the hook used the key */
	boolean offerKey(final KeySpecial special, final Character unicodeValue, final KeyKeyboard kbMove, final boolean isDown) {
		return this.keyHook != null && this.keyHook.offer(special, unicodeValue, kbMove, isDown);
	}

	/**
	 * Whether a click on the dimmed part closes the drawer (over mode).
	 * @param close false to keep it open until Escape or the close button
	 */
	public void setCloseOnBackdrop(final boolean close) {
		this.closeOnBackdrop = close;
	}

	/** @return whether the panel shows its close button */
	public boolean isShowCloseButton() {
		return this.showCloseButton;
	}

	/**
	 * Show or hide the close button of the panel.
	 * @param show false to hide it
	 */
	public void setShowCloseButton(final boolean show) {
		this.showCloseButton = show;
		this.closeButton.setVisible(show);
	}

	/**
	 * The length of the panel, in pixels of the window.
	 * @param windowLength the length of the window (or of the container) along the panel's axis, in pixels
	 * @return the length, never more than the window
	 */
	float panelLengthPx(final float windowLength) {
		float length;
		if (this.sizeFraction > 0.0f) {
			length = windowLength * this.sizeFraction;
		} else {
			float logical = this.size;
			if (logical <= 0.0f) {
				logical = getStyle().number("size", StyleState.NORMAL, DEFAULT_SIZE);
			}
			length = px(logical);
		}
		return Math.max(0.0f, Math.min(windowLength, length));
	}

	/** The length of the push panel now: its full length times how far the slide went. */
	float pushLengthPx(final float windowLength) {
		return Math.round(panelLengthPx(windowLength) * this.pushTween.get());
	}

	// ========================================================================
	// Open and close
	// ========================================================================

	/** @return whether the panel is open */
	public boolean isOpen() {
		return this.open;
	}

	/**
	 * Open or close the panel from the program: it emits nothing ({@link #onOpen}, {@link #onClose} are the user's).
	 * @param open true to open
	 */
	public void setOpen(final boolean open) {
		change(open, false);
	}

	/**
	 * A button that toggles the drawer, with the Material {@code menu} icon: the user opening it fires
	 * {@link #onOpen(Runnable)}.
	 * @return a new flat button, named by a tooltip
	 */
	public Button hamburger() {
		final Button button = new Button();
		button.setStyleName("Drawer.hamburger");
		final Icon icon = Icon.create("menu");
		icon.setIconSize(20);
		button.setContent(icon);
		button.setTooltip("_T{ewol.drawer.open}");
		button.onClick(() -> change(!this.open, true));
		return button;
	}

	/** Open or close, from the user or the program. */
	void change(final boolean wanted, final boolean user) {
		if (this.open == wanted) {
			return;
		}
		this.open = wanted;
		apply(wanted, false);
		if (user) {
			emit(wanted ? OPEN : CLOSE);
		}
	}

	private void apply(final boolean wanted, final boolean instant) {
		if (this.mode == DrawerMode.OVER) {
			applyOver(wanted);
		} else {
			applyPush(wanted, instant);
		}
	}

	private void applyOver(final boolean wanted) {
		if (wanted) {
			if (this.overlay == null) {
				this.overlay = new DrawerOverlay(this, this.frame);
				this.overlay.onClose(result -> {
					if (!this.programmatic && this.open) {
						// closed by the window itself: Escape off the panel, the backdrop
						this.open = false;
						emit(CLOSE);
					}
				});
			} else if (this.overlay.getContent() != this.frame) {
				this.overlay.setContent(this.frame);
			}
			this.overlay.applySide();
			if (!this.overlay.isShowing()) {
				this.overlay.show(getWindow());
			}
		} else if (this.overlay != null && this.overlay.isShowing()) {
			this.programmatic = true;
			try {
				this.overlay.close();
			} finally {
				this.programmatic = false;
			}
		}
	}

	private void applyPush(final boolean wanted, final boolean instant) {
		if (wanted) {
			this.focusBefore = getWidgetManager().focusGet();
			if (this.overlay != null && this.overlay.getContent() == this.frame) {
				this.overlay.clearContent();
			}
			this.closingPush = false;
			final boolean wasThere = this.layout.hasPanel();
			this.layout.showPanel(this.frame);
			if (!wasThere) {
				// a panel still sliding out starts again from where it is
				this.pushTween.jump(0.0f);
			}
			if (instant) {
				this.pushTween.jump(1.0f);
			} else {
				this.pushTween.go(1.0f);
			}
		} else {
			final Widget focused = getWidgetManager().focusGet();
			final boolean inside = isInsideFrame(focused);
			this.closingPush = true;
			if (instant) {
				this.pushTween.jump(0.0f);
			} else {
				this.pushTween.go(0.0f);
			}
			if (inside && this.focusBefore != null && !this.focusBefore.isDisposed()) {
				this.focusBefore.requestFocus();
			}
			this.focusBefore = null;
		}
	}

	private boolean isInsideFrame(final Widget widget) {
		for (Widget it = widget; it != null; it = it.getParentWidget()) {
			if (it == this.frame) {
				return true;
			}
		}
		return false;
	}

	// ========================================================================
	// Events and Fluent API
	// ========================================================================

	/**
	 * Listen to the user opening the drawer.
	 * @param listener what to do
	 * @return this drawer
	 */
	public Drawer onOpen(final Runnable listener) {
		subscribe(OPEN, listener);
		return this;
	}

	/**
	 * Listen to the user closing the drawer (Escape, the backdrop, the close button).
	 * @param listener what to do
	 * @return this drawer
	 */
	public Drawer onClose(final Runnable listener) {
		subscribe(CLOSE, listener);
		return this;
	}

	/**
	 * Fluent: the edge the panel comes from.
	 * @param side the edge
	 * @return this drawer
	 */
	public Drawer side(final DrawerSide side) {
		setSide(side);
		return this;
	}

	/**
	 * Fluent: the mode.
	 * @param mode over or push
	 * @return this drawer
	 */
	public Drawer mode(final DrawerMode mode) {
		setMode(mode);
		return this;
	}

	/**
	 * Fluent: the length of the panel in logical pixels.
	 * @param size the length
	 * @return this drawer
	 */
	public Drawer panelSize(final float size) {
		setPanelSize(size);
		return this;
	}

	/**
	 * Fluent: the length of the panel as a fraction of the window.
	 * @param fraction 0 to 1
	 * @return this drawer
	 */
	public Drawer panelFraction(final float fraction) {
		setPanelFraction(fraction);
		return this;
	}

	/**
	 * Fluent: the page.
	 * @param content the widget
	 * @return this drawer
	 */
	public Drawer content(final Widget content) {
		setContent(content);
		return this;
	}

	/**
	 * Fluent: the panel.
	 * @param panel the widget
	 * @return this drawer
	 */
	public Drawer panel(final Widget panel) {
		setPanel(panel);
		return this;
	}

	/**
	 * Fluent: open or close from the program, emitting nothing.
	 * @param open true to open
	 * @return this drawer
	 */
	public Drawer open(final boolean open) {
		setOpen(open);
		return this;
	}

	/**
	 * Fluent: whether the backdrop closes the over mode.
	 * @param close false to keep it
	 * @return this drawer
	 */
	public Drawer closeOnBackdrop(final boolean close) {
		setCloseOnBackdrop(close);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public Drawer onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Drawer onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Drawer id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Drawer tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Drawer tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Drawer shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Drawer visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Drawer grow() {
		super.grow();
		return this;
	}

	@Override
	public Drawer grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Drawer stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Drawer stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Drawer align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Drawer minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Drawer minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Drawer minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Drawer maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Drawer maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Drawer maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Drawer width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Drawer height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Drawer widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Drawer heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Drawer clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Drawer clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Drawer focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Drawer tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Drawer style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Drawer disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Drawer cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
