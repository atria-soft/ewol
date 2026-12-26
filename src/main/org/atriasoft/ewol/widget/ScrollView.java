/*
 * @author Edouard DUPIN
 * @copyright 2024, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.FMath;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A widget larger than its room, scrolled with scrollbars, the wheel or the keys.
 * <pre>{@code
 * final Column lines = Column.create();
 * Column.of(header, ScrollView.create().content(lines), footer);   // it grows and stretches: the free height is its own
 * }</pre>
 * <p>{@link #showHorizontal(boolean)} and {@link #showVertical(boolean)} turn a scrollbar off.</p>
 */
public class ScrollView extends SingleContainer {
	private static final Logger LOGGER = LoggerFactory.getLogger(ScrollView.class);

	// Scrollbar dimensions
	protected static final float SCROLLBAR_WIDTH = 12.0f;
	protected static final float SCROLLBAR_MIN_LENGTH = 20.0f;
	protected static final float SCROLLBAR_PADDING = 2.0f;

	// Scrollbar visibility options
	private boolean propertyShowHorizontal = true;
	private boolean propertyShowVertical = true;

	// Scroll offset
	private Vector2f scrollOffset = Vector2f.ZERO;

	// Compositing for drawing scrollbars
	private CompositingGC compositing = new CompositingGC();

	// Colors: the theme's "ScrollView" style (track, thumb, thumb-hover, thumb-drag)

	// Drag state
	private boolean isDraggingVertical = false;
	private boolean isDraggingHorizontal = false;
	private boolean isHoveringVertical = false;
	private boolean isHoveringHorizontal = false;
	private float dragStartOffset = 0;
	private float dragStartMouse = 0;

	// Pixel scrolling amount for mouse wheel
	private float pixelScrolling = 30.0f;

	/** The natural size of a scroll view on each axis, in logical pixels, when its content is larger. */
	public static final float NATURAL_SIZE = 100.0f;

	/**
	 * Constructor: a scroll view grows and stretches by default (it takes the room its parent has, never 0x0); its
	 * natural size is its content's, up to {@link #NATURAL_SIZE} on each axis.
	 */
	public ScrollView() {
		this.propertyGrow = 1.0f;
		this.propertyStretch = true;
	}

	@Override
	protected Alignment getDefaultChildAlign() {
		return Alignment.TOP_LEFT;
	}

	/**
	 * Color of a scrollbar thumb from the theme.
	 * @param dragging the thumb is dragged
	 * @param hovering the mouse is over the thumb
	 * @return the color
	 */
	protected Color getThumbColor(final boolean dragging, final boolean hovering) {
		final Style style = getStyle();
		final int state = getStyleState();
		final Color thumb = style.color("thumb", state, Color.GRAY);
		if (dragging) {
			return style.color("thumb-drag", state, thumb);
		}
		if (hovering) {
			return style.color("thumb-hover", state, thumb);
		}
		return thumb;
	}

	// ========================================================================
	// Properties
	// ========================================================================

	/** A scroll view scrolls its content on both axes (wheel, Shift + wheel), with or without scrollbars. */
	@Override
	protected boolean scrollsHorizontally() {
		return true;
	}

	@Override
	protected boolean scrollsVertically() {
		return true;
	}

	public boolean isShowHorizontal() {
		return this.propertyShowHorizontal;
	}

	public void setShowHorizontal(final boolean value) {
		if (this.propertyShowHorizontal == value) {
			return;
		}
		this.propertyShowHorizontal = value;
		requestRedraw();
		requestLayout();
	}

	public boolean isShowVertical() {
		return this.propertyShowVertical;
	}

	public void setShowVertical(final boolean value) {
		if (this.propertyShowVertical == value) {
			return;
		}
		this.propertyShowVertical = value;
		requestRedraw();
		requestLayout();
	}

	// ========================================================================
	// Size calculation
	// ========================================================================

	@Override
	protected void measure() {
		// Call Widget's measure, NOT SingleContainer's
		// We don't want to inherit the child's min size - that's the whole point of scrolling
		this.minSize = Vector2f.ZERO;
		this.maxSize = Vector2f.MAX_VALUE;

		// Still calculate child's min/max so it knows its own size; the view is as large as its content, up to its
		// natural size (it scrolls past it)
		if (this.subWidget != null) {
			LayoutPass.measure(this.subWidget);
			final Vector2f content = this.subWidget.getMeasuredMinSize();
			final float natural = px(NATURAL_SIZE);
			this.minSize = new Vector2f(Math.min(content.x(), natural), Math.min(content.y(), natural));
		}
	}

