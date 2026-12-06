package org.atriasoft.ewol.widget.meta;

import java.lang.ref.WeakReference;
import java.util.function.Consumer;


import org.atriasoft.etk.Color;
import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Matrix4f;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.CloseResult;
import org.atriasoft.ewol.widget.Overlay;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.backend3d.OpenGL;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.atriasoft.ewol.internal.OverlayMotion;
import org.atriasoft.ewol.internal.WidgetInternals;

/**
 * Popover widget that displays contextual content near an anchor point.
 *
 * <p>The popover automatically positions itself (top, bottom, left, right)
 * based on available space, with an arrow pointing toward the anchor.
 * It supports arbitrary child widgets and closes on outside click.</p>
 *
 * <p>Usage pattern follows {@link SelectPopup}: extends Widget, pushed onto
 * the popup stack, manages its own internal Box for visible content.</p>
 */
public final class Popover extends Widget implements Overlay {
	private static final Logger LOGGER = LoggerFactory.getLogger(Popover.class);


	// Configuration
	private PopoverPosition preferredPosition = PopoverPosition.AUTO;
	private Vector2f anchorPoint = Vector2f.ZERO;
	private Vector2f anchorSize = Vector2f.ZERO;
	private boolean closeOnOutsideClick = true;
	private boolean closeOnHoverLeave = false;
	private boolean closeOnAnchorClick = false;
	private boolean managedByParent = false;
	private boolean closedByKey = false;
	// How far the tip of the arrow is from the frame, as wide at its base (12: read at a glance
	// next to the 8 px corners of the frame)
	private float arrowSize = 12.0f;

	// Internal UI
	private final Box popupBox;
	private final CompositingGC arrowDraw = new CompositingGC();

	// Computed state
	private PopoverPosition resolvedPosition = PopoverPosition.BOTTOM;
	private Vector2f popupOrigin = Vector2f.ZERO;
	private Vector2f popupSize = Vector2f.ZERO;
	private Vector2f arrowTip = Vector2f.ZERO;
	private Vector2f arrowBase1 = Vector2f.ZERO;
	private Vector2f arrowBase2 = Vector2f.ZERO;

	// Bounding box covering popup + arrow for hit testing
	private Vector2f hitBoxOrigin = Vector2f.ZERO;
	private Vector2f hitBoxSize = Vector2f.ZERO;

	// Extended zone covering popup + arrow + anchor + margin for hover leave detection
	private static final float HOVER_MARGIN = 5.0f;
	/** How far the base of the arrow goes into the frame: it covers the border line under it. */
	private static final float ARROW_OVERLAP = 1.0f;
	// How far the border of the arrow goes past its fill, per pixel of border: at the tip (its
	// sides meet at about 53 degrees) and along the base
	private static final float ARROW_TIP_BORDER = 2.24f;
	private static final float ARROW_SIDE_BORDER = 1.12f;
	private Vector2f hoverZoneOrigin = Vector2f.ZERO;
	private Vector2f hoverZoneSize = Vector2f.ZERO;

	// Events
	/** The popover closed (Escape, a click outside, its trigger, the code): how it closed. */
	public static final WidgetEvent<CloseResult> CLOSE = WidgetEvent.of(Popover.class, "CLOSE");

	/** The window the popover is shown over, null when it is not shown. */
	private Window shownIn = null;
	/** The widget that had the focus when the popover was shown: it gets it back when the popover closes. */
	private WeakReference<Widget> focusBeforeShow = null;

	public Popover() {
		setFocusable(true);
		setMaxClickCount(1);
		// the layer of the popover is the whole window
		setStretch(true);

		// the frame is not a child of the popover (it takes its own events): it is displayed by it
		this.popupBox = new Box() {
			@Override
			protected Widget displayParent() {
				return Popover.this;
			}

			/**
			 * The frame is not a child of the window: Escape closes the popover when the content did not use it (a
			 * calendar that goes back from its list of months to its days takes it first).
			 */
			@Override
			protected boolean systemEventEntry(final EntrySystem event) {
				final EventEntry key = event.event();
				if (!Popover.this.managedByParent && Popover.this.isShowing() && key.type() == KeyKeyboard.CHARACTER
						&& key.status() == KeyStatus.down && !key.repeat() && key.getChar() != null
						&& key.getChar() == (char) 0x1B) {
					if (!WidgetInternals.offerKey(getWidgetManager().focusGet(), this, key)) {
						Popover.this.closeByKey();
					}
					return true;
				}
				return super.systemEventEntry(event);
			}
		};
		// look: the theme's "Popover.frame" style (color(), borderColor()... win over it)
		this.popupBox.setStyleName("Popover.frame");
		// it opens and closes from the center of its frame
		OverlayMotion.setFrame(this, this.popupBox);
	}

