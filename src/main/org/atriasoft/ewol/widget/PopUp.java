/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.Distance;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.gale.key.KeyStatus;

/**
 * Pop-up Display a sub element in a field inside the whole size (id set in pup-up windows)
 */
public class PopUp extends Box {
	protected boolean propertyCloseOutEvent = false;

	/**
	 * Constructor
	 */
	public PopUp() {
		//super(new Uri("THEME", "shape/PopUp.json", "ewol"));
		this.propertyMinSize = new Dimension2f(new Vector2f(80, 80), Distance.POURCENT);
		this.propertyExpand = Vector2b.FALSE;
	}

	@JsonProperty("out-click-remove")
	@JacksonXmlProperty(isAttribute = true, localName = "out-click-remove")
	public boolean isPropertyCloseOutEvent() {
		return this.propertyCloseOutEvent;
	}

	/**
	 * Whether a position is inside the frame of this pop-up, the part a click does not dismiss.
	 * A pop-up is its own frame; a {@link Dialog}, which fills the window with a veil, answers for
	 * its dialog box.
	 * @param pos the position, in window coordinates
	 * @return true on the frame (its upper bounds excluded)
	 */
	protected boolean isInsideFrame(final Vector2f pos) {
		return pos.x() >= this.origin.x() && pos.x() < this.origin.x() + this.size.x()
				&& pos.y() >= this.origin.y() && pos.y() < this.origin.y() + this.size.y();
	}

	/**
	 * Called when the pop-up closes on a click outside of its frame ({@link #closeOnOutside(boolean)}).
	 * Default: the pop-up is destroyed.
	 */
	protected void onOutsideClick() {
		autoDestroy();
	}

	/**
	 * With the close on outside click, a position outside of the frame belongs to the pop-up (it
	 * would belong to nobody otherwise, and the click would be lost).
	 */
	@Override
	public Widget getWidgetAtPos(final Vector2f pos) {
		if (this.propertyHide) {
			return null;
		}
		if (this.propertyCloseOutEvent && !isInsideFrame(pos)) {
			return this;
		}
		return super.getWidgetAtPos(pos);
	}

	@Override
	public boolean onEventInput(final EventInput event) {
		if (!this.propertyCloseOutEvent) {
			return false;
		}
		// A click (the first button) that ends outside of the frame: the pointer pressed and released there
		if (event.inputId() != 1 || event.status() != KeyStatus.pressSingle) {
			return false;
		}
		if (isInsideFrame(event.pos())) {
			return false;
		}
		onOutsideClick();
		return true;
	}

	public void setPropertyCloseOutEvent(final boolean propertyCloseOutEvent) {
		if (this.propertyCloseOutEvent == propertyCloseOutEvent) {
			return;
		}
		this.propertyCloseOutEvent = propertyCloseOutEvent;
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Create a new PopUp.
	 * @return a new PopUp
	 */
	public static PopUp create() {
		return new PopUp();
	}

	/**
	 * Fluent method to set close on outside click.
	 * @param closeOnOutside true to close when clicking outside
	 * @return this popup for chaining
	 */
	public PopUp closeOnOutside(final boolean closeOnOutside) {
		setPropertyCloseOutEvent(closeOnOutside);
		return this;
	}

	/**
	 * Fluent method to set the content widget.
	 * @param widget the widget to display in popup
	 * @return this popup for chaining
	 */
	public PopUp content(final Widget widget) {
		setSubWidget(widget);
		return this;
	}
}
