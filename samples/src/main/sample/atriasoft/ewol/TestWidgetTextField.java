package sample.atriasoft.ewol;

import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;

public class TestWidgetTextField implements TestWidgetInterface {
	@Override
	public Widget getWidget() {
		final var testWidget = new TextField();

		return testWidget;
	}

	@Override
	public String getTitle() {
		return "Test TextField";
	}

	@Override
	public String getDescription() {
		return "Single-line text input field";
	}

	@Override
	public String getCategory() {
		return "Basic";
	}
}
