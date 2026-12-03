/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.compositing.Compositing;
import org.atriasoft.ewol.compositing.CompositingDrawing;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.widget.model.ListRole;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AbstractCellList extends ScrollableWidget {
	private static final Logger LOGGER = LoggerFactory.getLogger(AbstractCellList.class);
	// drawing capabilities ....
	protected List<Compositing> listObject = new ArrayList<>();

	protected List<Integer> listSizeX = new ArrayList<>();

	protected List<Integer> listSizeY = new ArrayList<>();
	protected Map<String, Compositing> compositingElements = new HashMap<>();
	// list properties ...
	protected int paddingSizeX = 0;
	protected int paddingSizeY = 0;
	
	protected int displayStartRaw = 0;

	protected int displayCurrentNbLine = 0;

	protected int nbVisibleRaw = 0;

	/** The row selected through {@link #onItemEvent} (mouse or keyboard), -1 for none. */
	private int cursorRow = -1;
	/** The number of rows when cursorRow was set: another count is another content, the row is lost. */
	private int cursorRowCount = 0;
	// function call to display the list :
	
	public AbstractCellList() {
		this.paddingSizeX = 2;
		this.paddingSizeY = 2;
		this.nbVisibleRaw = 0;
		this.propertyCanFocus = true;
		this.propertyTabStop = true;
		setKeyboardRepeat(true);
		this.limitScrolling = new Vector2f(1.0f, 0.5f);
		addComposeElement("drawing", new CompositingGC());
		addComposeElement("text", new CompositingText());
	}
	
	protected void addComposeElement(final String name, final Compositing element) {
		this.compositingElements.put(name, element);
		//this.listObject.add(element);
	}
	
	/**
	 * Calculate an element size to estimate the render size.
	 * @note Does not generate the with the same size.
	 * @param pos Position of column and Raw of the element.
	 * @return The estimate size of the element.
	 */
	protected Vector2f calculateElementSize(final Vector2i pos) {
		if (getComposeElement("text") instanceof final CompositingText tmpText) {
			if (getData(ListRole.Text, pos) instanceof final String myTextToWrite) {
				final Vector2f textSize = tmpText.calculateSize(myTextToWrite);
				//final Vector2i count = getMatrixSize();
				return new Vector2f(textSize.x(), textSize.y() + this.paddingSizeY * 3);
			}
		}
		return Vector2f.ZERO;
	}
	
	@Override
	public void calculateMinMaxSize() {
		/*int fontId = getDefaultFontId();
		int minWidth = ewol::getWidth(fontId, this.label);
		int minHeight = ewol::getHeight(fontId);
		this.minSize.x = 3+minWidth;
		this.minSize.y = 3+minHeight;
		*/
		this.minSize = new Vector2f(200, 150);
	}
	
	protected void clearComposeElement() {
		for (final Entry<String, Compositing> it : this.compositingElements.entrySet()) {
			//it.setValue(null);
			it.getValue().clear();
		}
	}
	
	public void clearObjects() {
		//this.listObject.clear();
	}
	
	/**
	 * Draw the background
	 */
	protected void drawBackground() {
		if (getComposeElement("drawing") instanceof final CompositingDrawing BGObjects) {
			final Color basicBG = getBasicBG();
			BGObjects.setColor(basicBG);
			BGObjects.setPos(Vector2f.ZERO);
			BGObjects.rectangleWidth(new Vector2f(this.size.x(), this.size.y()));
		}
	}
	
	/**
	 * Draw an element in the specific size and position.
	 * @param pos Position of colomn and Raw of the element.
	 * @param start Start display position.
	 * @param size Render raw size
	 * @return The estimate size of the element.
	 */
	protected void drawElement(final Vector2i pos, final Vector2f start, final Vector2f size) {
		if (getData(ListRole.Text, pos) instanceof final String myTextToWrite) {
			if (getData(ListRole.BgColor, pos) instanceof final Color bg) {
				if (getComposeElement("drawing") instanceof final CompositingDrawing BGObjects) {
					BGObjects.setColor(bg);
					BGObjects.setPos(new Vector2f(start.x(), start.y()));
					BGObjects.rectangleWidth(size);
				}
			}
			if (!myTextToWrite.isEmpty()) {
				if (getData(ListRole.FgColor, pos) instanceof final Color fg) {
					if (getComposeElement("text") instanceof final CompositingText tmpText) {
						final int displayPositionY = (int) (start.y() + this.paddingSizeY);
						tmpText.setColor(fg);
						tmpText.setPos(new Vector2f(start.x() + this.paddingSizeX, displayPositionY));
						tmpText.print(myTextToWrite);
					}
				}
			}
		}
	}
	
	protected void flushElements() {
		for (final Entry<String, Compositing> it : this.compositingElements.entrySet()) {
			it.getValue().flush();
		}
		for (final Compositing elem : this.listObject) {
			if (elem != null) {
				elem.flush();
			}
		}
	}
	
	/**
	 * Background of the list: the theme's ("background1" of the widget's style, "AbstractCellList" by default).
	 * @return the color
	 */
	protected Color getBasicBG() {
		return themeColor("background1", Color.WHITE);
	}

	/**
	 * A color of the widget's theme style.
	 * @param key name of the color in the style (text, background1, background2, selected...)
	 * @param fallback color when the theme has none
	 * @return the color
	 */
	protected Color themeColor(final String key, final Color fallback) {
		return getStyle().color(key, getStyleState(), fallback);
	}
	
	protected Compositing getComposeElement(final String name) {
		return this.compositingElements.get(name);
	}
	
	protected Object getData(final ListRole role, final Vector2i pos) {
		switch (role) {
			case Text:
				return "";
			case FgColor:
				return themeColor("text", Color.BLACK);
			case BgColor:
				if (pos.y() % 2 == 0) {
					return themeColor("background1", Color.WHITE);
				}
				return themeColor("background2", Color.GRAY);
			default:
				break;
		}
		return null;
	}
	
	/**
	 * Get the number of colomn and row available in the list
	 * @return Number of colomn and row
	 */
	protected Vector2i getMatrixSize() {
		return new Vector2i(1, 0);
	}
	
	@Override
	protected void onDraw() {
		for (final Entry<String, Compositing> it : this.compositingElements.entrySet()) {
			it.getValue().draw();
		}
		for (final Compositing elem : this.listObject) {
			if (elem != null) {
				elem.draw();
			}
		}
		super.onDraw();
	}
	
	@Override
	public boolean onEventInput(final EventInput event) {
		Vector2f relativePos = relativePosition(new Vector2f(event.pos().x(), event.pos().y()));
		if (super.onEventInput(event)) {
			keepFocus();
			// nothing to do ... done on upper widget ...
			return true;
		}
		if (this.listSizeY.size() == 0) {
			return false;
		}
		relativePos = new Vector2f(relativePos.x() + this.scrollOrigin.x(),
				this.size.y() - relativePos.y() + this.scrollOrigin.y());
		// Find the colomn and the row
		Vector2i pos = Vector2i.ZERO;
		float offsetY = 0;
		for (int iii = 0; iii < this.listSizeY.size() - 1; iii++) {
			final int previous = (int) offsetY;
			offsetY += this.listSizeY.get(iii);
			if (relativePos.y() < offsetY && relativePos.y() >= previous) {
				pos = pos.withY(iii);
				offsetY = previous;
				break;
			}
			if (iii == this.listSizeY.size() - 2 && relativePos.y() >= offsetY) {
				pos = pos.withY(iii + 1);
				break;
			}
		}
		float offsetX = 0;
		for (int iii = 0; iii < this.listSizeX.size() - 1; iii++) {
			final int previous = (int) offsetX;
			offsetX += this.listSizeX.get(iii);
			if (relativePos.x() < offsetX && relativePos.x() >= previous) {
				pos = pos.withX(iii);
				offsetX = previous;
				break;
			}
			if (iii == this.listSizeX.size() - 2 && relativePos.x() >= offsetX) {
				pos = pos.withX(iii + 1);
				break;
			}
		}
		final Vector2f posInternalMouse = relativePos.less(offsetX, offsetY);
		final boolean isUsed = onItemEvent(event, pos, posInternalMouse);
		if (isUsed && event.inputId() == 1
				&& (event.status() == KeyStatus.pressSingle || event.status() == KeyStatus.pressDouble)) {
			this.cursorRow = pos.y();
			this.cursorRowCount = getMatrixSize().y();
			// a click on a row gives the list the focus: the keys go to it, and its selection is drawn
			// with the stronger color of the focused state
			keepFocus();
		}
		return isUsed;
	}
	
	// ========================================================================
	// Keyboard
	// ========================================================================

	/**
	 * The selected row, where the keyboard starts from. The list keeps no selection itself (a
	 * subclass does: it handles the click in {@link #onItemEvent}), so by default it is the last row
	 * a click or a key was used on; a subclass that selects otherwise overrides this.
	 * @return the row, -1 for none
	 */
	protected int getSelectedRow() {
		if (getMatrixSize().y() != this.cursorRowCount) {
			this.cursorRow = -1;
		}
		return this.cursorRow < getMatrixSize().y() ? this.cursorRow : -1;
	}

	/**
	 * Up/Down move the selection, Home/End go to the first/last row, PageUp/PageDown move by a page,
	 * Enter validates the selected row. A move is a click on the row (a single press is sent to
	 * {@link #onItemEvent}), Enter a double click, so a subclass needs nothing more. The row is
	 * scrolled into view. A held key repeats the moves, not Enter.
	 */
	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down) {
			return false;
		}
		final boolean enter = event.type() == KeyKeyboard.CHARACTER && event.getChar() != null
				&& (event.getChar() == '\n' || event.getChar() == '\r');
		final int count = getMatrixSize().y();
		final int current = getSelectedRow();
		switch (event.type()) {
			case UP:
				return count > 0 && selectRow(current < 0 ? count - 1 : current - 1);
			case DOWN:
				return count > 0 && selectRow(current < 0 ? 0 : current + 1);
			case PAGE_UP:
				return count > 0 && selectRow(current < 0 ? 0 : current - rowsPerPage());
			case PAGE_DOWN:
				return count > 0 && selectRow(current < 0 ? 0 : current + rowsPerPage());
			case START:
				return count > 0 && selectRow(0);
			case END:
				return count > 0 && selectRow(count - 1);
			case CHARACTER:
				if (!enter) {
					return false;
				}
				// Not taken without a row, or when the subclass ignores the double click: the dialog
				// around the list then presses its default button
				if (current < 0 || current >= count) {
					return false;
				}
				return event.repeat() || sendRowEvent(current, KeyStatus.pressDouble);
			default:
				return false;
		}
	}

	private int rowsPerPage() {
		final int rowHeight = this.listSizeY.isEmpty() ? 20 : Math.max(1, this.listSizeY.get(0));
		return Math.max(1, (int) (this.size.y() / rowHeight) - 1);
	}

	private boolean selectRow(final int wanted) {
		final int row = Math.max(0, Math.min(getMatrixSize().y() - 1, wanted));
		sendRowEvent(row, KeyStatus.pressSingle);
		this.cursorRow = row;
		this.cursorRowCount = getMatrixSize().y();
		ensureRowVisible(row);
		markToRedraw();
		return true;
	}

	private boolean sendRowEvent(final int row, final KeyStatus status) {
		final EventInput click = new EventInput(KeyType.mouse, status, 1, this.origin, new KeySpecial());
		return onItemEvent(click, new Vector2i(0, row), Vector2f.ZERO);
	}

	/**
	 * Scroll the least so that a row is fully shown (nothing done before the first layout).
	 */
	protected void ensureRowVisible(final int row) {
		if (row < 0 || row >= this.listSizeY.size()) {
			return;
		}
		float top = 0;
		for (int iii = 0; iii < row; iii++) {
			top += this.listSizeY.get(iii);
		}
		final float bottom = top + this.listSizeY.get(row);
		float scroll = this.scrollOrigin.y();
		if (top < scroll) {
			scroll = top;
		} else if (bottom > scroll + this.size.y()) {
			scroll = bottom - this.size.y();
		}
		this.scrollOrigin = this.scrollOrigin.withY(Math.max(0.0f, scroll));
	}

	/**
	 * set a raw visible in the main display
	 * @param _id Id of the raw that might be visible.
	 */
	//void setRawVisible(int _id);
	@Override
	protected void onGetFocus() {
		LOGGER.debug("AbstractCellList get focus");
		// the selection is drawn stronger while the list has the focus
		markToRedraw();
	}
	
	protected boolean onItemEvent(final EventInput event, final Vector2i pos, final Vector2f mousePosition) {
		return false;
	}
	
	@Override
	protected void onLostFocus() {
		LOGGER.debug("AbstractCellList Lost focus");
		markToRedraw();
	}
	
	@Override
	public void onRegenerateDisplay() {
		if (!needRedraw()) {
			return;
		}
		// clean the object list ...
		clearComposeElement();
		// -------------------------------------------------------
		// -- Calculate the size of each element
		// -------------------------------------------------------
		final Vector2i matrixSize = getMatrixSize();
		// set the correct number of element in the List
		this.listSizeX.clear();
		for (int iii = 0; iii < matrixSize.x(); iii++) {
			this.listSizeX.add(0);
		}
		// set the correct number of element in the List
		this.listSizeY.clear();
		for (int iii = 0; iii < matrixSize.y(); iii++) {
			this.listSizeY.add(0);
		}
		// set real values
		for (int yyy = 0; yyy < matrixSize.y(); ++yyy) {
			for (int xxx = 0; xxx < matrixSize.x(); ++xxx) {
				final Vector2i pos = new Vector2i(xxx, yyy);
				final Vector2f elementSize = calculateElementSize(pos);
				if (elementSize.x() > this.listSizeX.get(xxx)) {
					this.listSizeX.set(xxx, (int) elementSize.x());
				}
				if (elementSize.y() > this.listSizeY.get(yyy)) {
					this.listSizeY.set(yyy, (int) elementSize.y());
				}
			}
		}
		// -------------------------------------------------------
		// -- Fill property appliance
		// -------------------------------------------------------
		if (this.propertyFill.x()) {
			int fullSize = 0;
			for (final int size : this.listSizeX) {
				fullSize += size;
			}
			if (fullSize < this.size.x()) {
				// need to expand all elements:
				final int residualAdd = (int) ((this.size.x() - fullSize) / matrixSize.x());
				if (residualAdd != 0) {
					for (int iii = 0; iii < this.listSizeX.size(); iii++) {
						this.listSizeX.set(iii, this.listSizeX.get(iii) + residualAdd);
					}
				}
			}
		}
		/*
		if (propertyFill.y() == true) {
			int fullSize = 0;
			for (auto size: this.listSizeY) {
				fullSize += size;
			}
			if (fullSize < this.size.y() ) {
				// need to expand all elements:
				int residualAdd = (this.size.y() - fullSize) / matrixSize.y();
				if (residualAdd != 0) {
					for (auto size: this.listSizeY) {
						size += residualAdd;
					}
				}
			}
		}
		*/
		// -------------------------------------------------------
		// -- Calculate the start position size of each element
		// -------------------------------------------------------
		final List<Integer> listStartPosX = new ArrayList<>();
		final List<Integer> listStartPosY = new ArrayList<>();
		int lastPositionX = 0;
		for (final Integer size : this.listSizeX) {
			listStartPosX.add(lastPositionX);
			lastPositionX += size;
		}
		int lastPositionY = 0;
		for (final Integer size : this.listSizeY) {
			lastPositionY += size;
			listStartPosY.add(lastPositionY);
		}
		// -------------------------------------------------------
		// -- Update the scrollBar
		// -------------------------------------------------------
		this.maxSize = new Vector2f(lastPositionX, lastPositionY);
		// -------------------------------------------------------
		// -- Clean the background
		// -------------------------------------------------------
		drawBackground();
		// -------------------------------------------------------
		// -- Draw each element
		// -------------------------------------------------------
		for (int yyy = 0; yyy < matrixSize.y(); ++yyy) {
			final float startYposition = this.size.y() + this.scrollOrigin.y() - listStartPosY.get(yyy);
			if (startYposition + this.listSizeY.get(yyy) < 0) {
				// ==> element out of range ==> nothing to display
				break;
			}
			if (startYposition > this.size.y()) {
				// ==> element out of range ==> nothing to display
				continue;
			}
			for (int xxx = 0; xxx < matrixSize.x(); ++xxx) {
				final float startXposition = -this.scrollOrigin.x() + listStartPosX.get(xxx);
				//LOGGER.error("display start: " + startXposition);
				if (startXposition + this.listSizeX.get(xxx) < 0) {
					// ==> element out of range ==> nothing to display
					continue;
				}
				if (startXposition > this.size.x()) {
					// ==> element out of range ==> nothing to display
					break;
				}
				drawElement(new Vector2i(xxx, yyy), new Vector2f(startXposition, startYposition),
						new Vector2f(this.listSizeX.get(xxx), this.listSizeY.get(yyy)));
			}
		}
		// -------------------------------------------------------
		// -- Draw Scrolling widget
		// -------------------------------------------------------
		super.onRegenerateDisplay();
		// flush all compositing drawing
		flushElements();
	}
	
	protected void removeComposeElement() {
		this.compositingElements.clear();
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public AbstractCellList tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public AbstractCellList tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public AbstractCellList expand(final boolean x, final boolean y) {
		super.expand(x, y);
		return this;
	}

	@Override
	public AbstractCellList expandX(final boolean expand) {
		super.expandX(expand);
		return this;
	}

	@Override
	public AbstractCellList expandY(final boolean expand) {
		super.expandY(expand);
		return this;
	}

	@Override
	public AbstractCellList fill(final boolean x, final boolean y) {
		super.fill(x, y);
		return this;
	}

	@Override
	public AbstractCellList fillX(final boolean fill) {
		super.fillX(fill);
		return this;
	}

	@Override
	public AbstractCellList fillY(final boolean fill) {
		super.fillY(fill);
		return this;
	}

	@Override
	public AbstractCellList expandIfFree(final boolean x, final boolean y) {
		super.expandIfFree(x, y);
		return this;
	}

	@Override
	public AbstractCellList expandIfFreeX(final boolean expand) {
		super.expandIfFreeX(expand);
		return this;
	}

	@Override
	public AbstractCellList expandIfFreeY(final boolean expand) {
		super.expandIfFreeY(expand);
		return this;
	}

	@Override
	public AbstractCellList gravity(final Gravity gravity) {
		super.gravity(gravity);
		return this;
	}

	@Override
	public AbstractCellList visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public AbstractCellList minSize(final Dimension2f size) {
		super.minSize(size);
		return this;
	}

	@Override
	public AbstractCellList minSizePixel(final float x, final float y) {
		super.minSizePixel(x, y);
		return this;
	}

	@Override
	public AbstractCellList minSizePixelX(final float x) {
		super.minSizePixelX(x);
		return this;
	}

	@Override
	public AbstractCellList minSizePixelY(final float y) {
		super.minSizePixelY(y);
		return this;
	}

	@Override
	public AbstractCellList maxSize(final Dimension2f size) {
		super.maxSize(size);
		return this;
	}

	@Override
	public AbstractCellList maxSizePixel(final float x, final float y) {
		super.maxSizePixel(x, y);
		return this;
	}

	@Override
	public AbstractCellList maxSizePixelX(final float x) {
		super.maxSizePixelX(x);
		return this;
	}

	@Override
	public AbstractCellList maxSizePixelY(final float y) {
		super.maxSizePixelY(y);
		return this;
	}

	@Override
	public AbstractCellList focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public AbstractCellList tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public AbstractCellList style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public AbstractCellList disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}
	// END fluent overrides
}
