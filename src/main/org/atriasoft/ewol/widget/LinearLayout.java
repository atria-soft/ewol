/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.Distance;
import org.atriasoft.etk.math.FMath;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.ewol.Gravity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Lays its children out one after the other, along one axis (see {@link Row} and {@link Column}, which fix the
 * initial orientation; the mode stays a property that can change at runtime).
 */
public class LinearLayout extends MultiContainer {
	private static final Logger LOGGER = LoggerFactory.getLogger(LinearLayout.class);

	public enum DisplayMode {
		HORIZONTAL, //!< Horizontal mode
		VERTICAL; //!< Vertical mode
	}
	
	protected Dimension2f propertyBorderSize = Dimension2f.ZERO; //!< Border size needed for all the display
	protected DisplayMode propertyMode = DisplayMode.HORIZONTAL; //!< Method to display the widget list (vert/hory ...)
	protected float propertyGap = 0.0f; //!< Space in whole pixels between two consecutive visible children
	
	/**
	 * Constructor
	 */
	public LinearLayout() {
		
	}
	
	/**
	 * Constructor
	 * @param mode The mode to display the elements
	 */
	public LinearLayout(final DisplayMode mode) {
		this.propertyMode = mode;
	}
	
	@Override
	public void calculateMinMaxSize() {
		LOGGER.trace("[{}] update minimum size", getId());
		List<Widget> orderedSubWidget = this.subWidget;
		if (this.propertyMode == DisplayMode.VERTICAL) {
			orderedSubWidget = this.subWidget.reversed();
		}
		this.childrenGrow = Vector2b.FALSE;
		this.minSize = this.propertyMinSize.getPixel();
		final Vector2f tmpBorderSize = this.propertyBorderSize.getPixel();
		LOGGER.trace("[{}] {{}} set min size: {}", getId(), getClass().getCanonicalName(), this.minSize);
		boolean first = true;
		for (final Widget it : orderedSubWidget) {
			if (it == null) {
				continue;
			}
			it.calculateMinMaxSize();
			if (it.canExpand().x()) {
				this.childrenGrow = this.childrenGrow.withX(true);
			}
			if (it.canExpand().y()) {
				this.childrenGrow = this.childrenGrow.withY(true);
			}
			final Vector2f tmpSize = it.getCalculateMinSize();
			LOGGER.trace("[{}] NewMinSize={}", getId(), tmpSize);
			LOGGER.trace("[{}] {{}}     Get minSize={}", getId(), getClass().getCanonicalName(), tmpSize);
			final float gap = first || !it.isVisible() ? 0.0f : this.propertyGap;
			if (it.isVisible()) {
				first = false;
			}
			if (this.propertyMode == DisplayMode.VERTICAL) {
				this.minSize = this.minSize.withY(this.minSize.y() + gap + tmpSize.y());
				if (tmpSize.x() > this.minSize.x()) {
					this.minSize = this.minSize.withX(tmpSize.x());
				}
			} else {
				this.minSize = this.minSize.withX(this.minSize.x() + gap + tmpSize.x());
				if (tmpSize.y() > this.minSize.y()) {
					this.minSize = this.minSize.withY(tmpSize.y());
				}
			}
		}
		this.minSize = this.minSize.add(tmpBorderSize.multiply(2));
		LOGGER.trace("[{}] Result min size : {}", getId(), this.minSize);
	}
	
	@JsonProperty("border")
	@JacksonXmlProperty(isAttribute = true, localName = "border")
	public Dimension2f getBorderSize() {
		return this.propertyBorderSize;
	}
	
	@JsonProperty("mode")
	@JacksonXmlProperty(isAttribute = true, localName = "mode")
	public DisplayMode getMode() {
		return this.propertyMode;
	}
	
