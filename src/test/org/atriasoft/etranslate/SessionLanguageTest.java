package org.atriasoft.etranslate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.Subscription;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The language of the user's session: the parsing of {@code locale.conf}, and the watch that applies a change of the
 * file unless the application or the property chose the language.
 */
class SessionLanguageTest {
	private static final long WAIT_SECONDS = 10L;
	private String savedProperty;

	@BeforeAll
	static void setUpClass() {
		Ewol.init();
	}

	@BeforeEach
	void remember() {
		// surefire pins ewol.lang=en: the watch applies nothing while it is set
		this.savedProperty = System.getProperty(ETranslate.LANGUAGE_PROPERTY);
		System.clearProperty(ETranslate.LANGUAGE_PROPERTY);
		ETranslate.setLanguage(null);
	}

	@AfterEach
	void restore() {
		ETranslate.stopFollowingSessionLanguage();
		if (this.savedProperty == null) {
			System.clearProperty(ETranslate.LANGUAGE_PROPERTY);
		} else {
			System.setProperty(ETranslate.LANGUAGE_PROPERTY, this.savedProperty);
		}
		ETranslate.setLanguage(null);
	}

	@Test
	void lcAllWinsOverLcMessagesAndLang() {
		assertEquals("DE", SessionLanguage.parse("LANG=fr_FR.UTF-8\nLC_MESSAGES=es_ES.UTF-8\nLC_ALL=de_DE.UTF-8\n"));
	}

	@Test
	void lcMessagesWinsOverLang() {
		assertEquals("FR", SessionLanguage.parse("LANG=en_US.UTF-8\nLC_MESSAGES=fr_FR.UTF-8\n"));
	}

	@Test
	void langAloneIsRead() {
		assertEquals("EN", SessionLanguage.parse("LANG=en_US.UTF-8\n"));
		assertEquals("FR", SessionLanguage.parse("LANG=fr@euro"));
		assertEquals("PT", SessionLanguage.parse("LANG=pt_BR"));
	}

	@Test
	void quotesCommentsAndBlankLinesAreHandled() {
		assertEquals("FR", SessionLanguage.parse("# the session\n\n  ; another comment\nLANG=\"fr_FR.UTF-8\"\n"));
		assertEquals("FR", SessionLanguage.parse("LANG='fr_FR.UTF-8'"));
		assertEquals("FR", SessionLanguage.parse("# LANG=en_US.UTF-8\nLANG=fr_FR.UTF-8"));
		assertEquals("FR", SessionLanguage.parse("  LANG = fr_FR.UTF-8  \r\n"));
		assertEquals("FR", SessionLanguage.parse("LANG=en_US.UTF-8\nLANG=fr_FR.UTF-8\n"), "the last assignment wins");
	}

	@Test
	void anEmptyValueIsSkippedAndCAndPosixMeanNoLanguage() {
		assertEquals("FR", SessionLanguage.parse("LC_ALL=\nLC_MESSAGES=\"\"\nLANG=fr_FR.UTF-8\n"));
		assertEquals("", SessionLanguage.parse("LANG=C\n"));
		assertEquals("", SessionLanguage.parse("LANG=C.UTF-8\n"));
		assertEquals("", SessionLanguage.parse("LANG=POSIX\n"));
		assertEquals("", SessionLanguage.parse("LC_ALL=C\nLANG=fr_FR.UTF-8\n"), "LC_ALL=C wins, as in a shell");
	}

	@Test
	void nothingUsefulGivesNoLanguage() {
		assertEquals("", SessionLanguage.parse(""));
		assertEquals("", SessionLanguage.parse("# nothing\n"));
		assertEquals("", SessionLanguage.parse("LC_TIME=fr_FR.UTF-8\ngarbage\n=\n"));
	}

	@Test
	void theDefaultFileIsNamedLocaleConf() {
		assertEquals("locale.conf", SessionLanguage.defaultFile().getFileName().toString());
	}

	@Test
	void aMissingDirectoryIsNotWatched(@TempDir final Path dir) {
		assertNull(SessionLanguage.start(dir.resolve("absent").resolve("locale.conf"), Runnable::run));
		assertFalse(ETranslate.followSessionLanguage(dir.resolve("absent").resolve("locale.conf"), Runnable::run));
	}

	@Test
	void aSecondStartDoesNotCreateASecondWatch(@TempDir final Path dir) {
		assertTrue(ETranslate.followSessionLanguage(dir.resolve("locale.conf"), Runnable::run));
		final List<String> posted = Collections.synchronizedList(new ArrayList<>());
		assertTrue(ETranslate.followSessionLanguage(dir.resolve("other.conf"), runnable -> posted.add("other")));
		assertTrue(posted.isEmpty());
	}