	// ========================================================================
	// Content
	// ========================================================================

	/**
	 * Set the content widget displayed inside the popover.
	 * @param widget the content
	 * @throws IllegalArgumentException when it is null: {@link #clearContent()} empties the popover
	 */
	public void setContent(final Widget widget) {
		if (widget == null) {
			throw new IllegalArgumentException("Popover.setContent(null): clearContent() empties the popover");
		}
		this.popupBox.setContent(widget);
	}

	/**
	 * @return the content widget of the popover, null when it has none
	 */
	public Widget getContent() {
		return this.popupBox.getContent();
	}

	/**
	 * Take the content out of the popover (it is not destroyed).
	 */
	public void clearContent() {
		this.popupBox.clearContent();
	}

	// ========================================================================
	// Size calculation
	// ========================================================================

	@Override
	protected void measure() {
		this.minSize = Vector2f.ZERO;
		this.maxSize = new Vector2f(Float.MAX_VALUE, Float.MAX_VALUE);
		WidgetInternals.measure(this.popupBox);
	}

	// ========================================================================
	// Layout / positioning
	// ========================================================================

	@Override
	protected void onLayout() {
		requestRedraw();

		WidgetInternals.measure(this.popupBox);
		final Vector2f popupMinSize = this.popupBox.getMeasuredMinSize();

		final float popupWidth = popupMinSize.x();
		float popupHeight = popupMinSize.y();

		// Resolve position
		this.resolvedPosition = resolvePosition(popupWidth, popupHeight);

		// Calculate anchor center
		final float anchorCenterX = this.anchorPoint.x() + this.anchorSize.x() * 0.5f;
		final float anchorCenterY = this.anchorPoint.y() + this.anchorSize.y() * 0.5f;

		// Calculate popup origin based on resolved position
		this.popupSize = new Vector2f(popupWidth, popupHeight);
		this.popupOrigin = originFor(this.anchorPoint, this.anchorSize);

		// Calculate arrow vertices
		calculateArrowVertices(anchorCenterX, anchorCenterY);

		// Calculate hit box (bounding box of popup + arrow)
		calculateHitBox();

		// Calculate extended hover zone (hitBox UNION anchor + margin)
		calculateHoverZone();

		// Position and size the popup box
		WidgetInternals.setOrigin(this.popupBox, this.popupOrigin);
		WidgetInternals.setSize(this.popupBox, this.popupSize);
		WidgetInternals.onLayout(this.popupBox);
	}

	/**
	 * Fast relocation: move the popover to a new anchor point without
	 * recalculating sizes. Only the position, arrow, and hit boxes are updated.
	 * Used by follow-mouse mode for instant tracking.
	 */
	void relocateToAnchor(final Vector2f newAnchorPoint) {
		this.anchorPoint = newAnchorPoint;
		this.anchorSize = Vector2f.ZERO;

		final float anchorCenterX = newAnchorPoint.x();
		final float anchorCenterY = newAnchorPoint.y();

		// Reuse existing popup size — only recompute origin
		this.popupOrigin = originFor(newAnchorPoint, Vector2f.ZERO);

		// Recalculate arrow, hit box, hover zone
		calculateArrowVertices(anchorCenterX, anchorCenterY);
		calculateHitBox();
		calculateHoverZone();

		// Move the popup box and propagate to children (size unchanged)
		WidgetInternals.setOrigin(this.popupBox, this.popupOrigin);
		WidgetInternals.onLayout(this.popupBox);

		requestRedraw();
	}

