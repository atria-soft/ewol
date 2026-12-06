/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.widget.meta.ColorPickerDialog;

/**
 * Call a protected hook of a widget from a test, as the framework does (this class is in the package of
 * {@link Widget}, in the tests only, so the hooks declared there are reachable on any widget). For the tests that
 * reach the inside of a widget; a test of a behaviour drives the widget with real input
 * ({@code test.atriasoft.ewol.UserInput}).
 */
public final class TestAccess {
	private TestAccess() {}

	/**
	 * Give a pointer event to the widget itself (not through its parents).
	 * @param widget the widget
	 * @param event the event
	 * @return true when the widget used it
	 */
	public static boolean onEventInput(final Widget widget, final EventInput event) {
		return widget.onEventInput(event);
	}

	/**
	 * Where the arrow of a sorted column of a tree starts.
	 * @param view the tree
	 * @param before true for a column whose arrow goes before the text (a right-aligned one)
	 * @param xOffset the left of the column
	 * @param colWidth the width of the column
	 * @param textX the left of the text of the header
	 * @return the left of the arrow
	 */
	public static float sortArrowX(final TreeView<?> view, final boolean before, final float xOffset, final float colWidth,
			final float textX) {
		return view.sortArrowX(before, xOffset, colWidth, textX);
	}

	/**
	 * Give a key to the widget itself (not through its parents).
	 * @param widget the widget
	 * @param event the key
	 * @return true when the widget used it
	 */
	public static boolean onEventEntry(final Widget widget, final EventEntry event) {
		return widget.onEventEntry(event);
	}

	/**
	 * Tell the widget it got the focus (its hook only: the focus does not move).
	 * @param widget the widget
	 */
	public static void onGetFocus(final Widget widget) {
		widget.onGetFocus();
	}

	/**
	 * Whether a redraw was asked for since the last call, and forget it (as a drawing does).
	 * @param widget the widget
	 * @return true when the widget had to be drawn again
	 */
	public static boolean consumeRedraw(final Widget widget) {
		return widget.consumeRedraw();
	}

	/**
	 * The widgets a walk of the tree goes through: the children of the widget, and its part for a compound widget
	 * ({@code getChildren()} does not give the parts). For the tests that look for a widget inside another.
	 * @param widget the widget
	 * @return the widgets directly in it
	 */
	public static List<Widget> treeChildren(final Widget widget) {
		return widget.treeChildren();
	}

	/**
	 * The widget that receives the mouse at a position, asked of this widget itself (the hook of its author).
	 * @param widget the widget
	 * @param pos the position in the window, in pixels of the screen
	 * @return the widget found, null if none
	 */
	public static Widget getWidgetAtPos(final Widget widget, final Vector2f pos) {
		return widget.getWidgetAtPos(pos);
	}

	/**
	 * The frame of a whole number field, from its first part to its last.
	 * @param field the number field
	 * @return the start and the stop of the frame
	 */
	public static Vector2f[] frameBounds(final NumberField field) {
		return field.getFrameBounds();
	}

	/**
	 * The corners of a ring drawn out of a frame.
	 * @param radius the corners of the frame
	 * @param offset how far out the ring lies
	 * @return the corners of the ring
	 */
	public static BorderRadius ringRadius(final BorderRadius radius, final float offset) {
		return AbstractBox.ringRadius(radius, offset);
	}

	/**
	 * The scroll of a scrollable widget (a list, a tree), in pixels.
	 * @param widget the widget
	 * @return its scroll origin
	 */
	public static Vector2f scrollOrigin(final ScrollableWidget widget) {
		return widget.scrollOrigin;
	}

	/**
	 * The dialog a color picker opens on a click, on its color, not shown yet.
	 * @param picker the picker
	 * @return a new dialog
	 */
	public static ColorPickerDialog colorPickerDialog(final ColorPicker picker) {
		return picker.createPopup();
	}

	/**
	 * The entry of a number field.
	 * @param field the field
	 * @return its entry
	 */
	public static TextField numberEntry(final NumberField field) {
		return field.widgetEntry;
	}

