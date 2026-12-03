/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.filechooser;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.esignal.Signal;
import org.atriasoft.esignal.SignalEmpty;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.CompositingIcons;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.compositing.IconAtlas;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.resource.font.FontMode;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.gale.key.KeyStatus;

/**
 * The path of the folder shown, as clickable segments in a field: "Home › Documents › Projects".
 * A click on a segment opens it; a click on the free end of the field asks to type a path
 * ({@link #signalEdit}). The first segments give way to "…" when the path is too long.
 *
 * <p>Theme style {@code PathBar}: {@code background}, {@code border-color}, {@code border-width},
 * {@code border-radius}, {@code text} (the folder shown), {@code text-muted} (its parents),
 * {@code separator}, {@code hover}, {@code height}.</p>
 */
public class PathBar extends Widget {
	private static final List<String> ICONS = List.of("home", "computer", "chevron-right");
	private static final int ICON_SIZE = 16;
	private static final float PAD_X = 6.0f;
	private static final float CRUMB_PAD = 6.0f;
	private static final float SEPARATOR = 14.0f;

	/** A segment is clicked: the folder to open. */
	public final Signal<Path> signalNavigate = new Signal<>();
	/** The free end of the field is clicked: type a path. */
	public final SignalEmpty signalEdit = new SignalEmpty();

	private final List<PathCrumb> crumbs = new ArrayList<>();
	/** Left and right of each segment drawn (index in crumbs), from the last layout. */
	private final List<float[]> hits = new ArrayList<>();
	private final List<Path> hitPaths = new ArrayList<>();
	private int hoverHit = -1;

	private final CompositingGC base = new CompositingGC();
	private final CompositingIcons icons = new CompositingIcons();
	private final CompositingText text = new CompositingText();

	public PathBar() {
		this.propertyCanFocus = false;
	}

	/**
	 * @param newCrumbs the segments of the folder shown, the folder last
	 */
	public void setCrumbs(final List<PathCrumb> newCrumbs) {
		this.crumbs.clear();
		this.crumbs.addAll(newCrumbs);
		this.hoverHit = -1;
		markToRedraw();
	}

	@Override
	public void calculateMinMaxSize() {
		final float height = getStyle().number("height", getStyleState(), 32.0f);
		this.minSize = new Vector2f(120, height);
	}

	@Override
	public void onChangeSize() {
		super.onChangeSize();
		markToRedraw();
	}

	private int hitAt(final float xxx) {
		for (int iii = 0; iii < this.hits.size(); iii++) {
			final float[] hit = this.hits.get(iii);
			if (xxx >= hit[0] && xxx < hit[1]) {
				return iii;
			}
		}
		return -1;
	}

	@Override
	public boolean onEventInput(final EventInput event) {
		final Vector2f rel = relativePosition(event.pos());
		if (event.status() == KeyStatus.leave) {
			setHover(-1);
			return false;
		}
		if (event.inputId() == 0) {
			setHover(hitAt(rel.x()));
			return false;
		}
		if (event.inputId() != 1) {
			return false;
		}
		if (event.status() == KeyStatus.pressSingle) {
			final int hit = hitAt(rel.x());
			if (hit >= 0) {
				this.signalNavigate.emit(this.hitPaths.get(hit));
			} else {
				this.signalEdit.emit();
			}
		}
		return true;
	}

	private void setHover(final int hit) {
		if (hit != this.hoverHit) {
			this.hoverHit = hit;
			markToRedraw();
		}
	}

	private float crumbWidth(final PathCrumb crumb, final boolean last) {
		if (last) {
			this.text.setFontMode(FontMode.BOLD);
		}
		float width = this.text.calculateSize(crumb.label()).x() + 2 * CRUMB_PAD;
		this.text.setFontMode(FontMode.REGULAR);
		if (crumb.icon() != null) {
			width += ICON_SIZE + 6.0f;
		}
		return width;
	}

