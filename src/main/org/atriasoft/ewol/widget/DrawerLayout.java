/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import org.atriasoft.etk.math.Vector2f;

/**
 * The layout of a {@link Drawer}: its content, and the panel beside it in the push mode (the panel takes its length
 * from the content, which keeps the rest). Internal.
 */
final class DrawerLayout extends MultiContainer {
	/** What the layout asks its owner: the edge of the panel and its length now. */
	interface Metrics {
		DrawerSide side();

		/**
		 * @param whole the length of the layout along the axis of the panel, in pixels
		 * @return the length of the panel, in pixels
		 */
		float length(float whole);
	}

	private final Metrics metrics;
	private Widget content = null;
	private Widget panel = null;

	@Override
	protected boolean childrenStack() {
		return true;
	}

	DrawerLayout(final Metrics metrics) {
		this.metrics = metrics;
		this.propertyStretch = true;
	}

	Widget getContentWidget() {
		return this.content;
	}

	void setContentWidget(final Widget widget) {
		if (this.content == widget) {
			return;
		}
		if (this.content != null) {
			remove(this.content);
		}
		this.content = widget;
		if (widget != null) {
			add(widget);
		}
		requestLayout();
	}

	/** Put the panel beside the content (push mode). */
	void showPanel(final Widget frame) {
		if (this.panel == frame) {
			return;
		}
		hidePanel();
		this.panel = frame;
		add(frame);
		requestLayout();
	}

	/** Take the panel away. */
	void hidePanel() {
		if (this.panel != null) {
			remove(this.panel);
			this.panel = null;
			requestLayout();
		}
	}

	boolean hasPanel() {
		return this.panel != null;
	}

	@Override
	protected void measure() {
		this.minSize = Vector2f.ZERO;
		this.maxSize = Vector2f.MAX_VALUE;
		if (this.content != null) {
			LayoutPass.measure(this.content);
			this.minSize = this.content.getMeasuredMinSize();
		}
		if (this.panel != null) {
			LayoutPass.measure(this.panel);
		}
	}

	@Override
	protected void onLayout() {
		if (this.propertyHide) {
			return;
		}
		final Vector2f origin = this.origin.add(this.offset);
		final Vector2f whole = this.size;
		final DrawerSide side = this.metrics.side();
		float length = 0.0f;
		if (this.panel != null) {
			length = this.metrics.length(side.isVertical() ? whole.x() : whole.y());
		}
		Vector2f panelOrigin = origin;
		Vector2f panelSize = whole;
		Vector2f contentOrigin = origin;
		Vector2f contentSize = whole;
		switch (side) {
		case LEFT:
			panelSize = new Vector2f(length, whole.y());
			contentOrigin = new Vector2f(origin.x() + length, origin.y());
			contentSize = new Vector2f(whole.x() - length, whole.y());
			break;
		case RIGHT:
			panelOrigin = new Vector2f(origin.x() + whole.x() - length, origin.y());
			panelSize = new Vector2f(length, whole.y());
			contentSize = new Vector2f(whole.x() - length, whole.y());
			break;
		case TOP:
			panelOrigin = new Vector2f(origin.x(), origin.y() + whole.y() - length);
			panelSize = new Vector2f(whole.x(), length);
			contentSize = new Vector2f(whole.x(), whole.y() - length);
			break;
		default:
			panelSize = new Vector2f(whole.x(), length);
			contentOrigin = new Vector2f(origin.x(), origin.y() + length);
			contentSize = new Vector2f(whole.x(), whole.y() - length);
			break;
		}
		if (this.content != null) {
			placeChild(this.content, contentOrigin, contentSize);
		}
		if (this.panel != null) {
			placeChild(this.panel, panelOrigin, panelSize);
		}
	}
}