	/**
	 * The button of a number field that steps down.
	 * @param field the field
	 * @return the button
	 */
	public static Button numberStepDown(final NumberField field) {
		return field.widgetButtonDown;
	}

	/**
	 * The button of a number field that steps up.
	 * @param field the field
	 * @return the button
	 */
	public static Button numberStepUp(final NumberField field) {
		return field.widgetButtonUp;
	}

	/**
	 * A step button of a number field is pressed and held (it steps once, then repeats on the ticks).
	 * @param field the field
	 * @param direction 1 up, -1 down
	 */
	public static void startHold(final NumberField field, final int direction) {
		field.startHold(direction);
	}

	/**
	 * Time passes while a step button is held.
	 * @param field the field
	 * @param seconds the time of the frame
	 */
	public static void holdTick(final NumberField field, final float seconds) {
		field.holdTick(seconds);
	}

	/**
	 * The held step button is released.
	 * @param field the field
	 */
	public static void stopHold(final NumberField field) {
		field.stopHold();
	}

	/**
	 * Whether a step button of a number field is held.
	 * @param field the field
	 * @return true while held
	 */
	public static boolean isHolding(final NumberField field) {
		return field.isHolding();
	}

	/**
	 * The parent of a widget (a container, a widget holding parts, the window).
	 * @param widget the widget
	 * @return its parent, null when it has none
	 */
	public static Widget parentOf(final Widget widget) {
		return widget.getParentWidget();
	}

	/**
	 * Give a cell list the heights of its rows, as its drawing measures them (a test that does not draw).
	 * @param list the list
	 * @param heights the height of each row, in pixels
	 */
	public static void setRowHeights(final AbstractCellList list, final List<Integer> heights) {
		list.listSizeY.clear();
		list.listSizeY.addAll(heights);
	}

	/**
	 * Whether a widget fills the slot its parent gives (it grows or stretches).
	 * @param widget the widget
	 * @return true when it fills the slot
	 */
	public static boolean fillsSlot(final Widget widget) {
		return widget.fillsSlot();
	}

	/**
	 * The widgets with content laid out at 0x0 under a root (the warning of debug).
	 * @param root the root
	 * @param out where they go
	 */
	public static void collectEmptyWidgets(final Widget root, final List<Widget> out) {
		Widget.collectEmptyWidgets(root, out);
	}

	/**
	 * The translation of the camera of a widget's viewport ({@code Widget.cameraTranslation}).
	 * @param width the width of the viewport in pixels
	 * @param height the height of the viewport in pixels
	 * @param offset the scroll offset of the widget
	 * @param downOffsetX the part cut on the left by the parents
	 * @param downOffsetY the part cut at the bottom by the parents
	 * @return the translation
	 */
	public static Vector3f cameraTranslation(final float width, final float height, final Vector2f offset, final int downOffsetX,
			final int downOffsetY) {
		return Widget.cameraTranslation(width, height, offset, downOffsetX, downOffsetY);
	}

	/**
	 * The clip a widget draws itself and its children in (its size, cut by its parent's).
	 * @param widget the widget
	 * @param parentClip the clip of its parent
	 * @return its clip
	 */
	public static DrawProperty clipOf(final Widget widget, final DrawProperty parentClip) {
		return widget.clipOf(parentClip);
	}

	/**
	 * @return the clip of the focus ring noted while a layer was drawn, which the window draws after it; null when
	 *         none waits
	 */
	public static DrawProperty pendingFocusRingClip() {
		return Widget.pendingFocusRingClip();
	}

	/**
	 * The scrolled inside of a text area (it takes the clicks and draws the lines).
	 * @param area the text area
	 * @return its view
	 */
	public static ScrollableWidget textAreaView(final TextArea area) {
		return area.view();
	}

	/**
	 * @param area a text area
	 * @return the line on the screen the cursor is on, 0 at the top
	 */
	public static int textAreaCaretLine(final TextArea area) {
		return area.caretLine();
	}

	/**
	 * @param area a text area
	 * @return the number of lines on the screen (the wrapped lines counted)
	 */
	public static int textAreaLineCount(final TextArea area) {
		return area.model().lineCount();
	}