	/**
	 * The margin of the frame box: its frame is drawn inside it (the room of its shadow), so the
	 * frame, not the margin, is placed against the anchor and carries the arrow.
	 * @return the margin in pixels
	 */
	private Insets frameMargin() {
		return this.popupBox.getMarginPx();
	}

	/**
	 * The origin of the popup box (of {@link #popupSize}) on a side of an anchor, in the window.
	 * Coordinate system: Y=0 at bottom, Y increases upward.
	 * @param anchor the bottom-left corner of the anchor
	 * @param anchorArea the size of the anchor (zero for a point)
	 * @return the origin, kept inside the window
	 */
	private Vector2f originFor(final Vector2f anchor, final Vector2f anchorArea) {
		final Insets margin = frameMargin();
		final float popupWidth = this.popupSize.x();
		final float popupHeight = this.popupSize.y();
		final float anchorCenterX = anchor.x() + anchorArea.x() * 0.5f;
		final float anchorCenterY = anchor.y() + anchorArea.y() * 0.5f;
		// the frame centered on the anchor (the margins may differ on both sides)
		final float centeredX = anchorCenterX - popupWidth * 0.5f - (margin.left() - margin.right()) * 0.5f;
		final float centeredY = anchorCenterY - popupHeight * 0.5f - (margin.bottom() - margin.top()) * 0.5f;
		float originX;
		float originY;
		switch (this.resolvedPosition) {
			case TOP:
				// Popup above anchor, arrow points down
				originX = centeredX;
				originY = anchor.y() + anchorArea.y() + px(this.arrowSize) - margin.bottom();
				break;
			case LEFT:
				// Popup left of anchor, arrow points right
				originX = anchor.x() - px(this.arrowSize) - popupWidth + margin.right();
				originY = centeredY;
				break;
			case RIGHT:
				// Popup right of anchor, arrow points left
				originX = anchor.x() + anchorArea.x() + px(this.arrowSize) - margin.left();
				originY = centeredY;
				break;
			case BOTTOM:
			default:
				// Popup below anchor, arrow points up
				originX = centeredX;
				originY = anchor.y() - px(this.arrowSize) - popupHeight + margin.top();
				break;
		}
		// Clamp to window bounds
		originX = Math.max(0, Math.min(originX, this.size.x() - popupWidth));
		originY = Math.max(0, Math.min(originY, this.size.y() - popupHeight));
		return new Vector2f(originX, originY);
	}

	/**
	 * Resolve the best position for the popover based on available space.
	 */
	private PopoverPosition resolvePosition(final float popupWidth, final float popupHeight) {
		if (this.preferredPosition != PopoverPosition.AUTO) {
			return this.preferredPosition;
		}

		final float neededVertical = popupHeight + px(this.arrowSize);
		final float neededHorizontal = popupWidth + px(this.arrowSize);

		// Available space in each direction
		final float spaceBelow = this.anchorPoint.y();
		final float spaceAbove = this.size.y() - (this.anchorPoint.y() + this.anchorSize.y());
		final float spaceLeft = this.anchorPoint.x();
		final float spaceRight = this.size.x() - (this.anchorPoint.x() + this.anchorSize.x());

		// Priority: BOTTOM > TOP > RIGHT > LEFT
		if (spaceBelow >= neededVertical) {
			return PopoverPosition.BOTTOM;
		}
		if (spaceAbove >= neededVertical) {
			return PopoverPosition.TOP;
		}
		if (spaceRight >= neededHorizontal) {
			return PopoverPosition.RIGHT;
		}
		if (spaceLeft >= neededHorizontal) {
			return PopoverPosition.LEFT;
		}

		// Nothing fits perfectly - pick the direction with most space
		float maxSpace = spaceBelow;
		PopoverPosition best = PopoverPosition.BOTTOM;
		if (spaceAbove > maxSpace) {
			maxSpace = spaceAbove;
			best = PopoverPosition.TOP;
		}
		if (spaceRight > maxSpace) {
			maxSpace = spaceRight;
			best = PopoverPosition.RIGHT;
		}
		if (spaceLeft > maxSpace) {
			best = PopoverPosition.LEFT;
		}
		return best;
	}

