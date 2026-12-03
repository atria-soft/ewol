package sample.atriasoft.ewol.ComplexWindow1;

import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.Distance;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.LinearLayout.DisplayMode;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.Window;

public class MainWindow extends Window {
	
	public MainWindow() {
		//! [ewol_sample_HW_windows_title]
		setPropertyTitle("Simple sample test");
		//EwolObject.getContext().getFontDefault().setName("FreeSans");
		LinearLayout sizerMain = new LinearLayout(DisplayMode.VERTICAL);
		sizerMain.setPropertyExpand(Vector2b.TRUE);
		sizerMain.setPropertyFill(Vector2b.TRUE);
		setSubWidget(sizerMain);
		
		LinearLayout sizerHori1 = new LinearLayout(DisplayMode.HORIZONTAL);
		sizerHori1.setPropertyExpand(Vector2b.TRUE);
		sizerHori1.setPropertyFill(Vector2b.TRUE);
		sizerMain.subWidgetAdd(sizerHori1);
		
		LinearLayout sizerHori2 = new LinearLayout(DisplayMode.HORIZONTAL);
		sizerHori2.setPropertyExpand(Vector2b.TRUE);
		sizerHori2.setPropertyFill(Vector2b.TRUE);
		sizerMain.subWidgetAdd(sizerHori2);
		
		{
			Spacer simpleSpacer = new Spacer();
			simpleSpacer.setPropertyMinSize(new Dimension2f(new Vector2f(100, 100), Distance.PIXEL));
			simpleSpacer.setPropertyColor(Color.ALICE_BLUE);
			simpleSpacer.setPropertyExpand(Vector2b.TRUE);
			simpleSpacer.setPropertyFill(Vector2b.TRUE);
			sizerHori1.subWidgetAdd(simpleSpacer);
		}
		{
			Spacer simpleSpacer = new Spacer();
			simpleSpacer.setPropertyColor(Color.DARK_GREEN);
			simpleSpacer.setPropertyExpand(Vector2b.TRUE);
			simpleSpacer.setPropertyFill(Vector2b.TRUE);
			sizerHori1.subWidgetAdd(simpleSpacer);
		}
		{
			Spacer simpleSpacer = new Spacer();
			simpleSpacer.setPropertyColor(Color.CHOCOLATE);
			simpleSpacer.setPropertyExpand(Vector2b.TRUE);
			simpleSpacer.setPropertyFill(Vector2b.TRUE);
			sizerHori1.subWidgetAdd(simpleSpacer);
		}
		{
			Spacer simpleSpacer = new Spacer();
			simpleSpacer.setPropertyColor(Color.GREEN_YELLOW);
			simpleSpacer.setPropertyExpand(Vector2b.TRUE);
			simpleSpacer.setPropertyFill(Vector2b.TRUE);
			sizerHori2.subWidgetAdd(simpleSpacer);
		}
		{
			Spacer simpleSpacer = new Spacer();
			simpleSpacer.setPropertyColor(Color.PINK);
			simpleSpacer.setPropertyExpand(Vector2b.TRUE);
			simpleSpacer.setPropertyFill(Vector2b.TRUE);
			sizerHori2.subWidgetAdd(simpleSpacer);
		}
	}
}
