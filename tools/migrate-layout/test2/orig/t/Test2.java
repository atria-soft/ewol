package t;

import java.util.function.Supplier;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.ewol.Gravity;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.Popup;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.SplitPane;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.menu.MenuBar;

public class Test2 extends Box {
	private Label field;
	private Button fb;
	private final Widget[] arr = new Widget[3];

	Test2() {
		expand(true, false);
		this.field = Label.create("f")
				.expand(true, false)  // comment kept
				.fill(true, false);
		final Row row = Row.create();
		row.add(this.field);
		this.fb = new Button();
		row.add(this.fb);
		final Label x = Label.create("a").expand(true, false);
		x.fill(true, false);
		row.add(x);
		row.add(Row.of(Label.create("p").expand(true, true), Label.create("q")).expand(true, true));
		final Column col = Column.of(Label.create("r").expand(true, false).fill(true, false), Button.create("s"));
		final Box panel = Box.panel(Label.create("t").expand(true, true).fill(true, true));
		final SplitPane sp = SplitPane.horizontal();
		sp.first(Label.create("u").expand(true, true).fill(true, true)).second(Button.create("v").expand(true, true));
		final RadioGroup rg = RadioGroup.vertical();
		final Label rl = new Label("w");
		rl.setExpand(Vector2b.TRUE_FALSE);
		rl.setFill(Vector2b.TRUE_FALSE);
		rg.subWidgetAdd(rl);
		final MenuBar mb = new MenuBar();
		final Label ml = new Label("y");
		ml.expand(true, false);
		mb.subWidgetAdd(ml);
		this.arr[0] = new Label("z");
		this.arr[0].expand(true, false);
		row.add(this.arr[0]);
		final Supplier<Widget> sup = () -> new Label("lam").expand(true, false).fill(true, false);
		final Widget cond = row != null ? new Label("c1").expand(false, false) : new Label("c2").expand(false, false);
		final Button anon = new Button() {
			{
				setExpand(Vector2b.TRUE_FALSE);
				setFill(Vector2b.TRUE_FALSE);
			}
		};
		row.add(anon);
		final Row rr = Row.create();
		final Label old = new Label("old");
		rr.add(old);
		rr.subWidgetReplace(old, new Label("new").expand(true, false).fill(true, false));
		final Popup pop = new Popup();
		pop.setSubWidget(Label.create("pp").expand(false, true).fill(false, true));
	}

	void other() {
		this.field.setExpand(Vector2b.FALSE);
		this.fb.expand(true, true);
	}

	Button chainKeep() {
		return Button.create("k");
	}
}
