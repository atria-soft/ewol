package org.atriasoft.ewol.widget;

import org.atriasoft.ewol.theme.StyleState;

/**
 * One box of a {@link PinInput}: a frame (the {@code PinInput.cell} style) around one character. It takes no focus and
 * no input: its input does, and tells it whether it is the box the next character goes to.
 */
final class PinCell extends AbstractBox {
	private static final float DEFAULT_WIDTH = 40.0f;
	private static final float DEFAULT_HEIGHT = 48.0f;

	private final PinInput owner;
	private final Label label = new Label("");
	private boolean current = false;
	private boolean filled = false;

	PinCell(final PinInput owner) {
		this.owner = owner;
		this.label.setAlign(Alignment.CENTER);
		setPart(this.label);
		setFocusable(false);
		setTabStop(false);
		setStyleName("PinInput.cell");
	}

	/**
	 * What the box shows.
	 * @param text the character, or the dot of a secret code, empty for an empty box
	 * @param current whether the next character goes to this box
	 */
	void show(final String text, final boolean current) {
		this.filled = !text.isEmpty();
		if (!this.label.getText().equals(text)) {
			this.label.setText(text);
		}
		if (this.current != current) {
			this.current = current;
		}
		requestRedrawTree();
	}

	boolean isFilled() {
		return this.filled;
	}

	@Override
	protected int getStyleState(final boolean disabled) {
		int state = super.getStyleState(disabled);
		if (this.current && this.owner.isFocused() && !disabled) {
			state |= StyleState.FOCUSED;
		}
		if (this.owner.isInvalid()) {
			state |= StyleState.INVALID;
		}
		if (this.filled) {
			state |= StyleState.CHECKED;
		}
		return state;
	}

	@Override
	protected void measure() {
		setLeastInside(getStyle().number("cell-width", StyleState.NORMAL, DEFAULT_WIDTH),
				getStyle().number("cell-height", StyleState.NORMAL, DEFAULT_HEIGHT));
		super.measure();
	}
}
