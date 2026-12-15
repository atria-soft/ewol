/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

/**
 * One event of a {@link Timeline}: a title, and as wanted a label (a date, an hour: on the other side of the line), a
 * description, an icon (a bigger dot that holds it), a tone and a widget in place of the description.
 * <pre>{@code
 * TimelineItem.create("Deployed").label("10:42").description("Version 2.4 is live").tone(TimelineTone.SUCCESS);
 * }</pre>
 *
 * <p>A timeline reads the item when it is added: build it complete, or change its tone with
 * {@link Timeline#setItemTone(int, TimelineTone)}. The texts are not translated by the timeline's own, a
 * {@code _T{key}} marker is (as in a label).</p>
 */
public final class TimelineItem {
	private String title;
	private String label = null;
	private String description = null;
	private String icon = null;
	private TimelineTone tone = TimelineTone.PRIMARY;
	private Widget content = null;

	private TimelineItem(final String title) {
		this.title = title == null ? "" : title;
	}

	/**
	 * An item with a title.
	 * @param title the title (the first line, next to the dot)
	 * @return a new item
	 */
	public static TimelineItem create(final String title) {
		return new TimelineItem(title);
	}

	/** @return the title */
	public String getTitle() {
		return this.title;
	}

	/** @return the label (a date, an hour), null for none */
	public String getLabel() {
		return this.label;
	}

	/** @return the description, null for none */
	public String getDescription() {
		return this.description;
	}

	/** @return the name of the icon in the dot, null for a plain dot */
	public String getIcon() {
		return this.icon;
	}

	/** @return the tone of the dot */
	public TimelineTone getTone() {
		return this.tone;
	}

	/** @return the widget shown in place of the description, null for none */
	public Widget getContent() {
		return this.content;
	}

	/**
	 * Set the title.
	 * @param title the title
	 * @return this item
	 */
	public TimelineItem title(final String title) {
		this.title = title == null ? "" : title;
		return this;
	}

	/**
	 * Set the label, shown on the other side of the line from the texts.
	 * @param label a date, an hour; null or empty for none
	 * @return this item
	 */
	public TimelineItem label(final String label) {
		this.label = label == null || label.isEmpty() ? null : label;
		return this;
	}

	/**
	 * Set the description, under the title.
	 * @param description the text; null or empty for none
	 * @return this item
	 */
	public TimelineItem description(final String description) {
		this.description = description == null || description.isEmpty() ? null : description;
		return this;
	}

	/**
	 * Put an icon in the dot: the dot is bigger ({@code icon-dot-size}).
	 * @param icon the name of an icon of the theme; null for a plain dot
	 * @return this item
	 */
	public TimelineItem icon(final String icon) {
		this.icon = icon == null || icon.isEmpty() ? null : icon;
		return this;
	}

	/**
	 * Set the tone of the dot.
	 * @param tone the tone (null: {@link TimelineTone#PRIMARY})
	 * @return this item
	 */
	public TimelineItem tone(final TimelineTone tone) {
		this.tone = tone == null ? TimelineTone.PRIMARY : tone;
		return this;
	}

	/**
	 * Show a widget in place of the description (a card, a button, a list). A widget belongs to one place: an item is
	 * added to one timeline.
	 * @param content the widget; null for the description
	 * @return this item
	 */
	public TimelineItem content(final Widget content) {
		this.content = content;
		return this;
	}
}
