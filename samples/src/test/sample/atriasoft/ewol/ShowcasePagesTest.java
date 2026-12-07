package sample.atriasoft.ewol;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import java.util.List;

import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The pages of the Showcase are built anew each time they are shown: showing one twice must not fail. */
class ShowcasePagesTest {
	@BeforeAll
	static void setUpClass() {
		Uri.setApplication(Showcase.class, "test-ewol/");
		HeadlessUi.start();
	}

	@Test
	void everyPageIsShownTwice() {
		Showcase.addTranslations();
		final Showcase showcase = new Showcase(0);
		final HeadlessUi ui = HeadlessUi.showUnchecked(showcase);
		final List<String> names = Showcase.pageNames();
		for (int iii = 0; iii < names.size(); iii++) {
			final int index = iii;
			for (int pass = 0; pass < 2; pass++) {
				assertDoesNotThrow(() -> showcase.select(index), "page " + names.get(index) + " shown again");
				ui.frame();
			}
		}
	}

	@Test
	void everyPageIsCreatedTwice() {
		Showcase.addTranslations();
		final Window window = Window.create("Showcase");
		HeadlessUi.showUnchecked(window);
		final List<String> names = Showcase.pageNames();
		for (int iii = 0; iii < names.size(); iii++) {
			final int index = iii;
			final ShowcasePage page = Showcase.newPage(index);
			assertDoesNotThrow(() -> {
				page.create(new Label("tools"));
				page.create(new Label("tools"));
			}, "page " + names.get(index) + " created twice");
		}
	}
}