	/**
	 * Get the content area size (viewport size minus scrollbars if visible)
	 */
	protected Vector2f getContentAreaSize() {
		float width = this.size.x();
		float height = this.size.y();

		if (needsVerticalScrollbar() && this.propertyShowVertical) {
			width -= px(SCROLLBAR_WIDTH);
		}
		if (needsHorizontalScrollbar() && this.propertyShowHorizontal) {
			height -= px(SCROLLBAR_WIDTH);
		}

		return new Vector2f(Math.max(0, width), Math.max(0, height));
	}

	/**
	 * Get the content size (child widget size)
	 */
	protected Vector2f getContentSize() {
		if (this.subWidget == null) {
			return Vector2f.ZERO;
		}
		return this.subWidget.getSize();
	}

	/**
	 * Check if vertical scrollbar is needed
	 */
	protected boolean needsVerticalScrollbar() {
		if (this.subWidget == null) {
			return false;
		}
		final Vector2f contentSize = this.subWidget.getMeasuredMinSize();
		return contentSize.y() > this.size.y();
	}

	/**
	 * Check if horizontal scrollbar is needed
	 */
	protected boolean needsHorizontalScrollbar() {
		if (this.subWidget == null) {
			return false;
		}
		final Vector2f contentSize = this.subWidget.getMeasuredMinSize();
		float availableWidth = this.size.x();
		if (needsVerticalScrollbar() && this.propertyShowVertical) {
			availableWidth -= px(SCROLLBAR_WIDTH);
		}
		return contentSize.x() > availableWidth;
	}

	// ========================================================================
	// Size and position
	// ========================================================================

	@Override
	protected void onLayout() {
		// Don't call SingleContainer's onLayout - we handle child sizing ourselves
		if (this.propertyHide) {
			return;
		}
		if (this.subWidget == null) {
			return;
		}

		// Calculate content area (viewport)
		final Vector2f contentArea = getContentAreaSize();

		// Get child's minimum size
		Vector2f childSize = this.subWidget.getMeasuredMinSize();
		// A content that grows or stretches (a column, a list: the layouts stretch by default) takes at least the
		// visible area; a widget that does neither keeps its natural size, at the top left
		final boolean fill = this.subWidget.fillsSlot();
		if (fill && childSize.x() < contentArea.x()) {
			childSize = childSize.withX(contentArea.x());
		}
		if (fill && childSize.y() < contentArea.y()) {
			childSize = childSize.withY(contentArea.y());
		}
		// never over the largest size of the content
		final Vector2f least = this.subWidget.getMeasuredMinSize();
		final Vector2f largest = this.subWidget.getMeasuredMaxSize();
		childSize = new Vector2f(Math.min(childSize.x(), Math.max(least.x(), largest.x())),
				Math.min(childSize.y(), Math.max(least.y(), largest.y())));

		// A filling content wider than the area while the vertical bar shows is fitted to the area, so the bar
		// does not cover it (and the other way round), never under its least size: what does not fit scrolls
		if (fill && needsVerticalScrollbar() && this.propertyShowVertical && childSize.x() > contentArea.x()) {
			childSize = childSize.withX(Math.max(least.x(), contentArea.x()));
		}
		if (fill && needsHorizontalScrollbar() && this.propertyShowHorizontal && childSize.y() > contentArea.y()) {
			childSize = childSize.withY(Math.max(least.y(), contentArea.y()));
		}

		// Clamp scroll offset
		final float maxScrollX = Math.max(0, childSize.x() - contentArea.x());
		final float maxScrollY = Math.max(0, childSize.y() - contentArea.y());
		this.scrollOffset = new Vector2f(
				FMath.avg(0, this.scrollOffset.x(), maxScrollX),
				FMath.avg(0, this.scrollOffset.y(), maxScrollY));

		// Position child at ScrollView's origin (adjusted for horizontal scrollbar)
		float childOriginX = this.origin.x() + this.offset.x();
		float childOriginY = this.origin.y() + this.offset.y();
		if (needsHorizontalScrollbar() && this.propertyShowHorizontal) {
			childOriginY += px(SCROLLBAR_WIDTH);
		}

		// Standard GUI convention: scrollOffset (0,0) = top-left of content visible
		// In OpenGL coords: Y=0 is bottom, so we need to invert vertical scrolling
		// When scrollOffset.y = 0, show top of content (offset child down by maxScrollY)
		// When scrollOffset.y = maxScrollY, show bottom of content (offset = 0)
		final float invertedScrollY = maxScrollY - this.scrollOffset.y();

		// A content smaller than the area is placed by its align (the top left by default)
		final Vector2f free = new Vector2f(Math.max(0, contentArea.x() - childSize.x()),
				Math.max(0, contentArea.y() - childSize.y()));
		final Vector2f shift = this.subWidget.getEffectiveAlign(getChildAlign()).offset(free);

		this.subWidget.setOrigin(new Vector2f(childOriginX + shift.x(), childOriginY + shift.y()));
		this.subWidget.setSize(childSize);
		// Use offset for scrolling: X is normal, Y is inverted for standard GUI behavior
		this.subWidget.setOffset(new Vector2f(-this.scrollOffset.x(), -invertedScrollY));
		LayoutPass.place(this.subWidget);
		this.subWidget.requestRedraw();
		// Also mark ScrollView for redraw to update scrollbar visibility
		requestRedraw();
	}