	/**
	 * @param area a text area
	 * @param line a line on the screen
	 * @return its text
	 */
	public static String textAreaLine(final TextArea area, final int line) {
		return area.model().lineText(line);
	}

	/**
	 * @param area a text area
	 * @return the first line that shows, the number of whole lines that show and the lines the last drawing printed
	 */
	public static int[] textAreaVisible(final TextArea area) {
		final TextAreaView view = area.view();
		return new int[] { view.firstVisibleLine(), view.visibleLines(), view.drawnLines };
	}

	/**
	 * @param area a text area
	 * @return the placeholder its last drawing printed, translated, null when it printed none
	 */
	public static String textAreaPlaceholderShown(final TextArea area) {
		return area.view().drawnPlaceholder;
	}

	/**
	 * @param area a text area
	 * @return the paragraphs its text measured and wrapped so far (each one costs a pass over its characters)
	 */
	public static int textAreaParagraphsWrapped(final TextArea area) {
		return area.model().paragraphsWrapped;
	}

	/**
	 * @param area a text area
	 * @param line a line on the screen
	 * @return where its drawing paints the selection on the line (from, to, from the start of the line), null nowhere
	 */
	public static float[] textAreaSelectionOnLine(final TextArea area, final int line) {
		return area.view().selectionOnLine(line, area.getSelectionStart(), area.getSelectionEnd());
	}

	/**
	 * The position a click lands on in a text of one line, every character as wide (a font that draws them all).
	 * @param text the text
	 * @param charWidth the width of each character (each half of a surrogate pair)
	 * @param x the distance of the click from the start of the line
	 * @return the position
	 */
	public static int textAreaOffsetAt(final String text, final float charWidth, final float x) {
		final TextAreaText model = new TextAreaText(value -> charWidth);
		model.setText(text);
		return model.offsetAt(0, x);
	}

	/**
	 * The lines of a text wrapped at a width, every character as wide.
	 * @param text the text
	 * @param charWidth the width of each character (each half of a surrogate pair)
	 * @param wrapWidth the width the lines wrap at
	 * @return its lines on the screen
	 */
	public static List<String> textAreaWrappedLines(final String text, final float charWidth, final float wrapWidth) {
		final TextAreaText model = new TextAreaText(value -> charWidth);
		model.setText(text);
		model.setWrapWidth(wrapWidth);
		final List<String> lines = new ArrayList<>();
		for (int iii = 0; iii < model.lineCount(); iii++) {
			lines.add(model.lineText(iii));
		}
		return lines;
	}

	/**
	 * @param area a text area
	 * @return the height of a line of its text, in pixels (its font)
	 */
	public static float textAreaLineHeight(final TextArea area) {
		return area.view().lineHeight();
	}

	/**
	 * The point of the window over a position of a text area's text (a click there lands on it).
	 * @param area the text area
	 * @param pos the position in the text, shown on the screen
	 * @return the absolute point, in the middle of the line, just after the character before
	 */
	public static Vector2f textAreaPoint(final TextArea area, final int pos) {
		final TextAreaView view = area.view();
		final TextAreaText model = area.model();
		final int line = model.lineOf(pos, false);
		final float x = view.textLeft() - view.scrollX() + model.xOf(line, pos) + 0.5f;
		final float y = view.textTop() + view.scrollY() - (line + 0.5f) * view.lineHeight();
		return view.getOrigin().add(new Vector2f(x, y));
	}

	/**
	 * The visible frame of a pop-up or a dialog (the frame box inside the veil of a dialog).
	 * @param popup the pop-up
	 * @return its origin (bottom left, absolute) and its size
	 */
	public static Rectangle2f frameOf(final Popup popup) {
		final Widget frame = popup.frameWidget();
		return new Rectangle2f(frame.getOrigin(), frame.getSize());
	}

	/** A rectangle: the origin and the size of a frame. */
	public record Rectangle2f(Vector2f origin, Vector2f size) {
		public float left() {
			return this.origin.x();
		}

		public float bottom() {
			return this.origin.y();
		}

		public float right() {
			return this.origin.x() + this.size.x();
		}

		public float top() {
			return this.origin.y() + this.size.y();
		}
	}
}
