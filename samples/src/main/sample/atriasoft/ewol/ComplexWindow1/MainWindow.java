package sample.atriasoft.ewol.ComplexWindow1;

import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.LinearLayout.DisplayMode;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.Window;

public class MainWindow extends Window {
	
	public MainWindow() {
		//! [ewol_sample_HW_windows_title]
		setTitle("Simple sample test");
		//EwolObject.getContext().getFontDefault().setName("FreeSans");
		LinearLayout sizerMain = new LinearLayout(DisplayMode.VERTICAL);
		setSubWidget(sizerMain);
		
		LinearLayout sizerHori1 = new LinearLayout(DisplayMode.HORIZONTAL);
		sizerHori1.setGrow(1);
		sizerMain.subWidgetAdd(sizerHori1);
		
		LinearLayout sizerHori2 = new LinearLayout(DisplayMode.HORIZONTAL);
		sizerHori2.setGrow(1);
		sizerMain.subWidgetAdd(sizerHori2);
		
		{
			Spacer simpleSpacer = new Spacer();
			simpleSpacer.minSize(100, 100);
			simpleSpacer.setBackground(Color.ALICE_BLUE);
			simpleSpacer.setGrow(1);
			simpleSpacer.setStretch(true);
			sizerHori1.subWidgetAdd(simpleSpacer);
		}
		{
			Spacer simpleSpacer = new Spacer();
			simpleSpacer.setBackground(Color.DARK_GREEN);
			simpleSpacer.setGrow(1);
			simpleSpacer.setStretch(true);
			sizerHori1.subWidgetAdd(simpleSpacer);
		}
		{
			Spacer simpleSpacer = new Spacer();
			simpleSpacer.setBackground(Color.CHOCOLATE);
			simpleSpacer.setGrow(1);
			simpleSpacer.setStretch(true);
			sizerHori1.subWidgetAdd(simpleSpacer);
		}
		{
			Spacer simpleSpacer = new Spacer();
			simpleSpacer.setBackground(Color.GREEN_YELLOW);
			simpleSpacer.setGrow(1);
			simpleSpacer.setStretch(true);
			sizerHori2.subWidgetAdd(simpleSpacer);
		}
		{
			Spacer simpleSpacer = new Spacer();
			simpleSpacer.setBackground(Color.PINK);
			simpleSpacer.setGrow(1);
			simpleSpacer.setStretch(true);
			sizerHori2.subWidgetAdd(simpleSpacer);
		}
	}
}
