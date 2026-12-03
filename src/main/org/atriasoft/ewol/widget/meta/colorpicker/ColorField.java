/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.colorpicker;

import org.atriasoft.esignal.Signal;
import org.atriasoft.esignal.SignalEmpty;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.gale.key.KeyStatus;

/**
 * A text field of the color picker (the hex code, a channel): an {@link TextField} that tells when it loses the
 * focus (the text is then put in its normal form), steps with up and down (a channel), and shows an invalid text
 * with the {@code invalid} state of the {@code TextField} style (the danger color on its frame).
 */
public class ColorField extends TextField {
	/** The field loses the focus: its text is final. */
	public final SignalEmpty signalCommit = new SignalEmpty();
	/** Up (+1) or down (-1) is pressed; 10 times that with shift. Only if {@link #stepWithArrows} is on. */
	public final Signal<Integer> signalStep = new Signal<>();

	private boolean stepWithArrows = false;
	private boolean invalid = false;

	public ColorField() {
		super();
	}

	public ColorField stepWithArrows(final boolean enable) {
		this.stepWithArrows = enable;
		return this;
	}

	public boolean isInvalid() {
		return this.invalid;
	}

	/**
	 * Show that the text is not a valid value (or not): the frame takes the danger color of the theme.
	 * @param newInvalid true for the invalid state
	 */
	public void setInvalid(final boolean newInvalid) {
		if (this.invalid == newInvalid) {
			return;
		}
		this.invalid = newInvalid;
		markToRedraw();
	}

	@Override
	protected int getStyleState(final boolean disabled) {
		int state = super.getStyleState(disabled);
		if (this.invalid) {
			state |= StyleState.INVALID;
		}
		return state;
	}

	@Override
	protected void onLostFocus() {
		super.onLostFocus();
		this.signalCommit.emit();
	}

	@Override
	public boolean onEventEntry(final EventEntry event) {
		if (this.stepWithArrows && event.status() == KeyStatus.down) {
			final int ten = event.specialKey().getShift() ? 10 : 1;
			switch (event.type()) {
				case UP:
					this.signalStep.emit(ten);
					return true;
				case DOWN:
					this.signalStep.emit(-ten);
					return true;
				default:
					break;
			}
		}
		return super.onEventEntry(event);
	}
}
