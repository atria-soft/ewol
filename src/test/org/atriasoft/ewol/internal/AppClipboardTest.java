package org.atriasoft.ewol.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.atriasoft.gale.context.ClipBoard;
import org.atriasoft.gale.context.ClipboardBackend;
import org.atriasoft.gale.context.ClipboardList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The clipboard of the widgets is gale's, with no copy of ewol's own. */
class AppClipboardTest {
	/** A clipboard of the window system: what it answers is what the test says. */
	private static final class FakeSystem implements ClipboardBackend {
		String text = "";

		@Override
		public String read(final ClipboardList list) {
			return this.text;
		}

		@Override
		public boolean write(final ClipboardList list, final String written) {
			this.text = written;
			return true;
		}
	}

	private FakeSystem installed;

	@BeforeEach
	void clear() {
		ClipBoard.forget(ClipboardList.CLIPBOARD_STD);
	}

	@AfterEach
	void remove() {
		if (this.installed != null) {
			ClipBoard.remove(this.installed);
		}
		ClipBoard.forget(ClipboardList.CLIPBOARD_STD);
	}

	@Test
	void withoutASystemClipboardTheLastCopyPastes() {
		AppClipboard.copy("in the process");
		assertEquals("in the process", AppClipboard.paste());
	}

	@Test
	void theTextOfTheSystemPastesAndWhatItHoldsNoLongerDoesNot() {
		this.installed = new FakeSystem();
		ClipBoard.install(this.installed);
		AppClipboard.copy("mine");
		assertEquals("mine", this.installed.text);
		this.installed.text = "from another program";
		assertEquals("from another program", AppClipboard.paste());
		// another program copied an image: the system holds no text, and the text copied here is not pasted again
		this.installed.text = "";
		assertEquals("", AppClipboard.paste());
	}

	@Test
	void nothingPastesWhenNothingWasCopied() {
		assertEquals("", AppClipboard.paste());
	}
}
