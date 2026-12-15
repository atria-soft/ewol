package sample.atriasoft.ewol.gallery;

import java.time.Duration;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.widget.Accordion;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Breadcrumb;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Carousel;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Drawer;
import org.atriasoft.ewol.widget.DrawerMode;
import org.atriasoft.ewol.widget.DrawerSide;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Pagination;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Sidebar;
import org.atriasoft.ewol.widget.SidebarGroup;
import org.atriasoft.ewol.widget.SidebarItem;
import org.atriasoft.ewol.widget.SidebarVariant;
import org.atriasoft.ewol.widget.Stepper;
import org.atriasoft.ewol.widget.TabPlacement;
import org.atriasoft.ewol.widget.TabView;
import org.atriasoft.ewol.widget.Timeline;
import org.atriasoft.ewol.widget.TimelineItem;
import org.atriasoft.ewol.widget.TimelineSide;
import org.atriasoft.ewol.widget.TimelineTone;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.tour.Tour;
import org.atriasoft.ewol.widget.tour.TourStep;

/** The gallery entries that move the user between places: tabs, slides, steps, pages, side panels. */
public final class GalleryNavigation {
	private GalleryNavigation() {
	}

	static List<GalleryEntry> entries() {
		final GalleryFamily family = GalleryFamily.NAVIGATION;
		final Class<?> source = GalleryNavigation.class;
		return List.of(
				new GalleryEntry("tabview", family, source, GalleryNavigation::tabView)
						.scenario(GalleryNavigation::tabViewScenario),
				new GalleryEntry("tabviewside", family, source, GalleryNavigation::tabViewSide)
						.scenario(GalleryNavigation::tabViewSideScenario),
				new GalleryEntry("carousel", family, source, GalleryNavigation::carousel),
				new GalleryEntry("accordion", family, source, GalleryNavigation::accordion)
						.scenario(GalleryNavigation::accordionScenario),
				new GalleryEntry("breadcrumb", family, source, GalleryNavigation::breadcrumb),
				new GalleryEntry("pagination", family, source, GalleryNavigation::pagination),
				new GalleryEntry("stepper", family, source, GalleryNavigation::stepper),
				new GalleryEntry("timeline", family, source, GalleryNavigation::timeline),
				new GalleryEntry("tour", family, source, GalleryNavigation::tour)
						.scenario(GalleryNavigation::tourScenario),
				new GalleryEntry("drawer", family, source, GalleryNavigation::drawer),
				new GalleryEntry("sidebar", family, source, GalleryNavigation::sidebar));
	}

	static Widget tabView() {
		// gallery:begin tabview
		final Label status = Label.muted("Tab 0");
		final TabView tabs = TabView.create()
				.tab("Profile", Label.create("Your name, your picture."))
				.tab("Security", Column.of(Label.create("Two-step login"), CheckBox.create("Enabled")).gap(6))
				.tab("Billing", Label.create("Nothing to pay."))
				.onChange(index -> status.setText("Tab " + index));
		return Column.of(tabs, status).gap(8);
		// gallery:end
	}

	static Widget tabViewSide() {
		// gallery:begin tabviewside
		final Label status = Label.muted("Nothing closed");
		final TabView files = TabView.create().tabsAt(TabPlacement.LEFT).closableTabs(true)
				.tab("Main.java", "file", Label.create("class Main {}"))
				.tab("Notes.txt", "file", Label.create("Things to do"))
				.tab("Readme.md", "file", Label.create("How to build it"));
		// the cross only asks: the application removes the tab
		files.onClose(index -> {
			status.setText("Closed " + files.getTabText(index));
			files.removeTab(index);
		});
		final Button add = Button.icon("add").tooltip("New file");
		add.onClick(() -> {
			files.tab("New " + (files.getTabCount() + 1), "file", Label.create("An empty file"));
			files.select(files.getTabCount() - 1);
		});
		files.afterTabs(add);
		files.minSize(380, 160);
		return Column.of(files, status).gap(8);
		// gallery:end
	}

	static Widget carousel() {
		// gallery:begin carousel
		final Label status = Label.muted("Slide 0");
		final Carousel slides = Carousel.create().wrap(true)
				.slide(Box.panel(Label.heading("Welcome")).minSize(260, 90))
				.slide(Box.panel(Label.heading("Build with ewol")).minSize(260, 90))
				.slide(Box.panel(Label.heading("Ship it")).minSize(260, 90))
				.onChange(index -> status.setText("Slide " + index));
		return Column.of(slides, status).gap(8);
		// gallery:end
	}

	static Widget accordion() {
		// gallery:begin accordion
		final Label status = Label.muted("Section 0 opened");
		final Accordion faq = Accordion.create()
				.section("Shipping", Label.create("Orders leave within two days."))
				.section("Returns", "history", Label.create("Send it back within 30 days."))
				.section("Warranty", Column.of(Label.create("Two years."), CheckBox.create("Remind me")))
				.onToggle((index, open) -> status.setText("Section " + index + (open ? " opened" : " closed")));
		faq.setOpen(0, true);
		return Column.of(faq, status).gap(8);
		// gallery:end
	}

	static Widget breadcrumb() {
		// gallery:begin breadcrumb
		final Label status = Label.muted("Where do you want to go?");
		final Breadcrumb path = Breadcrumb.create().onSelect(index -> status.setText("Go to item " + index));
		path.setItems(List.of(Breadcrumb.Item.of("Home", "home"), Breadcrumb.Item.of("Shop"),
				Breadcrumb.Item.of("Garden"), Breadcrumb.Item.of("Tools"), Breadcrumb.Item.of("Shovels")));
		return Column.of(path, status).gap(8);
		// gallery:end
	}

