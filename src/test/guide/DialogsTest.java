package guide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.notification.Toast;
import org.junit.jupiter.api.Test;

class DialogsTest {
	@Test
	void theSettingsSaveTheServer() {
		final HeadlessUi ui = HeadlessUi.show(Dialogs::window);
		assertTrue(ui.toasts().isEmpty());
		ui.click(ui.button("Settings"));                              // the dialog opens on top
		final TextField server = ui.findById(TextField.class, "server");
		ui.clear(server).type("example.org");
		ui.click(ui.button("Save"));
		final List<Toast> toasts = ui.toasts();                       // the toasts shown now, the oldest first
		assertEquals(1, toasts.size());
		assertEquals("Saved", toasts.get(0).getTitle());
		assertEquals("example.org", toasts.get(0).getDescription());
	}
}
