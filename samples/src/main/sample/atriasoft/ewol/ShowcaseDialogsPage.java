package sample.atriasoft.ewol;

import java.util.List;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;

/** Dialogs: a form with a default button, a nested confirmation, a number that needs correcting. */
final class ShowcaseDialogsPage extends ShowcasePage {
	@Override
	String titleKey() {
		return "showcase.page.dialogs";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("dialogs", 5);
	}

	@Override
	void fill(final List<Widget> sections) {
		sections.add(section(tr("showcase.dialogs.section"),
				buttons(Button.create(tr("showcase.dialogs.form"), ShowcaseDialogsPage::openForm),
						Button.create(tr("showcase.dialogs.number"), ShowcaseDialogsPage::openNumber),
						Button.danger(tr("showcase.dialogs.delete"), ShowcaseDialogsPage::openDelete))));
	}

	/**
	 * A dialog of a form: Enter in a field validates (the default button), Escape cancels; when something is
	 * typed, cancelling asks first, in a second dialog over the first.
	 */
	private static void openForm() {
		final TextField name = TextField.create().placeholder(tr("showcase.dialogs.name.placeholder"));
		final NumberField age = NumberField.create().range(0, 150).value(30);
		final CheckBox news = CheckBox.create(tr("showcase.dialogs.news"));
		final Column content = Column.of(field(tr("showcase.dialogs.name"), name),
				field(tr("showcase.dialogs.age"), age), news).gap(8).padding(12);
		content.expand(true, false).fill(true, false).gravity(Gravity.TOP_LEFT);
		final Dialog dialog = dialog(tr("showcase.dialogs.form.title"), content, 50, 40);
		final Button cancel = footerButton(tr("showcase.common.cancel"), dialog::cancel, ButtonVariant.SECONDARY);
		final Button ok = footerButton(tr("showcase.common.ok"), () -> {
			info(tr("showcase.dialogs.saved"), tr("showcase.dialogs.values", name.getPropertyValue(),
					age.getPropertyValue(), news.isChecked() ? tr("showcase.form.yes") : tr("showcase.form.no")));
			windows().popUpWidgetPop();
		}, ButtonVariant.PRIMARY);
		dialog.footer(cancel).footer(ok).defaultButton(ok);
		// Escape and Cancel: leave at once, or ask when there is something to lose.
		dialog.onCancel(() -> {
			if (name.getPropertyValue().isEmpty()) {
				windows().popUpWidgetPop();
				return;
			}
			confirm(tr("showcase.dialogs.discard.title"), tr("showcase.dialogs.discard.text"),
					tr("showcase.dialogs.discard.yes"), ButtonVariant.DANGER, () -> {
						windows().popUpWidgetPop();
						windows().popUpWidgetPop();
					});
		});
		windows().popUpWidgetPush(dialog);
		name.keepFocus();
	}

	/** A number with a range: a value out of it is corrected by Enter, the dialog waits for the next Enter. */
	private static void openNumber() {
		final NumberField quantity = NumberField.create().range(1, 10).value(5);
		final Column content = Column.of(new Label(tr("showcase.dialogs.number.text")),
				field(tr("showcase.dialogs.quantity"), quantity)).gap(8).padding(12);
		content.expand(true, false).fill(true, false).gravity(Gravity.TOP_LEFT);
		final Dialog dialog = dialog(tr("showcase.dialogs.number.title"), content, 50, 34);
		final Button cancel = footerButton(tr("showcase.common.cancel"), dialog::cancel, ButtonVariant.SECONDARY);
		final Button ok = footerButton(tr("showcase.common.ok"), () -> {
			info(tr("showcase.dialogs.saved"), tr("showcase.dialogs.quantity.value", quantity.getPropertyValue()));
			windows().popUpWidgetPop();
		}, ButtonVariant.PRIMARY);
		dialog.footer(cancel).footer(ok).defaultButton(ok);
		windows().popUpWidgetPush(dialog);
		// keepFocus() on a NumberField does not reach its entry: the traversal from the dialog does.
		Ewol.getContext().getWidgetManager().focusNext();
	}

	/** A plain confirmation whose default button is the dangerous action. */
	private static void openDelete() {
		confirm(tr("showcase.dialogs.delete.title"), tr("showcase.dialogs.delete.text"),
				tr("showcase.dialogs.delete.yes"), ButtonVariant.DANGER,
				() -> {
					windows().popUpWidgetPop();
					info(tr("showcase.dialogs.deleted"), tr("showcase.dialogs.deleted.text"));
				});
	}

	/**
	 * A small confirmation over what is shown: Enter does the action, Escape (or the other button) closes it.
	 * @param action what the confirmation does, it closes the dialogs itself
	 */
	private static void confirm(final String title, final String text, final String yesText,
			final ButtonVariant variant, final Runnable action) {
		final Label label = new Label(text);
		final Column content = Column.of(label).padding(12);
		content.expand(true, false).fill(true, false);
		final Dialog dialog = dialog(title, content, 40, 30);
		final Button no = footerButton(tr("showcase.common.cancel"), dialog::cancel, ButtonVariant.SECONDARY);
		final Button yes = footerButton(yesText, action, variant);
		dialog.footer(no).footer(yes).defaultButton(yes);
		windows().popUpWidgetPush(dialog);
	}
}
