package sample.atriasoft.ewol.gallery;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.List;

import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonGroup;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.media.ImageCropper;
import org.atriasoft.ewol.widget.media.SignaturePad;

/** The gallery entries about pictures and handwriting. */
public final class GalleryMedia {
	private GalleryMedia() {
	}

	static List<GalleryEntry> entries() {
		final GalleryFamily family = GalleryFamily.MEDIA;
		final Class<?> source = GalleryMedia.class;
		return List.of(
				new GalleryEntry("imagecropper", family, source, GalleryMedia::imageCropper),
				new GalleryEntry("signaturepad", family, source, GalleryMedia::signaturePad));
	}

	static Widget imageCropper() {
		// gallery:begin imagecropper
		final BufferedImage picture = new BufferedImage(400, 240, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D graphics = picture.createGraphics();
		graphics.setPaint(new GradientPaint(0, 0, new Color(0x2A6FB0), 400, 240, new Color(0xF0B040)));
		graphics.fillRect(0, 0, 400, 240);
		graphics.dispose();
		final Label status = Label.muted("Drag the frame");
		final ImageCropper cropper = ImageCropper.create(picture).minCropSize(20)
				.onCropChange(crop -> status.setText("Crop " + crop.width + " x " + crop.height));
		cropper.minSize(360, 220);
		final ButtonGroup ratio = ButtonGroup.single("Free", "1:1", "16:9")
				.onChange(index -> cropper.setAspectRatio(index == 1 ? 1.0 : index == 2 ? 16.0 / 9.0 : 0.0));
		ratio.setSelectedIndex(0);
		final Row tools = Row.of(ratio, Button.create("+", cropper::zoomIn), Button.create("-", cropper::zoomOut),
				Button.create("Rotate", cropper::rotateRight)).gap(8);
		return Column.of(tools, cropper, status).gap(8);
		// gallery:end
	}

	static Widget signaturePad() {
		// gallery:begin signaturepad
		final Label status = Label.muted("Sign with the pointer");
		final SignaturePad pad = SignaturePad.create().hint("Sign here")
				.onStrokeEnd(stroke -> status.setText("Stroke of " + stroke.points().size() + " points"))
				.onClear(() -> status.setText("Cleared"));
		pad.minSize(320, 120);
		final Row buttons = Row.of(Button.create("Clear", pad::clear), Button.create("Undo", pad::undo)).gap(8);
		return Column.of(pad, buttons, status).gap(8);
		// gallery:end
	}
}