	/**
	 * Calculate the three vertices of the arrow triangle.
	 */
	private void calculateArrowVertices(final float anchorCenterX, final float anchorCenterY) {
		final float halfArrow = px(this.arrowSize) * 0.5f;
		// The arrow leaves the frame (inside the margin), its base over the frame's border line
		final Insets margin = frameMargin();
		final float frameLeft = this.popupOrigin.x() + margin.left();
		final float frameRight = this.popupOrigin.x() + this.popupSize.x() - margin.right();
		final float frameBottom = this.popupOrigin.y() + margin.bottom();
		final float frameTop = this.popupOrigin.y() + this.popupSize.y() - margin.top();

		// Clamp arrow tip position to the popup edge range
		switch (this.resolvedPosition) {
			case BOTTOM:
				// Arrow points UP from top edge of popup toward anchor
				float tipX = Math.max(frameLeft + halfArrow, Math.min(anchorCenterX, frameRight - halfArrow));
				float tipY = frameTop + px(this.arrowSize);
				this.arrowTip = new Vector2f(tipX, tipY);
				this.arrowBase1 = new Vector2f(tipX - halfArrow, frameTop - px(ARROW_OVERLAP));
				this.arrowBase2 = new Vector2f(tipX + halfArrow, frameTop - px(ARROW_OVERLAP));
				break;
			case TOP:
				// Arrow points DOWN from bottom edge of popup toward anchor
				tipX = Math.max(frameLeft + halfArrow, Math.min(anchorCenterX, frameRight - halfArrow));
				tipY = frameBottom - px(this.arrowSize);
				this.arrowTip = new Vector2f(tipX, tipY);
				this.arrowBase1 = new Vector2f(tipX - halfArrow, frameBottom + px(ARROW_OVERLAP));
				this.arrowBase2 = new Vector2f(tipX + halfArrow, frameBottom + px(ARROW_OVERLAP));
				break;
			case LEFT:
				// Arrow points RIGHT from right edge of popup toward anchor
				tipX = frameRight + px(this.arrowSize);
				tipY = Math.max(frameBottom + halfArrow, Math.min(anchorCenterY, frameTop - halfArrow));
				this.arrowTip = new Vector2f(tipX, tipY);
				this.arrowBase1 = new Vector2f(frameRight - px(ARROW_OVERLAP), tipY - halfArrow);
				this.arrowBase2 = new Vector2f(frameRight - px(ARROW_OVERLAP), tipY + halfArrow);
				break;
			case RIGHT:
				// Arrow points LEFT from left edge of popup toward anchor
				tipX = frameLeft - px(this.arrowSize);
				tipY = Math.max(frameBottom + halfArrow, Math.min(anchorCenterY, frameTop - halfArrow));
				this.arrowTip = new Vector2f(tipX, tipY);
				this.arrowBase1 = new Vector2f(frameLeft + px(ARROW_OVERLAP), tipY - halfArrow);
				this.arrowBase2 = new Vector2f(frameLeft + px(ARROW_OVERLAP), tipY + halfArrow);
				break;
			default:
				break;
		}
	}

	/**
	 * Calculate bounding box covering both popup and arrow for hit testing.
	 */
	private void calculateHitBox() {
		final float minX = Math.min(this.popupOrigin.x(),
				Math.min(this.arrowTip.x(), Math.min(this.arrowBase1.x(), this.arrowBase2.x())));
		final float minY = Math.min(this.popupOrigin.y(),
				Math.min(this.arrowTip.y(), Math.min(this.arrowBase1.y(), this.arrowBase2.y())));
		final float maxX = Math.max(this.popupOrigin.x() + this.popupSize.x(),
				Math.max(this.arrowTip.x(), Math.max(this.arrowBase1.x(), this.arrowBase2.x())));
		final float maxY = Math.max(this.popupOrigin.y() + this.popupSize.y(),
				Math.max(this.arrowTip.y(), Math.max(this.arrowBase1.y(), this.arrowBase2.y())));
		// with the room of the border of the arrow, past its tip
		final float pad = ARROW_TIP_BORDER * this.popupBox.getBorderWidthPx().top();
		this.hitBoxOrigin = new Vector2f(minX - pad, minY - pad);
		this.hitBoxSize = new Vector2f(maxX - minX + 2.0f * pad, maxY - minY + 2.0f * pad);
	}

