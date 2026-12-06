/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import java.util.function.Consumer;
import java.util.function.Function;

import org.atriasoft.etk.Color;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.gale.context.Cursor;

/**
 * A dialog that asks for a text, made by {@link Dialog#prompt(String, String)}: a label, a field that has the focus
 * when the dialog is shown, Cancel and OK (the primary button: Enter in the field confirms).
 *
 * <pre>{@code
 * Dialog.prompt("Rename", "New name")
 *     .text(current)
 *     .validator(name -> name.isBlank() ? "Give a name" : null)   // keeps the dialog open with the message
 *     .onConfirm(name -> rename(name))
 *     .show();
 * }</pre>
 */
public final class PromptDialog extends Dialog {
	/** The user confirmed a text (accepted by the validator): the text. */
	public static final WidgetEvent<String> CONFIRM = WidgetEvent.of(PromptDialog.class, "CONFIRM");

	private final Label label;
	private final TextField field;
	private final Label error;
	/** Why a text is refused (null: accepted), null to accept every text. */
	private Function<String, String> validator = null;

	/**
	 * @param title the title (not null)
	 * @param label what to type, plain text (not null)
	 */
	protected PromptDialog(final String title, final String label) {
		this.label = Dialog.message(label, "prompt(title, label)", "label");
		this.field = TextField.create();
		this.field.setStretch(true);
		this.field.minWidth(260);
		this.error = new Label("");
		this.error.setStyleName("Dialog.error");
		this.error.setVisible(false);
		title(title);
		super.setContent(Column.of(this.label, this.field, this.error).gap(8));
		cancelButton();
		final Button ok = footerButton(ETranslate.tr("ewol.common.ok"), this::confirmText);
		addFooter(ok);
		setPrimaryButton(ok);
	}

	/** OK, Enter: the text goes through the validator, then the dialog closes CONFIRMED (or shows why not). */
	private void confirmText() {
		final String problem = this.validator == null ? null : this.validator.apply(this.field.getText());
		if (problem != null) {
			this.error.setText(problem);
			this.error.setVisible(true);
			this.field.requestFocus();
			return;
		}
		this.error.setVisible(false);
		close(CloseResult.CONFIRMED);
	}

	@Override
	protected void onShowing() {
		this.error.setVisible(false);
	}

	@Override
	protected void onShown() {
		this.field.requestFocus();
		this.field.selectAll();
	}

	@Override
	protected void onClosing(final CloseResult result) {
		if (result == CloseResult.CONFIRMED) {
			emit(CONFIRM, this.field.getText());
		}
	}

	/**
	 * @return the text of the field
	 */
	public String getText() {
		return this.field.getText();
	}

	/**
	 * @param text the text of the field (selected when the dialog is shown)
	 */
	public void setText(final String text) {
		this.field.setText(text);
	}

	/**
	 * Fluent method: the text of the field (selected when the dialog is shown).
	 * @param text the text
	 * @return this dialog for chaining
	 */
	public PromptDialog text(final String text) {
		setText(text);
		return this;
	}

	/**
	 * Fluent method: the placeholder of the field.
	 * @param placeholder the text shown while the field is empty
	 * @return this dialog for chaining
	 */
	public PromptDialog placeholder(final String placeholder) {
		this.field.setPlaceholder(placeholder);
		return this;
	}

	/**
	 * Fluent method: check the text before the dialog closes (OK, Enter). The function returns why the text is
	 * refused (shown under the field, the dialog stays open), or null to accept it.
	 * @param validator the check (null: every text is accepted)
	 * @return this dialog for chaining
	 */
	public PromptDialog validator(final Function<String, String> validator) {
		this.validator = validator;
		return this;
	}

	/**
	 * @return the field of the dialog (to tune it: a password, a length)
	 */
	public TextField getField() {
		return this.field;
	}

	/**
	 * Add a listener of {@link #CONFIRM}: called with the text the user confirmed (accepted by the
	 * {@link #validator(Function)}), before the {@link #CLOSE} listeners. It lives as long as the dialog.
	 * {@link #onConfirm(Runnable)} runs at the same moment but gets no text.
	 * A lambda picks the overload by its parameter list ({@code () -> ...} or {@code value -> ...}); a method reference
	 * to an overloaded method ({@code onConfirm(System.out::println)}) does not compile as it fits both: write the
	 * lambda.
	 * @param listener the listener (not null)
	 * @return this dialog for chaining
	 */
	public PromptDialog onConfirm(final Consumer<String> listener) {
		subscribe(CONFIRM, listener);
		return this;
	}

	/**
	 * Add a listener of a confirmed closing that does not need the text: see {@link #onConfirm(Consumer)} for the
	 * lambda to write rather than a method reference.
	 * @param listener the listener (not null)
	 * @return this dialog for chaining
	 */
	@Override
	public PromptDialog onConfirm(final Runnable listener) {
		super.onConfirm(listener);
		return this;
	}

