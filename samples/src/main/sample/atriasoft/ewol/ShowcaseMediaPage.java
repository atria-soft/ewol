package sample.atriasoft.ewol;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.List;

import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonGroup;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Image;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.media.ImageCropper;
import org.atriasoft.ewol.widget.media.SignaturePad;
import org.atriasoft.ewol.widget.qr.QrCode;
import org.atriasoft.ewol.widget.qr.QrErrorCorrection;
import org.atriasoft.ewol.widget.qr.QrMatrix;

/** Media: crop an image (a frame with eight handles, a ratio, zoom, turns) and sign with the pointer. */
final class ShowcaseMediaPage extends ShowcasePage {
	private static final float CROP_HEIGHT = 300.0f;
	private static final float PAD_HEIGHT = 160.0f;
	private static final float PREVIEW_SIZE = 140.0f;
	private static final float QR_HEIGHT = 240.0f;

	@Override
	void fill(final List<Widget> sections) {
		sections.add(cropperSection());
		sections.add(signatureSection());
		sections.add(qrCodeSection());
	}

	/** What the code is made of, or that the text does not fit. */
	private static String describe(final QrCode code) {
		final QrMatrix matrix = code.getMatrix();
		if (matrix == null) {
			return tr("showcase.media.qr.tooLong");
		}
		final QrErrorCorrection used = matrix.getErrorCorrection();
		final QrErrorCorrection selected = code.getErrorCorrection();
		if (used != selected) {
			return tr("showcase.media.qr.infoBoosted", matrix.getVersion(), matrix.getSize(), matrix.getMask(), selected.getLetter(),
					used.getLetter());
		}
		return tr("showcase.media.qr.info", matrix.getVersion(), matrix.getSize(), matrix.getMask(), used.getLetter());
	}

	private static Widget qrCodeSection() {
		final QrErrorCorrection[] levels = QrErrorCorrection.values();
		final QrCode code = QrCode.create("https://github.com/atria-soft/ewol").errorCorrection(QrErrorCorrection.QUARTILE)
				.id("qrcode");
		final Label info = Label.muted(describe(code)).id("qrInfo");
		final TextField text = TextField.create().id("qrText").stretch();
		text.setText(code.getText());
		text.onChange(value -> {
			code.setText(value);
			info.setText(describe(code));
		});
		final Select<String> level = Select.create(tr("showcase.media.qr.low"), tr("showcase.media.qr.medium"),
				tr("showcase.media.qr.quartile"), tr("showcase.media.qr.high")).id("qrLevel")
				.selectedIndex(QrErrorCorrection.QUARTILE.ordinal()).onChange((index, label) -> {
					code.setErrorCorrection(levels[index]);
					info.setText(describe(code));
				});
		code.grow().stretch().height(QR_HEIGHT);
		return section(tr("showcase.media.qr"),
				row(Label.muted(tr("showcase.media.qr.text")), text),
				row(Label.muted(tr("showcase.media.qr.level")), level),
				code,
				info);
	}