	/**
	 * Calculate extended hover zone = bounding box of (hitBox UNION anchor) + margin.
	 * This covers the gap between popup and anchor (arrow zone) so the mouse
	 * can travel between them without triggering a close.
	 */
	private void calculateHoverZone() {
		final float minX = Math.max(0, Math.min(this.hitBoxOrigin.x(), this.anchorPoint.x()) - px(HOVER_MARGIN));
		final float minY = Math.max(0, Math.min(this.hitBoxOrigin.y(), this.anchorPoint.y()) - px(HOVER_MARGIN));
		final float maxX = Math.min(this.size.x(),
				Math.max(this.hitBoxOrigin.x() + this.hitBoxSize.x(),
						this.anchorPoint.x() + this.anchorSize.x()) + px(HOVER_MARGIN));
		final float maxY = Math.min(this.size.y(),
				Math.max(this.hitBoxOrigin.y() + this.hitBoxSize.y(),
						this.anchorPoint.y() + this.anchorSize.y()) + px(HOVER_MARGIN));
		this.hoverZoneOrigin = new Vector2f(minX, minY);
		this.hoverZoneSize = new Vector2f(maxX - minX, maxY - minY);
	}

	// ========================================================================
	// Rendering
	// ========================================================================

	@Override
	protected void onRegenerateDisplay() {
		if (!consumeRedraw()) {
			return;
		}
		// Regenerate popup box
		this.popupBox.requestRedraw();
		WidgetInternals.systemRegenerateDisplay(this.popupBox);

		// Regenerate arrow triangle, in the coordinates of the hit box: systemDraw draws it in a
		// viewport limited to that box
		this.arrowDraw.clear();
		// Its border first, the frame's: a slightly larger triangle under the fill, so that the arrow
		// stands out of a surface of the same color, like the frame does
		final Color borderColor = this.popupBox.getBorderColor();
		final float borderWidth = this.popupBox.getBorderWidthPx().top();
		if (borderColor != null && borderColor.a() > 0.0f && borderWidth > 0.0f) {
			final Vector2f baseMiddle = this.arrowBase1.add(this.arrowBase2).multiply(0.5f);
			final Vector2f outward = this.arrowTip.less(baseMiddle).normalize();
			final Vector2f along = this.arrowBase2.less(this.arrowBase1).normalize();
			this.arrowDraw.setColor(borderColor);
			this.arrowDraw.setPos(this.arrowTip.add(outward.multiply(borderWidth * ARROW_TIP_BORDER))
					.less(this.hitBoxOrigin));
			this.arrowDraw.addVertex();
			this.arrowDraw.setPos(this.arrowBase1.less(along.multiply(borderWidth * ARROW_SIDE_BORDER))
					.less(this.hitBoxOrigin));
			this.arrowDraw.addVertex();
			this.arrowDraw.setPos(this.arrowBase2.add(along.multiply(borderWidth * ARROW_SIDE_BORDER))
					.less(this.hitBoxOrigin));
			this.arrowDraw.addVertex();
		}
		this.arrowDraw.setColor(this.popupBox.getBackground());
		this.arrowDraw.setPos(this.arrowTip.less(this.hitBoxOrigin));
		this.arrowDraw.addVertex();
		this.arrowDraw.setPos(this.arrowBase1.less(this.hitBoxOrigin));
		this.arrowDraw.addVertex();
		this.arrowDraw.setPos(this.arrowBase2.less(this.hitBoxOrigin));
		this.arrowDraw.addVertex();
		this.arrowDraw.flush();
	}

