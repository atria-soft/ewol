package test.atriasoft.ewol;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Form;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ListView;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.atriasoft.ewol.internal.WidgetInternals;

/**
 * The example "With the target API" of {@code doc/API_CONVENTIONS.md}, copied as it is written there (the sample
 * {@code UsersExample} holds it too), then used: a name typed and added, the list that grows, Delete and its
 * confirmation.
 */
class TargetApiExampleTest {
	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@AfterEach
	void tearDown() {
		EwolTestContext.setCurrentWindow(null);
	}

	// ---- the example, as written in the doc ----
	static Widget usersScreen() {
		final TextField name = TextField.create().placeholder("Name");
		final CheckBox admin = CheckBox.create("Administrator");
		final ListView<String> users = ListView.<String>create().grow();
		return Column.of(
				Form.create().row("Name", name).row(admin),
				users,
				Row.of(Spacer.flex(),
						Button.primary("Add", () -> users.add(name.getText() + (admin.isChecked() ? " (admin)" : ""))),
						Button.danger("Delete", () -> Dialog.confirm("Delete the user?", "This cannot be undone.")
								.confirmButton("Delete", ButtonVariant.DANGER)
								.onConfirm(() -> users.remove(users.getSelectedItem()))
								.show())).gap(8)
		).gap(8).padding(12);
	}
	// ----

	private static <W extends Widget> W find(final Widget root, final Class<W> type) {
		final W found = UserInput.find(root, type);
		assertNotNull(found, "no " + type.getSimpleName() + " in the screen");
		return found;
	}

	private static Button button(final Widget root, final String text) {
		for (final Widget child : TestAccess.treeChildren(root)) {
			if (child instanceof final Button button) {
				final Label label = UserInput.find(button, Label.class);
				if (label != null && text.equals(label.getText())) {
					return button;
				}
			}
			final Button found = child == null ? null : button(child, text);
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	@Test
	void theExampleRunsAsWritten() {
		final Window window = Window.create("Users").size(800, 600).content(usersScreen());
		EwolTestContext.setCurrentWindow(window);
		WidgetInternals.measure(window);
		WidgetInternals.setSize(window, new Vector2f(800, 600));
		WidgetInternals.onLayout(window);
		@SuppressWarnings("unchecked")
		final ListView<String> users = find(window, ListView.class);
		final TextField name = find(window, TextField.class);
		final CheckBox admin = find(window, CheckBox.class);
		// the list takes the height the form and the buttons leave
		assertTrue(users.getSize().y() > 400, "the list grows: " + users.getSize());
		name.setText("Alice");
		UserInput.click(button(window, "Add"));
		name.setText("Bob");
		admin.setChecked(true);
		UserInput.click(button(window, "Add"));
		assertEquals(List.of("Alice", "Bob (admin)"), users.getItems());
		// Delete, confirmed: the user selected goes
		users.setSelectedItem("Alice");
		UserInput.click(button(window, "Delete"));
		assertEquals(1, window.getPopupCount());
		final Dialog dialog = find(window, Dialog.class);
		UserInput.click(dialog.getPrimaryButton());
		assertFalse(dialog.isShowing());
		assertEquals(List.of("Bob (admin)"), users.getItems());
	}
}