	private static void replaceBy(final Path dir, final Path file, final String content) throws IOException {
		final Path temp = dir.resolve("locale.conf.tmp");
		Files.writeString(temp, content);
		Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE);
	}

	/** Write the file as the desktop does and wait for the watch to hand the change over (to the inline executor). */
	private static void writeAndWait(final Path dir, final Path file, final CountDownLatch handed, final String content)
			throws IOException, InterruptedException {
		replaceBy(dir, file, content);
		assertTrue(handed.await(WAIT_SECONDS, TimeUnit.SECONDS), "the change of the file is seen");
	}

	@Test
	void aChangeOfTheFileChangesTheLanguageWhenNothingForcedIt(@TempDir final Path dir) throws Exception {
		final Path file = dir.resolve("locale.conf");
		ETranslate.setLanguage("EN");
		ETranslate.setLanguage(null);
		final String before = ETranslate.getLanguage();
		final String target = "FR".equals(before) ? "DE" : "FR";
		final List<String> heard = Collections.synchronizedList(new ArrayList<>());
		final Object owner = new Object();
		final Subscription subscription = ETranslate.onLanguageChange(owner, (self, language) -> heard.add(language));
		try {
			final CountDownLatch handed = new CountDownLatch(1);
			assertTrue(ETranslate.followSessionLanguage(file, runnable -> {
				runnable.run();
				handed.countDown();
			}));
			writeAndWait(dir, file, handed, "LANG=en_US.UTF-8\nLC_MESSAGES=" + target.toLowerCase() + "_XX.UTF-8\n");
			assertEquals(target, ETranslate.getLanguage());
			assertEquals(List.of(target), heard, "the listeners hear the change");
		} finally {
			subscription.unsubscribe();
		}
	}

	@Test
	void theFileIsIgnoredWhenTheApplicationForcedALanguage(@TempDir final Path dir) throws Exception {
		final Path file = dir.resolve("locale.conf");
		ETranslate.setLanguage("EN");
		final CountDownLatch handed = new CountDownLatch(1);
		assertTrue(ETranslate.followSessionLanguage(file, runnable -> {
			runnable.run();
			handed.countDown();
		}));
		writeAndWait(dir, file, handed, "LANG=fr_FR.UTF-8\n");
		assertEquals("EN", ETranslate.getLanguage(), "setLanguage stops the follow");
	}

	@Test
	void givingTheLanguageBackTakesTheLastLanguageOfTheSession(@TempDir final Path dir) throws Exception {
		final Path file = dir.resolve("locale.conf");
		ETranslate.setLanguage("EN");
		final CountDownLatch handed = new CountDownLatch(1);
		assertTrue(ETranslate.followSessionLanguage(file, runnable -> {
			runnable.run();
			handed.countDown();
		}));
		writeAndWait(dir, file, handed, "LANG=en_US.UTF-8\nLC_MESSAGES=fr_FR.UTF-8\n");
		assertTrue(ETranslate.isLanguageSet());
		ETranslate.setLanguage(null);
		assertFalse(ETranslate.isLanguageSet());
		assertEquals("FR", ETranslate.getLanguage(), "setLanguage(null) takes the language the session took meanwhile");
	}

	@Test
	void thePropertyStopsTheFollow(@TempDir final Path dir) throws Exception {
		final Path file = dir.resolve("locale.conf");
		System.setProperty(ETranslate.LANGUAGE_PROPERTY, "en");
		ETranslate.setLanguage(null);
		final CountDownLatch handed = new CountDownLatch(1);
		assertTrue(ETranslate.followSessionLanguage(file, runnable -> {
			runnable.run();
			handed.countDown();
		}));
		writeAndWait(dir, file, handed, "LANG=fr_FR.UTF-8\n");
		assertEquals("EN", ETranslate.getLanguage());
	}

	@Test
	void aGarbledFileKeepsTheLanguage(@TempDir final Path dir) throws Exception {
		final Path file = dir.resolve("locale.conf");
		ETranslate.setLanguage(null);
		final String before = ETranslate.getLanguage();
		final CountDownLatch handed = new CountDownLatch(1);
		assertTrue(ETranslate.followSessionLanguage(file, runnable -> {
			runnable.run();
			handed.countDown();
		}));
		final Path temp = dir.resolve("locale.conf.tmp");
		Files.write(temp, new byte[] { 'L', 'A', 'N', 'G', '=', (byte) 0xff, (byte) 0xfe, '\n' });
		Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE);
		// not handed over (unreadable): follow with a good file to know the garbled one was seen
		assertFalse(handed.await(500, TimeUnit.MILLISECONDS));
		assertEquals(before, ETranslate.getLanguage());
	}
}