	@Override
	public void onChangeSize() {
		// Not super.onChangeSize(): MultiContainer's lays every child out in the whole sizer first, a pass thrown away
		// below that a child may not forget (a scroll view clamps its offset to that taller viewport). The C++ ewol
		// calls Widget::onChangeSize() here, which only marks the widget to redraw: done at the end.
		List<Widget> orderedSubWidget = this.subWidget;
		if (this.propertyMode == DisplayMode.VERTICAL) {
			orderedSubWidget = this.subWidget.reversed();
		}
		final Vector2f tmpBorderSize = this.propertyBorderSize.getPixel();
		LOGGER.trace("[{}] update size: {} nbElement: {} borderSize={} from border={}", getId(), this.size,
				orderedSubWidget.size(), tmpBorderSize, this.propertyBorderSize);
		final Vector2f localWidgetSize = this.size.less(tmpBorderSize.multiply(2.0f));
		// -1- calculate min-size and expand requested:
		Vector2f minSize = Vector2f.ZERO;
		Vector2i nbWidgetExpand = Vector2i.ZERO;
		// the children that expand if free (expandIfFree) and do not expand on that axis
		Vector2i nbWidgetIfFree = Vector2i.ZERO;
		boolean first = true;
		for (final Widget it : orderedSubWidget) {
			if (it == null) {
				continue;
			}
			final Vector2f tmpSize = it.getCalculateMinSize();
			final float gap = first || !it.isVisible() ? 0.0f : this.propertyGap;
			if (it.isVisible()) {
				first = false;
			}
			if (this.propertyMode == DisplayMode.VERTICAL) {
				minSize = new Vector2f(Math.max(minSize.x(), tmpSize.x()), minSize.y() + gap + tmpSize.y());
			} else {
				minSize = new Vector2f(minSize.x() + gap + tmpSize.x(), Math.max(minSize.y(), tmpSize.y()));
			}
			final Vector2b expand = it.canExpand();
			nbWidgetExpand = nbWidgetExpand.add(expand.x() ? 1 : 0, expand.y() ? 1 : 0);
			final Vector2b ifFree = it.canExpandIfFree();
			nbWidgetIfFree = nbWidgetIfFree.add(ifFree.x() && !expand.x() ? 1 : 0, ifFree.y() && !expand.y() ? 1 : 0);
		}
		// -2- Calculate the size to add at every elements: the free space along the axis of the sizer goes to the
		// children that expand along it; when none does, to the ones that expand if free (wherever they are), never
		// to both. It is divided by the number of children that take it, on this axis only.
		final boolean vertical = this.propertyMode == DisplayMode.VERTICAL;
		final int nbExpandAlong = vertical ? nbWidgetExpand.y() : nbWidgetExpand.x();
		final int nbIfFreeAlong = vertical ? nbWidgetIfFree.y() : nbWidgetIfFree.x();
		final boolean ifFreeTakes = nbExpandAlong == 0 && nbIfFreeAlong > 0;
		final int nbGrowing = ifFreeTakes ? nbIfFreeAlong : nbExpandAlong;
		float deltaExpandSize = 0.0f;
		if (nbGrowing > 0) {
			if (vertical) {
				deltaExpandSize = (localWidgetSize.y() - minSize.y()) / nbGrowing;
			} else {
				deltaExpandSize = (localWidgetSize.x() - minSize.x()) / nbGrowing;
			}
			if (deltaExpandSize < 0.0) {
				deltaExpandSize = 0;
			}
		}
		// -3- Configure all at the min size ...
		for (final Widget it : orderedSubWidget) {
			if (it == null) {
				continue;
			}
			it.setSize(it.getCalculateMinSize());
		}
		// -4- For each element we apply the minmax range and update if needed
		while (deltaExpandSize > 0.0001f) {
			float residualNext = 0.0f;
			// get the number of element that need to devide...
			int countCalculation = nbGrowing;
			// -4.1- Update every subWidget size
			for (final Widget it : orderedSubWidget) {
				if (it == null) {
					continue;
				}
				Vector2f tmpSizeMin = it.getSize();
				final Vector2f tmpSizeMax = it.getCalculateMaxSize();
				// Now update his size  his size in X and the current sizer size in Y:
				if (this.propertyMode == DisplayMode.VERTICAL) {
					if (it.canExpand().y() || (ifFreeTakes && it.canExpandIfFree().y())) {
						float sizeExpand = tmpSizeMin.y() + deltaExpandSize;
						if (sizeExpand > tmpSizeMax.y()) {
							residualNext += (sizeExpand - tmpSizeMax.y());
							sizeExpand = tmpSizeMax.y();
							countCalculation--;
						}
						tmpSizeMin = tmpSizeMin.withY(sizeExpand);
					}
					it.setSize(tmpSizeMin);
				} else {
					if (it.canExpand().x() || (ifFreeTakes && it.canExpandIfFree().x())) {
						float sizeExpand = tmpSizeMin.x() + deltaExpandSize;
						if (sizeExpand > tmpSizeMax.x()) {
							residualNext += (sizeExpand - tmpSizeMax.x());
							sizeExpand = tmpSizeMax.x();
							countCalculation--;
						}
						tmpSizeMin = tmpSizeMin.withX(sizeExpand);
					}
					it.setSize(tmpSizeMin);
				}
			}
			// Reset size add ...
			deltaExpandSize = 0.0f;
			if (residualNext < 0.0001f) {
				break;
			}
			if (countCalculation <= 0) {
				break;
			}
			deltaExpandSize = residualNext / countCalculation;
			if (deltaExpandSize < 0.0f) {
				deltaExpandSize = 0.0f;
				break;
			}
		}
		// -5- Update the expand in the second size if vert ==> X and if hori ==> Y
		for (final Widget it : orderedSubWidget) {
			if (it == null) {
				continue;
			}
			// Now update his size, his size in X and the current sizer size in Y:
			if (this.propertyMode == DisplayMode.VERTICAL) {
				if (!it.canExpand().x() && !it.canExpandIfFree().x()) {
					continue;
				}
				Vector2f tmpSizeMin = it.getSize();
				tmpSizeMin = tmpSizeMin
						.withX(FMath.avg(tmpSizeMin.x(), localWidgetSize.x(), it.getCalculateMaxSize().x()));
				it.setSize(tmpSizeMin);
			} else {
				if (!it.canExpand().y() && !it.canExpandIfFree().y()) {
					continue;
				}
				Vector2f tmpSizeMin = it.getSize();
				tmpSizeMin = tmpSizeMin
						.withY(FMath.avg(tmpSizeMin.y(), localWidgetSize.y(), it.getCalculateMaxSize().y()));
				it.setSize(tmpSizeMin);
			}
		}
		// -6- Force size at the entire number:
		for (final Widget it : orderedSubWidget) {
			if (it == null) {
				continue;
			}
			it.setSize(Vector2f.clipInt(it.getSize()));
		}
		// -7- get under Size
		Vector2f underSize = Vector2f.ZERO;
		boolean firstUnder = true;
		for (final Widget it : orderedSubWidget) {
			if (it == null) {
				continue;
			}
			final Vector2f size = it.getSize();
			final float gap = firstUnder || !it.isVisible() ? 0.0f : this.propertyGap;
			if (it.isVisible()) {
				firstUnder = false;
			}
			if (this.propertyMode == DisplayMode.VERTICAL) {
				underSize = new Vector2f(Math.max(underSize.x(), size.x()), underSize.y() + gap + size.y());
			} else {
				underSize = new Vector2f(underSize.x() + gap + size.x(), Math.max(underSize.y(), size.y()));
			}
		}
		final Vector2f deltas = localWidgetSize.less(underSize);
		
		// -8- Calculate the local origin, depending of the gravity:
		Vector2f tmpOrigin = this.origin.add(tmpBorderSize).add(this.propertyGravity.gravityGenerateDelta(deltas));
		// -9- Set sub widget origin:
		// For perpendicular centering, use the smaller of underSize and localWidgetSize.
		// Otherwise, when the content overflows the container, children would be centered
		// relative to the overflow area, shifting them out of the visible region.
		final Vector2f crossAlignSize = Vector2f.min(underSize, localWidgetSize);
		boolean firstPlaced = true;
		for (final Widget it : orderedSubWidget) {
			if (it == null) {
				continue;
			}
			if (!firstPlaced && it.isVisible()) {
				if (this.propertyMode == DisplayMode.VERTICAL) {
					tmpOrigin = tmpOrigin.withY(tmpOrigin.y() + this.propertyGap);
				} else {
					tmpOrigin = tmpOrigin.withX(tmpOrigin.x() + this.propertyGap);
				}
			}
			if (it.isVisible()) {
				firstPlaced = false;
			}
			Vector2f origin;
			final Vector2f size = it.getSize();
			if (this.propertyMode == DisplayMode.VERTICAL) {
				origin = Vector2f.clipInt(tmpOrigin.add(this.offset)
						.add(this.propertyGravity.gravityGenerateDelta(new Vector2f(crossAlignSize.x() - size.x(), 0.0f))));
			} else {
				origin = Vector2f.clipInt(tmpOrigin.add(this.offset)
						.add(this.propertyGravity.gravityGenerateDelta(new Vector2f(0.0f, crossAlignSize.y() - size.y()))));
			}
			it.setOrigin(origin);
			if (this.propertyMode == DisplayMode.VERTICAL) {
				tmpOrigin = tmpOrigin.withY(tmpOrigin.y() + size.y());
			} else {
				tmpOrigin = tmpOrigin.withX(tmpOrigin.x() + size.x());
			}
		}
		// -10- Update all subSize at every element:
		for (final Widget it : orderedSubWidget) {
			if (it == null) {
				continue;
			}
			it.onChangeSize();
		}
		markToRedraw();
	}
	
