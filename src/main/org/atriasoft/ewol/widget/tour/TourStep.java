/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.tour;

import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.meta.PopoverPosition;

/**
 * One step of a {@link Tour}: a card with a title and a text, pointing at a widget (or alone, in the middle of the
 * window).
 * <pre>{@code
 * TourStep.at(saveButton).title("Save").text("Your work is kept here.");
 * TourStep.at("search").title("Search").text("Type to filter the list.").position(PopoverPosition.BOTTOM);
 * TourStep.centered().title("Welcome").text("A short visit of the window.");
 * }</pre>
 */
public final class TourStep {
	private final Widget target;
	private final String targetId;
	private String title = "";
	private String text = "";
	private Widget content = null;
	private PopoverPosition position = PopoverPosition.AUTO;
	private Runnable beforeShow = null;
	private String nextText = null;

	private TourStep(final Widget target, final String targetId) {
		this.target = target;
		this.targetId = targetId;
	}

	/**
	 * A step that points at a widget.
	 * @param widget the widget (not null)
	 * @return the step
	 * @throws IllegalArgumentException when the widget is null
	 */
	public static TourStep at(final Widget widget) {
		if (widget == null) {
			throw new IllegalArgumentException("TourStep.at(null): a step points at a widget (TourStep.centered() has no target)");
		}
		return new TourStep(widget, null);
	}

	/**
	 * A step that points at the widget of an id, looked up in the window when the step shows (a widget built later, or
	 * by {@link #beforeShow(Runnable)}, is found).
	 * @param id the id of the widget (not null or empty)
	 * @return the step
	 * @throws IllegalArgumentException when the id is null or empty
	 */
	public static TourStep at(final String id) {
		if (id == null || id.isEmpty()) {
			throw new IllegalArgumentException("TourStep.at(id): the id is null or empty (TourStep.centered() has no target)");
		}
		return new TourStep(null, id);
	}

	/**
	 * A step with no target: its card is in the middle of the window and nothing is highlighted.
	 * @return the step
	 */
	public static TourStep centered() {
		return new TourStep(null, null);
	}

	/**
	 * The title of the card.
	 * @param newTitle the title (null: none)
	 * @return this step
	 */
	public TourStep title(final String newTitle) {
		this.title = newTitle == null ? "" : newTitle;
		return this;
	}

	/**
	 * The text of the card, wrapped at the width of the card.
	 * @param newText the text (null: none)
	 * @return this step
	 */
	public TourStep text(final String newText) {
		this.text = newText == null ? "" : newText;
		return this;
	}

	/**
	 * A widget shown in the card under the text (a picture, a check box "do not show again").
	 * @param widget the widget (null: none)
	 * @return this step
	 */
	public TourStep content(final Widget widget) {
		this.content = widget;
		return this;
	}

	/**
	 * Where the card goes around the target; {@link PopoverPosition#AUTO} (the default) chooses as a popover does: the
	 * first side with room for the card and its arrow (below, above, right, left), else the side with the most room.
	 * Whatever the position the card stays inside the window.
	 * @param newPosition the side of the target the card is on (null: AUTO)
	 * @return this step
	 */
	public TourStep position(final PopoverPosition newPosition) {
		this.position = newPosition == null ? PopoverPosition.AUTO : newPosition;
		return this;
	}

	/**
	 * What to do before the step shows, before its target is looked up (open a menu, select a tab, scroll a list so
	 * that the target exists).
	 * @param action the action (null: none)
	 * @return this step
	 */
	public TourStep beforeShow(final Runnable action) {
		this.beforeShow = action;
		return this;
	}

	/**
	 * The text of the button that goes to the next step, instead of "Next" ("Finish" on the last step keeps its own
	 * text unless this is set).
	 * @param newText the text (null: the default one)
	 * @return this step
	 */
	public TourStep nextText(final String newText) {
		this.nextText = newText;
		return this;
	}

	Widget target() {
		return this.target;
	}

	String targetId() {
		return this.targetId;
	}

	boolean isCentered() {
		return this.target == null && this.targetId == null;
	}

	String title() {
		return this.title;
	}

	String text() {
		return this.text;
	}

	Widget content() {
		return this.content;
	}

	PopoverPosition position() {
		return this.position;
	}

	Runnable beforeShow() {
		return this.beforeShow;
	}

	String nextText() {
		return this.nextText;
	}
}
