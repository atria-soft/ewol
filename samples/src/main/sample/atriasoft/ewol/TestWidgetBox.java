package sample.atriasoft.ewol;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.DimensionBorderRadius;
import org.atriasoft.etk.DimensionInsets;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Widget;

public class TestWidgetBox implements TestWidgetInterface {
	@Override
	public Widget getWidget() {
		final var innerWidget = new Box();
		// this.testWidget.setSource(new Uri("DATA", "mireA.png"));
		innerWidget.setExpand(Vector2b.FALSE);
		innerWidget.setExpandIfFree(Vector2b.TRUE);
		innerWidget.setFill(Vector2b.TRUE);
		innerWidget.setBackground(Color.PINK);
		innerWidget.setMinSize(new Dimension2f(new Vector2f(50, 80)));
		
		final var testWidget = new Box(innerWidget);
		testWidget.setExpand(Vector2b.FALSE);
		testWidget.setFill(Vector2b.FALSE);
		testWidget.setBorderWidth(new DimensionInsets(10));
		testWidget.setCornerRadius(new DimensionBorderRadius(25));
		testWidget.setBorderColor(Color.BLACK);
		testWidget.setBackground(Color.GREEN_YELLOW);
		testWidget.setPadding(new DimensionInsets(15, 15));
		testWidget.setMargin(new DimensionInsets(25, 25));
		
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
