package sample.atriasoft.ewol;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Widget;

public class TestWidgetBox implements TestWidgetInterface {
	@Override
	public Widget getWidget() {
		final var innerWidget = new Box();
		// this.testWidget.setSource(new Uri("DATA", "mireA.png"));
		innerWidget.setStretch(true);
		innerWidget.setBackground(Color.PINK);
		innerWidget.minSize(50, 80);
		
		final var testWidget = new Box(innerWidget);
		testWidget.borderWidth(10);
		testWidget.cornerRadius(25);
		testWidget.setBorderColor(Color.BLACK);
		testWidget.setBackground(Color.GREEN_YELLOW);
		testWidget.padding(15, 15);
		testWidget.margin(25, 25);
		
		return testWidget;
	}
	
	@Override
	public String getTitle() {
		return "Simple CheckBox";
	}

	@Override
	public String getDescription() {
		return "Container with border and background";
	}

	@Override
	public String getCategory() {
		return "Layout";
	}
}