	@Override
	public void onRegenerateDisplay() {
		if (!needRedraw()) {
			return;
		}
		final Style style = getStyle();
		final int state = getStyleState();
		this.base.clear();
		this.icons.clear();
		this.text.clear();
		this.icons.setAtlas(IconAtlas.get(ICON_SIZE, ICONS));
		this.hits.clear();
		this.hitPaths.clear();
		final float radius = style.number("border-radius", state, 6.0f);
		final float border = style.number("border-width", state, 1.0f);
		if (border > 0) {
			this.base.setColor(style.color("border-color", state, Color.GRAY));
			this.base.setPos(Vector2f.ZERO);
			this.base.rectangleRadius(this.size, radius);
		}
		this.base.setColor(style.color("background", state, Color.WHITE));
		this.base.setPos(new Vector2f(border, border));
		this.base.rectangleRadius(this.size.less(border), Math.max(0.0f, radius - border));

		// the segments that fit, from the folder shown backward
		final float room = this.size.x() - 2 * PAD_X;
		final float ellipsisWidth = this.text.calculateSize("…").x() + 2 * CRUMB_PAD + SEPARATOR;
		int first = this.crumbs.size();
		float used = 0.0f;
		while (first > 0) {
			final float width = crumbWidth(this.crumbs.get(first - 1), first == this.crumbs.size())
					+ (first < this.crumbs.size() ? SEPARATOR : 0.0f);
			final float reserve = first - 1 > 0 ? ellipsisWidth : 0.0f;
			if (used + width + reserve > room && first < this.crumbs.size()) {
				break;
			}
			used += width;
			first--;
		}
		final float textHeight = this.text.calculateSize("Ay").y();
		final float textY = Math.round((this.size.y() - textHeight) * 0.5f);
		final float iconY = Math.round((this.size.y() - ICON_SIZE) * 0.5f);
		final Color muted = style.color("text-muted", state, Color.GRAY);
		final Color strong = style.color("text", state, Color.BLACK);
		final Color separator = style.color("separator", state, muted);
		final Color hover = style.color("hover", state, Color.NONE);
		this.text.setClipping(new Vector2f(PAD_X, 0), new Vector2f(this.size.x() - PAD_X, this.size.y()));
		float xxx = PAD_X;
		final int hoverHitBefore = this.hoverHit;
		if (first > 0) {
			// "…": the folders hidden, a click opens the nearest of them
			final float width = this.text.calculateSize("…").x() + 2 * CRUMB_PAD;
			addHit(xxx, xxx + width, this.crumbs.get(first - 1).path(), hoverHitBefore, hover);
			this.text.setColor(muted);
			this.text.setPos(new Vector2f(xxx + CRUMB_PAD, textY));
			this.text.print("…");
			xxx += width;
			this.icons.print("chevron-right", new Vector2f(xxx - 1, iconY), separator);
			xxx += SEPARATOR;
		}
		for (int iii = first; iii < this.crumbs.size(); iii++) {
			final PathCrumb crumb = this.crumbs.get(iii);
			final boolean last = iii == this.crumbs.size() - 1;
			final float width = Math.min(crumbWidth(crumb, last), this.size.x() - PAD_X - xxx);
			addHit(xxx, xxx + width, crumb.path(), hoverHitBefore, hover);
			float left = xxx + CRUMB_PAD;
			if (crumb.icon() != null) {
				this.icons.print(crumb.icon(), new Vector2f(left, iconY), last ? strong : muted);
				left += ICON_SIZE + 6.0f;
			}
			if (last) {
				this.text.setFontMode(FontMode.BOLD);
			}
			this.text.setColor(last ? strong : muted);
			this.text.setPos(new Vector2f(left, textY));
			this.text.print(crumb.label());
			this.text.setFontMode(FontMode.REGULAR);
			xxx += width;
			if (!last) {
				this.icons.print("chevron-right", new Vector2f(xxx - 1, iconY), separator);
				xxx += SEPARATOR;
			}
		}
		this.base.flush();
		this.icons.flush();
		this.text.flush();
	}

	private void addHit(final float left, final float right, final Path path, final int hover, final Color hoverColor) {
		if (this.hits.size() == hover) {
			this.base.setColor(hoverColor);
			this.base.setPos(new Vector2f(left, 4));
			this.base.rectangleRadius(new Vector2f(right, this.size.y() - 4), 4.0f);
		}
		this.hits.add(new float[] { left, right });
		this.hitPaths.add(path);
	}

	@Override
	protected void onDraw() {
		this.base.draw();
		this.icons.draw();
		this.text.draw();
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public PathBar tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public PathBar tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public PathBar expand(final boolean x, final boolean y) {
		super.expand(x, y);
		return this;
	}

	@Override
	public PathBar expandX(final boolean expand) {
		super.expandX(expand);
		return this;
	}

	@Override
	public PathBar expandY(final boolean expand) {
		super.expandY(expand);
		return this;
	}

	@Override
	public PathBar fill(final boolean x, final boolean y) {
		super.fill(x, y);
		return this;
	}

	@Override
	public PathBar fillX(final boolean fill) {
		super.fillX(fill);
		return this;
	}

	@Override
	public PathBar fillY(final boolean fill) {
		super.fillY(fill);
		return this;
	}

	@Override
	public PathBar expandIfFree(final boolean x, final boolean y) {
		super.expandIfFree(x, y);
		return this;
	}

	@Override
	public PathBar expandIfFreeX(final boolean expand) {
		super.expandIfFreeX(expand);
		return this;
	}

	@Override
	public PathBar expandIfFreeY(final boolean expand) {
		super.expandIfFreeY(expand);
		return this;
	}

	@Override
	public PathBar gravity(final Gravity gravity) {
		super.gravity(gravity);
		return this;
	}

	@Override
	public PathBar visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public PathBar minSize(final Dimension2f size) {
		super.minSize(size);
		return this;
	}

	@Override
	public PathBar minSizePixel(final float x, final float y) {
		super.minSizePixel(x, y);
		return this;
	}

	@Override
	public PathBar minSizePixelX(final float x) {
		super.minSizePixelX(x);
		return this;
	}

	@Override
	public PathBar minSizePixelY(final float y) {
		super.minSizePixelY(y);
		return this;
	}

	@Override
	public PathBar maxSize(final Dimension2f size) {
		super.maxSize(size);
		return this;
	}

	@Override
	public PathBar maxSizePixel(final float x, final float y) {
		super.maxSizePixel(x, y);
		return this;
	}

	@Override
	public PathBar maxSizePixelX(final float x) {
		super.maxSizePixelX(x);
		return this;
	}

	@Override
	public PathBar maxSizePixelY(final float y) {
		super.maxSizePixelY(y);
		return this;
	}

	@Override
	public PathBar focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public PathBar tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public PathBar style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public PathBar disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}
	// END fluent overrides
}
