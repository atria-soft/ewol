package org.atriasoft.ewol.widget;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.Ewol;

/**
 * A focus trap on any container: the keyboard focus of Tab and Shift+Tab stays inside it while it is active, as it does
 * in a dialog. A box of a form that must be finished first, a panel that is modal for the keyboard only, the content of
 * a wizard step.
 *
 * <pre>{@code
 * final FocusScope scope = FocusScope.of(panel);   // one scope per container, kept by it
 * scope.trap(true);                                // Tab now turns round inside the panel; the focus went in
 * scope.trap(false);                               // free again; the focus went back to where it was
 * }</pre>
 *
 * <p>The scope is a handle on a widget, not a widget: nothing is added to the tree, so the layout does not change and
 * any container works (a {@code Box}, a {@code Column}, the content of a {@code Drawer}, a floating panel).</p>
 *
 * <ul>
 * <li><b>Activation</b> ({@link #trap(boolean) trap(true)}, {@link #activate()}): the focus goes to
 * {@link #initialFocus(Widget) the chosen widget}, else to the first tab stop of the container. A focus already inside
 * stays where it is, unless a widget was chosen. The widget that had the focus is remembered. The focus moves only
 * when the container is reachable now: in the window shown, shown itself, and in the part of the window that owns Tab
 * (a dialog on top owns it). Otherwise the scope is only registered (with the window the container belongs to, shown
 * or not) and the focus is left alone: the next Tab from outside enters the container once it is reachable.</li>
 * <li><b>While active</b>: Tab and Shift+Tab go round the tab stops of the container only (after the last, the first),
 * and a Tab pressed from outside of it enters it. The mouse is not trapped (a click outside moves the focus there);
 * the next Tab brings it back.</li>
 * <li><b>Deactivation</b> ({@code trap(false)}, {@link #deactivate()}) or <b>removal</b> (the container or a widget
 * around it leaves its parent, or is disposed, while the scope is active): the focus goes back to the widget that had it
 * before, if that widget is still attached to a window. The focus goes back only when it is inside the container
 * (or nowhere): a focus the user moved outside is left alone. On removal the scope stops trapping at once, but the
 * focus goes back at the start of the next frame, once the container that took the widget out has finished (a blur
 * listener may change that container); a widget that left with the container is not given the focus.</li>
 * <li><b>Nesting</b>: a scope inside another one wins while both are active. Two scopes that hold each other not: the
 * one that has the focus, else the last activated.</li>
 * <li>A scope on a container that is hidden or disabled is as if it were not there (Tab is left to the rest of the
 * window): it stays active and takes over when the container is shown again.</li>
 * <li>A dialog, a popup, a drawer over the content and a popover are traps already (the window keeps Tab in the one on
 * top): a scope inside one of them works as in the window, inside that overlay.</li>
 * </ul>
 *
 * <p>Changing the state is the code's: nothing is emitted. Activating needs the container to be in the content of a
 * window ({@link IllegalStateException} otherwise): add it first; the window need not be the one shown yet.</p>
 */
public final class FocusScope {
	private final Widget container;
	private Widget initial;
	private WeakReference<Widget> before = new WeakReference<>(null);
	private Window window;

	private FocusScope(final Widget container) {
		this.container = container;
	}

	/**
	 * The scope of a container: the same one at each call.
	 * @param container the widget whose Tab stops make the scope
	 * @return its scope, inactive until {@link #trap(boolean)}
	 * @throws IllegalArgumentException for a null container
	 */
	public static FocusScope of(final Widget container) {
		if (container == null) {
			throw new IllegalArgumentException("FocusScope.of(container): the container is null");
		}
		if (container.focusScope == null) {
			container.focusScope = new FocusScope(container);
		}
		return container.focusScope;
	}

	/** @return the container the scope is on */
	public Widget getContainer() {
		return this.container;
	}

	/** @return whether the scope traps the focus now */
	public boolean isActive() {
		return this.window != null;
	}

	/**
	 * The widget that takes the focus when the scope becomes active.
	 * @return the widget chosen, null for the first tab stop
	 */
	public Widget getInitialFocus() {
		return this.initial;
	}

	/**
	 * Choose the widget that takes the focus when the scope becomes active (null: the first tab stop of the container).
	 * It takes effect at the next activation. A widget that is not in the container, or that cannot be focused then,
	 * is not used: the first tab stop is.
	 * @param widget the widget, or null
	 * @return this scope
	 */
	public FocusScope initialFocus(final Widget widget) {
		this.initial = widget;
		return this;
	}

	/**
	 * Turn the trap on or off.
	 * @param on true to trap the focus in the container, false to release it
	 * @return this scope
	 * @throws IllegalStateException to turn it on when the container is not in a window
	 */
	public FocusScope trap(final boolean on) {
		if (on) {
			activate();
		} else {
			deactivate();
		}
		return this;
	}

