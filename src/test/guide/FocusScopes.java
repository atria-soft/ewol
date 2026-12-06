package guide;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.FocusScope;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Switch;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;

public final class FocusScopes {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final TextField name = TextField.create().placeholder("Name").id("name");
		final TextField email = TextField.create().placeholder("E-mail").id("email");
		final Button save = Button.create("Save").id("save");
		final Box form = Box.panel(Column.of(name, email, save).gap(6).padding(8));
		// the container keeps its scope: Tab and Shift+Tab go round name, email and save only, once it is on
		final FocusScope scope = FocusScope.of(form).initialFocus(email);
		final Switch trap = Switch.create("Trap focus").id("trap").onChange(on -> scope.trap(on));
		return Window.create("Focus scope").size(400, 360).content(Column.of(
				Label.create("Outside"), TextField.create().placeholder("Before").id("before"),
				form,
				TextField.create().placeholder("After").id("after"), trap
		).gap(8).padding(12));
	}
}
