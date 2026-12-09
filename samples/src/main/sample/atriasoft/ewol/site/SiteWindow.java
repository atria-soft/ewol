package sample.atriasoft.ewol.site;

import org.atriasoft.ewol.widget.Window;

/** The window of a picture of the site: a plain window, which {@link SiteCapture} keeps drawing. */
final class SiteWindow extends Window {
	SiteWindow(final String title) {
		setTitle(title);
	}
}