	/**
	 * The content of a prompt is its message, its field and its error line: it is not replaced (a dialog of your own is {@code Dialog.create().content(widget)}).
	 * A {@code Dialog} subclass keeps the content API of the dialog: this one refuses it (see doc/API_CONVENTIONS.md).
	 * @param widget ignored
	 * @throws IllegalStateException always
	 */
	@Override
	public void setContent(final Widget widget) {
		throw refuse("setContent(widget)");
	}

	/**
	 * The content of a prompt is its message, its field and its error line: it is not taken away.
	 * @throws IllegalStateException always
	 */
	@Override
	public void clearContent() {
		throw refuse("clearContent()");
	}

	/**
	 * A prompt has no content of yours: its body (its message, its field and its error line) is its own and stays out of reach.
	 * @return null always
	 */
	@Override
	public Widget getContent() {
		return null;
	}

	private static IllegalStateException refuse(final String call) {
		return new IllegalStateException("PromptDialog." + call + ": a prompt is made of its message, its field and its error line and nothing else, "
				+ "it has no content of yours; Dialog.create().content(widget) builds a dialog of your own");
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Dialog
	@Override
	public PromptDialog skin(final DialogSkin skin) {
		super.skin(skin);
		return this;
	}

	@Override
	public PromptDialog button(final String label, final Runnable action) {
		super.button(label, action);
		return this;
	}

	@Override
	public PromptDialog button(final String label) {
		super.button(label);
		return this;
	}

	@Override
	public PromptDialog primaryButton(final String label, final Runnable action) {
		super.primaryButton(label, action);
		return this;
	}

	@Override
	public PromptDialog primaryButton(final String label) {
		super.primaryButton(label);
		return this;
	}

	@Override
	public PromptDialog cancelButton(final String label) {
		super.cancelButton(label);
		return this;
	}

	@Override
	public PromptDialog cancelButton() {
		super.cancelButton();
		return this;
	}

	@Override
	public PromptDialog confirmButton(final String label) {
		super.confirmButton(label);
		return this;
	}

	@Override
	public PromptDialog confirmButton(final String label, final ButtonVariant variant) {
		super.confirmButton(label, variant);
		return this;
	}

	@Override
	public PromptDialog onCancel(final Runnable listener) {
		super.onCancel(listener);
		return this;
	}

	@Override
	public PromptDialog addFooter(final Widget widget) {
		super.addFooter(widget);
		return this;
	}

	@Override
	public PromptDialog title(final String title) {
		super.title(title);
		return this;
	}

	@Override
	public PromptDialog content(final Widget widget) {
		super.content(widget);
		return this;
	}

	// from Popup
	@Override
	public PromptDialog placement(final Alignment placement) {
		super.placement(placement);
		return this;
	}

	@Override
	public PromptDialog windowMargin(final float margin) {
		super.windowMargin(margin);
		return this;
	}

	@Override
	public PromptDialog windowMargin(final float vertical, final float horizontal) {
		super.windowMargin(vertical, horizontal);
		return this;
	}

	@Override
	public PromptDialog windowMargin(final float top, final float right, final float bottom, final float left) {
		super.windowMargin(top, right, bottom, left);
		return this;
	}

	@Override
	public PromptDialog size(final float width, final float height) {
		super.size(width, height);
		return this;
	}

	@Override
	public PromptDialog sizePercent(final float widthPercent, final float heightPercent) {
		super.sizePercent(widthPercent, heightPercent);
		return this;
	}

	@Override
	public PromptDialog show() {
		super.show();
		return this;
	}

	@Override
	public PromptDialog show(final Window window) {
		super.show(window);
		return this;
	}

	@Override
	public PromptDialog onClose(final Consumer<CloseResult> listener) {
		super.onClose(listener);
		return this;
	}

	@Override
	public PromptDialog cancelAction(final Runnable action) {
		super.cancelAction(action);
		return this;
	}

	@Override
	public PromptDialog closeOnOutsideClick(final boolean closeOnOutside) {
		super.closeOnOutsideClick(closeOnOutside);
		return this;
	}

	// from AbstractBox
	@Override
	public PromptDialog borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public PromptDialog borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public PromptDialog background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public PromptDialog transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public PromptDialog border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public PromptDialog cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public PromptDialog padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public PromptDialog padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public PromptDialog padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public PromptDialog margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public PromptDialog margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public PromptDialog margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public PromptDialog onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public PromptDialog onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public PromptDialog id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public PromptDialog tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public PromptDialog tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public PromptDialog shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public PromptDialog visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public PromptDialog grow() {
		super.grow();
		return this;
	}

	@Override
	public PromptDialog grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public PromptDialog stretch() {
		super.stretch();
		return this;
	}

	@Override
	public PromptDialog stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public PromptDialog align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public PromptDialog minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public PromptDialog minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public PromptDialog minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public PromptDialog maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public PromptDialog maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public PromptDialog maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public PromptDialog width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public PromptDialog height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public PromptDialog widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public PromptDialog heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public PromptDialog clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public PromptDialog clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public PromptDialog focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public PromptDialog tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public PromptDialog style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public PromptDialog disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public PromptDialog cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