	static Widget pagination() {
		// gallery:begin pagination
		final Label status = Label.muted("Page 5");
		final Pagination pages = Pagination.create().pageCount(20).page(5).showFirstLast(true)
				.pageSizes(List.of(10, 25, 50))
				.onPageChange(page -> status.setText("Page " + page))
				.onPageSize(size -> status.setText(size + " per page"));
		return Column.of(pages, status).gap(8);
		// gallery:end
	}

	static Widget stepper() {
		// gallery:begin stepper
		final Label status = Label.muted("Use the buttons");
		final Stepper wizard = Stepper.create()
				.step("Account", "Who you are", "account")
				.step("Address", "Where to send it")
				.step("Payment")
				.onStepSelect(index -> status.setText("Step " + (index + 1) + " chosen"));
		final Row buttons = Row.of(Button.create("Back", wizard::previous), Button.create("Next", wizard::next)).gap(8);
		return Column.of(wizard, buttons, status).gap(8);
		// gallery:end
	}

	static Widget timeline() {
		// gallery:begin timeline
		final Label status = Label.muted("Click an event");
		final Timeline history = Timeline.create().contentSide(TimelineSide.ALTERNATE)
				.item("09:00", "Order received", "Paid by card")
				.item(TimelineItem.create("Packed").label("10:30").tone(TimelineTone.SUCCESS).icon("check"))
				.item(TimelineItem.create("Delayed").label("14:15").description("Waiting for the carrier")
						.tone(TimelineTone.WARNING))
				.pending("Delivery")
				.onActivate(index -> status.setText("Event " + (index + 1)));
		return Column.of(history, status).gap(8);
		// gallery:end
	}

	static Widget tour() {
		// gallery:begin tour
		final Label status = Label.muted("Start the tour");
		final TextField search = TextField.create().placeholder("Search").id("gallerySearch");
		final Button save = Button.create("Save").id("gallerySave");
		final Tour visit = Tour.create()
				.step(TourStep.centered().title("Welcome").text("A short visit of this form."))
				.step(TourStep.at(search).title("Search").text("Type here to find anything."))
				.step(TourStep.at("gallerySave").title("Save").text("Your work is kept here."))
				.onStepChange(index -> status.setText("Step " + (index + 1)))
				.onFinish(() -> status.setText("Tour finished"));
		final Button start = Button.create("Start the tour", () -> visit.start());
		return Column.of(Row.of(search, save).gap(8), start, status).gap(8);
		// gallery:end
	}

	static Widget drawer() {
		// gallery:begin drawer
		final Drawer drawer = new Drawer().side(DrawerSide.RIGHT).mode(DrawerMode.OVER).panelSize(200)
				.panel(Column.of(Label.heading("Filters"), CheckBox.create("Only new")).gap(6).padding(8))
				.content(Label.create("The page, dimmed when the drawer is open").stretch());
		drawer.minSize(360, 160);
		return Column.of(drawer.hamburger(), drawer).gap(8);
		// gallery:end
	}

	static Widget sidebar() {
		// gallery:begin sidebar
		final Label page = Label.create("Home").stretch();
		final Sidebar menu = new Sidebar()
				.header(Label.heading("My app"))
				.add(SidebarGroup.create("Platform").add(
						SidebarItem.create("home", "Home").key("home"),
						SidebarItem.create("folder", "Inbox").key("inbox").badge(12),
						SidebarItem.create("folder", "Projects").add(
								SidebarItem.create(null, "Atria").key("atria"),
								SidebarItem.create(null, "Ewol").key("ewol"))))
				.add(SidebarItem.create("settings", "Settings").key("settings"))
				.variant(SidebarVariant.PLAIN)
				.breakpoint(300)
				.active("home");
		menu.onSelect(key -> page.setText(key));
		menu.setContent(Column.of(menu.trigger(), page).stretch());
		menu.minSize(420, 260);
		return menu;
		// gallery:end
	}

	private static void tourScenario(final GalleryDriver user) {
		user.pause(Duration.ofMillis(300));
		user.click(user.button("Start the tour")).pause(Duration.ofMillis(900));
		user.click(user.button("Next")).pause(Duration.ofMillis(900));
		user.click(user.button("Next")).pause(Duration.ofMillis(900));
		user.click(user.button("Finish")).pause(Duration.ofMillis(700));
	}

	private static void tabViewScenario(final GalleryDriver user) {
		user.pause(Duration.ofMillis(300));
		user.click(user.button("Security")).pause(Duration.ofMillis(700));
		user.click(user.button("Billing")).pause(Duration.ofMillis(700));
	}

	private static void tabViewSideScenario(final GalleryDriver user) {
		user.pause(Duration.ofMillis(300));
		user.click(user.button("Notes.txt")).pause(Duration.ofMillis(700));
		// the cross of the tab shown (the other crosses are hidden)
		user.click(user.find(Icon.class, icon -> "_T{ewol.tabview.close}".equals(icon.getTooltip())
				&& !Color.NONE.equals(icon.getTint()))).pause(Duration.ofMillis(700));
		user.click(user.find(Button.class, button -> "New file".equals(button.getTooltip()))).pause(Duration.ofMillis(900));
	}

	private static void accordionScenario(final GalleryDriver user) {
		user.pause(Duration.ofMillis(300));
		user.click(user.button("Returns")).pause(Duration.ofMillis(700));
		user.click(user.button("Warranty")).pause(Duration.ofMillis(700));
	}
}
