/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.DrawProperty;
import org.atriasoft.ewol.object.EwolObject;
import org.atriasoft.ewol.theme.ThemeManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A widget built from a widget of its own, its <em>part</em> (the row of a mark and a text of a check box, the column
 * of a title and a body of a section): it measures, places, draws and hands the input to its part as a container does
 * to its child, but the part is not the application's. A compound widget has no {@code setContent}, {@code add} nor
 * {@code remove}: what it shows is said by its own methods ({@code CheckBox.text(label)}, {@code Section.add(widgets...)}).
 * <pre>{@code
 * public final class Readout extends CompoundWidget {
 *     private final Label value = Label.create("");
 *     public Readout(final String name) { setPart(Row.of(Label.muted(name), Spacer.flex(), this.value).gap(8)); }
 *     public Readout value(final String text) { this.value.setText(text); return this; }
 * }
 * }</pre>
 *
 * <p>An author builds a compound widget the same way: extend this class, build the part in the constructor and give it
 * with {@link #setPart(Widget)}. {@link SingleContainer} is the compound widget whose part is the application's: its
 * content.</p>
 *
 * <p>The part is not in {@link #getChildren()}: the application cannot reach it, so it cannot add to it, take a widget
 * out of it or clear it (the compound widget would no longer know what it holds). Tab, the shortcuts and the other walks
 * of the tree of ewol go through it all the same.</p>
 */
public abstract class CompoundWidget extends Widget {
	private static final Logger LOGGER = LoggerFactory.getLogger(CompoundWidget.class);
	/** The part: read and changed by the widgets of this package only ({@link #getPart()} elsewhere). */
	Widget subWidget = null;
	/** The theme and the texts as of the last measure ({@link #onThemeOrTextsChange()}). */
	private long seenThemeGeneration = ThemeManager.generation();
	private int seenTextRevision = ETranslate.getRevision();

	/** A compound widget without part yet: the constructor of the subclass gives it ({@link #setPart(Widget)}). */
	protected CompoundWidget() {}

	/**
	 * The widget this one is built from.
	 * @return the part, null before it is given
	 */
	protected final Widget getPart() {
		return this.subWidget;
	}

	/**
	 * Give the widget this one is built from: the one there was leaves (it is not destroyed), the new one leaves the
	 * container it was in.
	 * @param part the part (not null: {@link #clearPart()} takes it away)
	 * @throws IllegalArgumentException when the part is null
	 */
	protected final void setPart(final Widget part) {
		if (part == null) {
			throw new IllegalArgumentException(getClass().getSimpleName() + ".setPart(null): clearPart() takes the part away");
		}
		if (part == this.subWidget) {
			return;
		}
		if (this.subWidget != null) {
			this.subWidget.removeParent();
			this.subWidget = null;
		}
		this.subWidget = part;
		part.setParent(this);
		requestRedraw();
		requestLayout();
	}

	/**
	 * Take the part away (it is not destroyed: it can go elsewhere); nothing when there is none.
	 */
	protected final void clearPart() {
		if (this.subWidget == null) {
			return;
		}
		this.subWidget.removeParent();
		this.subWidget = null;
		requestRedraw();
		requestLayout();
	}

	/**
	 * A new theme or new texts (a language) came since the last measure: the part a subclass built from style values
	 * ({@code getStyle().number(...)}) or from translated texts ({@code ETranslate.tr(...)}) is built again here. Called
	 * from {@link #measure()}, before the part is measured: both changes lay the whole window out, so the new part gets
	 * its size in the same pass. ({@link #onThemeChange()} runs when the widget is drawn, after the layout: too late for
	 * a part whose size depends on the theme.)
	 */
	protected void onThemeOrTextsChange() {}

	@Override
	protected void measure() {
		// call main class
		super.measure();
		final long themeGeneration = ThemeManager.generation();
		final int textRevision = ETranslate.getRevision();
		if (themeGeneration != this.seenThemeGeneration || textRevision != this.seenTextRevision) {
			this.seenThemeGeneration = themeGeneration;
			this.seenTextRevision = textRevision;
			onThemeOrTextsChange();
		}
		// call sub classes
		if (this.subWidget != null) {
			LayoutPass.measure(this.subWidget);
			final Vector2f min = this.subWidget.getMeasuredMinSize();
			this.minSize = Vector2f.max(this.minSize, min);
		}
		LOGGER.trace("[{}] Result min size : {}", getUid(), this.minSize);
	}

	@Override
	protected void drawWidgetTree(final int level) {
		super.drawWidgetTree(level);
		if (this.subWidget != null) {
			this.subWidget.drawWidgetTree(level + 1);
		}
	}

	@Override
	public EwolObject findById(final String objectName) {
		final EwolObject tmpObject = super.findById(objectName);
		if (tmpObject != null) {
			return tmpObject;
		}
		if (this.subWidget != null) {
			return this.subWidget.findById(objectName);
		}
		return null;
	}

	/**
	 * A compound widget gives no child: its part is its own (see {@link SingleContainer} and {@link Box}, whose part is
	 * the application's, for the ones that give theirs).
	 * @return an empty list
	 */
	@Override
	public List<Widget> getChildren() {
		return List.of();
	}

	/** The part first, then the widgets {@link #getChildren()} gives that are not the part (a subclass that adds some). */
	@Override
	List<Widget> treeChildren() {
		final List<Widget> given = getChildren();
		if (this.subWidget == null || given.contains(this.subWidget)) {
			return given;
		}
		final List<Widget> out = new ArrayList<>(given.size() + 1);
		out.add(this.subWidget);
		out.addAll(given);
		return out;
	}

	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		if (this.propertyHide) {
			return null;
		}
		if (this.subWidget != null) {
			return this.subWidget.getWidgetAtPos(pos);
		}
		return this;
	}

	@Override
	protected void onLayout() {
		super.onLayout();
		if (this.propertyHide) {
			return;
		}
		if (this.subWidget == null) {
			return;
		}
		// one slot, the whole widget: the part fills it when it grows or stretches, else keeps its natural size
		final boolean fill = this.subWidget.fillsSlot();
		this.subWidget.layoutInSlot(this.origin.add(this.offset), this.size, fill, fill, getChildAlign());
	}

	@Override
	protected void onRegenerateDisplay() {
		regenerateDisplay();
	}

	/** Regenerate the display of the part (a subclass that draws calls it before its own drawing). */
	protected void regenerateDisplay() {
		if (this.subWidget != null) {
			this.subWidget.systemRegenerateDisplay();
		}
	}

	@Override
	protected void requestDestroyFromChild(final EwolObject child) {
		if (this.subWidget != child) {
			return;
		}
		if (this.subWidget == null) {
			return;
		}
		this.subWidget.removeParent();
		this.subWidget = null;
		requestRedraw();
	}

	@Override
	protected void setOffset(final Vector2f newVal) {
		if (this.offset.equals(newVal)) {
			return;
		}
		super.setOffset(newVal);
		// recalculate the new sise and position of sub widget ...
		onLayout();
	}

	@Override
	protected void systemDraw(final DrawProperty displayProp) {
		if (this.propertyHide) {
			// widget is hidden ...
			return;
		}
		super.systemDraw(displayProp);
		if (this.subWidget != null) {
			final DrawProperty prop = clipOf(displayProp);
			this.subWidget.systemDraw(prop);
		} else {
			LOGGER.trace("[{}]       ++++++ : [null]", getUid());
		}
	}

	@Override
	public void requestRedrawTree() {
		super.requestRedrawTree();
		if (this.subWidget != null) {
			this.subWidget.requestRedrawTree();
		}
	}
}