	@Override
	protected void systemDraw(final DrawProperty displayProp) {
		if (!isVisible()) {
			return;
		}
		// Draw the popup box clipped to its region (same pattern as SelectPopup)
		final DrawProperty clippedProp = displayProp.withLimit(this.popupOrigin, this.popupSize);
		WidgetInternals.systemDraw(this.popupBox, clippedProp);

		// Draw arrow in a viewport limited to the hitBox area (popup + arrow zone).
		// We replicate the viewport/matrix setup from Widget.systemDrawWidget()
		// scoped to the hitBox to avoid setting a full-window viewport.
		final DrawProperty arrowClip = displayProp.withLimit(this.hitBoxOrigin, this.hitBoxSize);
		if (arrowClip.size().x() > 0 && arrowClip.size().y() > 0) {
			OverlayMotion.setViewPort(this.popupBox, arrowClip.origin(), arrowClip.size());
			final Vector2i downOffset = Vector2i.min(
					new Vector2i((int) (this.hitBoxOrigin.x() - arrowClip.origin().x()),
							(int) (this.hitBoxOrigin.y() - arrowClip.origin().y())),
					Vector2i.ZERO);
			final Matrix4f tmpTranslate = Matrix4f.createMatrixTranslate(
					new Vector3f(-arrowClip.size().x() / 2 + downOffset.x(),
							-arrowClip.size().y() / 2 + downOffset.y(), -1.0f).clipInteger());
			final Matrix4f tmpProjection = Matrix4f.createMatrixOrtho(
					-arrowClip.size().x() / 2, arrowClip.size().x() / 2,
					-arrowClip.size().y() / 2, arrowClip.size().y() / 2, -500, 500);
			OpenGL.push();
			OpenGL.setMatrix(tmpProjection);
			OpenGL.setCameraMatrix(tmpTranslate);
			this.arrowDraw.draw(true);
			OpenGL.pop();
		}
	}

