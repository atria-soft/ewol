package sample.atriasoft.ewol;

import java.util.List;
import java.util.function.Consumer;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.ProgressBar;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;

/**
 * Dialogs: a form with a primary button, a nested confirmation, a number that needs correcting, a prompt, an alert; a
 * work on a thread of its own that shows its progress.
 */
final class ShowcaseDialogsPage extends ShowcasePage {
	@Override
	String titleKey() {
		return "showcase.page.dialogs";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("dialogs", 9);
	}

	@Override
	void fill(final List<Widget> sections) {
		sections.add(section(tr("showcase.dialogs.section"),
				buttons(Button.create(tr("showcase.dialogs.form"), ShowcaseDialogsPage::openForm),
						Button.create(tr("showcase.dialogs.number"), ShowcaseDialogsPage::openNumber),
						Button.create(tr("showcase.dialogs.rename"), ShowcaseDialogsPage::openRename),
						Button.danger(tr("showcase.dialogs.delete"), ShowcaseDialogsPage::openDelete),
						Button.create(tr("showcase.dialogs.about"), () -> Dialog.alert(tr("showcase.dialogs.about.title"),
								tr("showcase.dialogs.about.text")).show()))));
		sections.add(section(tr("showcase.dialogs.place.section"),
				placement("centered", dialog -> {}),
				placement("corner", dialog -> dialog.placement(Alignment.BOTTOM_RIGHT).windowMargin(20)),
				placement("big", dialog -> dialog.placement(Alignment.BOTTOM_RIGHT).windowMargin(20).sizePercent(97, 80)),
				placement("bar", dialog -> dialog.placement(Alignment.TOP).windowMargin(8).sizePercent(100, 0)),
				placement("side", dialog -> dialog.placement(Alignment.LEFT).windowMargin(12).sizePercent(30, 100)),
				placement("bounded", dialog -> dialog.sizePercent(60, 50).minWidth(420).maxWidth(640))));
		final ProgressBar progress = ProgressBar.create().minWidth(240);
		final Button load = Button.create(tr("showcase.dialogs.load"));
		load.onClick(() -> load(load, progress));
		sections.add(section(tr("showcase.dialogs.load.section"), row(load, progress)));
	}

	/**
	 * A button that opens a dialog placed one way, and the sentence that says which way. The dialog holds a short text
	 * (a frame is never narrower than its content) and keeps its place when the window is resized.
	 * @param name the end of the keys {@code showcase.dialogs.place.NAME} (the button) and {@code .NAME.text}
	 * @param place sets the placement of the dialog
	 */
	private static Widget placement(final String name, final Consumer<Dialog> place) {
		final String text = tr("showcase.dialogs.place." + name + ".text");
		final Button button = Button.create(tr("showcase.dialogs.place." + name), () -> {
			final Dialog dialog = Dialog.create().title(tr("showcase.dialogs.place." + name))
					.content(Column.of(new Label(tr("showcase.dialogs.place.inside"))).padding(12)).cancelButton(tr("showcase.common.close"));
			place.accept(dialog);
			dialog.show();
		});
		button.minWidth(150);
		return row(button, new Label(text));
	}

	/** The slow part on a thread of its own; each change of a widget goes back to the UI thread (Ewol.runLater). */
	private static void load(final Button load, final ProgressBar progress) {
		load.setDisabled(true);
		progress.setProgress(0);
		final int count = 40;
		new Thread(() -> {
			for (int iii = 1; iii <= count; iii++) {
				try {
					Thread.sleep(50);
				} catch (final InterruptedException ex) {
					Thread.currentThread().interrupt();
					return;
				}
				final float done = iii / (float) count;
				Ewol.runLater(() -> progress.setProgress(done));
			}
			Ewol.runLater(() -> {
				load.setDisabled(false);
				info(tr("showcase.dialogs.loaded"), tr("showcase.dialogs.loaded.text", count));
			});
		}, "showcase-load").start();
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
		// the focus of a number field goes to its entry
		quantity.requestFocus();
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
