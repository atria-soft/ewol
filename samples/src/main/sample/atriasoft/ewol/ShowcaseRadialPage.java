package sample.atriasoft.ewol;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.RadialItem;
import org.atriasoft.ewol.widget.RadialMenu;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeyStatus;

/**
 * A ring of choices around the pointer: a right click opens it (click mode), a second ring has a sub-ring, and a
 * third one is held with the Q key (hold mode: aim with the mouse, release to choose).
 */
final class ShowcaseRadialPage extends ShowcasePage {
	/** The rings of the page, closed when the page is left. */
	private final List<RadialMenu> rings = new ArrayList<>();

	@Override
	void onLeave() {
		for (final RadialMenu ring : this.rings) {
			ring.close();
		}
		this.rings.clear();
	}

	@Override
	String titleKey() {
		return "showcase.page.radial";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("radial", 6);
	}

	@Override
	void fill(final List<Widget> sections) {
		this.rings.clear();
		final Label status = Label.muted(tr("showcase.radial.none"));
		final Label hover = Label.muted(tr("showcase.radial.hover.none"));

		// Click mode: a right click opens the ring around the pointer
		final RadialMenu clickRing = makeRing(status, hover, false,
				RadialItem.of(tr("showcase.radial.attack"), "edit").shortcut('a'),
				RadialItem.of(tr("showcase.radial.heal"), "plus").shortcut('h'),
				RadialItem.of(tr("showcase.radial.look"), "eye"),
				RadialItem.of(tr("showcase.radial.open"), "folder"),
				RadialItem.of(tr("showcase.radial.save"), "save"),
				RadialItem.of(tr("showcase.radial.drop"), "delete").disabled(true));
		final Zone clickZone = new Zone(clickRing, '\0', tr("showcase.radial.zone.click"));

		// A ring with a sub-ring: the sub-ring opens in place, Backspace or the centre goes back
		final RadialMenu subRing = makeRing(status, hover, false,
				RadialItem.of(tr("showcase.radial.attack"), "edit"),
				RadialItem.of(tr("showcase.radial.spells"), "settings").sub(
						RadialItem.of(tr("showcase.radial.fire")),
						RadialItem.of(tr("showcase.radial.ice")),
						RadialItem.of(tr("showcase.radial.light")),
						RadialItem.of(tr("showcase.radial.wind"))),
				RadialItem.of(tr("showcase.radial.bag"), "folder").sub(
						RadialItem.of(tr("showcase.radial.potion")),
						RadialItem.of(tr("showcase.radial.key"))),
				RadialItem.of(tr("showcase.radial.run"), "arrow-forward"));
		final Zone subZone = new Zone(subRing, '\0', tr("showcase.radial.zone.sub"));

		// Hold mode: Q opens it, the mouse aims (even beyond the ring), releasing Q chooses
		final RadialMenu holdRing = makeRing(status, hover, true,
				RadialItem.of(tr("showcase.radial.home"), "home"),
				RadialItem.of(tr("showcase.radial.search"), "search"),
				RadialItem.of(tr("showcase.radial.settings"), "settings"),
				RadialItem.of(tr("showcase.radial.music"), "music"),
				RadialItem.of(tr("showcase.radial.sound"), "volume"),
				RadialItem.of(tr("showcase.radial.bookmark"), "bookmark"),
				RadialItem.of(tr("showcase.radial.cloud"), "cloud"),
				RadialItem.of(tr("showcase.radial.calendar"), "calendar"));
		holdRing.releaseKey('q');
		final Zone holdZone = new Zone(holdRing, 'q', tr("showcase.radial.zone.hold"));

		sections.add(section(tr("showcase.radial.click"),
				Label.muted(tr("showcase.radial.click.note")),
				Box.panel(clickZone).stretch(),
				Label.muted(tr("showcase.radial.sub.note")),
				Box.panel(subZone).stretch()));
		sections.add(section(tr("showcase.radial.hold"),
				Label.muted(tr("showcase.radial.hold.note")),
				Box.panel(holdZone).stretch()));
		sections.add(section(tr("showcase.radial.result"), status, hover));
	}

	private RadialMenu makeRing(final Label status, final Label hover, final boolean hold, final RadialItem... items) {
		final RadialMenu ring = RadialMenu.create(items)
				.onSelect(item -> {
					status.setText(tr("showcase.radial.chose", item.getLabel()));
					hover.setText(tr("showcase.radial.hover.none"));
				})
				.onCancel(() -> {
					status.setText(tr("showcase.radial.cancelled"));
					hover.setText(tr("showcase.radial.hover.none"));
				})
				.onHover(item -> hover.setText(tr("showcase.radial.hover", item.getLabel())));
		ring.setSelectOnRelease(hold);
		this.rings.add(ring);
		return ring;
	}

	/**
	 * A zone that opens a ring: at the right click of the pointer, or (with a key) when the key is pressed over the
	 * zone. A click gives it the focus, so that the key reaches it.
	 */
	private static final class Zone extends Label {
		private final RadialMenu ring;
		private final char key;
		private float lastX = 300;
		private float lastY = 300;

		Zone(final RadialMenu ring, final char key, final String text) {
			super(text);
			this.ring = ring;
			this.key = key;
			setMaxClickCount(3);
			setFocusable(true);
			setStretch(true);
			minSize(100, 56);
		}

		@Override
		protected boolean onEventInput(final EventInput event) {
			this.lastX = event.pos().x();
			this.lastY = event.pos().y();
			if (event.inputId() == 3 && event.status() == KeyStatus.pressSingle && this.key == 0) {
				this.ring.open(windows(), this.lastX, this.lastY);
				return true;
			}
			if (event.inputId() == 1 && event.status() == KeyStatus.pressSingle) {
				requestFocus();
				return true;
			}
			return false;
		}

		@Override
		protected boolean onEventEntry(final EventEntry event) {
			if (this.key != 0 && event.type() == KeyKeyboard.CHARACTER && event.status() == KeyStatus.down
					&& !event.repeat() && event.getChar() != null && Character.toLowerCase(event.getChar()) == this.key) {
				this.ring.open(windows(), this.lastX, this.lastY);
				return true;
			}
			return false;
		}
	}
}