	/**
	 * Trap the focus in the container: the focus goes in (see the class), Tab stays inside. Nothing changes when it is
	 * already active.
	 * @return this scope
	 * @throws IllegalStateException when the container is not in a window
	 */
	public FocusScope activate() {
		if (this.window != null) {
			return this;
		}
		final Window current = this.container.getWindow();
		Window own = this.container.findOwnWindow();
		if (own == null && current != null && current.getPopoverManager().hasActivePopovers()) {
			// a container in the content of a popover: drawn on a layer of its own, outside the tree of the window
			own = current;
		}
		if (own == null) {
			throw new IllegalStateException("FocusScope.activate(): the container is not in a window; add it to the "
					+ "content of a window first (a scope is set up on the window the container belongs to, shown or not)");
		}
		this.window = own;
		own.addFocusScope(this);
		final WidgetManager manager = this.container.getWidgetManager();
		final Widget focused = manager.focusGet();
		// the focus moves only when the container is reachable now: in the window shown, shown itself, and in the part of
		// the window that owns Tab (a dialog on top owns it: the scope behind it waits, and Tab enters it later)
		final boolean reachable = own == current && this.container.isShownInTree()
				&& isInside(this.container, own.getTabBase(focused));
		if (!reachable) {
			this.before = new WeakReference<>(null);
			return this;
		}
		final boolean inside = focused != null && isInside(focused, this.container);
		this.before = new WeakReference<>(inside ? null : focused);
		final Widget target = target();
		if (target != null && (!inside || this.initial != null)) {
			manager.focusKeepFromCode(target);
		}
		return this;
	}

	/**
	 * Release the focus: Tab goes through the whole window again, and the focus goes back to the widget that had it before
	 * the scope was activated, if it is still attached and the focus is in the container (or nowhere). Nothing changes when
	 * the scope is not active.
	 * @return this scope
	 */
	public FocusScope deactivate() {
		final Window current = this.window;
		if (current == null) {
			return this;
		}
		this.window = null;
		current.removeFocusScope(this);
		final Widget previous = this.before.get();
		this.before = new WeakReference<>(null);
		giveFocusBack(previous);
		return this;
	}

	/**
	 * The widget leaves: it is the container or holds it. Called by the window, from {@code Widget.removeParent} (or the
	 * end of the widget), while the container that takes the widget out is still going through its children. The scope
	 * stops trapping at once (data only); the focus goes back at the start of the next frame, when the container is done:
	 * moving the focus runs the blur and focus listeners of the application, which may change that very container.
	 */
	void treeLeft() {
		final Window current = this.window;
		if (current == null) {
			return;
		}
		this.window = null;
		current.removeFocusScope(this);
		final Widget previous = this.before.get();
		this.before = new WeakReference<>(null);
		if (previous != null) {
			Ewol.runLater(() -> giveFocusBack(previous));
		}
	}

	/** @return the widget that gets the focus on activation: the chosen one when it can, else the first tab stop */
	private Widget target() {
		if (this.initial != null && this.initial.isFocusable() && !this.initial.isDisabled()
				&& isShownIn(this.initial, this.container)) {
			return this.initial;
		}
		final List<Widget> stops = new ArrayList<>();
		this.container.collectTabStops(stops);
		for (final Widget stop : stops) {
			if (isShownIn(stop, this.container)) {
				return stop;
			}
		}
		return null;
	}

	/**
	 * The focus goes back to the widget that had it before, when it is still in a window (one that left with the
	 * container is not: the parent link is cut by then, which is why a removal waits) and the focus is in the container
	 * or nowhere.
	 */
	private void giveFocusBack(final Widget previous) {
		if (previous == null) {
			return;
		}
		final WidgetManager manager = this.container.getWidgetManager();
		final Widget focused = manager.focusGet();
		final boolean nowhere = focused == null || focused instanceof Window;
		if (!nowhere && !isInside(focused, this.container)) {
			return;
		}
		// the widget must be in the window shown (a scope of another window ending does not move the focus there)
		if (previous.isDisabled() || !previous.isFocusable() || !isAttached(previous)
				|| previous.findOwnWindow() != previous.getWindow()) {
			return;
		}
		manager.focusKeepRestoring(previous);
	}

	/** Whether a widget is the container or inside it. */
	private static boolean isInside(final Widget widget, final Widget container) {
		for (Widget it = widget; it != null; it = it.getParentWidget()) {
			if (it == container) {
				return true;
			}
		}
		return false;
	}

	/** Whether a widget is shown and alive on the way up to the container (the container included). */
	private static boolean isShownIn(final Widget widget, final Widget container) {
		for (Widget it = widget; it != null; it = it.getParentWidget()) {
			if (it.propertyHide || it.isDisposed()) {
				return false;
			}
			if (it == container) {
				return true;
			}
		}
		return false;
	}

	/** Whether a widget is in a window, shown and alive. */
	private static boolean isAttached(final Widget widget) {
		for (Widget it = widget; it != null; it = it.getParentWidget()) {
			if (it.propertyHide || it.isDisposed()) {
				return false;
			}
			if (it instanceof Window) {
				return true;
			}
		}
		return false;
	}

	/**
	 * The scope Tab goes round in, among the active ones under a root: the innermost one; of two that do not hold each
	 * other, the one with the focus, else the later in the list (the last activated). A scope whose container is
	 * hidden, disabled or taken out is passed over.
	 * @param scopes the active scopes, in the order they were activated
	 * @param base the root of the part of the window the focus is in (the pop-up on top, the main widget...)
	 * @param focused the widget that has the focus, null for none
	 * @return the container of the scope, null when none applies
	 */
	static Widget innermost(final List<FocusScope> scopes, final Widget base, final Widget focused) {
		FocusScope best = null;
		for (final FocusScope scope : scopes) {
			final Widget box = scope.container;
			if (box.isDisabled() || !isShownIn(box, base)) {
				continue;
			}
			if (best == null || isInside(box, best.container) && box != best.container) {
				best = scope;
			} else if (isInside(best.container, box)) {
				continue;
			} else if (focused == null || !isInside(focused, best.container) || isInside(focused, box)) {
				best = scope;
			}
		}
		return best == null ? null : best.container;
	}
}
