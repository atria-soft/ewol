package t2;

import org.atriasoft.ewol.widget.menu.MenuPopup;

/** MenuPopup next to the package's own Menu: left as it is. */
public class Clash {
	public MenuPopup build(final Menu menu) {
		return MenuPopup.create().item(menu.name(), () -> {});
	}
}
