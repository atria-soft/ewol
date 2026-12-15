package guide;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.qr.QrCode;
import org.atriasoft.ewol.widget.qr.QrErrorCorrection;
import org.atriasoft.ewol.widget.qr.QrMatrix;

public final class QrCodes {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	/** What a code is made of, or why there is none. */
	static String describe(final QrMatrix matrix) {
		if (matrix == null) {
			return "Too long";
		}
		return "Version " + matrix.getVersion() + ", " + matrix.getSize() + " x " + matrix.getSize() + ", level "
				+ matrix.getErrorCorrection();
	}

	static Window window() {
		// the code of a text, encoded when the text or the level changes; it grows with the room, its modules whole pixels
		final QrCode code = QrCode.create("https://github.com/atria-soft/ewol")
				.errorCorrection(QrErrorCorrection.QUARTILE).id("code");
		final Label info = Label.muted(describe(code.getMatrix())).id("info");
		final TextField text = TextField.create().id("text").stretch();
		text.setText(code.getText());
		text.onChange(value -> {
			code.setText(value);
			info.setText(describe(code.getMatrix()));
		});
		return Window.create("QR code").size(420, 520).content(Column.of(text, code.grow().stretch(), info).gap(10).padding(14));
	}
}