	// ========================================================================
	// Scrollbar geometry helpers
	// ========================================================================

	/**
	 * Get vertical scrollbar track rectangle (x, y, width, height)
	 */
	protected float[] getVerticalTrackRect() {
		float x = this.size.x() - px(SCROLLBAR_WIDTH);
		float y = needsHorizontalScrollbar() && this.propertyShowHorizontal ? px(SCROLLBAR_WIDTH) : 0;
		float height = this.size.y() - y;
		return new float[] { x, y, px(SCROLLBAR_WIDTH), height };
	}

	/**
	 * Get horizontal scrollbar track rectangle (x, y, width, height)
	 */
	protected float[] getHorizontalTrackRect() {
		float width = this.size.x() - (needsVerticalScrollbar() && this.propertyShowVertical ? px(SCROLLBAR_WIDTH) : 0);
		return new float[] { 0, 0, width, px(SCROLLBAR_WIDTH) };
	}

	/**
	 * Get vertical scrollbar thumb rectangle (x, y, width, height)
	 */
	protected float[] getVerticalThumbRect() {
		final float[] track = getVerticalTrackRect();
		final Vector2f contentSize = getContentSize();
		final Vector2f contentArea = getContentAreaSize();

		if (contentSize.y() <= contentArea.y()) {
			return null;
		}

		final float trackHeight = track[3] - 2 * px(SCROLLBAR_PADDING);
		final float thumbHeight = Math.max(px(SCROLLBAR_MIN_LENGTH),
				trackHeight * contentArea.y() / contentSize.y());

		final float maxScroll = contentSize.y() - contentArea.y();
		final float scrollRatio = maxScroll > 0 ? this.scrollOffset.y() / maxScroll : 0;
		// Invert thumb position: scrollRatio=0 (top of content) -> thumb at top of track (high Y)
		// scrollRatio=1 (bottom of content) -> thumb at bottom of track (low Y)
		final float thumbY = track[1] + px(SCROLLBAR_PADDING) + (1 - scrollRatio) * (trackHeight - thumbHeight);

		return new float[] {
				track[0] + px(SCROLLBAR_PADDING),
				thumbY,
				px(SCROLLBAR_WIDTH) - 2 * px(SCROLLBAR_PADDING),
				thumbHeight
		};
	}

	/**
	 * Get horizontal scrollbar thumb rectangle (x, y, width, height)
	 */
	protected float[] getHorizontalThumbRect() {
		final float[] track = getHorizontalTrackRect();
		final Vector2f contentSize = getContentSize();
		final Vector2f contentArea = getContentAreaSize();

		if (contentSize.x() <= contentArea.x()) {
			return null;
		}

		final float trackWidth = track[2] - 2 * px(SCROLLBAR_PADDING);
		final float thumbWidth = Math.max(px(SCROLLBAR_MIN_LENGTH),
				trackWidth * contentArea.x() / contentSize.x());

		final float maxScroll = contentSize.x() - contentArea.x();
		final float scrollRatio = maxScroll > 0 ? this.scrollOffset.x() / maxScroll : 0;
		final float thumbX = track[0] + px(SCROLLBAR_PADDING) + scrollRatio * (trackWidth - thumbWidth);

		return new float[] {
				thumbX,
				track[1] + px(SCROLLBAR_PADDING),
				thumbWidth,
				px(SCROLLBAR_WIDTH) - 2 * px(SCROLLBAR_PADDING)
		};
	}

