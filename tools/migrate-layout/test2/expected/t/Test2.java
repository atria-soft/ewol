package t;

import java.util.function.Supplier;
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
				.grow().stretch(false)  // comment kept
				;
		final Row row = Row.create();
		row.add(this.field);
		this.fb = new Button();
		row.add(this.fb);
		final Label x = Label.create("a").grow();
		row.add(x);
		row.add(Row.of(Label.create("p").grow(), Label.create("q")).grow());
		final Column col = Column.of(Label.create("r").stretch(), Button.create("s").grow().stretch());
		final Box panel = Box.panel(Label.create("t").stretch());
		final SplitPane sp = SplitPane.horizontal();
		sp.first(Label.create("u").stretch()).second(Button.create("v").stretch());
		final RadioGroup rg = RadioGroup.vertical();
		final Label rl = new Label("w");
		rl.setStretch(true);
		rg.subWidgetAdd(rl);
		final MenuBar mb = new MenuBar();
		final Label ml = new Label("y");
		ml.setGrow(1);
		mb.subWidgetAdd(ml);
		this.arr[0] = new Label("z");
		this.arr[0].setGrow(1);
		row.add(this.arr[0]);
		final Supplier<Widget> sup = () -> new Label("lam").expand(true, false).fill(true, false);
		final Widget cond = row != null ? new Label("c1") : new Label("c2");
		final Button anon = new Button() {
			{
				setGrow(1);
			}
		};
		row.add(anon);
		final Row rr = Row.create();
		final Label old = new Label("old");
		rr.add(old);
		rr.subWidgetReplace(old, new Label("new").grow());
		final Popup pop = new Popup();
		pop.setSubWidget(Label.create("pp").stretch());
	}

	void other() {
		this.field.setGrow(0);
		this.field.setStretch(false);
		this.fb.setGrow(1);
		this.fb.setStretch(true);
	}

	Button chainKeep() {
		return Button.create("k").grow().stretch();
	}
}
