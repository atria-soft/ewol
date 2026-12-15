package sample.atriasoft.ewol.gallery;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.time.Duration;
import java.util.List;

import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonGroup;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.map.GeoPoint;
import org.atriasoft.ewol.widget.map.MapMarker;
import org.atriasoft.ewol.widget.map.MapPolyline;
import org.atriasoft.ewol.widget.map.MapView;
import org.atriasoft.ewol.widget.map.TileSources;
import org.atriasoft.ewol.widget.media.ImageCropper;
import org.atriasoft.ewol.widget.media.SignaturePad;
import org.atriasoft.ewol.widget.qr.QrCode;
import org.atriasoft.ewol.widget.qr.QrErrorCorrection;
import org.atriasoft.ewol.widget.qr.QrMatrix;

/** The gallery entries about pictures and handwriting. */
public final class GalleryMedia {
	private GalleryMedia() {
	}

	static List<GalleryEntry> entries() {
		final GalleryFamily family = GalleryFamily.MEDIA;
		final Class<?> source = GalleryMedia.class;
		return List.of(
				new GalleryEntry("imagecropper", family, source, GalleryMedia::imageCropper).scenario(GalleryMedia::imageCropperScenario),
				new GalleryEntry("signaturepad", family, source, GalleryMedia::signaturePad),
				new GalleryEntry("mapview", family, source, GalleryMedia::mapView).scenario(GalleryMedia::mapViewScenario),
				new GalleryEntry("qrcode", family, source, GalleryMedia::qrCode).scenario(GalleryMedia::qrCodeScenario));
	}

	static Widget qrCode() {
		// gallery:begin qrcode
		// encoded by ewol itself (ISO/IEC 18004), when the text changes; the modules stay whole pixels as it grows
		final QrCode code = QrCode.create("ewol").errorCorrection(QrErrorCorrection.MEDIUM).id("qrcode");
		final Label info = Label.muted("");
		final Runnable describe = () -> {
			final QrMatrix matrix = code.getMatrix();
			info.setText(matrix == null ? "Too long"
					: "Version " + matrix.getVersion() + ", " + matrix.getSize() + " x " + matrix.getSize() + ", mask "
							+ matrix.getMask() + ", level " + matrix.getErrorCorrection());
		};
		describe.run();
		final TextField text = TextField.create().id("qrText").stretch();
		text.setText(code.getText());
		text.onChange(value -> {
			code.setText(value);
			describe.run();
		});
		code.minSize(240, 240);
		return Column.of(text, code.grow().stretch(), info).gap(8);
		// gallery:end
	}

	private static void qrCodeScenario(final GalleryDriver user) {
		final TextField text = user.findById(TextField.class, "qrText");
		user.pause(Duration.ofMillis(400));
		user.click(text);
		user.press("ctrl+a").press("backspace").pause(Duration.ofMillis(300));
		for (final char letter : "https://github.com/atria-soft/ewol".toCharArray()) {
			user.type(String.valueOf(letter)).pause(Duration.ofMillis(60));
		}
		user.pause(Duration.ofMillis(800));
	}

	static Widget mapView() {
		// gallery:begin mapview
		final GeoPoint paris = GeoPoint.of(48.8566, 2.3522);
		final GeoPoint lyon = GeoPoint.of(45.7640, 4.8357);
		final Label status = Label.muted("Drag the map, zoom with the wheel");
		// the debug source draws its tiles here: a real backend (TileSources.osm()...) reaches a tile server
		final MapView map = new MapView().source(TileSources.debug()).view(paris, 5).id("map")
				.onViewChange(view -> status.setText("Zoom " + String.format("%.1f", view.zoom())))
				.onMarkerClick(marker -> status.setText(marker.label()));
		map.addMarker(MapMarker.of(paris, "Paris"));
		map.addMarker(MapMarker.of(lyon, "Lyon"));
		map.addPolyline(MapPolyline.of(List.of(paris, lyon)));
		map.minSize(520, 250);
		return Column.of(map, status).gap(8);
		// gallery:end
	}

	private static void mapViewScenario(final GalleryDriver user) {
		final MapView map = user.findById(MapView.class, "map");
		user.pause(Duration.ofMillis(400));
		user.drag(map, -90.0f, 30.0f).pause(Duration.ofMillis(500));
		user.type("+").pause(Duration.ofMillis(600));
		user.type("+").pause(Duration.ofMillis(700));
	}

	private static void imageCropperScenario(final GalleryDriver user) {
		final ImageCropper cropper = user.findById(ImageCropper.class, "cropper");
		user.pause(Duration.ofMillis(400));
		user.click(cropper);
		for (int i = 0; i < 12; i++) {
			user.type("]").pause(Duration.ofMillis(90));
		}
		user.pause(Duration.ofMillis(600));
		for (int i = 0; i < 20; i++) {
			user.type("[").pause(Duration.ofMillis(70));
		}
		user.pause(Duration.ofMillis(600));
		user.click(user.button("Reset")).pause(Duration.ofMillis(700));
	}

	static Widget imageCropper() {
		// gallery:begin imagecropper
		final BufferedImage picture = new BufferedImage(400, 240, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D graphics = picture.createGraphics();
		graphics.setPaint(new GradientPaint(0, 0, new Color(0x2A6FB0), 400, 240, new Color(0xF0B040)));
		graphics.fillRect(0, 0, 400, 240);
		graphics.dispose();
		final Label status = Label.muted("Drag the frame");
		// angleControls: a slider and a reset under the image; [ and ] turn it by a degree, a drag beyond a corner turns it too
		final ImageCropper cropper = ImageCropper.create(picture).minCropSize(20).id("cropper").angleControls(true)
				.onCropChange(crop -> status.setText("Crop " + crop.width + " x " + crop.height))
				.onAngleChange(angle -> status.setText("Angle " + String.format("%.1f", angle)));
		cropper.minSize(360, 250);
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