	@JsonProperty("gap")
	@JacksonXmlProperty(isAttribute = true, localName = "gap")
	public float getGap() {
		return this.propertyGap;
	}

	/**
	 * Set the space in pixels between two consecutive children (none before the first, nor after the last).
	 * The gap is rounded to whole pixels, like the sizes and the positions the layout gives to the children:
	 * a gap of 7.5 is 8 (a fractional gap would alternate between 7 and 8 px from one child to the next).
	 * @param propertyGap the gap in pixels, negative values count as 0
	 */
	public void setGap(final float propertyGap) {
		final float gap = Math.round(Math.max(0.0f, propertyGap));
		if (this.propertyGap == gap) {
			return;
		}
		this.propertyGap = gap;
		markToRedraw();
		requestUpdateSize();
	}

	public void setBorderSize(final Dimension2f propertyBorderSize) {
		if (this.propertyBorderSize.equals(propertyBorderSize)) {
			return;
		}
		this.propertyBorderSize = propertyBorderSize;
	}
	
	public void setMode(final DisplayMode propertyMode) {
		if (this.propertyMode.equals(propertyMode)) {
			return;
		}
		this.propertyMode = propertyMode;
	}
	
	// ========================================================================
	// Fluent API (the factories are Row.of / Column.of)
	// ========================================================================
	
