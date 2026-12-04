package sample.atriasoft.ewol;

import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Widget;

public class TestWidgetCheckBox implements TestWidgetInterface {

	@Override
	public Widget getWidget() {
		final CheckBox testWidget = new CheckBox("Hello, how are you?");
		// this.testWidget.setSource(new Uri("DATA", "mireA.png"));
		testWidget.setGrow(1);
		testWidget.setStretch(true);
		return testWidget;
	}

	@Override
	public String getTitle() {
		return "Simple CheckBox";
	}

	@Override
	public String getDescription() {
		return "Boolean checkbox with label";
	}

	@Override
	public String getCategory() {
		return "Basic";
	}
}
