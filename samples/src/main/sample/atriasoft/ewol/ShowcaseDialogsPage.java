package sample.atriasoft.ewol;

import java.util.List;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;

/** Dialogs: a form with a primary button, a nested confirmation, a number that needs correcting, a prompt. */
final class ShowcaseDialogsPage extends ShowcasePage {
	@Override
	String titleKey() {
		return "showcase.page.dialogs";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("dialogs", 6);
	}

	@Override
	void fill(final List<Widget> sections) {
		sections.add(section(tr("showcase.dialogs.section"),
				buttons(Button.create(tr("showcase.dialogs.form"), ShowcaseDialogsPage::openForm),
						Button.create(tr("showcase.dialogs.number"), ShowcaseDialogsPage::openNumber),
						Button.create(tr("showcase.dialogs.rename"), ShowcaseDialogsPage::openRename),
						Button.danger(tr("showcase.dialogs.delete"), ShowcaseDialogsPage::openDelete))));
	}

	/**
	 * A dialog of a form: Enter in a field validates (the primary button), Escape cancels; when something is
	 * typed, cancelling asks first, in a second dialog over the first.
	 */
	private static void openForm() {
		final TextField name = TextField.create().placeholder(tr("showcase.dialogs.name.placeholder"));
		final NumberField age = NumberField.create().range(0, 150).value(30);
		final CheckBox news = CheckBox.create(tr("showcase.dialogs.news"));
		final Column content = Column.of(field(tr("showcase.dialogs.name"), name),
				field(tr("showcase.dialogs.age"), age), news).gap(8).padding(12);
		final Dialog dialog = Dialog.create().title(tr("showcase.dialogs.form.title")).content(content)
				.cancelButton(tr("showcase.common.cancel"))
				.primaryButton(tr("showcase.common.ok"), () -> info(tr("showcase.dialogs.saved"),
						tr("showcase.dialogs.values", name.getText(), Math.round(age.getValue()),
								news.isChecked() ? tr("showcase.form.yes") : tr("showcase.form.no"))));
		// Escape and Cancel: leave at once, or ask when there is something to lose.
		dialog.cancelAction(() -> {
			if (name.getText().isEmpty()) {
				dialog.close();
				return;
			}
			Dialog.confirm(tr("showcase.dialogs.discard.title"), tr("showcase.dialogs.discard.text"))
					.confirmButton(tr("showcase.dialogs.discard.yes"), ButtonVariant.DANGER)
					.onConfirm(dialog::close)
					.show();
		});
		dialog.show();
		name.requestFocus();
	}

	/** A number with a range: a value out of it is corrected by Enter, the dialog waits for the next Enter. */
	private static void openNumber() {
		final NumberField quantity = NumberField.create().range(1, 10).value(5);
		final Column content = Column.of(new Label(tr("showcase.dialogs.number.text")),
				field(tr("showcase.dialogs.quantity"), quantity)).gap(8).padding(12);
		Dialog.create().title(tr("showcase.dialogs.number.title")).content(content)
				.cancelButton(tr("showcase.common.cancel"))
				.primaryButton(tr("showcase.common.ok"), () -> info(tr("showcase.dialogs.saved"),
						tr("showcase.dialogs.quantity.value", Math.round(quantity.getValue()))))
				.show();
		// requestFocus() on a NumberField does not reach its entry: the traversal from the dialog does.
		Ewol.getContext().getWidgetManager().focusNext();
	}

	/** A ready-made prompt: the field has the focus, an empty name keeps it open with a message. */
	private static void openRename() {
		Dialog.prompt(tr("showcase.dialogs.rename.title"), tr("showcase.dialogs.rename.label"))
				.text("Untitled")
				.validator(text -> text.isBlank() ? tr("showcase.dialogs.rename.empty") : null)
				.onConfirm((final String text) -> info(tr("showcase.dialogs.rename.title"),
						tr("showcase.dialogs.renamed", text)))
				.show();
	}

	/** A ready-made confirmation whose primary button is the dangerous action. */
	private static void openDelete() {
		Dialog.confirm(tr("showcase.dialogs.delete.title"), tr("showcase.dialogs.delete.text"))
				.confirmButton(tr("showcase.dialogs.delete.yes"), ButtonVariant.DANGER)
				.onConfirm(() -> info(tr("showcase.dialogs.deleted"), tr("showcase.dialogs.deleted.text")))
				.show();
	}
}
