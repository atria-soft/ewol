package sample.atriasoft.ewol;

import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Image;
import org.atriasoft.ewol.widget.Widget;

public class TestWidgetImage implements TestWidgetInterface {

	Image testWidget;
	Button buttonAspectRatio;

	@Override
	public Widget getWidget() {
		this.testWidget = new Image();
		this.testWidget.setSource(new Uri("DATA", "mireA.png"));
		this.testWidget.setGrow(1);
		this.testWidget.setStretch(true);
		this.testWidget.minSize(16, 16);

		this.buttonAspectRatio = Button.createLabelButton("keep aspect ratio");
		this.buttonAspectRatio.minSize(16, 16);
		////////////// addButton(this.buttonAspectRatio);
		this.buttonAspectRatio.signalClick.connectAuto(this, TestWidgetImage::eventButtonChangeKeepRatio);
		return this.testWidget;
	}

	@Override
	public String getTitle() {
		return "Simple Image";
	}

	@Override
	public String getDescription() {
		return "Bitmap image display";
	}

	@Override
	public String getCategory() {
		return "Basic";
	}

	public static void eventButtonChangeImage(final TestWidgetImage self, final Boolean value) {
		if (value) {
			self.testWidget.setSource(new Uri("DATA", "mireC.png"));
		} else {
			self.testWidget.setSource(new Uri("DATA", "mireA.png"));
		}
	}

	public static void eventButtonChangeKeepRatio(final TestWidgetImage self) {
		final boolean state = self.testWidget.isKeepAspectRatio();
		self.testWidget.setKeepAspectRatio(!state);
		// self.buttonAspectRatio.setText(state ? "fkeep aspect ratio" :
		// "un-keep aspect ratio");
	}

}
