package t;

import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.DimensionBorderRadius;
import org.atriasoft.etk.DimensionInsets;
import org.atriasoft.etk.Distance;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Gravity;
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
			a.setExpand(Vector2b.TRUE_FALSE);
			a.setFill(Vector2b.TRUE_FALSE);
			subWidgetAdd(a);
			setExpand(Vector2b.TRUE);
			setFill(Vector2b.TRUE);
			setGravity(Gravity.TOP_LEFT);
		}
	}

	static class MyBtn extends Button {
		MyBtn() {
			setExpand(Vector2b.FALSE);
			setFill(Vector2b.FALSE);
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
		l2.expandX(true);
		l2.fillX(true);
		row.subWidgetAdd(l2);
		final Button b1 = Button.create("b");
		b1.expand(false, false);
		row.subWidgetAdd(b1);
		final Button b2 = Button.create("b2");
		col.subWidgetAdd(b2);
		row.add(Button.create("b3").expand(true, false).fill(true, false), Label.create("z").expand(true, true).fill(true, true));
		final LinearLayout v = new LinearLayout(DisplayMode.VERTICAL);
		final Label l3 = new Label("c");
		l3.expand(true, false).fill(true, false);
		v.subWidgetAdd(l3);
		final LinearLayout h = new LinearLayout();
		final Label l4 = new Label("d");
		l4.setExpand(Vector2b.TRUE_FALSE);
		h.subWidgetAdd(l4);
		final LinearLayout m = new LinearLayout();
		m.setMode(DisplayMode.VERTICAL);
		final Label l5 = new Label("e");
		l5.setExpand(new Vector2b(true, false));
		l5.setFill(new Vector2b(true, false));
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
		if (flag) l8.setExpand(Vector2b.TRUE);
		row.add(l8);
		final VCol vc = new VCol();
		final Label l9 = new Label("i");
		l9.expand(true, false).fill(true, false);
		vc.subWidgetAdd(l9);
		final ScrollView sv = new ScrollView();
		final Row inner = Row.create().expand(true, true).fill(true, true);
		sv.setSubWidget(inner);
		final Stack st = Stack.create();
		final Label l10 = new Label("j");
		l10.expand(true, false).fill(true, false);
		st.add(l10);
		final Dialog dlg = Dialog.create();
		final Button ok = Button.create("ok");
		ok.expand(true, false);
		dlg.footer(ok);
		final Section sec = Section.create("s");
		final Label l11 = new Label("k");
		l11.expand(true, false).fill(true, false);
		sec.add(l11);
		final Widget sp = Spacer.flex().expandY(false);
		row.add(sp);
		final Label l12 = new Label("m").expandIfFree(true, false);
		row.add(l12);
		final Label l13 = new Label("n");
		l13.setExpandIfFree(Vector2b.TRUE);
		l13.setFill(Vector2b.TRUE);
		row.add(l13);
		new Button().expand(true, true);
	}

	Widget helper() {
		final Button hb = new Button();
		hb.setExpand(Vector2b.FALSE);
		return hb;
	}

	private Label makeLabel(final String t) {
		final Label x = new Label(t);
		x.expand(true, false).fill(true, false);
		return x;
	}

	void usesHelper() {
		final Column c = Column.create();
		c.add(makeLabel("a"));
		c.add(makeLabel("b"));
	}

	void sizes() {
		final Box box = new Box();
		box.setPadding(new DimensionInsets(4));
		box.setMargin(new DimensionInsets(2, 3));
		box.padding(new DimensionInsets(1, 2, 3, 4));
		box.setBorderWidth(new DimensionInsets(new Insets(1, 2, 3, 4), Distance.PIXEL));
		box.borderWidth(new DimensionInsets(2));
		box.setMargin(DimensionInsets.ZERO);
		box.setCornerRadius(new DimensionBorderRadius(5));
		box.cornerRadius(new DimensionBorderRadius(1, 2, 3, 4));
		box.setCornerRadius(DimensionBorderRadius.ZERO);
		box.setPadding(new DimensionInsets(new Insets(5)));
		final DimensionInsets di = new DimensionInsets(7);
		box.setPadding(di);
		final Dimension2f px = box.getMinSize();
		final Insets ins = box.getPadding().getPixel();
		box.setMinSize(new Dimension2f(new Vector2f(10, 20), Distance.PIXEL));
		box.setMaxSize(new Dimension2f(new Vector2f(30, 40)));
		box.setMaxSize(new Dimension2f(new Vector2f(0, 50)));
		box.maxSize(new Dimension2f(new Vector2f(120.0f, 0f), Distance.PIXEL));
		box.minSize(new Dimension2f(new Vector2f(50, 25), Distance.POURCENT));
		box.maxSize(Dimension2f.ZERO);
		final Vector2f vv = new Vector2f(1, 2);
		box.setMinSize(new Dimension2f(vv));
		box.setMinSize(new Dimension2f(vv, Distance.MILLIMETER));
		box.minSizePixel(5, 6);
		box.minSizePixelX(5).minSizePixelY(6).maxSizePixelX(7);
		box.setNoMinSize();
		box.setNoMaxSize();
		box.setMaxSize(new Dimension2f(Vector2f.MAX_VALUE, Distance.PIXEL));
		final LinearLayout ll = new LinearLayout();
		ll.border(new Dimension2f(new Vector2f(3, 3), Distance.PIXEL));
		ll.setBorderSize(new Dimension2f(new Vector2f(3, 4)));
		ll.setBorderSize(Dimension2f.ZERO);
		final Icon ic = Icon.create("a").iconSize(new Dimension2f(new Vector2f(16, 16)));
		ic.setIconSize(new Dimension2f(new Vector2f(16, 8)));
		final Image im = new Image();
		im.setImageSize(new Dimension2f(new Vector2f(16, 8)));
		im.border(new Dimension2f(new Vector2f(2, 2)));
		final Gravity g = Gravity.valueOf("TOP");
		final Gravity g2 = new Gravity(null, null, null);
		final Gravity g3 = box.getGravity();
		final org.atriasoft.ewol.Gravity g4 = org.atriasoft.ewol.Gravity.CENTER;
		final boolean ce = box.canExpand().x();
		g3.x();
	}

	void grids() {
		final Grid g = Grid.create(3);
		g.setColNumber(3);
		g.add(0, 1, Label.create("a").expand(true, false));
		g.subWidgetAdd(2, 3, new Label("b"));
		g.setColSize(0, 100);
		g.setRowSize(20);
		g.subWidgetRemove(1, 2);
		final Grid g2 = Grid.create().columns(2).rowSize(10);
		g2.gravityTop();
		g2.add(1, 0, new Label("c"));
		final Grid g3 = new Grid();
		g3.setGravityBottom();
		g3.setBorderSize(new Vector2f(4, 4));
	}

	void ifs(final Label a, final boolean f) {
		if (f)
			a.setExpand(Vector2b.TRUE);
		if (f) {
			a.setExpand(Vector2b.TRUE);
			a.setFill(Vector2b.TRUE);
		}
	}
}
