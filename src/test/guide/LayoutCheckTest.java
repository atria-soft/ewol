package guide;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.ewol.testing.HeadlessUi;
import org.junit.jupiter.api.Test;

class LayoutCheckTest {
	@Test
	void theSettingsWindowHasNoProblemOfLayout() {
		final HeadlessUi ui = HeadlessUi.show(Dialogs::window);
		// one line per widget: Class#name x,y wxh min wxh "text" .style [state] FLAGS
		assertTrue(ui.dump().contains("\"Settings\""));
		// only the widgets with a flag, each with its path, then "N widgets, M problems"
		final String problems = ui.dumpProblems();
		assertTrue(problems.endsWith(", 0 problems"), problems);
	}
}
