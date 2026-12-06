/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;

/**
 * The line of a {@link SidebarItem}: the box that is hovered, focused and highlighted when active (the {@code
 * Sidebar.item} style): icon, label, badge, the action shown on hover and the chevron of an item with sub-items.
 * Internal.
 */
final class SidebarRow extends AbstractBox {
	private final SidebarItem item;
	private final LinearLayout layout;
	private final Icon icon;
	private final Label label;
	private final Badge badge;
	private final Button action;
	private final Icon chevron;
	private boolean active = false;
	private boolean rail = false;
	private boolean hasAction = false;
	private boolean hasBadge = false;
	private boolean hasChildren = false;

	SidebarRow(final SidebarItem item, final String iconName, final String text) {
		this.item = item;
		this.layout = new LinearLayout(LinearLayout.DisplayMode.HORIZONTAL);
		this.layout.setAlign(Alignment.CENTER);
		setPart(this.layout);
		this.icon = iconName == null ? null : Icon.create(iconName);
		if (this.icon != null) {
			this.icon.setIconSize(18);
			this.icon.setAlign(Alignment.CENTER);
			this.layout.add(this.icon);
		}
		this.label = new Label(text == null ? "" : text);
		this.label.setAlign(Alignment.LEFT);
		this.label.setGrow(1.0f);
		this.layout.add(this.label);
		this.badge = new Badge("");
		this.badge.setVisible(false);
		this.badge.setAlign(Alignment.CENTER);
		this.layout.add(this.badge);
		this.action = new Button();
		this.action.setStyleName("Sidebar.action");
		this.action.setTabStop(false);
		this.action.setVisible(false);
		this.action.setAlign(Alignment.CENTER);
		this.layout.add(this.action);
		this.chevron = Icon.create("chevron-right");
		this.chevron.setIconSize(16);
		this.chevron.setAlign(Alignment.CENTER);
		this.chevron.setVisible(false);
		this.layout.add(this.chevron);
		this.layout.setStretch(true);
		setStretch(true);
		setStyleName("Sidebar.item");
		setFocusable(true);
		setTabStop(false);
		setMaxClickCount(1);
		applyGap();
	}

	private void applyGap() {
		this.layout.setGap(getStyle().number("gap", StyleState.NORMAL, 8.0f));
	}

	@Override
	protected void measure() {
		applyGap();
		super.measure();
	}

	Label getLabel() {
		return this.label;
	}

	Badge getBadge() {
		return this.badge;
	}

	Button getAction() {
		return this.action;
	}

	void setIconName(final String name) {
		if (this.icon != null && name != null) {
			this.icon.setIcon(name);
		}
	}

	void setBadgeText(final String text) {
		this.hasBadge = text != null && !text.isEmpty();
		this.badge.setText(text == null ? "" : text);
		refresh();
	}

	void setHasAction(final boolean has, final String iconName) {
		this.hasAction = has;
		if (has) {
			final Icon actionIcon = Icon.create(iconName);
			actionIcon.setIconSize(16);
			this.action.setContent(actionIcon);
		}
		refresh();
	}

	void setChildren(final boolean has) {
		this.hasChildren = has;
		refresh();
	}

	void setExpanded(final boolean expanded) {
		this.chevron.setIcon(expanded ? "chevron-down" : "chevron-right");
	}

	void setActive(final boolean active) {
		if (this.active != active) {
			this.active = active;
			requestRedraw();
		}
	}

	boolean isActive() {
		return this.active;
	}

	void setRail(final boolean rail) {
		if (this.rail == rail) {
			return;
		}
		this.rail = rail;
		this.layout.setAlign(rail ? Alignment.CENTER : Alignment.LEFT);
		setTooltip(rail ? this.label.getText() : null);
		refresh();
	}

	/** Show the parts that apply: a rail shows the icon alone. */
	void refresh() {
		this.label.setVisible(!this.rail || this.icon == null);
		this.badge.setVisible(!this.rail && this.hasBadge);
		this.chevron.setVisible(!this.rail && this.hasChildren);
		this.action.setVisible(!this.rail && this.hasAction && (isHovered() || isFocused()));
		requestLayout();
	}

	@Override
	protected void onHoverChange(final boolean hovered) {
		super.onHoverChange(hovered);
		if (this.hasAction && !this.rail) {
			this.action.setVisible(hovered || isFocused());
		}
	}

	@Override
	protected int getStyleState(final boolean disabled) {
		int state = super.getStyleState(disabled);
		if (this.active) {
			state |= StyleState.CHECKED;
		}
		return state;
	}

	@Override
	protected boolean hidesFocusRingOnPointer() {
		return true;
	}

	@Override
	protected void onGetFocus() {
		this.item.rowFocused();
		if (this.hasAction && !this.rail) {
			this.action.setVisible(true);
		}
		requestRedraw();
	}

	@Override
	protected void onLostFocus() {
		if (this.hasAction && !this.rail && !isHovered()) {
			this.action.setVisible(false);
		}
		requestRedraw();
	}

	private boolean overAction(final Vector2f pos) {
		if (!this.action.isVisible()) {
			return false;
		}
		final Vector2f origin = this.action.getOrigin();
		final Vector2f size = this.action.getSize();
		return pos.x() >= origin.x() && pos.x() <= origin.x() + size.x() && pos.y() >= origin.y()
				&& pos.y() <= origin.y() + size.y();
	}

	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		if (this.propertyHide) {
			return null;
		}
		if (overAction(pos)) {
			return this.action;
		}
		return super.getWidgetAtPos(pos) == null ? null : this;
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		if (event.inputId() == 0 || event.status() == KeyStatus.leave || event.status() == KeyStatus.abort) {
			return false;
		}
		if (event.inputId() != 1) {
			return false;
		}
		if (KeyStatus.pressSingle == event.status() && !overAction(event.pos())) {
			requestFocus(FocusCause.POINTER);
			this.item.chooseByUser();
			return true;
		}
		return false;
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down) {
			return false;
		}
		final KeySpecial special = event.specialKey();
		if (special != null && (special.getCtrl() || special.getAlt() || special.getMeta())) {
			return false;
		}
		final KeyKeyboard type = event.type();
		if (type == KeyKeyboard.DOWN) {
			this.item.moveFocus(1);
			return true;
		}
		if (type == KeyKeyboard.UP) {
			this.item.moveFocus(-1);
			return true;
		}
		if (type == KeyKeyboard.START) {
			this.item.moveFocusTo(true);
			return true;
		}
		if (type == KeyKeyboard.END) {
			this.item.moveFocusTo(false);
			return true;
		}
		if (type == KeyKeyboard.RIGHT) {
			this.item.arrowRight();
			return true;
		}
		if (type == KeyKeyboard.LEFT) {
			this.item.arrowLeft();
			return true;
		}
		if (type == KeyKeyboard.CHARACTER && event.getChar() != null && (event.getChar() == ' ' || event.isEnter())) {
			if (!event.repeat()) {
				this.item.chooseByUser();
			}
			return true;
		}
		return false;
	}
}
