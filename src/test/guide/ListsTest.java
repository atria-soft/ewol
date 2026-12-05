package guide;

import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ListView;
import org.junit.jupiter.api.Test;

class ListsTest {
	@Test
	void aClickOnACityShowsItsCountry() {
		final HeadlessUi ui = HeadlessUi.show(Lists::window);
		final ListView<Lists.City> cities = ui.find(ListView.class);
		ui.select(cities, Lists.CITIES.get(2));                       // clicks the row of Berlin: onSelect runs
		ui.find(Label.class, label -> label.getText().equals("Berlin is in Germany"));
		ui.activate(cities, Lists.CITIES.get(0));                     // a double click on Paris: onActivate runs
		ui.find(Label.class, label -> label.getText().equals("Opened Paris"));
	}
}
