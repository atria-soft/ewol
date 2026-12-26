/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.internal.OverlayMotion;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;

/**
 * The over mode of a {@link Drawer}: a pop-up of the window that dims what is behind (the veil, the {@code Drawer.veil}
 * style), holds the keyboard (Tab stays in the panel, Escape closes, the focus goes back where it was) and sits its
 * frame against one edge. Internal: an application uses {@code Drawer}.
 */
final class DrawerOverlay extends Popup {
	/** The style of the veil. */
	static final String VEIL_STYLE = "Drawer.veil";

	private final Drawer drawer;
	private final Widget frame;

	DrawerOverlay(final Drawer drawer, final Widget frame) {
		this.drawer = drawer;
		this.frame = frame;
		setStyleName(VEIL_STYLE);
		// the veil fills the window; the frame is placed against an edge in it
		setStretch(true);
		setFocusable(true);
		setContent(frame);
		setCloseOnOutsideClick(true);
		// the frame slides in from its edge, the veil stays
		OverlayMotion.setFrame(this, frame);
		applySide();
	}

	/** Tell the motion which way the frame comes from. */
	void applySide() {
		final DrawerSide side = this.drawer.getSide();
		OverlayMotion.setSlide(this, side.outX(), side.outY());
	}

	@Override
	protected boolean isInsideFrame(final Vector2f pos) {
		final Vector2f start = this.frame.getOrigin();
		final Vector2f stop = start.add(this.frame.getSize());
		return pos.x() >= start.x() && pos.x() < stop.x() && pos.y() >= start.y() && pos.y() < stop.y();
	}

	/** A click on the veil closes the drawer, unless the application turned it off. */
	@Override
	protected void onOutsideClick() {
		if (this.drawer.isCloseOnBackdrop()) {
			cancel();
		}
	}

	/** The focus may be on the pop-up itself, which has no frame above it: the drawer's hook gets the key. */
	@Override
	protected boolean onEventShortCut(
			final KeySpecial special,
			final Character unicodeValue,
			final KeyKeyboard kbMove,
			final boolean isDown) {
		return this.drawer.offerKey(special, unicodeValue, kbMove, isDown) || super.onEventShortCut(special, unicodeValue, kbMove, isDown);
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
		return this.frame;
	}

	@Override
	protected void onLayout() {
		super.onLayout();
		if (this.propertyHide) {
			return;
		}
		final Vector2f start = this.insidePositionStart;
		final Vector2f window = this.insidePositionStop.less(start);
		final float length = this.drawer.panelLengthPx(this.drawer.getSide().isVertical() ? window.x() : window.y());
		final Vector2f origin;
		final Vector2f size;
		switch (this.drawer.getSide()) {
		case LEFT:
			origin = start;
			size = new Vector2f(length, window.y());
			break;
		case RIGHT:
			origin = new Vector2f(start.x() + window.x() - length, start.y());
			size = new Vector2f(length, window.y());
			break;
		case TOP:
			origin = new Vector2f(start.x(), start.y() + window.y() - length);
			size = new Vector2f(window.x(), length);
			break;
		default:
			origin = start;
			size = new Vector2f(window.x(), length);
			break;
		}
		// placed as computed: its own settings are already in the length
		this.frame.setOrigin(origin);
		this.frame.setSize(size);
		LayoutPass.place(this.frame);
	}
}
