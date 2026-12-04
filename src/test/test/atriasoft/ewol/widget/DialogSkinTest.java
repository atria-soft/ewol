package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.DialogSkin;
import org.atriasoft.ewol.widget.TestAccess;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * The dialogs follow the current theme; a skin, set on one dialog or on every
 * new one, wins over the theme.
 */
class DialogSkinTest {
	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@AfterEach
	void restore() {
		Dialog.setDefaultSkin(null);
		ThemeManager.reset();
	}

	@Test
	void aNewDialogFollowsTheTheme() {
		final Dialog dialog = Dialog.create();
		assertEquals(DialogSkin.fromTheme(ThemeManager.get()), dialog.getSkin());
		assertEquals(ThemeManager.get().color("overlay"), dialog.getBackground());
		ThemeManager.set(Theme.DARK);
		assertEquals(DialogSkin.fromTheme(ThemeManager.get()), dialog.getSkin());
		assertEquals(ThemeManager.get().color("overlay"), dialog.getBackground());
	}

	@Test
	void aNewDialogFollowsTheDefaultSkin() {
		Dialog.setDefaultSkin(DialogSkin.DARK);
		final Dialog dialog = Dialog.create();
		assertSame(DialogSkin.DARK, dialog.getSkin());
		assertEquals(DialogSkin.DARK.overlay(), dialog.getBackground());
		// A skin wins over a theme switch.
		ThemeManager.set(Theme.LIGHT);
		assertEquals(DialogSkin.DARK.overlay(), dialog.getBackground());
	}

	@Test
	void aDialogCanBeSkinnedOnItsOwnAndGivenBackToTheTheme() {
		final Dialog dialog = Dialog.create().skin(DialogSkin.DARK);
		assertSame(DialogSkin.DARK, dialog.getSkin());
		assertEquals(DialogSkin.fromTheme(ThemeManager.get()), Dialog.getDefaultSkin());
		dialog.setSkin(null);
		assertEquals(ThemeManager.get().color("overlay"), dialog.getBackground());
	}

	@Test
	void aSkinnedDialogKeepsItsPlainFrame() {
		// The theme's frame is a raised surface; a skin keeps the plain frame it was made for.
		final Dialog dialog = Dialog.create();
		final Box frame = (Box) TestAccess.treeChildren(dialog).get(0);
		assertEquals("Dialog.frame", frame.getStyleName());
		dialog.setSkin(DialogSkin.DARK);
		assertEquals("Box", frame.getStyleName());
		dialog.setSkin(null);
		assertEquals("Dialog.frame", frame.getStyleName());
	}
}
