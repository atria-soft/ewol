package sample.atriasoft.ewol;

import java.util.List;

import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonGroup;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Drawer;
import org.atriasoft.ewol.widget.DrawerMode;
import org.atriasoft.ewol.widget.DrawerSide;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Sidebar;
import org.atriasoft.ewol.widget.SidebarGroup;
import org.atriasoft.ewol.widget.SidebarItem;
import org.atriasoft.ewol.widget.SidebarVariant;
import org.atriasoft.ewol.widget.Widget;

/**
 * A sidebar (variants, side, collapse to a rail, narrow mode) and a drawer (over, push, each side), each in a framed
 * area of the page.
 *
 * <p>Later: the Showcase's own left navigation could be a {@link Sidebar} (the pages as items, the theme and language
 * in the footer); it is not replaced yet.
 */
final class ShowcaseNavigationPage extends ShowcasePage {
	private static final float FRAME_HEIGHT = 380.0f;
	/** The breakpoint of the theme (the {@code breakpoint} key of the {@code Sidebar} style). */
	private static final float DEFAULT_BREAKPOINT = -1.0f;
	/** A breakpoint wider than any window: the sidebar is always narrow. */
	private static final float ALWAYS_NARROW = 100000.0f;

	@Override
	String titleKey() {
		return "showcase.page.navigation";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("navigation", 6);
	}

	@Override
	void fill(final List<Widget> sections) {
		sections.add(sidebarSection());
		sections.add(drawerSection());
	}

	private static Widget sidebarSection() {
		final Label chosen = Label.muted(tr("showcase.navigation.chosen.none"));
		final Label page = Label.title(tr("showcase.navigation.page.home")).stretch();
		final Label events = Label.muted(tr("showcase.navigation.events.none"));
		final Sidebar sidebar = new Sidebar()
				.header(Label.heading(tr("showcase.navigation.app")))
				.add(SidebarGroup.create(tr("showcase.navigation.group.platform")).add(
						SidebarItem.create("home", tr("showcase.navigation.home")).key("home"),
						SidebarItem.create("download", tr("showcase.navigation.inbox")).key("inbox").badge(12)
								.action("add", () -> events.setText(tr("showcase.navigation.action.new"))),
						SidebarItem.create("folder", tr("showcase.navigation.projects")).add(
								SidebarItem.create(null, "Atria").key("atria"),
								SidebarItem.create(null, "Ewol").key("ewol"),
								SidebarItem.create(null, "Dementia").key("dementia"))))
				.add(SidebarGroup.create(tr("showcase.navigation.group.account")).add(
						SidebarItem.create("settings", tr("showcase.navigation.settings")).key("settings"),
						SidebarItem.create("information", tr("showcase.navigation.help")).key("help").badge(120)))
				.footer(Label.muted(tr("showcase.navigation.footer")))
				.active("home");
		sidebar.onSelect(key -> {
			chosen.setText(tr("showcase.navigation.chosen", key));
			page.setText(key);
		});
		sidebar.onCollapse(on -> events.setText(tr(on ? "showcase.navigation.event.collapsed" : "showcase.navigation.event.expanded")));
		sidebar.onResize(width -> events.setText(tr("showcase.navigation.event.resized", Math.round(width))));
		final Button trigger = sidebar.trigger();
		sidebar.setContent(Column.of(Row.of(trigger).stretch(), page).stretch().gap(8));
		sidebar.stretch().height(FRAME_HEIGHT);
		final ButtonGroup variants = ButtonGroup.single(tr("showcase.navigation.variant.plain"),
				tr("showcase.navigation.variant.floating"), tr("showcase.navigation.variant.inset"))
				.select(0).onChange(index -> sidebar.setVariant(SidebarVariant.values()[index]));
		final ButtonGroup sides = ButtonGroup.single(tr("showcase.navigation.side.left"), tr("showcase.navigation.side.right"))
				.select(0).onChange(index -> sidebar.setSide(index == 0 ? DrawerSide.LEFT : DrawerSide.RIGHT));
		final Button collapse = Button.create(tr("showcase.navigation.collapse"), () -> sidebar.setCollapsed(!sidebar.isCollapsed()));
		final CheckBox narrow = CheckBox.create(tr("showcase.navigation.narrow"))
				.onChange(on -> sidebar.setBreakpoint(on ? ALWAYS_NARROW : DEFAULT_BREAKPOINT));
		return section(tr("showcase.navigation.sidebar"),
				row(Label.muted(tr("showcase.navigation.variant")), variants, Label.muted(tr("showcase.navigation.side")), sides),
				row(collapse, narrow, chosen),
				events,
				Box.panel(sidebar).stretch());
	}

	private static Widget drawerSection() {
		final Label events = Label.muted(tr("showcase.navigation.events.none"));
		final Drawer drawer = new Drawer()
				.panel(Column.of(Label.heading(tr("showcase.navigation.drawer.title")),
						Label.create(tr("showcase.navigation.drawer.text"))).gap(8).padding(16))
				.content(Label.create(tr("showcase.navigation.drawer.page")).stretch())
				.panelSize(260)
				.onOpen(() -> events.setText(tr("showcase.navigation.event.opened")))
				.onClose(() -> events.setText(tr("showcase.navigation.event.closed")));
		drawer.stretch().height(FRAME_HEIGHT);
		final ButtonGroup modes = ButtonGroup.single(tr("showcase.navigation.mode.over"), tr("showcase.navigation.mode.push"))
				.select(0).onChange(index -> drawer.setMode(index == 0 ? DrawerMode.OVER : DrawerMode.PUSH));
		final ButtonGroup sides = ButtonGroup.single(tr("showcase.navigation.side.left"), tr("showcase.navigation.side.right"),
				tr("showcase.navigation.side.top"), tr("showcase.navigation.side.bottom"))
				.select(0).onChange(index -> drawer.setSide(DrawerSide.values()[index]));
		final Button open = Button.create(tr("showcase.navigation.drawer.open"), () -> drawer.setOpen(true));
		return section(tr("showcase.navigation.drawer"),
				row(Label.muted(tr("showcase.navigation.mode")), modes, Label.muted(tr("showcase.navigation.side")), sides),
				row(drawer.hamburger(), open, events),
				Box.panel(drawer).stretch());
	}
}