	/**
	 * Fluent method to set the space between two consecutive children.
	 * @param gap the gap in pixels, rounded to whole pixels (see {@link #setGap(float)})
	 * @return this sizer for chaining
	 */
	public LinearLayout gap(final float gap) {
		setGap(gap);
		return this;
	}

	/**
	 * Fluent method to set the same border size, in pixels, on both axes (the space around the children).
	 * @param padding the space in pixels
	 * @return this sizer for chaining
	 */
	public LinearLayout padding(final float padding) {
		setBorderSize(new Dimension2f(new Vector2f(padding, padding), Distance.PIXEL));
		return this;
	}

	/**
	 * Fluent method to set border size.
	 * @param border the border size
	 * @return this sizer for chaining
	 */
	public LinearLayout border(final Dimension2f border) {
		setBorderSize(border);
		return this;
	}
	
	/**
	 * Fluent method to add a child widget.
	 * @param widget the widget to add
	 * @return this sizer for chaining
	 */
	public LinearLayout add(final Widget widget) {
		subWidgetAdd(widget);
		return this;
	}
	
	/**
	 * Fluent method to add multiple child widgets.
	 * @param widgets the widgets to add
	 * @return this sizer for chaining
	 */
	public LinearLayout add(final Widget... widgets) {
		for (final Widget widget : widgets) {
			subWidgetAdd(widget);
		}
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from MultiContainer
	@Override
	public LinearLayout lockExpand(final boolean x, final boolean y) {
		super.lockExpand(x, y);
		return this;
	}

	// from Widget
	@Override
	public LinearLayout tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public LinearLayout tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public LinearLayout expand(final boolean x, final boolean y) {
		super.expand(x, y);
		return this;
	}

	@Override
	public LinearLayout expandX(final boolean expand) {
		super.expandX(expand);
		return this;
	}

	@Override
	public LinearLayout expandY(final boolean expand) {
		super.expandY(expand);
		return this;
	}

	@Override
	public LinearLayout fill(final boolean x, final boolean y) {
		super.fill(x, y);
		return this;
	}

	@Override
	public LinearLayout fillX(final boolean fill) {
		super.fillX(fill);
		return this;
	}

	@Override
	public LinearLayout fillY(final boolean fill) {
		super.fillY(fill);
		return this;
	}

	@Override
	public LinearLayout expandIfFree(final boolean x, final boolean y) {
		super.expandIfFree(x, y);
		return this;
	}

	@Override
	public LinearLayout expandIfFreeX(final boolean expand) {
		super.expandIfFreeX(expand);
		return this;
	}

	@Override
	public LinearLayout expandIfFreeY(final boolean expand) {
		super.expandIfFreeY(expand);
		return this;
	}

	@Override
	public LinearLayout gravity(final Gravity gravity) {
		super.gravity(gravity);
		return this;
	}

	@Override
	public LinearLayout visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public LinearLayout minSize(final Dimension2f size) {
		super.minSize(size);
		return this;
	}

	@Override
	public LinearLayout minSizePixel(final float x, final float y) {
		super.minSizePixel(x, y);
		return this;
	}

	@Override
	public LinearLayout minSizePixelX(final float x) {
		super.minSizePixelX(x);
		return this;
	}

	@Override
	public LinearLayout minSizePixelY(final float y) {
		super.minSizePixelY(y);
		return this;
	}

	@Override
	public LinearLayout maxSize(final Dimension2f size) {
		super.maxSize(size);
		return this;
	}

	@Override
	public LinearLayout maxSizePixel(final float x, final float y) {
		super.maxSizePixel(x, y);
		return this;
	}

	@Override
	public LinearLayout maxSizePixelX(final float x) {
		super.maxSizePixelX(x);
		return this;
	}

	@Override
	public LinearLayout maxSizePixelY(final float y) {
		super.maxSizePixelY(y);
		return this;
	}

	@Override
	public LinearLayout focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public LinearLayout tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public LinearLayout style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public LinearLayout disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}
	// END fluent overrides
}
