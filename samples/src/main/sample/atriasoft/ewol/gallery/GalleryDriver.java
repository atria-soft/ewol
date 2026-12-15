package sample.atriasoft.ewol.gallery;

import java.time.Duration;
import java.util.function.Predicate;

import org.atriasoft.ewol.widget.Widget;

/**
 * What a {@link GalleryScenario} can do to the widget of an entry: the gestures of a user, written once for two
 * drivers. {@code HeadlessGalleryDriver} runs them on {@code HeadlessUi} (the tests: a scenario that cannot find its
 * widget fails), the driver of the site tool runs them on a real window and films it.
 *
 * <p>A widget is found among the widgets that are shown: the window, then the pop-ups, menus and tooltips it opened,
 * so a scenario finds the menu its own click opened.</p>
 */
public interface GalleryDriver {
	/**
	 * Rest the pointer on the center of a widget (a tooltip shows after its delay: {@link #pause(Duration)}).
	 * @param widget the widget
	 * @return this driver
	 */
	GalleryDriver hover(Widget widget);

	/**
	 * Click a widget with the left button, at its center.
	 * @param widget the widget
	 * @return this driver
	 */
	GalleryDriver click(Widget widget);

	/**
	 * Click a widget with the left button, at a point given as fractions of its size (a cell of a table, not its
	 * center).
	 * @param widget the widget
	 * @param fx the horizontal place, 0 the left edge, 1 the right one
	 * @param fy the vertical place, 0 the bottom edge, 1 the top one (as the coordinates of the window)
	 * @return this driver
	 */
	GalleryDriver clickAt(Widget widget, float fx, float fy);

	/**
	 * Type characters: they go to the widget that has the focus.
	 * @param text the text
	 * @return this driver
	 */
	GalleryDriver type(String text);

	/**
	 * Press a key: {@code "enter"}, {@code "escape"}, {@code "down"}, {@code "ctrl+s"}...
	 * @param keys the key and its modifiers joined by {@code +}
	 * @return this driver
	 */
	GalleryDriver press(String keys);

	/**
	 * Let the time pass, frames running (what moves, moves; the film shows it).
	 * @param time how long
	 * @return this driver
	 */
	GalleryDriver pause(Duration time);

	/**
	 * Drag from the center of a widget by an offset, the button held (a slider, a splitter).
	 * @param widget the widget the press starts on
	 * @param dx the horizontal move, in pixels (positive to the right)
	 * @param dy the vertical move, in pixels (positive up, as the coordinates of the window)
	 * @return this driver
	 */
	GalleryDriver drag(Widget widget, float dx, float dy);

	/**
	 * The first widget of a type that is shown and matches.
	 * @param type the class of the widget
	 * @param test what it must match
	 * @param <W> the class of the widget
	 * @return the widget
	 * @throws AssertionError when none is shown
	 */
	<W extends Widget> W find(Class<W> type, Predicate<? super W> test);

	/**
	 * The first widget of a type that is shown.
	 * @param type the class of the widget
	 * @param <W> the class of the widget
	 * @return the widget
	 * @throws AssertionError when none is shown
	 */
	default <W extends Widget> W find(final Class<W> type) {
		return find(type, widget -> true);
	}

	/**
	 * The widget of a type that is shown and has this id.
	 * @param type the class of the widget
	 * @param id the id given with {@code id("...")}
	 * @param <W> the class of the widget
	 * @return the widget
	 * @throws AssertionError when none is shown
	 */
	default <W extends Widget> W findById(final Class<W> type, final String id) {
		return find(type, widget -> id.equals(widget.getId()));
	}

	/**
	 * The button that reads this text.
	 * @param text its text
	 * @return the button
	 * @throws AssertionError when none is shown
	 */
	org.atriasoft.ewol.widget.Button button(String text);
}
