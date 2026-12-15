package guide;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonGroup;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.media.ImageCropper;
import org.atriasoft.ewol.widget.media.SignaturePad;

public final class Media {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	/** A picture to crop: in an application it comes from ImageIO.read(file). */
	static BufferedImage picture() {
		final BufferedImage image = new BufferedImage(400, 240, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D graphics = image.createGraphics();
		graphics.setPaint(new GradientPaint(0, 0, new Color(0x2A6FB0), 400, 240, new Color(0xF0B040)));
		graphics.fillRect(0, 0, 400, 240);
		graphics.dispose();
		return image;
	}

	static Window window() {
		final Label status = Label.muted("Nothing yet").id("status");
		// the frame of the crop, in pixels of the image; the events are the user's, the setters are silent
		// angleControls adds a slider and a reset under the image: the picture turns under the upright frame
		final ImageCropper cropper = ImageCropper.create(picture()).minCropSize(20).id("cropper").angleControls(true)
				.onCropChange(crop -> status.setText("Crop " + crop.width + " x " + crop.height + " at " + crop.x + ", " + crop.y));
		final ButtonGroup ratio = ButtonGroup.single("Free", "1:1", "16:9").id("ratio")
				.onChange(index -> cropper.setAspectRatio(index == 1 ? 1.0 : index == 2 ? 16.0 / 9.0 : 0.0));
		ratio.setSelectedIndex(0);
		final Row tools = Row.of(ratio, Button.create("+").onClick(cropper::zoomIn), Button.create("-").onClick(cropper::zoomOut),
				Button.create("Rotate").id("rotate").onClick(cropper::rotateRight)).gap(8);
		// the pad keeps the strokes as data and gives an image; clear and undo from the code emit nothing
		final SignaturePad pad = SignaturePad.create().id("pad")
				.onStrokeEnd(stroke -> status.setText("Stroke of " + stroke.points().size() + " points"))
				.onClear(() -> status.setText("Cleared"));
		final Row buttons = Row.of(Button.create("Clear").id("clear").onClick(pad::clear),
				Button.create("Undo").id("undo").onClick(pad::undo),
				Button.create("Export").id("export").onClick(() -> {
					final BufferedImage png = pad.toInkImage(2.0f, 4.0f);     // transparent, null while empty
					final Rectangle crop = cropper.getCrop();
					status.setText(png == null ? "Nothing signed" : "Signature " + png.getWidth() + " x " + png.getHeight()
							+ ", crop " + crop.width + " x " + crop.height);
				})).gap(8);
		return Window.create("Media").size(640, 640).content(Column.of(
				tools,
				cropper.grow().stretch(),
				pad.grow().stretch(),
				buttons,
				status
		).gap(10).padding(14));
	}
}
