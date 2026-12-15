package org.atriasoft.ewol.widget;

import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.FMath;
import org.atriasoft.etk.math.Matrix4f;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.HighSpeedMode;
import org.atriasoft.ewol.Padding;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.render.UiFrame;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.atriasoft.gale.render.PixelRect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Widget to integrate a scroll bar in a widget. This is not a stadalone widget.
 */
public class ScrollableWidget extends Widget {
	private static final Logger LOGGER = LoggerFactory.getLogger(ScrollableWidget.class);
	
	public enum ScrollMode {
		NORMAL, //!< No Zoom , can UP and down, left and right
		CENTER, //!< Zoom enable, no move left and right
		GAME, //!< Zoom enable, no move left and right
	}

	public static final int CALCULATE_SIMULTANEOUS_FINGER = 5;

	private CompositingGC compositingScrollbar = new CompositingGC();
	protected static final float SCROLLBAR_WIDTH = 8.0f;

	/**
	 * Constructor: a list, a tree or any scrolled view grows and stretches by default (it takes the room its parent
	 * has, never 0x0).
	 */
	public ScrollableWidget() {
		this.propertyGrow = 1.0f;
		this.propertyStretch = true;
	}

	/** A scrollable widget moves its content on both axes (in every mode: zoom included). */
	@Override
	protected boolean scrollsHorizontally() {
		return true;
	}

	@Override
	protected boolean scrollsVertically() {
		return true;
	}
	/** The room between the thumb and the edges of its track. */
	private static final float THUMB_INSET = 1.0f;

	/**
	 * The corners of the thumb: a pill, round across its width, and no more than half its length
	 * (a short thumb in a small view stays a pill, its arcs do not cross).
	 * @param thumbLength the length of the thumb
	 * @return the radius of its corners
	 */
	private static float thumbRadius(final float thumbLength) {
		return Math.max(0.0f, Math.min(px(SCROLLBAR_WIDTH) * 0.5f - px(THUMB_INSET), thumbLength * 0.5f));
	}
	// Scrollbar colors: the theme's ("track" and "thumb" of the widget's style, "ScrollableWidget" by default)
	protected Vector2f scrollOrigin = Vector2f.ZERO;
	protected Vector2f maxSize = Vector2f.ZERO;
	Vector2f limitScrolling = Vector2f.ZERO;
	private ScrollMode scrollMode = ScrollMode.NORMAL;
	private float pixelScrolling = 20;
	private Vector2f highSpeedStartPos;
	private HighSpeedMode highSpeedMode = HighSpeedMode.speedModeDisable;
	private int highSpeedButton = -1;
	private KeyType highSpeedType = KeyType.unknow;
	// finger section:
	private boolean singleFingerMode = true;
	private final boolean[] fingerPresent = { false, false, false, false, false };
	private boolean fingerScoolActivated = false;
	private final Vector2f[] fingerMoveStartPos = new Vector2f[CALCULATE_SIMULTANEOUS_FINGER];

	/**
	 * Get the single finger capabilities
	 * @return true The single finger mode is active
	 * @return false The To finger mode is active
	 */
	public boolean getSingleFinger() {
		return this.singleFingerMode;
	}

	@Override
	protected void onDraw() {
		this.compositingScrollbar.draw();
	}

