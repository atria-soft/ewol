package t;

import static org.atriasoft.ewol.widget.Button.createLabelButton;

import org.atriasoft.ewol.widget.Button;

/** The factory reached through a static import: the import and the call are both renamed. */
public class StaticBar {
	public Button quit() {
		return createLabelButton("Quit");
	}
}
