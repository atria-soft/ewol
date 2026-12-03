package sample.atriasoft.ewol;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.SplitPane;
import org.atriasoft.ewol.widget.Widget;

public class TestWidgetSplitPane implements TestWidgetInterface {
	
	@Override
	public Widget getWidget() {
		// Create left panel with colored box and label
		final var leftBox = new Box();
		leftBox.setBackground(Color.LIGHT_BLUE);
		leftBox.grow().stretch();
		
		final Column leftContent = Column.create().add(Label.create("Left Panel")).add(leftBox);
		
		// Create right panel with colored box and label
		final var rightBox = new Box();
		rightBox.setBackground(Color.LIGHT_GREEN);
		rightBox.grow().stretch();
		
		final Column rightContent = Column.create().add(Label.create("Right Panel")).add(rightBox);
		
		// Create horizontal split pane
		final var horizontalSplit = SplitPane.horizontal().splitPosition(0.4f).separatorSize(8).minSizes(80, 80)
				.first(leftContent).second(rightContent)
				.onSplitChange(ratio -> System.out.println("Horizontal split ratio: " + ratio));
		
		// Create top panel for vertical split
		final var topBox = new Box();
		topBox.setBackground(Color.LIGHT_CORAL);
		topBox.grow().stretch();
		
		final Column topContent = Column.create().add(Label.create("Top Panel")).add(topBox);
		
		// Create main vertical split pane containing horizontal split at bottom
		final var mainSplit = SplitPane.vertical().splitPosition(0.3f).separatorSize(8).minSizes(60, 100)
				.first(topContent).second(horizontalSplit)
				.onSplitChange(ratio -> System.out.println("Vertical split ratio: " + ratio)).grow();
		
		return mainSplit;
	}
	
	@Override
	public String getTitle() {
		return "SplitPane";
	}

	@Override
	public String getDescription() {
		return "Resizable split layout";
	}

	@Override
	public String getCategory() {
		return "Layout";
	}
}
