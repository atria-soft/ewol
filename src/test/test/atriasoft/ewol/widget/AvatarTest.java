/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Avatar;
import org.atriasoft.ewol.widget.AvatarGroup;
import org.atriasoft.ewol.widget.AvatarSize;
import org.atriasoft.ewol.widget.AvatarStatus;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The avatar and the avatar group: initials, colors from the name, sizes, the status, the "+N" avatar. */
class AvatarTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
		ETranslate.setLanguage(null);
	}

	@Test
	void initialsComeFromTheName() {
		assertEquals("AL", Avatar.initialsOf("Ada Lovelace"));
		assertEquals("AL", Avatar.initialsOf("  ada   lovelace "));
		assertEquals("G", Avatar.initialsOf("grace"));
		assertEquals("", Avatar.initialsOf(""));
		assertEquals("", Avatar.initialsOf(null));
		final Avatar avatar = Avatar.of("Ada Lovelace");
		assertEquals("AL", avatar.getInitials());
		assertEquals("Ada Lovelace", avatar.getName());
		avatar.setInitials("X1");
		assertEquals("X1", avatar.getInitials(), "initials given by hand win over the name");
	}

	@Test
	void theColorIsStablePerNameAndComesFromTheTheme() {
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Avatar").size(400, 200)
				.content(Column.of(Avatar.of("Ada Lovelace"), Button.create("Other"))));
		final Avatar first = ui.find(Avatar.class);
		final Avatar same = Avatar.of("ada lovelace ");
		assertEquals(first.getColorIndex(), same.getColorIndex(), "case and spaces do not change the color");
		assertEquals(Avatar.colorIndexOf("Ada Lovelace"), first.getColorIndex());
		assertNotNull(first.getBackground());
		final List<Integer> seen = new ArrayList<>();
		for (final String name : List.of("Ada", "Bob", "Carl", "Dina", "Eve", "Frank", "Gus", "Hal", "Ivy", "Jo")) {
			final int index = Avatar.colorIndexOf(name);
			assertTrue(index >= 0 && index < 6);
			if (!seen.contains(index)) {
				seen.add(index);
			}
		}
		assertTrue(seen.size() > 1, "names spread over the palette");
		first.setColorByName(false);
		assertFalse(first.isColorByName());
		ui.checkLayout();
	}

	@Test
	void sizesFollowTheVariantAndTheAvatarStaysSquare() {
		final Avatar small = Avatar.of("Ada Lovelace").variant(AvatarSize.SMALL);
		final Avatar medium = Avatar.of("Ada Lovelace");
		final Avatar large = Avatar.of("Ada Lovelace").variant(AvatarSize.LARGE);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Avatar").size(400, 300)
				.content(Column.of(small, medium, large)));
		assertEquals(AvatarSize.SMALL, small.getVariant());
		assertTrue(small.getSize().x() < medium.getSize().x());
		assertTrue(medium.getSize().x() < large.getSize().x());
		assertEquals(medium.getSize().x(), medium.getSize().y(), 0.5f, "a disc: width equals height");
		assertEquals(large.getSize().x(), large.getSize().y(), 0.5f);
		ui.checkLayout();
	}

	@Test
	void anImageAndAStatusAreKept() {
		final Avatar avatar = Avatar.of("Ada Lovelace", new Uri("THEME", "icon/close.svg?lib=ewol")).status(AvatarStatus.ONLINE);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Avatar").size(400, 200)
				.content(Column.of(avatar, Button.create("Other"))));
		assertEquals(AvatarStatus.ONLINE, avatar.getStatus());
		assertNotNull(avatar.getImage());
		avatar.setImage(null);
		assertNull(avatar.getImage());
		avatar.setStatus(null);
		assertEquals(AvatarStatus.NONE, avatar.getStatus());
		ui.frame();
		ui.frame();
		ui.checkLayout();
	}

	@Test
	void anAvatarNeverTakesTheFocus() {
		final Avatar avatar = Avatar.of("Ada Lovelace");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Avatar").size(400, 200)
				.content(Column.of(avatar, Button.create("Other"))));
		assertFalse(avatar.isFocusable());
		assertFalse(avatar.isTabStop());
		ui.click(avatar);
		assertFalse(avatar.isFocused());
	}

	@Test
	void theGroupShowsMaxAvatarsThenAPlusN() {
		final Avatar ada = Avatar.of("Ada Lovelace");
		final Avatar grace = Avatar.of("Grace Hopper");
		final Avatar alan = Avatar.of("Alan Turing");
		final Avatar linus = Avatar.of("Linus Torvalds");
		final AvatarGroup group = AvatarGroup.of(ada, grace, alan, linus).max(2);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Group").size(400, 200)
				.content(Column.of(group, Button.create("Other"))));
		assertEquals(2, group.getHiddenCount());
		assertNotNull(group.getMoreAvatar());
		assertEquals("+2", group.getMoreAvatar().getInitials());
		assertEquals(4, group.getAvatars().size());
		assertTrue(ada.isVisible() && grace.isVisible());
		assertEquals("Alan Turing, Linus Torvalds", group.getMoreAvatar().getTooltip());
		ui.checkLayout();
		group.setMax(0);
		assertEquals(0, group.getHiddenCount());
		assertNull(group.getMoreAvatar());
		group.setMax(10);
		assertNull(group.getMoreAvatar(), "max above the count hides nothing");
		group.setMax(3);
		assertEquals("+1", group.getMoreAvatar().getInitials());
		assertEquals("Linus Torvalds", group.getMoreAvatar().getTooltip());
	}

	@Test
	void theAvatarsOverlapAndTheGroupSizesThem() {
		final AvatarGroup group = AvatarGroup.of(Avatar.of("Ada Lovelace"), Avatar.of("Grace Hopper"),
				Avatar.of("Alan Turing"));
		final Avatar single = Avatar.of("Ada Lovelace");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Group").size(400, 200)
				.content(Column.of(group, single)));
		final float one = single.getSize().x();
		float sum = 0.0f;
		for (final Avatar avatar : group.getAvatars()) {
			sum += avatar.getSize().x();
		}
		assertTrue(group.getSize().x() < sum, "the avatars overlap: narrower than three side by side");
		assertTrue(group.getSize().x() > one);
		group.setVariant(AvatarSize.LARGE);
		ui.frame();
		for (final Avatar avatar : group.getAvatars()) {
			assertEquals(AvatarSize.LARGE, avatar.getVariant());
		}
		assertThrows(IllegalArgumentException.class, () -> group.add(null));
		assertNotEquals(0, group.getSize().y());
	}

	@Test
	void aBackgroundTheApplicationSetWinsOverTheColorOfTheName() {
		final Avatar avatar = Avatar.of("Ada Lovelace");
		final Color mine = new Color(0.1f, 0.2f, 0.3f, 1.0f);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Avatar").size(400, 200)
				.content(Column.of(avatar, Button.create("Other"))));
		final Color byName = avatar.getBackground();
		assertNotEquals(mine, byName);
		avatar.setBackground(mine);
		ui.frame();
		assertEquals(mine, avatar.getBackground());
	}

	@Test
	void thePlusNAvatarIsQuietNotTheColorOfAName() {
		final Avatar ada = Avatar.of("Ada Lovelace");
		final AvatarGroup group = AvatarGroup.of(ada, Avatar.of("Grace Hopper"), Avatar.of("Alan Turing")).max(1);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Group").size(400, 200).content(Column.of(group)));
		final Avatar more = group.getMoreAvatar();
		assertNotNull(more);
		assertNotEquals(ada.getBackground(), more.getBackground(), "the +N is quiet, not the color of a name");
		ui.checkLayout();
	}

	@Test
	void thePointerFindsTheAvatarOnTopWhereTwoOverlap() {
		final Avatar ada = Avatar.of("Ada Lovelace");
		final Avatar grace = Avatar.of("Grace Hopper");
		final AvatarGroup group = AvatarGroup.of(ada, grace);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Group").size(400, 200).content(Column.of(group)));
		ui.checkLayout();
		final float y = grace.getOrigin().y() + grace.getSize().y() / 2.0f;
		final Vector2f inOverlap = new Vector2f(grace.getOrigin().x() + 1.0f, y);
		final Widget hit = TestAccess.getWidgetAtPos(group, inOverlap);
		assertNotNull(hit);
		assertSame(TestAccess.getWidgetAtPos(ada, inOverlap), hit, "the first one is drawn on top: it gets the pointer");
		assertNotEquals(TestAccess.getWidgetAtPos(grace, inOverlap), hit);
		final Vector2f onlyGrace = new Vector2f(grace.getOrigin().x() + grace.getSize().x() - 2.0f, y);
		assertSame(TestAccess.getWidgetAtPos(grace, onlyGrace), TestAccess.getWidgetAtPos(group, onlyGrace));
	}
}
