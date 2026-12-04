package guide;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.compositing.TextBase;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;

public final class Texts {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final String userName = "Bob <admin>";
		return Window.create("Texts").size(480, 320).content(Column.of(
				Label.create(userName),                                     // plain text: shown as it is
				Label.create("").markup("<b>Bold</b>, <i>italic</i>, <font color='red'>red</font>"),
				Label.create("").markup("First line<br/>Second line"),      // a line break is <br/>
				Label.create("").markup("Hello <b>" + TextBase.escapeMarkup(userName) + "</b>"),   // a user text in markup
				Label.title("A title"), Label.heading("A heading"), Label.muted("A quiet note"),
				Label.create("Large").fontSize(24)                         // logical pixels
		).gap(8).padding(12));
	}
}
