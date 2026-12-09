package sample.atriasoft.ewol.site;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.meta.Popover;

/** Finds the widgets that are shown in a window, in the order of {@code HeadlessUi.find}: overlays first. */
final class WidgetSearch {
	private WidgetSearch() {
	}

	/**
	 * Every widget of a type that is shown and matches: in the tooltip and the popovers first, then in the pop-up on top
	 * (a dialog, a menu), then below, then in the window.
	 * @param window the window
	 * @param type the class of the widget
	 * @param test what it must match
	 * @param <W> the class of the widget
	 * @return the widgets, maybe none
	 */
	static <W extends Widget> List<W> findAll(final Window window, final Class<W> type, final Predicate<? super W> test) {
		final List<W> out = new ArrayList<>();
		final List<Widget> layers = new ArrayList<>(WidgetInternals.treeChildren(window));
		Collections.reverse(layers);
		final List<Widget> over = new ArrayList<>();
		for (final Popover popover : window.getPopoverManager().getActivePopovers()) {
			if (popover.getContent() != null) {
				over.add(popover.getContent());
			}
		}
		Collections.reverse(over);
		if (window.getTooltipManager().getFrame() != null && window.getTooltipManager().isShown()) {
			over.add(0, window.getTooltipManager().getFrame());
		}
		layers.addAll(0, over);
		for (final Widget layer : layers) {
			collect(layer, type, test, out);
		}
		return out;
	}

	/**
	 * Every widget of a type inside a widget (it included), shown or not.
	 * @param root the widget
	 * @param type the class of the widgets
	 * @param <W> the class of the widgets
	 * @return the widgets
	 */
	static <W extends Widget> List<W> within(final Widget root, final Class<W> type) {
		final List<W> out = new ArrayList<>();
		collect(root, type, widget -> true, out);
		return out;
	}

	private static <W extends Widget> void collect(final Widget root, final Class<W> type, final Predicate<? super W> test,
			final List<W> out) {
		if (root == null || !root.isVisible()) {
			return;
		}
		if (type.isInstance(root) && test.test(type.cast(root))) {
			out.add(type.cast(root));
		}
		for (final Widget child : WidgetInternals.treeChildren(root)) {
			collect(child, type, test, out);
		}
	}
}
