package sample.atriasoft.ewol;

import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;

public class TestWidgetTextField implements TestWidgetInterface {
	@Override
	public Widget getWidget() {
		final var testWidget = new TextField();
		testWidget.setPropertyExpand(Vector2b.FALSE);
		testWidget.setPropertyFill(Vector2b.FALSE);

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
