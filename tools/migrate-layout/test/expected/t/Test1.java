package t;

import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.DimensionInsets;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Grid;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.Image;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.LinearLayout.DisplayMode;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.Section;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.Stack;
import org.atriasoft.ewol.widget.Widget;

public class Test1 {
	static class Phys {
		boolean g;
		Phys gravity(final boolean b) { this.g = b; return this; }
		boolean gravity() { return this.g; }
	}

	static class VCol extends LinearLayout {
		VCol() {
			super(DisplayMode.VERTICAL);
			final Label a = new Label("a");
			a.setStretch(true);
			subWidgetAdd(a);
			setGrow(1);
			setAlign(Alignment.TOP_LEFT);
		}
	}

	static class MyBtn extends Button {
		MyBtn() {
		}
	}

	void unrelated() {
		final Phys w = new Phys();
		w.gravity(false);
		final boolean g = w.gravity();
	}

	void chains(final boolean flag) {
		final Row row = Row.create();
		final Column col = Column.create();
		final Label l1 = Label.create("x").expand(true, false).fill(true, false);
		row.add(l1);
		col.add(l1);
		final Label l2 = Label.create("y");
		l2.setGrow(1);
		row.subWidgetAdd(l2);
		final Button b1 = Button.create("b");
		row.subWidgetAdd(b1);
		final Button b2 = Button.create("b2");
		col.subWidgetAdd(b2);
		row.add(Button.create("b3").grow(), Label.create("z").grow().stretch());
		final LinearLayout v = new LinearLayout(DisplayMode.VERTICAL);
		final Label l3 = new Label("c");
		l3.stretch();
		v.subWidgetAdd(l3);
		final LinearLayout h = new LinearLayout();
		final Label l4 = new Label("d");
		l4.setGrow(1);
		h.subWidgetAdd(l4);
		final LinearLayout m = new LinearLayout();
		m.setMode(DisplayMode.VERTICAL);
		final Label l5 = new Label("e");
		l5.setStretch(true);
		m.subWidgetAdd(l5);
		final Label l6 = new Label("f");
		if (flag) {
			l6.expand(true, true);
		}
		l6.fill(true, true);
		row.add(l6);
		final Label l7 = new Label("g");
		l7.expand(flag, false);
		row.add(l7);
		final Label l8 = new Label("h");
		if (flag) l8.setGrow(1);
		row.add(l8);
		final VCol vc = new VCol();
		final Label l9 = new Label("i");
		l9.stretch();
		vc.subWidgetAdd(l9);
		final ScrollView sv = new ScrollView();
		final Row inner = Row.create();
		sv.setSubWidget(inner);
		final Stack st = Stack.create();
		final Label l10 = new Label("j");
		l10.stretch();
		st.add(l10);
		final Dialog dlg = Dialog.create();
		final Button ok = Button.create("ok");
		ok.setGrow(1);
		dlg.footer(ok);
		final Section sec = Section.create("s");
		final Label l11 = new Label("k");
		l11.stretch();
		sec.add(l11);
		final Widget sp = Spacer.flex();
		row.add(sp);
		final Label l12 = new Label("m").grow();
		row.add(l12);
		final Label l13 = new Label("n");
		l13.setGrow(1);
		l13.setStretch(true);
		row.add(l13);
		new Button().grow().stretch();
	}

	Widget helper() {
		final Button hb = new Button();
		return hb;
	}

	private Label makeLabel(final String t) {
		final Label x = new Label(t);
		x.stretch();
		return x;
	}

	void usesHelper() {
		final Column c = Column.create();
		c.add(makeLabel("a"));
		c.add(makeLabel("b"));
	}

	void sizes() {
		final Box box = new Box();
		box.padding(4);
		box.margin(2, 3);
		box.padding(1, 2, 3, 4);
		box.setBorderWidth(new Insets(1, 2, 3, 4));
		box.borderWidth(2);
		box.margin(0);
		box.cornerRadius(5);
		box.cornerRadius(1, 2, 3, 4);
		box.cornerRadius(0);
		box.padding(5);
		final DimensionInsets di = new DimensionInsets(7);
		box.setPadding(di);
		final Dimension2f px = box.getMinSize();
		final Insets ins = box.getPadding().getPixel();
		box.minSize(10, 20);
		box.maxSize(30, 40);
		box.maxHeight(50);
		box.maxWidth(120.0f);
		box.widthPercent(50).heightPercent(25);
		box.clearMaxSize();
		final Vector2f vv = new Vector2f(1, 2);
		box.minSize(vv.x(), vv.y());
		box.minSize(vv.x(), vv.y());
		box.minSize(5, 6);
		box.minWidth(5).minHeight(6).maxWidth(7);
		box.clearMinSize();
		box.clearMaxSize();
		box.clearMaxSize();
		final LinearLayout ll = new LinearLayout();
		ll.padding(3);
		ll.setBorderSize(new Dimension2f(new Vector2f(3, 4)));
		ll.setPadding(0);
		final Icon ic = Icon.create("a").iconSize(16);
		ic.setIconSize(new Dimension2f(new Vector2f(16, 8)));
		final Image im = new Image();
		im.imageSize(16, 8);
		im.border(2);
		final Alignment g = Gravity.valueOf("TOP");
		final Alignment g2 = new Gravity(null, null, null);
		final Alignment g3 = box.getAlign();
		final org.atriasoft.ewol.widget.Alignment g4 = org.atriasoft.ewol.widget.Alignment.CENTER;
		final boolean ce = box.canExpand().x();
		g3.x();
	}

	void grids() {
		final Grid g = Grid.create();
		g.add(Label.create("a").stretch(), 1, 0);
		g.add(new Label("b"), 3, 2);
		g.columnWidth(0, 100);
		g.rowHeight(20);
		g.removeAt(2, 1);
		final Grid g2 = Grid.create().rowHeight(10);
		g2.add(new Label("c"), 0, 1);
		final Grid g3 = new Grid();
		g3.padding(4);
	}

	void ifs(final Label a, final boolean f) {
		if (f)
			{ a.setGrow(1); a.setStretch(false); }
		if (f) {
			a.setGrow(1);
			a.setStretch(true);
		}
	}
}