	// ========================================================================
	// Event handling
	// ========================================================================

	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		if (!isVisible()) {
			return null;
		}
		// In managed mode, the popover is purely visual — it never intercepts
		// events. The parent (PopoverTrigger) handles the full lifecycle.
		if (this.managedByParent) {
			return null;
		}
		// Only a popover that closes on a click outside, or when the mouse leaves, has to see the
		// events of the whole window. Without them it takes just its own area: a popover that stays
		// open must not block the window under it.
		if (this.closeOnOutsideClick || this.closeOnHoverLeave) {
			return this;
		}
		return isInsideHitBox(pos) || isInsideAnchor(pos) ? this : null;
	}

	@Override
	protected boolean systemEventInput(final InputSystem event) {
		final Vector2f pos = event.event().pos();
		final boolean insidePopup = isInsidePopup(pos);

		if (onEventInput(event.event())) {
			return true;
		}
		// If inside popup, forward event to the popup box children
		final Widget target = insidePopup ? hitChild(this.popupBox, pos) : null;
		final boolean forward = target != null && target != this && target != this.popupBox;
		// the widget the pointer is on (not the popover that got the event) gives the tooltip
		notifyTooltipPointer(event, forward ? target : null);
		if (forward) {
			return WidgetInternals.systemEventInput(target, event);
		}
		return false;
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		final boolean insideHitBox = isInsideHitBox(event.pos());
		final boolean insideAnchor = isInsideAnchor(event.pos());
		final boolean insideAny = insideHitBox || insideAnchor;

		// Close on outside click
		if (!insideAny && this.closeOnOutsideClick
				&& event.inputId() == 1
				&& event.status() == KeyStatus.pressSingle) {
			LOGGER.debug("Click outside popover - closing");
			close();
			return true;
		}
		// A press on the anchor closes it: the widget that opened the popover toggles it. The popover takes the press
		// (the anchor under it never sees it), so it can not open the popover again.
		if (this.closeOnAnchorClick && insideAnchor && !insideHitBox
				&& event.inputId() == 1
				&& event.status() == KeyStatus.pressSingle) {
			LOGGER.debug("Click on the anchor - closing");
			close();
			return true;
		}
		// Close when hover leaves the extended zone (popup + arrow + anchor + margin)
		if (this.closeOnHoverLeave && event.inputId() == 0) {
			if (!isInsideHoverZone(event.pos())) {
				LOGGER.debug("Hover left extended zone - closing");
				close();
				return true;
			}
		}
		return false;
	}

	/**
	 * Check if position is inside the popup box.
	 */
	private boolean isInsidePopup(final Vector2f pos) {
		return pos.x() >= this.popupOrigin.x()
				&& pos.x() <= this.popupOrigin.x() + this.popupSize.x()
				&& pos.y() >= this.popupOrigin.y()
				&& pos.y() <= this.popupOrigin.y() + this.popupSize.y();
	}

	/**
	 * Check if position is inside the anchor widget area.
	 */
	private boolean isInsideAnchor(final Vector2f pos) {
		return pos.x() >= this.anchorPoint.x()
				&& pos.x() <= this.anchorPoint.x() + this.anchorSize.x()
				&& pos.y() >= this.anchorPoint.y()
				&& pos.y() <= this.anchorPoint.y() + this.anchorSize.y();
	}

	/**
	 * Check if position is inside the bounding box covering popup + arrow.
	 */
	boolean isInsideHitBox(final Vector2f pos) {
		return pos.x() >= this.hitBoxOrigin.x()
				&& pos.x() <= this.hitBoxOrigin.x() + this.hitBoxSize.x()
				&& pos.y() >= this.hitBoxOrigin.y()
				&& pos.y() <= this.hitBoxOrigin.y() + this.hitBoxSize.y();
	}

	/**
	 * Check if position is inside the extended hover zone
	 * (popup + arrow + anchor + margin).
	 */
	boolean isInsideHoverZone(final Vector2f pos) {
		return pos.x() >= this.hoverZoneOrigin.x()
				&& pos.x() <= this.hoverZoneOrigin.x() + this.hoverZoneSize.x()
				&& pos.y() >= this.hoverZoneOrigin.y()
				&& pos.y() <= this.hoverZoneOrigin.y() + this.hoverZoneSize.y();
	}

	// ========================================================================
	// Lifecycle
	// ========================================================================

	/**
	 * Close the popover because the user asked it with the keyboard (Escape). A trigger then does not
	 * open it again while the mouse stays on it.
	 */
	void closeByKey() {
		this.closedByKey = true;
		close();
	}

	/**
	 * @return true when the popover was closed with {@link #closeByKey()}
	 */
	public boolean isClosedByKey() {
		return this.closedByKey;
	}

	@Override
	public void close() {
		close(CloseResult.CANCELLED);
	}

	/**
	 * Close the popover: it leaves the popover layer, then {@link #CLOSE} is emitted. Nothing when it is not shown.
	 * @param result how it closed
	 */
	@Override
	public void close(final CloseResult result) {
		Overlay.checkResult(result);
		final Window window = this.shownIn;
		if (window == null) {
			return;
		}
		this.shownIn = null;
		window.getPopoverManager().remove(this);
		// the focus that was in the popover goes back (the keys must not reach a widget nobody sees)
		final Widget before = this.focusBeforeShow == null ? null : this.focusBeforeShow.get();
		this.focusBeforeShow = null;
		WidgetInternals.focusAfterLayerClosed(window, this, before);
		emit(CLOSE, result);
	}

	@Override
	public boolean isShowing() {
		return this.shownIn != null;
	}

	/** The window the popover is shown over (it has no parent), null when it is not shown: what its content is in. */
	@Override
	protected Widget displayParent() {
		return this.shownIn;
	}

	/** A popover destroyed while it is shown closes first ({@link CloseResult#CANCELLED}): its listeners hear it. */
	@Override
	protected void onDispose() {
		close();
		super.onDispose();
	}

	/**
	 * Show the popover over the window of the context, in the popover layer (above the dialogs).
	 * @return this popover for chaining
	 */
	@Override
	public Popover show() {
		return show(Overlay.currentWindow(this));
	}

	/**
	 * Show the popover over a window, in its popover layer (above the dialogs).
	 * @param window the window (not null)
	 * @return this popover for chaining
	 */
	@Override
	public Popover show(final Window window) {
		Overlay.checkWindow(window);
		Overlay.checkNotDestroyed(this);
		if (this.shownIn == window) {
			return this;
		}
		if (this.shownIn != null) {
			throw new IllegalStateException("The popover is shown over another window: close() it first");
		}
		this.closedByKey = false;
		this.shownIn = window;
		this.focusBeforeShow = new WeakReference<>(getWidgetManager().focusGet());
		window.getPopoverManager().show(this);
		return this;
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	public static Popover create() {
		return new Popover();
	}

	/**
	 * Show a popover at a mouse position.
	 */
	public static Popover showAt(final Vector2f mousePos, final Widget content) {
		return Popover.create()
				.content(content)
				.anchor(mousePos)
				.show();
	}

	/**
	 * Show a popover anchored to a widget.
	 */
	public static Popover showAt(final Vector2f origin, final Vector2f size,
			final Widget content, final PopoverPosition position) {
		return Popover.create()
				.content(content)
				.anchor(origin, size)
				.position(position)
				.show();
	}

	public Popover content(final Widget widget) {
		setContent(widget);
		return this;
	}

	public Popover anchor(final Vector2f point) {
		this.anchorPoint = point;
		this.anchorSize = Vector2f.ZERO;
		return this;
	}

	public Popover anchor(final Vector2f origin, final Vector2f size) {
		this.anchorPoint = origin;
		this.anchorSize = size;
		return this;
	}

	public Popover position(final PopoverPosition position) {
		this.preferredPosition = position;
		return this;
	}

	public Popover closeOnOutsideClick(final boolean close) {
		this.closeOnOutsideClick = close;
		return this;
	}

	/**
	 * Close the popover on a press on its anchor. The popover takes every press around it, so without this option
	 * the anchor is dead while it is open; with it the widget that opened the popover toggles it (a date button, a
	 * menu button). Off by default.
	 * @param close true to close on a press on the anchor
	 * @return this popover
	 */
	public Popover closeOnAnchorClick(final boolean close) {
		this.closeOnAnchorClick = close;
		return this;
	}

	/**
	 * @param point a point of the window
	 * @return whether a press there closes the popover as a press on its anchor ({@link #closeOnAnchorClick})
	 */
	public boolean closesOnAnchorPress(final Vector2f point) {
		return this.closeOnAnchorClick && isInsideAnchor(point) && !isInsideHitBox(point);
	}

	public Popover closeOnHoverLeave(final boolean close) {
		this.closeOnHoverLeave = close;
		return this;
	}

	/**
	 * Set managed mode: the popover lifecycle is controlled by an external parent
	 * (e.g. PopoverTrigger). In managed mode, the popover only intercepts events
	 * inside the popup content area, letting events outside pass through to the
	 * widget tree below.
	 */
	public Popover managed(final boolean managed) {
		this.managedByParent = managed;
		return this;
	}

	/**
	 * @return true when a parent (a PopoverTrigger) controls the lifecycle: a tooltip
	 */
	public boolean isManaged() {
		return this.managedByParent;
	}

	public Popover arrowSize(final float size) {
		this.arrowSize = size;
		return this;
	}

	public Popover color(final Color color) {
		this.popupBox.setBackground(color);
		return this;
	}

	public Popover borderColor(final Color color) {
		this.popupBox.setBorderColor(color);
		return this;
	}

	public Popover borderWidth(final Insets width) {
		this.popupBox.setBorderWidth(width);
		return this;
	}

	public Popover borderRadius(final BorderRadius radius) {
		this.popupBox.setCornerRadius(radius);
		return this;
	}

	public Popover padding(final Insets padding) {
		this.popupBox.setPadding(padding);
		return this;
	}

	/**
	 * Add a listener of {@link #CLOSE}, called for each closing of the popover with how it closed. It lives as long as
	 * the widget, with nothing to keep; {@code subscribe(CLOSE, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	@Override
	public Popover onClose(final Consumer<CloseResult> listener) {
		subscribe(CLOSE, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public Popover onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Popover onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Popover id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Popover tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Popover tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Popover shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Popover visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Popover grow() {
		super.grow();
		return this;
	}

	@Override
	public Popover grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Popover stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Popover stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Popover align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Popover minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Popover minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Popover minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Popover maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Popover maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Popover maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Popover width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Popover height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Popover widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Popover heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Popover clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Popover clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Popover focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Popover tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Popover style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Popover disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Popover cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