	// ========================================================================
	// Event handling
	// ========================================================================

	@Override
	protected boolean onEventInput(final EventInput event) {
		final Vector2f relativePos = relativePosition(new Vector2f(event.pos().x(), event.pos().y()));
		// Use widget-local coordinates in OpenGL system (Y=0 at bottom)
		// This matches the scrollbar rect coordinates from getVerticalTrackRect/getHorizontalTrackRect
		final float localX = relativePos.x();
		final float localY = relativePos.y();

		// Handle mouse events
		if (event.type() == KeyType.mouse) {
			// Handle drag move first (must work even if mouse moves outside scrollbar)
			if (this.isDraggingVertical) {
				if (event.status() == KeyStatus.move) {
					final Vector2f contentSize = getContentSize();
					final Vector2f contentArea = getContentAreaSize();
					final float[] track = getVerticalTrackRect();
					final float[] thumb = getVerticalThumbRect();
					if (thumb != null && contentSize.y() > contentArea.y()) {
						final float trackHeight = track[3] - 2 * px(SCROLLBAR_PADDING);
						final float thumbHeight = thumb[3];
						final float maxScroll = contentSize.y() - contentArea.y();
						final float availableTrack = trackHeight - thumbHeight;

						if (availableTrack > 0) {
							final float mouseDelta = localY - this.dragStartMouse;
							// Invert: moving thumb up (positive Y delta) = scrolling up = decreasing scrollOffset
							final float scrollDelta = -mouseDelta * maxScroll / availableTrack;
							this.scrollOffset = this.scrollOffset
									.withY(FMath.avg(0, this.dragStartOffset + scrollDelta, maxScroll));
							onLayout();
							requestRedraw();
						}
					}
					return true;
				}
				if (event.inputId() == 1 && (event.status() == KeyStatus.up || event.status() == KeyStatus.upAfter)) {
					this.isDraggingVertical = false;
					requestRedraw();
					return true;
				}
			}

			if (this.isDraggingHorizontal) {
				if (event.status() == KeyStatus.move) {
					final Vector2f contentSize = getContentSize();
					final Vector2f contentArea = getContentAreaSize();
					final float[] track = getHorizontalTrackRect();
					final float[] thumb = getHorizontalThumbRect();
					if (thumb != null && contentSize.x() > contentArea.x()) {
						final float trackWidth = track[2] - 2 * px(SCROLLBAR_PADDING);
						final float thumbWidth = thumb[2];
						final float maxScroll = contentSize.x() - contentArea.x();
						final float availableTrack = trackWidth - thumbWidth;

						if (availableTrack > 0) {
							final float mouseDelta = localX - this.dragStartMouse;
							final float scrollDelta = mouseDelta * maxScroll / availableTrack;
							this.scrollOffset = this.scrollOffset
									.withX(FMath.avg(0, this.dragStartOffset + scrollDelta, maxScroll));
							onLayout();
							requestRedraw();
						}
					}
					return true;
				}
				if (event.inputId() == 1 && (event.status() == KeyStatus.up || event.status() == KeyStatus.upAfter)) {
					this.isDraggingHorizontal = false;
					requestRedraw();
					return true;
				}
			}

			// Check for horizontal scrollbar interaction FIRST (it's at the bottom, check before vertical)
			if (this.propertyShowHorizontal && needsHorizontalScrollbar()) {
				final float[] track = getHorizontalTrackRect();
				final float[] thumb = getHorizontalThumbRect();

				if (thumb != null) {
					final boolean inTrack = localX >= track[0] && localX < track[0] + track[2]
							&& localY >= track[1] && localY < track[1] + track[3];
					final boolean inThumb = localX >= thumb[0] && localX < thumb[0] + thumb[2]
							&& localY >= thumb[1] && localY < thumb[1] + thumb[3];

					// Handle hover
					if (event.status() == KeyStatus.move) {
						final boolean wasHovering = this.isHoveringHorizontal;
						this.isHoveringHorizontal = inThumb || inTrack;
						if (wasHovering != this.isHoveringHorizontal) {
							requestRedraw();
						}
					}

					// Handle drag start on thumb
					if (event.inputId() == 1 && event.status() == KeyStatus.down && inThumb) {
						this.isDraggingHorizontal = true;
						this.dragStartOffset = this.scrollOffset.x();
						this.dragStartMouse = localX;
						return true;
					}

					// Handle click on track (jump to position)
					if (event.inputId() == 1 && event.status() == KeyStatus.down && inTrack && !inThumb) {
						final Vector2f contentSize = getContentSize();
						final Vector2f contentArea = getContentAreaSize();
						final float maxScroll = contentSize.x() - contentArea.x();
						final float trackWidth = track[2] - 2 * px(SCROLLBAR_PADDING);
						final float thumbWidth = thumb[2];
						// Calculate where we clicked relative to the track
						final float clickPosInTrack = localX - track[0] - px(SCROLLBAR_PADDING) - thumbWidth / 2;
						final float availableTrack = trackWidth - thumbWidth;
						if (availableTrack > 0) {
							final float clickRatio = FMath.avg(0, clickPosInTrack / availableTrack, 1);
							this.scrollOffset = this.scrollOffset.withX(clickRatio * maxScroll);
							onLayout();
							requestRedraw();
						}
						return true;
					}
				}
			}

			// Check for vertical scrollbar interaction
			if (this.propertyShowVertical && needsVerticalScrollbar()) {
				final float[] track = getVerticalTrackRect();
				final float[] thumb = getVerticalThumbRect();

				if (thumb != null) {
					final boolean inTrack = localX >= track[0] && localX < track[0] + track[2]
							&& localY >= track[1] && localY < track[1] + track[3];
					final boolean inThumb = localX >= thumb[0] && localX < thumb[0] + thumb[2]
							&& localY >= thumb[1] && localY < thumb[1] + thumb[3];

					// Handle hover
					if (event.status() == KeyStatus.move) {
						final boolean wasHovering = this.isHoveringVertical;
						this.isHoveringVertical = inThumb || inTrack;
						if (wasHovering != this.isHoveringVertical) {
							requestRedraw();
						}
					}

					// Handle drag start on thumb
					if (event.inputId() == 1 && event.status() == KeyStatus.down && inThumb) {
						this.isDraggingVertical = true;
						this.dragStartOffset = this.scrollOffset.y();
						this.dragStartMouse = localY;
						return true;
					}

					// Handle click on track (jump to position)
					if (event.inputId() == 1 && event.status() == KeyStatus.down && inTrack && !inThumb) {
						final Vector2f contentSize = getContentSize();
						final Vector2f contentArea = getContentAreaSize();
						final float maxScroll = contentSize.y() - contentArea.y();
						final float trackHeight = track[3] - 2 * px(SCROLLBAR_PADDING);
						final float thumbHeight = thumb[3];
						// In OpenGL: high Y = top of screen
						// thumb is positioned with (1 - scrollRatio) so thumb at top = scrollOffset 0
						// We want: click at top (high localY) -> scrollOffset 0 (show top of content)
						//          click at bottom (low localY) -> scrollOffset max (show bottom of content)
						final float trackBottom = track[1] + px(SCROLLBAR_PADDING);
						final float clickPosFromBottom = localY - trackBottom - thumbHeight / 2;
						final float availableTrack = trackHeight - thumbHeight;
						if (availableTrack > 0) {
							// clickPosFromBottom high (top of track) -> low scrollOffset
							// clickPosFromBottom low (bottom of track) -> high scrollOffset
							final float clickRatio = FMath.avg(0, 1 - clickPosFromBottom / availableTrack, 1);
							this.scrollOffset = this.scrollOffset.withY(clickRatio * maxScroll);
							onLayout();
							requestRedraw();
						}
						return true;
					}
				}
			}

			// Handle mouse wheel - vertical scrolling (or horizontal with Shift)
			// Gale sends inputId 4 for a notch down (the offset grows: later content is shown) and 5 for a
			// notch up (the offset shrinks: earlier content is shown), as ScrollableWidget and Slider read it
			if (event.inputId() == 4 && event.status() == KeyStatus.up) {
				// Shift + notch down = horizontal scroll right
				if (event.specialKey().getShift() && needsHorizontalScrollbar()) {
					final Vector2f contentSize = getContentSize();
					final Vector2f contentArea = getContentAreaSize();
					final float maxScroll = contentSize.x() - contentArea.x();
					this.scrollOffset = this.scrollOffset
							.withX(FMath.avg(0, this.scrollOffset.x() + px(this.pixelScrolling), maxScroll));
					onLayout();
					requestRedraw();
					return true;
				}
				// Normal notch down = scroll down = show content lower down = increase scrollOffset
				if (needsVerticalScrollbar()) {
					final Vector2f contentSize = getContentSize();
					final Vector2f contentArea = getContentAreaSize();
					final float maxScroll = contentSize.y() - contentArea.y();
					this.scrollOffset = this.scrollOffset
							.withY(FMath.avg(0, this.scrollOffset.y() + px(this.pixelScrolling), maxScroll));
					onLayout();
					requestRedraw();
					return true;
				}
			}

			if (event.inputId() == 5 && event.status() == KeyStatus.up) {
				// Shift + notch up = horizontal scroll left
				if (event.specialKey().getShift() && needsHorizontalScrollbar()) {
					final Vector2f contentSize = getContentSize();
					final Vector2f contentArea = getContentAreaSize();
					final float maxScroll = contentSize.x() - contentArea.x();
					this.scrollOffset = this.scrollOffset
							.withX(FMath.avg(0, this.scrollOffset.x() - px(this.pixelScrolling), maxScroll));
					onLayout();
					requestRedraw();
					return true;
				}
				// Normal notch up = scroll up = show content higher up = decrease scrollOffset
				if (needsVerticalScrollbar()) {
					final Vector2f contentSize = getContentSize();
					final Vector2f contentArea = getContentAreaSize();
					final float maxScroll = contentSize.y() - contentArea.y();
					this.scrollOffset = this.scrollOffset
							.withY(FMath.avg(0, this.scrollOffset.y() - px(this.pixelScrolling), maxScroll));
					onLayout();
					requestRedraw();
					return true;
				}
			}

			// Handle mouse wheel - horizontal scrolling (native horizontal wheel)
			if (event.inputId() == 11 && event.status() == KeyStatus.up) {
				if (needsHorizontalScrollbar()) {
					final Vector2f contentSize = getContentSize();
					final Vector2f contentArea = getContentAreaSize();
					final float maxScroll = contentSize.x() - contentArea.x();
					this.scrollOffset = this.scrollOffset
							.withX(FMath.avg(0, this.scrollOffset.x() - px(this.pixelScrolling), maxScroll));
					onLayout();
					requestRedraw();
					return true;
				}
			}

			if (event.inputId() == 10 && event.status() == KeyStatus.up) {
				if (needsHorizontalScrollbar()) {
					final Vector2f contentSize = getContentSize();
					final Vector2f contentArea = getContentAreaSize();
					final float maxScroll = contentSize.x() - contentArea.x();
					this.scrollOffset = this.scrollOffset
							.withX(FMath.avg(0, this.scrollOffset.x() + px(this.pixelScrolling), maxScroll));
					onLayout();
					requestRedraw();
					return true;
				}
			}

			// Handle leave
			if (event.status() == KeyStatus.leave) {
				this.isDraggingVertical = false;
				this.isDraggingHorizontal = false;
				this.isHoveringVertical = false;
				this.isHoveringHorizontal = false;
				requestRedraw();
			}
		}

		return false;
	}

	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		if (this.propertyHide) {
			return null;
		}
		// the content scrolls under the view: what is out of the view is not under the pointer
		if (pos.x() < this.origin.x() || pos.y() < this.origin.y() || pos.x() > this.origin.x() + this.size.x()
				|| pos.y() > this.origin.y() + this.size.y()) {
			return null;
		}