	/** A picture drawn here, so the page needs no file: a sky, a sun, hills, a house. */
	private static BufferedImage landscape() {
		final int width = 640;
		final int height = 400;
		final BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D graphics = image.createGraphics();
		graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		graphics.setPaint(new GradientPaint(0, 0, new Color(0x2E6DB4), 0, height, new Color(0xF6D7A0)));
		graphics.fillRect(0, 0, width, height);
		graphics.setColor(new Color(0xFFE27A));
		graphics.fillOval(470, 50, 90, 90);
		graphics.setColor(new Color(0x5E8C4E));
		graphics.fillOval(-120, 250, 520, 360);
		graphics.setColor(new Color(0x45733C));
		graphics.fillOval(220, 290, 560, 340);
		graphics.setColor(new Color(0xE8DCC0));
		graphics.fillRect(110, 220, 120, 80);
		graphics.setColor(new Color(0x9C3B2A));
		graphics.fill(new Polygon(new int[] { 95, 170, 245 }, new int[] { 222, 160, 222 }, 3));
		graphics.setColor(new Color(0x5A3A22));
		graphics.fillRect(155, 255, 30, 45);
		graphics.setColor(Color.WHITE);
		graphics.setStroke(new BasicStroke(3.0f));
		graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 26));
		graphics.drawString("640 x 400", 24, 44);
		graphics.dispose();
		return image;
	}

	/** The pixels of the frame, scaled down to fit the preview. */
	private static BufferedImage thumbnail(final BufferedImage crop) {
		if (crop == null) {
			return new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
		}
		final double scale = Math.min(1.0, PREVIEW_SIZE / Math.max(crop.getWidth(), crop.getHeight()));
		final int width = Math.max(1, (int) Math.round(crop.getWidth() * scale));
		final int height = Math.max(1, (int) Math.round(crop.getHeight() * scale));
		final BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D graphics = out.createGraphics();
		graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		graphics.drawImage(crop, 0, 0, width, height, null);
		graphics.dispose();
		return out;
	}

	private static Widget cropperSection() {
		final Label crop = Label.muted(tr("showcase.media.crop.none"));
		final Image preview = Image.create().width(PREVIEW_SIZE).height(PREVIEW_SIZE);
		final ImageCropper cropper = ImageCropper.create(landscape()).minCropSize(24).id("cropper").angleControls(true);
		cropper.stretch().height(CROP_HEIGHT);
		cropper.setCrop(110, 70, 400, 250);
		final Runnable refresh = () -> {
			final Rectangle frame = cropper.getCrop();
			crop.setText(tr("showcase.media.crop.value", frame.width, frame.height, frame.x, frame.y));
			preview.setSource(thumbnail(cropper.crop()));
		};
		cropper.onCropChange(frame -> refresh.run());
		cropper.onAngleChange(angle -> refresh.run());
		refresh.run();
		final ButtonGroup ratio = ButtonGroup.single(tr("showcase.media.ratio.free"), "1:1", "4:3", "16:9").id("ratio")
				.select(0).onChange(index -> {
					cropper.setAspectRatio(index == 1 ? 1.0 : index == 2 ? 4.0 / 3.0 : index == 3 ? 16.0 / 9.0 : 0.0);
					refresh.run();
				});
		final Row tools = Row.of(Button.create("+").onClick(cropper::zoomIn), Button.create("-").onClick(cropper::zoomOut),
				Button.create(tr("showcase.media.reset")).onClick(cropper::resetView),
				Button.create(tr("showcase.media.rotate")).id("rotate").onClick(() -> {
					cropper.rotateRight();
					refresh.run();
				}),
				Button.create(tr("showcase.media.flip")).onClick(() -> {
					cropper.flipHorizontal();
					refresh.run();
				})).gap(8);
		return section(tr("showcase.media.cropper"),
				row(Label.muted(tr("showcase.media.ratio")), ratio),
				tools,
				Row.of(cropper.grow().stretch(), Row.of(preview).padding(8)).gap(12).stretch(),
				crop);
	}

	private static Widget signatureSection() {
		final Label status = Label.muted(tr("showcase.media.sign.none"));
		final Image export = Image.create().width(PREVIEW_SIZE * 1.5f).height(PREVIEW_SIZE * 0.6f);
		final SignaturePad pad = SignaturePad.create().id("pad")
				.onStrokeEnd(stroke -> status.setText(tr("showcase.media.sign.stroke", stroke.points().size())))
				.onUndo(stroke -> status.setText(tr("showcase.media.sign.undone")))
				.onClear(() -> status.setText(tr("showcase.media.sign.cleared")));
		pad.stretch().height(PAD_HEIGHT);
		final Button clear = Button.create(tr("showcase.media.clear")).id("clear").onClick(() -> {
			pad.clear();
			status.setText(tr("showcase.media.sign.cleared"));
		});
		final Button undo = Button.create(tr("showcase.media.undo")).id("undo").onClick(() -> {
			pad.undo();
			status.setText(tr("showcase.media.sign.undone"));
		});
		final Button save = Button.create(tr("showcase.media.export")).id("export").onClick(() -> {
			final BufferedImage png = pad.toInkImage(2.0f, 6.0f);
			if (png == null) {
				status.setText(tr("showcase.media.sign.empty"));
				return;
			}
			export.setSource(png);
			status.setText(tr("showcase.media.sign.exported", png.getWidth(), png.getHeight()));
		});
		final CheckBox smooth = CheckBox.create(tr("showcase.media.smooth")).checked(true).onChange(on -> pad.setSmoothing(on));
		final CheckBox variable = CheckBox.create(tr("showcase.media.variable")).onChange(on -> pad.setVariableWidth(on));
		return section(tr("showcase.media.signature"),
				row(clear, undo, save, smooth, variable),
				status,
				Row.of(pad.grow().stretch(), export).gap(12).stretch());
	}
}