	/** The widget when the position is over it (the rows of a list are drawn, not widgets), else nothing. */
	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		if (isVisible() && pos.x() >= this.origin.x() && pos.y() >= this.origin.y()
				&& pos.x() <= this.origin.x() + this.size.x() && pos.y() <= this.origin.y() + this.size.y()) {
			return this;
		}
		return null;
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		LOGGER.trace("event: {}", event);
		final Vector2f upPos = relativePosition(new Vector2f(event.pos().x(), event.pos().y()));
		// Correction due to the open Gl insertion ...
		final Vector2f relativePos = upPos.withY(this.size.y() - upPos.y());
		final float barWidth = px(SCROLLBAR_WIDTH);
		final Padding paddingV = new Padding(barWidth, barWidth, barWidth, barWidth);
		final Padding paddingH = new Padding(barWidth, barWidth, barWidth, barWidth);
		if (this.scrollMode == ScrollMode.NORMAL) {
			if (event.type() == KeyType.mouse
					&& (this.highSpeedType == KeyType.unknow || this.highSpeedType == KeyType.mouse)) {
				if (event.inputId() == 1 && event.status() == KeyStatus.down) {
					// check if selected the scrolling position with the scrolling bar ...
					if (isOverVerticalBar(upPos)) {
						if (this.size.y() < this.maxSize.y() || this.scrollOrigin.y() != 0) {
							this.highSpeedMode = HighSpeedMode.speedModeEnableVertical;
							this.highSpeedType = KeyType.mouse;
							this.highSpeedStartPos = new Vector2f(
									relativePos.x(),
									this.scrollOrigin.y() / this.maxSize.y() * (this.size.y() - paddingV.y()));
							this.highSpeedButton = 1;
							// force direct scrolling in this case
							this.scrollOrigin = this.scrollOrigin.withY((int) (this.maxSize.y()
									* (relativePos.y() - paddingV.bottom()) / (this.size.y() - paddingV.bottom() * 2)));
							this.scrollOrigin = this.scrollOrigin.withY(FMath.avg(0.0f, this.scrollOrigin.y(),
									(this.maxSize.y() - this.size.y() * this.limitScrolling.y())));
							requestRedraw();
							return true;
						}
					} else if (isOverHorizontalBar(upPos)) {
						if (this.size.x() < this.maxSize.x() || this.scrollOrigin.x() != 0) {
							this.highSpeedMode = HighSpeedMode.speedModeEnableHorizontal;
							this.highSpeedType = KeyType.mouse;
							this.highSpeedStartPos = new Vector2f(
									this.scrollOrigin.x() / this.maxSize.x() * (this.size.x() - paddingH.x()),
									relativePos.y());
							this.highSpeedButton = 1;
							// force direct scrolling in this case
							this.scrollOrigin = this.scrollOrigin.withX((int) (this.maxSize.x()
									* (relativePos.x() - paddingH.left()) / (this.size.x() - paddingH.left() * 2)));
							this.scrollOrigin = this.scrollOrigin.withX(FMath.avg(0.0f, this.scrollOrigin.x(),
									(this.maxSize.x() - this.size.x() * this.limitScrolling.x())));
							requestRedraw();
							return true;
						}
					}
					return false;
				} else if (event.inputId() == 5 && event.status() == KeyStatus.up) {
					if (event.specialKey().getCtrl()) {
						changeZoom(1);
					} else if (event.specialKey().getShift()) {
						// Shift + scroll up = horizontal scroll left
						if (this.size.x() < this.maxSize.x() || this.scrollOrigin.x() != 0
								|| this.size.x() * this.limitScrolling.x() < this.maxSize.x()) {
							this.scrollOrigin = this.scrollOrigin.withX(this.scrollOrigin.x() - px(this.pixelScrolling));
							this.scrollOrigin = this.scrollOrigin.withX(FMath.avg(0.0f, this.scrollOrigin.x(),
									(this.maxSize.x() - this.size.x() * this.limitScrolling.x())));
							requestRedraw();
							return true;
						}
					} else if (this.size.y() < this.maxSize.y() || this.scrollOrigin.y() != 0
							|| this.size.y() * this.limitScrolling.y() < this.maxSize.y()) {
						this.scrollOrigin = this.scrollOrigin.withY(this.scrollOrigin.y() - px(this.pixelScrolling));
						this.scrollOrigin = this.scrollOrigin.withY(FMath.avg(0.0f, this.scrollOrigin.y(),
								(this.maxSize.y() - this.size.y() * this.limitScrolling.y())));
						requestRedraw();
						return true;
					}
				} else if (event.inputId() == 4 && event.status() == KeyStatus.up) {
					if (event.specialKey().getCtrl()) {
						changeZoom(-1);
					} else if (event.specialKey().getShift()) {
						// Shift + scroll down = horizontal scroll right
						if (this.size.x() < this.maxSize.x() || this.scrollOrigin.x() != 0
								|| this.size.x() * this.limitScrolling.x() < this.maxSize.x()) {
							this.scrollOrigin = this.scrollOrigin.withX(this.scrollOrigin.x() + px(this.pixelScrolling));
							this.scrollOrigin = this.scrollOrigin.withX(FMath.avg(0.0f, this.scrollOrigin.x(),
									(this.maxSize.x() - this.size.x() * this.limitScrolling.x())));
							requestRedraw();
							return true;
						}
					} else if (this.size.y() < this.maxSize.y() || this.scrollOrigin.y() != 0
							|| this.size.y() * this.limitScrolling.y() < this.maxSize.y()) {
						this.scrollOrigin = this.scrollOrigin.withY(this.scrollOrigin.y() + px(this.pixelScrolling));
						this.scrollOrigin = this.scrollOrigin.withY(FMath.avg(0.0f, this.scrollOrigin.y(),
								(this.maxSize.y() - this.size.y() * this.limitScrolling.y())));
						requestRedraw();
						return true;
					}
				} else if (event.inputId() == 11 && event.status() == KeyStatus.up) {
					// Scroll Left
					if (this.size.x() < this.maxSize.x() || this.scrollOrigin.x() != 0
							|| this.size.x() * this.limitScrolling.x() < this.maxSize.x()) {
						this.scrollOrigin = this.scrollOrigin.withX(this.scrollOrigin.x() - px(this.pixelScrolling));
						this.scrollOrigin = this.scrollOrigin.withX(FMath.avg(0.0f, this.scrollOrigin.x(),
								(this.maxSize.x() - this.size.x() * this.limitScrolling.x())));
						requestRedraw();
						return true;
					}
				} else if (event.inputId() == 10 && event.status() == KeyStatus.up) {
					// Scroll Right
					if (this.size.x() < this.maxSize.x() || this.scrollOrigin.x() != 0
							|| this.size.x() * this.limitScrolling.x() < this.maxSize.x()) {
						this.scrollOrigin = this.scrollOrigin.withX(this.scrollOrigin.x() + px(this.pixelScrolling));
						this.scrollOrigin = this.scrollOrigin.withX(FMath.avg(0.0f, this.scrollOrigin.x(),
								(this.maxSize.x() - this.size.x() * this.limitScrolling.x())));
						requestRedraw();
						return true;
					}
				} else if (event.inputId() == 2) {
					/*
					if (true == ewol::isSetCtrl()) {
						if (KeyStatus.down == typeEvent) {
							float zoom = 1.0;
							setZoom(zoom);
						}
					} else */ {
						if (event.status() == KeyStatus.down) {
							this.highSpeedMode = HighSpeedMode.speedModeInit;
							this.highSpeedType = KeyType.mouse;
							this.highSpeedStartPos = new Vector2f(relativePos.x(), relativePos.y());
							this.highSpeedButton = 2;
							return true;
						}
					}
				} else if (this.highSpeedMode != HighSpeedMode.speedModeDisable && event.status() == KeyStatus.leave) {
					this.highSpeedMode = HighSpeedMode.speedModeDisable;
					this.highSpeedType = KeyType.unknow;
					requestRedraw();
					return true;
				}
				if (event.inputId() == this.highSpeedButton && this.highSpeedMode != HighSpeedMode.speedModeDisable) {
					if (event.status() == KeyStatus.upAfter) {
						this.highSpeedMode = HighSpeedMode.speedModeDisable;
						this.highSpeedType = KeyType.unknow;
						return false;
					} else if (this.highSpeedMode == HighSpeedMode.speedModeGrepEndEvent) {
						if (event.status() == KeyStatus.pressSingle) {
							this.highSpeedMode = HighSpeedMode.speedModeDisable;
							this.highSpeedType = KeyType.unknow;
							this.highSpeedButton = -1;
							requestRedraw();
						}
						return true;
					} else if (event.status() == KeyStatus.up) {
						return true;
					} else if (this.highSpeedMode == HighSpeedMode.speedModeInit && event.status() == KeyStatus.move) {
						// wait that the cursor move more than 10 px to enable it :
						if (FMath.abs(relativePos.x() - this.highSpeedStartPos.x()) > 10
								|| FMath.abs(relativePos.y() - this.highSpeedStartPos.y()) > 10) {
							// the scrolling can start :
							// select the direction :
							if (relativePos.x() == this.highSpeedStartPos.x()) {
								this.highSpeedMode = HighSpeedMode.speedModeEnableVertical;
							} else if (relativePos.y() == this.highSpeedStartPos.y()) {
								this.highSpeedMode = HighSpeedMode.speedModeEnableHorizontal;
							} else {
								final float coef = (relativePos.y() - this.highSpeedStartPos.y())
										/ (relativePos.x() - this.highSpeedStartPos.x());
								if (FMath.abs(coef) <= 1) {
									this.highSpeedMode = HighSpeedMode.speedModeEnableHorizontal;
								} else {
									this.highSpeedMode = HighSpeedMode.speedModeEnableVertical;
								}
							}
							if (this.highSpeedMode == HighSpeedMode.speedModeEnableHorizontal) {
								this.highSpeedStartPos = this.highSpeedStartPos.withX(
										this.scrollOrigin.x() / this.maxSize.x() * (this.size.x() - paddingV.x()));
							} else {
								this.highSpeedStartPos = this.highSpeedStartPos.withY(
										this.scrollOrigin.y() / this.maxSize.y() * (this.size.y() - paddingV.y()));
							}
							requestRedraw();
						}
						this.scrollOrigin = this.scrollOrigin.withY(FMath.avg(0.0f, this.scrollOrigin.y(),
								(this.maxSize.y() - this.size.y() * this.limitScrolling.y())));
						return true;
					}
					if (this.highSpeedMode == HighSpeedMode.speedModeEnableHorizontal
							&& event.status() == KeyStatus.move) {
						this.scrollOrigin = this.scrollOrigin.withX((int) (this.maxSize.x()
								* (relativePos.x() - paddingH.left()) / (this.size.x() - paddingH.x())));
						this.scrollOrigin = this.scrollOrigin.withX(FMath.avg(0.0f, this.scrollOrigin.x(),
								(this.maxSize.x() - this.size.x() * this.limitScrolling.x())));
						requestRedraw();
						return true;
					}
					if (this.highSpeedMode == HighSpeedMode.speedModeEnableVertical
							&& event.status() == KeyStatus.move) {
						this.scrollOrigin = this.scrollOrigin.withY((int) (this.maxSize.y()
								* (relativePos.y() - paddingV.bottom()) / (this.size.y() - paddingV.y())));
						this.scrollOrigin = this.scrollOrigin.withY(FMath.avg(0.0f, this.scrollOrigin.y(),
								(this.maxSize.y() - this.size.y() * this.limitScrolling.y())));
						requestRedraw();
						return true;
					}
				}
			} else if (event.type() == KeyType.finger
					&& (this.highSpeedType == KeyType.unknow || this.highSpeedType == KeyType.finger)) {
				if (!this.singleFingerMode) {
					// ***********************
					// ** Two finger mode : **
					// ***********************
					if (event.inputId() >= 3) {
						return false;
					}
					final int idTable = event.inputId() - 1;
					if (event.status() == KeyStatus.down) {
						this.fingerPresent[idTable] = true;
					} else if (event.status() == KeyStatus.upAfter) {
						this.fingerPresent[idTable] = false;
					}
					if (!this.fingerScoolActivated) {
						this.fingerMoveStartPos[idTable] = new Vector2f(relativePos.x(), relativePos.y());
					}
					if (this.fingerPresent[0] && this.fingerPresent[1] && !this.fingerScoolActivated) {
						this.fingerScoolActivated = true;
						LOGGER.trace("SCROLL  == > START pos={}", this.fingerMoveStartPos);
					}
					if (this.fingerScoolActivated) {
						// 1: HighSpeedMode...
						// 2: remove all unneeded sub event ... ==> maybe a better methode ...
						if (event.status() == KeyStatus.move) {
							this.scrollOrigin = this.scrollOrigin.withX(this.scrollOrigin.x()
									- (relativePos.x() - this.fingerMoveStartPos[idTable].x()) * 0.5f);
							this.scrollOrigin = this.scrollOrigin.withY(this.scrollOrigin.y()
									- (relativePos.y() - this.fingerMoveStartPos[idTable].y()) * 0.5f);
							this.scrollOrigin = this.scrollOrigin.withX(FMath.avg(0.0f, this.scrollOrigin.x(),
									(this.maxSize.x() - this.size.x() * this.limitScrolling.x())));
							this.scrollOrigin = this.scrollOrigin.withY(FMath.avg(0.0f, this.scrollOrigin.y(),
									(this.maxSize.y() - this.size.y() * this.limitScrolling.y())));
							this.fingerMoveStartPos[idTable] = new Vector2f(relativePos.x(), relativePos.y());
							LOGGER.trace("SCROLL  == > MOVE this.scrollOrigin={} {} {}", this.scrollOrigin,
									relativePos, this.highSpeedStartPos);
							requestRedraw();
						}
						if (!this.fingerPresent[0] && !this.fingerPresent[1]) {
							if (event.status() == KeyStatus.upAfter) {
								// TODO : Reset event ...
								this.fingerScoolActivated = false;
								// WTF ??? _event.reset();
							}
						}
						return true;
					}
				} else // **************************
				// ** Single finger mode : **
				// **************************
				if (event.inputId() == 1) {
					LOGGER.trace("event 1: {}", event);
					if (event.status() == KeyStatus.down) {
						this.highSpeedMode = HighSpeedMode.speedModeInit;
						this.highSpeedType = KeyType.finger;
						this.highSpeedStartPos = new Vector2f(relativePos.x(), relativePos.y());
						LOGGER.trace("SCROLL  == > INIT");
						return true;
					} else if (event.status() == KeyStatus.upAfter) {
						this.highSpeedMode = HighSpeedMode.speedModeDisable;
						this.highSpeedType = KeyType.unknow;
						LOGGER.trace("SCROLL  == > DISABLE");
						requestRedraw();
						return true;
					} else if (this.highSpeedMode == HighSpeedMode.speedModeInit && event.status() == KeyStatus.move) {
						// wait that the cursor move more than 10 px to enable it :
						if (FMath.abs(relativePos.x() - this.highSpeedStartPos.x()) > 10
								|| FMath.abs(relativePos.y() - this.highSpeedStartPos.y()) > 10) {
							// the scrolling can start :
							// select the direction :
							this.highSpeedMode = HighSpeedMode.speedModeEnableFinger;
							LOGGER.debug("SCROLL  == > ENABLE");
							requestRedraw();
						}
						return true;
					} else if (this.highSpeedMode == HighSpeedMode.speedModeEnableFinger
							&& event.status() == KeyStatus.pressSingle) {
						// Keep all event in the range of moving
						return true;
					} else if (this.highSpeedMode == HighSpeedMode.speedModeEnableFinger
							&& event.status() == KeyStatus.pressDouble) {
						// Keep all event in the range of moving
						return true;
					}
					if (this.highSpeedMode == HighSpeedMode.speedModeEnableFinger && event.status() == KeyStatus.move) {
						//this.scrollOrigin.x = (int)(this.maxSize.x * x / this.size.x);
						this.scrollOrigin = this.scrollOrigin
								.withX(this.scrollOrigin.x() - (relativePos.x() - this.highSpeedStartPos.x()));
						this.scrollOrigin = this.scrollOrigin
								.withY(this.scrollOrigin.y() - (relativePos.y() - this.highSpeedStartPos.y()));
						this.scrollOrigin = this.scrollOrigin.withX(FMath.avg(0.0f, this.scrollOrigin.x(),
								(this.maxSize.x() - this.size.x() * this.limitScrolling.x())));
						this.scrollOrigin = this.scrollOrigin.withY(FMath.avg(0.0f, this.scrollOrigin.y(),
								(this.maxSize.y() - this.size.y() * this.limitScrolling.y())));
						this.highSpeedStartPos = new Vector2f(relativePos.x(), relativePos.y());
						LOGGER.trace("SCROLL  == > MOVE this.scrollOrigin={} {} {}", this.scrollOrigin, relativePos,
								this.highSpeedStartPos);
						requestRedraw();
						return true;
					}
				} else if (this.highSpeedMode == HighSpeedMode.speedModeDisable && event.status() == KeyStatus.leave) {
					this.highSpeedMode = HighSpeedMode.speedModeDisable;
					this.highSpeedType = KeyType.unknow;
					LOGGER.trace("SCROLL  == > DISABLE");
					requestRedraw();
					return true;
				}
			}
		} else if (this.scrollMode == ScrollMode.CENTER) {
			if (event.type() == KeyType.mouse) {
				float tmp1 = this.size.x() / this.maxSize.y();
				final float tmp2 = this.size.y() / this.maxSize.x();
				//LOGGER.info(" elements Zoom : " + tmp1 + " " + tmp2);
				tmp1 = FMath.min(tmp1, tmp2);
				if (event.inputId() == 4 && event.status() == KeyStatus.up) {
					this.zoom -= 0.1;
					if (tmp1 < 1.0) {
						this.zoom = FMath.max(tmp1, this.zoom);
					} else {
						this.zoom = FMath.max(1.0f, this.zoom);
					}
					requestRedraw();
					return true;
				} else if (event.inputId() == 5 && event.status() == KeyStatus.up) {
					this.zoom += 0.1;
					if (tmp1 > 1.0) {
						this.zoom = FMath.min(tmp1, this.zoom);
					} else {
						this.zoom = FMath.min(1.0f, this.zoom);
					}
					requestRedraw();
					return true;
				}
			}
		} else if (this.scrollMode == ScrollMode.GAME) {
			
		} else {
			LOGGER.error("Scrolling mode unknown: {}", this.scrollMode);
		}
		return false;
	}

	/**
	 * The focus ring of the theme (a list or a tree without a frame of its own): on its edges, over its rows. None in
	 * the game mode, which draws with its own projection.
	 */
	@Override
	protected void onRegenerateFocusRing(final CompositingGC target) {
		if (this.scrollMode == ScrollMode.GAME) {
			return;
		}
		drawFocusRing(target, Vector2f.ZERO, this.size, BorderRadius.ZERO);
	}

	@Override
	protected void onRegenerateDisplay() {
		this.compositingScrollbar.clear();
		if (this.scrollMode == ScrollMode.GAME || this.maxSize.equals(Vector2f.ZERO)) {
			this.compositingScrollbar.flush();
			return;
		}
		// the bars lie inside the room kept along the edges (a frame drawn by the widget)
		final float inset = scrollbarInset();
		// Draw vertical scrollbar if needed
		if (this.size.y() < this.maxSize.y() || this.scrollOrigin.y() != 0) {
			final float track = this.size.y() - 2.0f * inset;
			float lenScrollBar = track * this.size.y() / this.maxSize.y();
			lenScrollBar = FMath.avg(px(20.0f), lenScrollBar, track);
			final float maxScroll = this.maxSize.y() - this.size.y() * this.limitScrolling.y();
			float originScrollBar = 0;
			if (maxScroll > 0) {
				originScrollBar = this.scrollOrigin.y() / maxScroll;
			}
			originScrollBar = FMath.avg(0.0f, originScrollBar, 1.0f);
			originScrollBar *= (track - lenScrollBar);
			final float right = this.size.x() - inset;
			final float top = this.size.y() - inset;

			// Draw scrollbar background
			this.compositingScrollbar.setColor(getStyle().color("track", getStyleState(), Color.NONE));
			this.compositingScrollbar.setPos(new Vector2f(right - px(SCROLLBAR_WIDTH), inset));
			this.compositingScrollbar.rectangleWidth(new Vector2f(px(SCROLLBAR_WIDTH), track));

			// Draw scrollbar thumb: a pill inside the track
			this.compositingScrollbar.setColor(getStyle().color("thumb", getStyleState(), Color.GRAY));
			this.compositingScrollbar.setPos(new Vector2f(right - px(SCROLLBAR_WIDTH) + px(THUMB_INSET),
					top - originScrollBar - lenScrollBar + px(THUMB_INSET)));
			this.compositingScrollbar.rectangleRadius(new Vector2f(right - px(THUMB_INSET),
					top - originScrollBar - px(THUMB_INSET)), thumbRadius(lenScrollBar - 2.0f * px(THUMB_INSET)));
		}
		// Draw horizontal scrollbar if needed (at bottom, Y=0 in OpenGL)
		if (this.size.x() < this.maxSize.x() || this.scrollOrigin.x() != 0) {
			final float track = this.size.x() - 2.0f * inset - px(SCROLLBAR_WIDTH);
			float lenScrollBar = (this.size.x() - 2.0f * inset) * this.size.x() / this.maxSize.x();
			lenScrollBar = FMath.avg(px(20.0f), lenScrollBar, track);
			final float maxScroll = this.maxSize.x() - this.size.x() * this.limitScrolling.x();
			float originScrollBar = 0;
			if (maxScroll > 0) {
				originScrollBar = this.scrollOrigin.x() / maxScroll;
			}
			originScrollBar = FMath.avg(0.0f, originScrollBar, 1.0f);
			originScrollBar *= (track - lenScrollBar);

			// Draw scrollbar background
			this.compositingScrollbar.setColor(getStyle().color("track", getStyleState(), Color.NONE));
			this.compositingScrollbar.setPos(new Vector2f(inset, inset));
			this.compositingScrollbar.rectangleWidth(new Vector2f(track, px(SCROLLBAR_WIDTH)));

			// Draw scrollbar thumb: a pill inside the track
			this.compositingScrollbar.setColor(getStyle().color("thumb", getStyleState(), Color.GRAY));
			this.compositingScrollbar.setPos(new Vector2f(inset + originScrollBar + px(THUMB_INSET), inset + px(THUMB_INSET)));
			this.compositingScrollbar.rectangleRadius(
					new Vector2f(inset + originScrollBar + lenScrollBar - px(THUMB_INSET), inset + px(SCROLLBAR_WIDTH) - px(THUMB_INSET)),
					thumbRadius(lenScrollBar - 2.0f * px(THUMB_INSET)));
		}
		this.compositingScrollbar.flush();
	}

	/**
	 * Whether a scrollbar is drawn under a position: the arrow shows there, whatever the cursor of the widget (the text
	 * cursor of a text area is for its text, not for its bars).
	 * @param pos the position, in the coordinates of the window
	 * @return true over the vertical bar or the horizontal one, when it is shown
	 */
	private boolean isOverScrollbar(final Vector2f pos) {
		if (this.scrollMode == ScrollMode.GAME || this.maxSize.equals(Vector2f.ZERO)) {
			return false;
		}
		final Vector2f relative = relativePosition(pos);
		return isOverVerticalBar(relative) || isOverHorizontalBar(relative);
	}

	/**
	 * The zone of the vertical bar, the one the clicks and the cursor share: along the right edge, inside the
	 * {@link #scrollbarInset()}, and only when the bar is drawn.
	 * @param relative a position relative to the widget, y going up as in the drawing
	 */
	private boolean isOverVerticalBar(final Vector2f relative) {
		return (this.size.y() < this.maxSize.y() || this.scrollOrigin.y() != 0)
				&& relative.x() >= this.size.x() - scrollbarInset() - px(SCROLLBAR_WIDTH);
	}

	/**
	 * The zone of the horizontal bar, shared by the clicks and the cursor: along the bottom edge (y goes up, as in the
	 * drawing), inside the {@link #scrollbarInset()}, and only when the bar is drawn.
	 * @param relative a position relative to the widget, y going up as in the drawing
	 */
	private boolean isOverHorizontalBar(final Vector2f relative) {
		return (this.size.x() < this.maxSize.x() || this.scrollOrigin.x() != 0)
				&& relative.y() <= scrollbarInset() + px(SCROLLBAR_WIDTH);
	}

	/**
	 * Whether the click zone of a scrollbar holds a position (the tests).
	 * @param pos the position, in the coordinates of the window
	 * @return true over the vertical bar or the horizontal one, when it is shown
	 */
	boolean isOnScrollbar(final Vector2f pos) {
		return isOverScrollbar(pos);
	}

	/** The arrow over a scrollbar, the cursor of the widget everywhere else. */
	@Override
	protected Cursor getCursorAt(final Vector2f pos) {
		if (isOverScrollbar(pos)) {
			return Cursor.arrow;
		}
		return super.getCursorAt(pos);
	}

	/**
	 * The room kept between the edges of the widget and its scrollbars: a widget that draws its own frame gives the
	 * width of the frame, and the bars lie inside it. None by default: the bars touch the edges.
	 * @return the room, in pixels of the screen
	 */
	protected float scrollbarInset() {
		return 0.0f;
	}

	/**
	 * Scroll by a height while a drag and drop is held near an edge.
	 * @param dy the height, positive to show what is below
	 * @return true when it moved
	 */
	boolean autoScroll(final float dy) {
		final float max = Math.max(0.0f, this.maxSize.y() - this.size.y() * this.limitScrolling.y());
		final float next = Math.max(0.0f, Math.min(this.scrollOrigin.y() + dy, max));
		if (next == this.scrollOrigin.y()) {
			return false;
		}
		this.scrollOrigin = this.scrollOrigin.withY(next);
		requestRedraw();
		return true;
	}

	/**
	 * Reset the scoll of the subWidget
	 */
	public void resetScrollOrigin() {
		this.scrollOrigin = new Vector2f(0, 0);
	}

	/**
	 * Specify the mode of scrolling for this windows
	 * @param newMode the selected mode for the scrolling...
	 */
	protected void scrollingMode(final ScrollMode newMode) {
		this.scrollMode = newMode;
		if (this.scrollMode == ScrollMode.GAME) {
			// set the scene maximum size :
			this.maxSize = new Vector2f(FMath.max(this.size.x(), this.size.y()), this.maxSize.x());
			this.zoom = 1;
		}
	}

	/**
	 * set the scrolling limit when arriving at he end of the widget
	 * @param percentageLimit percent of the limit of view nothing in the widget when arriving at the end ...
	 */
	protected void setLimitScrolling(float percentageLimit) {
		percentageLimit = FMath.avg(0.1f, percentageLimit, 1.0f);
		this.limitScrolling = new Vector2f(percentageLimit, percentageLimit);
	}

	/**
	 * set the scrolling limit when arriving at he end of the widget
	 * @param percentageLimit percent of the limit of view nothing in the widget when arriving at the end for axis specific...
	 */
	protected void setLimitScrolling(final Vector2f percentageLimit) {
		this.limitScrolling = new Vector2f(FMath.avg(0.1f, percentageLimit.x(), 1.0f),
				FMath.avg(0.1f, percentageLimit.y(), 1.0f));
	}

	/**
	 * set the specific mawimum size of the widget
	 * @param localSize new Maximum size
	 */
	protected void setMaxSize(final Vector2f localSize) {
		this.maxSize = localSize;
	}

	/**
		 * Request a specific position for the scrolling of the current windows.
		 * @param borderWidth size of the border that requested the element might not to be
		 * @param currentPosition Position that is requested to view
		 * @param _center True if the position might be at the center of the widget
		 */
	protected void setScrollingPositionDynamic(final Vector2f borderWidth, final Vector2f currentPosition) {
		setScrollingPositionDynamic(borderWidth, currentPosition, false);
	}

	protected void setScrollingPositionDynamic(
			Vector2f borderWidth,
			final Vector2f currentPosition,
			final boolean center) {
		if (center) {
			borderWidth = new Vector2f(this.size.x() / 2 - borderWidth.x(), this.size.y() / 2 - borderWidth.y());
		}
		// check scrolling in X
		if (currentPosition.x() < (this.scrollOrigin.x() + borderWidth.x())) {
			this.scrollOrigin = this.scrollOrigin.withX(currentPosition.x() - borderWidth.x());
			this.scrollOrigin = this.scrollOrigin.withX(FMath.max(0.0f, this.scrollOrigin.x()));
		} else if (currentPosition.x() > (this.scrollOrigin.x() + this.size.x() - 2 * borderWidth.x())) {
			this.scrollOrigin = this.scrollOrigin.withX(currentPosition.x() - this.size.x() + 2 * borderWidth.x());
			this.scrollOrigin = this.scrollOrigin.withX(FMath.max(0.0f, this.scrollOrigin.x()));
		}
		// check scrolling in Y
		if (currentPosition.y() < (this.scrollOrigin.y() + borderWidth.y())) {
			this.scrollOrigin = this.scrollOrigin.withY(currentPosition.y() - borderWidth.y());
			this.scrollOrigin = this.scrollOrigin.withY(FMath.max(0.0f, this.scrollOrigin.y()));
		} else if (currentPosition.y() > (this.scrollOrigin.y() + this.size.y() - 2 * borderWidth.y())) {
			this.scrollOrigin = this.scrollOrigin.withY(currentPosition.y() - this.size.y() + 2 * borderWidth.y());
			this.scrollOrigin = this.scrollOrigin.withY(FMath.max(0.0f, this.scrollOrigin.y()));
		}
	}

	/**
	 * For mouse event when we have a scrolling UP and dows, specify the number of pixel that we scrolled
	 * @param nbPixel number of pixel scrolling
	 */
	protected void setScrollingSize(final float nbPixel) {
		this.pixelScrolling = nbPixel;
	}

	/**
	 * Set the single finger capabilities/
	 * @param status True if single inger mode, two otherwise/
	 */
	public void setSingleFinger(final boolean status) {
		if (this.singleFingerMode == status) {
			return;
		}
		this.singleFingerMode = status;
	}

	@Override
	protected void systemDraw(final DrawProperty displayProp) {
		UiFrame.push();
		// the rectangle of the widget for the 3D views: the one of the viewport these two modes set (drawn outside drawInClip, not scaled)
		final PixelRect outerRect = UiFrame.widgetRect(this.origin.x(), this.origin.y(), this.size.x(), this.size.y());
		try {
			if (this.scrollMode == ScrollMode.CENTER) {
				// here we invert the reference of the standard openGl view because the reference in the common display is Top left and not bottom left
				UiFrame.viewport(this.origin.x(), this.origin.y(), this.size.x(), this.size.y());
				final Matrix4f tmpProjection = Matrix4f.createMatrixOrtho(-this.size.x() / 2, this.size.x() / 2,
						-this.size.y() / 2, this.size.y() / 2, -1, 1);
				final Matrix4f tmpScale = Matrix4f.createMatrixScale(new Vector2f(this.zoom, this.zoom));
				final Matrix4f tmpTranslate = Matrix4f
						.createMatrixTranslate(new Vector2f(-this.maxSize.x() / 2, -this.maxSize.y() / 2));
				final Matrix4f tmpMat = tmpProjection.multiply(tmpScale).multiply(tmpTranslate);
				// set internal matrix system :
				UiFrame.projection(tmpMat);
				// Call the widget drawing methode
				onDraw();
			} else if (this.scrollMode == ScrollMode.GAME) {
				// here we invert the reference of the standard openGl view because the reference in the common display is Top left and not bottom left
				UiFrame.viewport(this.origin.x(), this.origin.y(), this.size.x(), this.size.y());
				final Matrix4f tmpProjection = Matrix4f.createMatrixOrtho(-this.size.x() / 2, this.size.x() / 2,
						-this.size.y() / 2, this.size.y() / 2, -1, 1);
				final Matrix4f tmpTranslate = Matrix4f
						.createMatrixTranslate(new Vector2f(-this.maxSize.x() / 2, -this.maxSize.y() / 2));
				final Matrix4f tmpMat = tmpProjection.multiply(tmpTranslate);
				// set internal matrix system :
				UiFrame.projection(tmpMat);
				// Call the widget drawing methode
				onDraw();
			} else {
				super.systemDraw(displayProp);
			}
		} finally {
			UiFrame.restoreWidgetRect(outerRect);
			UiFrame.pop();
		}
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public ScrollableWidget onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public ScrollableWidget onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public ScrollableWidget id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public ScrollableWidget tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public ScrollableWidget tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public ScrollableWidget shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public ScrollableWidget visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public ScrollableWidget grow() {
		super.grow();
		return this;
	}

	@Override
	public ScrollableWidget grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public ScrollableWidget stretch() {
		super.stretch();
		return this;
	}

	@Override
	public ScrollableWidget stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public ScrollableWidget align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public ScrollableWidget minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public ScrollableWidget minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public ScrollableWidget minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public ScrollableWidget maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public ScrollableWidget maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public ScrollableWidget maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public ScrollableWidget width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public ScrollableWidget height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public ScrollableWidget widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public ScrollableWidget heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public ScrollableWidget clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public ScrollableWidget clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public ScrollableWidget focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public ScrollableWidget tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public ScrollableWidget style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public ScrollableWidget disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public ScrollableWidget cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