		// Check if position is over scrollbars
		// Use widget-local coordinates in OpenGL system (Y=0 at bottom)
		// This matches the scrollbar rect coordinates from getVerticalTrackRect/getHorizontalTrackRect
		final Vector2f relativePos = relativePosition(pos);
		final float localX = relativePos.x();
		final float localY = relativePos.y();

		// Check vertical scrollbar
		if (this.propertyShowVertical && needsVerticalScrollbar()) {
			final float[] track = getVerticalTrackRect();
			if (localX >= track[0] && localX < track[0] + track[2]
					&& localY >= track[1] && localY < track[1] + track[3]) {
				return this;
			}
		}

		// Check horizontal scrollbar
		if (this.propertyShowHorizontal && needsHorizontalScrollbar()) {
			final float[] track = getHorizontalTrackRect();
			if (localX >= track[0] && localX < track[0] + track[2]
					&& localY >= track[1] && localY < track[1] + track[3]) {
				return this;
			}
		}

		// the child, or the view itself over a blank of the content (a gap, a margin): the wheel scrolls there too
		if (this.subWidget != null) {
			final Widget hit = this.subWidget.getWidgetAtPos(pos);
			if (hit != null) {
				return hit;
			}
		}
		return this;
	}

	// ========================================================================
	// Drawing
	// ========================================================================

	@Override
	protected void onDraw() {
		this.compositing.draw();
	}

	@Override
	protected void onRegenerateDisplay() {
		// Regenerate child first
		if (this.subWidget != null) {
			this.subWidget.systemRegenerateDisplay();
		}

		if (!consumeRedraw()) {
			return;
		}

		this.compositing.clear();

		// Draw vertical scrollbar
		if (this.propertyShowVertical && needsVerticalScrollbar()) {
			final float[] track = getVerticalTrackRect();
			final float[] thumb = getVerticalThumbRect();

			// Draw track
			this.compositing.setColor(getStyle().color("track", getStyleState(), Color.NONE));
			this.compositing.setPos(new Vector2f(track[0], track[1]));
			this.compositing.rectangle(new Vector2f(track[0] + track[2], track[1] + track[3]));

			// Draw thumb
			if (thumb != null) {
				final Color thumbColor = getThumbColor(this.isDraggingVertical, this.isHoveringVertical);
				this.compositing.setColor(thumbColor);
				this.compositing.setPos(new Vector2f(thumb[0], thumb[1]));
				this.compositing.rectangleRadius(new Vector2f(thumb[0] + thumb[2], thumb[1] + thumb[3]),
						(px(SCROLLBAR_WIDTH) - 2 * px(SCROLLBAR_PADDING)) / 2);
			}
		}

		// Draw horizontal scrollbar
		if (this.propertyShowHorizontal && needsHorizontalScrollbar()) {
			final float[] track = getHorizontalTrackRect();
			final float[] thumb = getHorizontalThumbRect();

			// Draw track
			this.compositing.setColor(getStyle().color("track", getStyleState(), Color.NONE));
			this.compositing.setPos(new Vector2f(track[0], track[1]));
			this.compositing.rectangle(new Vector2f(track[0] + track[2], track[1] + track[3]));

			// Draw thumb
			if (thumb != null) {
				final Color thumbColor = getThumbColor(this.isDraggingHorizontal, this.isHoveringHorizontal);
				this.compositing.setColor(thumbColor);
				this.compositing.setPos(new Vector2f(thumb[0], thumb[1]));
				this.compositing.rectangleRadius(new Vector2f(thumb[0] + thumb[2], thumb[1] + thumb[3]),
						(px(SCROLLBAR_WIDTH) - 2 * px(SCROLLBAR_PADDING)) / 2);
			}
		}

		// Flush the compositing to GPU
		this.compositing.flush();
	}

	@Override
	protected void systemDraw(final DrawProperty displayProp) {
		if (this.propertyHide) {
			return;
		}

		// Draw child with clipping to content area
		if (this.subWidget != null) {
			final Vector2f contentArea = getContentAreaSize();
			// Clip origin starts at ScrollView origin, adjusted for horizontal scrollbar
			float clipOriginY = this.origin.y();
			if (needsHorizontalScrollbar() && this.propertyShowHorizontal) {
				clipOriginY += px(SCROLLBAR_WIDTH);
			}
			final Vector2f clipOrigin = new Vector2f(this.origin.x(), clipOriginY);
			final Vector2f clipSize = contentArea;

			final DrawProperty prop = displayProp.withLimit(clipOrigin, clipSize);
			this.subWidget.systemDraw(prop);
		}

		// Draw scrollbars (on top of child) - use systemDrawWidget directly
		// to ensure scrollbars are drawn at fixed position without any parent offset
		systemDrawWidget(displayProp);
	}

	// ========================================================================
	// Scroll control methods
	// ========================================================================

	/**
	 * Get current scroll offset
	 */
	public Vector2f getScrollOffset() {
		return this.scrollOffset;
	}

	/**
	 * Set scroll offset
	 */
	public void setScrollOffset(final Vector2f offset) {
		if (this.subWidget == null) {
			return;
		}
		final Vector2f contentSize = getContentSize();
		final Vector2f contentArea = getContentAreaSize();
		final float maxScrollX = Math.max(0, contentSize.x() - contentArea.x());
		final float maxScrollY = Math.max(0, contentSize.y() - contentArea.y());

		this.scrollOffset = new Vector2f(
				FMath.avg(0, offset.x(), maxScrollX),
				FMath.avg(0, offset.y(), maxScrollY));
		onLayout();
		requestRedraw();
	}

	/**
	 * Scroll the least that shows a widget inside this view (its top-left corner first when it is larger than the
	 * view): the keyboard focus reaching it by Tab ({@link WidgetManager#focusNext()}). Nothing for a widget that is
	 * not laid out yet.
	 * @param widget a widget in this view
	 */
	public void scrollToShow(final Widget widget) {
		if (this.subWidget == null || widget == null) {
			return;
		}
		final Vector2f area = getContentAreaSize();
		final float left = this.origin.x();
		final float right = left + area.x();
		float bottom = this.origin.y();
		if (needsHorizontalScrollbar() && this.propertyShowHorizontal) {
			bottom += px(SCROLLBAR_WIDTH);
		}
		final float top = bottom + area.y();
		final Vector2f pos = widget.getOrigin();
		final Vector2f size = widget.getSize();
		// A larger scroll offset moves the content up (y) and to the left (x).
		float deltaY = 0.0f;
		if (pos.y() + size.y() > top) {
			deltaY = top - (pos.y() + size.y());
		} else if (pos.y() < bottom) {
			deltaY = Math.min(bottom - pos.y(), top - (pos.y() + size.y()));
		}
		float deltaX = 0.0f;
		if (pos.x() < left) {
			deltaX = pos.x() - left;
		} else if (pos.x() + size.x() > right) {
			deltaX = Math.min(pos.x() + size.x() - right, pos.x() - left);
		}
		if (deltaX == 0.0f && deltaY == 0.0f) {
			return;
		}
		setScrollOffset(this.scrollOffset.add(deltaX, deltaY));
	}

	/**
	 * Scroll to top
	 */
	public void scrollToTop() {
		setScrollOffset(new Vector2f(this.scrollOffset.x(), 0));
	}

	/**
	 * Scroll to bottom
	 */
	public void scrollToBottom() {
		if (this.subWidget == null) {
			return;
		}
		final Vector2f contentSize = getContentSize();
		final Vector2f contentArea = getContentAreaSize();
		final float maxScrollY = Math.max(0, contentSize.y() - contentArea.y());
		setScrollOffset(new Vector2f(this.scrollOffset.x(), maxScrollY));
	}

	/**
	 * Scroll to left
	 */
	public void scrollToLeft() {
		setScrollOffset(new Vector2f(0, this.scrollOffset.y()));
	}

	/**
	 * Scroll to right
	 */
	public void scrollToRight() {
		if (this.subWidget == null) {
			return;
		}
		final Vector2f contentSize = getContentSize();
		final Vector2f contentArea = getContentAreaSize();
		final float maxScrollX = Math.max(0, contentSize.x() - contentArea.x());
		setScrollOffset(new Vector2f(maxScrollX, this.scrollOffset.y()));
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Create a new ScrollView.
	 */
	public static ScrollView create() {
		return new ScrollView();
	}

	/**
	 * Fluent method to set horizontal scrollbar visibility.
	 */
	public ScrollView showHorizontal(final boolean show) {
		setShowHorizontal(show);
		return this;
	}

	/**
	 * Fluent method to set vertical scrollbar visibility.
	 */
	public ScrollView showVertical(final boolean show) {
		setShowVertical(show);
		return this;
	}

	/**
	 * Fluent method to set the content widget.
	 */
	public ScrollView content(final Widget widget) {
		setContent(widget);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public ScrollView onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public ScrollView onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public ScrollView id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public ScrollView tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public ScrollView tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public ScrollView shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public ScrollView visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public ScrollView grow() {
		super.grow();
		return this;
	}

	@Override
	public ScrollView grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public ScrollView stretch() {
		super.stretch();
		return this;
	}

	@Override
	public ScrollView stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public ScrollView align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public ScrollView minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public ScrollView minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public ScrollView minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public ScrollView maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public ScrollView maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public ScrollView maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public ScrollView width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public ScrollView height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public ScrollView widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public ScrollView heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public ScrollView clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public ScrollView clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public ScrollView focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public ScrollView tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public ScrollView style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public ScrollView disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public ScrollView cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
