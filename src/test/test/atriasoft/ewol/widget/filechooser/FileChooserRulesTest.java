package test.atriasoft.ewol.widget.filechooser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.atriasoft.ewol.widget.meta.filechooser.FileFormat;
import org.atriasoft.ewol.widget.meta.filechooser.FileTypeFilter;
import org.atriasoft.ewol.widget.meta.filechooser.NavigationHistory;
import org.atriasoft.ewol.widget.meta.filechooser.PathCompletion;
import org.atriasoft.ewol.widget.meta.filechooser.PathCrumb;
import org.atriasoft.ewol.widget.meta.filechooser.Place;
import org.atriasoft.ewol.widget.meta.filechooser.SaveTarget;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The rules of the file chooser around its list: type filters, history, path bar, save names,
 * places, sizes and dates, Tab completion.
 */
class FileChooserRulesTest {

	@Test
	void filtersMatchGlobsWithoutCase() {
		final FileTypeFilter images = FileTypeFilter.of("Images", "*.png", "*.jpg");
		assertTrue(images.matches("a.png"));
		assertTrue(images.matches("B.JPG"));
		assertFalse(images.matches("a.png.txt"));
		assertFalse(images.matches("png"));
		assertEquals("Images (*.png, *.jpg)", images.label());
		assertEquals(".png", images.defaultExtension());
		final FileTypeFilter maps = FileTypeFilter.of("Maps", "map-??.emap");
		assertTrue(maps.matches("map-01.emap"));
		assertFalse(maps.matches("map-1.emap"));
		assertNull(maps.defaultExtension());
		assertTrue(FileTypeFilter.ALL.matches("anything"));
		assertTrue(FileTypeFilter.ALL.acceptsAll());
		assertEquals("All files", FileTypeFilter.ALL.label());
	}

	@Test
	void aLegacyExtensionMakesAFilter() {
		assertEquals("PNG files (*.png)", FileTypeFilter.forExtension(".png").label());
		assertEquals("mapFactory files (*.mapFactory)", FileTypeFilter.forExtension(".mapFactory").label());
		assertEquals(".mapFactory", FileTypeFilter.forExtension("mapFactory").defaultExtension());
		assertEquals(FileTypeFilter.ALL, FileTypeFilter.forExtension(""));
		assertEquals(FileTypeFilter.ALL, FileTypeFilter.forExtension(null));
	}

	@Test
	void historyGoesBackAndForwardAndANewVisitDropsTheForwardSteps() {
		final NavigationHistory history = new NavigationHistory();
		assertFalse(history.canGoBack());
		history.visit(Path.of("/a"));
		history.visit(Path.of("/a"));
		history.visit(Path.of("/b"));
		history.visit(Path.of("/c"));
		assertEquals(Path.of("/b"), history.back());
		assertEquals(Path.of("/a"), history.back());
		assertNull(history.back());
		assertTrue(history.canGoForward());
		assertEquals(Path.of("/b"), history.forward());
		history.visit(Path.of("/d"));
		assertFalse(history.canGoForward());
		assertEquals(Path.of("/b"), history.back());
		history.replace(Path.of("/e"));
		assertEquals(Path.of("/e"), history.current());
		assertEquals(Path.of("/d"), history.forward());
	}

	@Test
	void thePathBarStartsAtHomeOrAtTheRoot() {
		final Path home = Path.of("/home/demo");
		final List<PathCrumb> inHome = PathCrumb.split(Path.of("/home/demo/Documents/Projects"), home);
		assertEquals(List.of("Home", "Documents", "Projects"), labels(inHome));
		assertEquals(Path.of("/home/demo/Documents"), inHome.get(1).path());
		assertEquals("home", inHome.get(0).icon());
		assertEquals(List.of("Home"), labels(PathCrumb.split(home, home)));
		final List<PathCrumb> outside = PathCrumb.split(Path.of("/usr/share/fonts"), home);
		assertEquals(List.of("Computer", "usr", "share", "fonts"), labels(outside));
		assertEquals(Path.of("/"), outside.get(0).path());
		assertEquals(List.of("Computer"), labels(PathCrumb.split(Path.of("/"), home)));
		// "/home/demonstration" is not in "/home/demo"
		assertEquals("Computer", PathCrumb.split(Path.of("/home/demonstration"), home).get(0).label());
	}

	private static List<String> labels(final List<PathCrumb> crumbs) {
		final List<String> out = new ArrayList<>();
		for (final PathCrumb crumb : crumbs) {
			out.add(crumb.label());
		}
		return out;
	}

	@Test
	void aSavedNameTakesTheExtensionOfItsFilter() {
		final FileTypeFilter maps = FileTypeFilter.forExtension(".mapFactory");
		assertEquals("valley.mapFactory", SaveTarget.withExtension("valley", maps));
		assertEquals("valley.mapFactory", SaveTarget.withExtension("valley.", maps));
		assertEquals("valley.MAPFACTORY", SaveTarget.withExtension("valley.MAPFACTORY", maps));
		assertEquals("v.png.mapFactory", SaveTarget.withExtension("v.png", maps));
		assertEquals("notes", SaveTarget.withExtension("notes", FileTypeFilter.ALL));
		assertEquals("notes", SaveTarget.withExtension("notes", null));
		final FileTypeFilter images = FileTypeFilter.of("Images", "*.png", "*.jpg");
		assertEquals("photo.jpg", SaveTarget.withExtension("photo.jpg", images));
		assertEquals("photo.png", SaveTarget.withExtension("photo", images));
	}

	@Test
	void aTypedNameIsResolvedInTheFolderShown() {
		final Path folder = Path.of("/data/maps");
		final Path home = Path.of("/home/demo");
		assertEquals(Path.of("/data/maps/new.emap"), SaveTarget.resolve(folder, " new.emap ", home));
		assertEquals(Path.of("/data/maps/sub/x.emap"), SaveTarget.resolve(folder, "sub/x.emap", home));
		assertEquals(Path.of("/data/other.emap"), SaveTarget.resolve(folder, "../other.emap", home));
		assertEquals(Path.of("/tmp/a"), SaveTarget.resolve(folder, "/tmp/a", home));
		assertEquals(Path.of("/home/demo/Documents"), SaveTarget.resolve(folder, "~/Documents", home));
		assertEquals(home, SaveTarget.resolve(folder, "~", home));
		assertNull(SaveTarget.resolve(folder, "   ", home));
	}

	@Test
	void savingOverAFileIsDetected(@TempDir final Path dir) throws IOException {
		final Path existing = dir.resolve("map.emap");
		Files.writeString(existing, "x");
		assertTrue(SaveTarget.replacesAFile(existing));
		assertFalse(SaveTarget.replacesAFile(dir.resolve("new.emap")));
		assertFalse(SaveTarget.replacesAFile(dir));
		// a link, even broken, is replaced: the user is asked first
		final Path broken = dir.resolve("broken.emap");
		Files.createSymbolicLink(broken, dir.resolve("gone.emap"));
		assertTrue(SaveTarget.replacesAFile(broken));
		final Path linked = dir.resolve("linked.emap");
		Files.createSymbolicLink(linked, existing);
		assertTrue(SaveTarget.replacesAFile(linked));
	}

	@Test
	void folderNamesAreChecked() {
		assertNull(SaveTarget.checkFolderName("Maps 2026"));
		assertNotNull(SaveTarget.checkFolderName(" "));
		assertNotNull(SaveTarget.checkFolderName(".."));
		assertNotNull(SaveTarget.checkFolderName("a/b"));
	}

	@Test
	void placesFollowTheUserFolders(@TempDir final Path home) throws IOException {
		Files.createDirectories(home.resolve("Documents"));
		Files.createDirectories(home.resolve("Bureau"));
		Files.createDirectories(home.resolve("Images"));
		Files.createDirectories(home.resolve(".config"));
		Files.writeString(home.resolve(".config/user-dirs.dirs"), """
				# written by xdg-user-dirs-update
				XDG_DESKTOP_DIR="$HOME/Bureau"
				XDG_PICTURES_DIR="$HOME/Images"
				XDG_MUSIC_DIR="$HOME"
				""");
		final Map<String, Path> dirs = Place.readUserDirs(home);
		assertEquals(home.resolve("Bureau"), dirs.get("DESKTOP"));
		assertEquals(home, dirs.get("MUSIC"));
		final List<String> labels = new ArrayList<>();
		final List<Path> paths = new ArrayList<>();
		for (final Place place : Place.standard(home)) {
			labels.add(place.label());
			paths.add(place.path());
		}
		// Downloads and Videos do not exist; Music is the home itself: not listed twice
		assertEquals(List.of("Home", "Desktop", "Documents", "Pictures"), labels);
		assertEquals(home.resolve("Bureau"), paths.get(1));
		assertEquals(home.resolve("Images"), paths.get(3));
	}

	@Test
	void devicesListTheRootsAndTheMountedVolumes(@TempDir final Path media) throws IOException {
		Files.createDirectories(media.resolve("USB KEY"));
		Files.writeString(media.resolve("not-a-volume.txt"), "x");
		final List<Place> devices = Place.devices(List.of(Path.of("/")), List.of(media, media.resolve("missing")));
		assertEquals(2, devices.size());
		assertEquals("Computer", devices.get(0).label());
		assertEquals("USB KEY", devices.get(1).label());
		assertEquals(Place.Section.DEVICES, devices.get(1).section());
	}

	@Test
	void devicesComeFromTheTableOfMountsWithoutTouchingThem() {
		final List<String> mounts = List.of( //
				"/dev/nvme0n1p2 / ext4 rw,relatime 0 0", //
				"proc /proc proc rw,nosuid 0 0", //
				"/dev/sdb1 /run/media/alice/USB\\040KEY vfat rw 0 0", //
				"server:/export /mnt/stale nfs rw,hard 0 0", //
				"/dev/sdc1 /media/alice/Photos ext4 rw 0 0", //
				"/dev/sdc1 /media/alice/Photos ext4 rw 0 0", //
				"/dev/sdd1 /mnt/deep/inside ext4 rw 0 0", //
				"tmpfs /media tmpfs rw 0 0", //
				"tmpfs /media/alice tmpfs rw 0 0", //
				"broken-line");
		final List<Path> parents = List.of(Path.of("/media/alice"), Path.of("/run/media/alice"), Path.of("/media"),
				Path.of("/mnt"));
		final List<Place> devices = Place.devicesFromMounts(List.of(Path.of("/")), parents, mounts);
		final List<String> labels = new ArrayList<>();
		for (final Place place : devices) {
			labels.add(place.label());
			assertEquals(Place.Section.DEVICES, place.section());
		}
		// no stat: the paths do not exist on this machine, they are listed all the same
		assertEquals(List.of("Computer", "USB KEY", "stale", "Photos"), labels);
		assertEquals(Path.of("/run/media/alice/USB KEY"), devices.get(1).path());
		assertEquals(Path.of("/mnt/stale"), devices.get(2).path());
	}

	@Test
	void sizesAndDatesAreShortForPeople() {
		assertEquals("0 bytes", FileFormat.size(0));
		assertEquals("1 byte", FileFormat.size(1));
		assertEquals("1023 bytes", FileFormat.size(1023));
		assertEquals("1.0 KB", FileFormat.size(1024));
		assertEquals("18 KB", FileFormat.size(18000));
		assertEquals("2.3 MB", FileFormat.size(2_400_000));
		assertEquals("52 MB", FileFormat.size(52L * 1024 * 1024));
		assertEquals("1.0 GB", FileFormat.size(1024L * 1024 * 1024));
		final ZonedDateTime now = ZonedDateTime.of(2026, 12, 2, 10, 0, 0, 0, ZoneOffset.UTC);
		assertEquals("Today 09:41", FileFormat.date(at(2026, 12, 2, 9, 41), now));
		assertEquals("Yesterday 18:20", FileFormat.date(at(2026, 12, 1, 18, 20), now));
		assertEquals("28 Nov", FileFormat.date(at(2026, 11, 28, 11, 5), now));
		assertEquals("14 Mar 2025", FileFormat.date(at(2025, 3, 14, 10, 0), now));
		assertEquals("2 December 2026, 09:41", FileFormat.longDate(at(2026, 12, 2, 9, 41), now));
		assertEquals("a-very-lon….png", FileFormat.middleEllipsis("a-very-long-name.png", 15));
		assertEquals("short.png", FileFormat.middleEllipsis("short.png", 15));
	}

	private static long at(final int year, final int month, final int day, final int hour, final int minute) {
		return ZonedDateTime.of(year, month, day, hour, minute, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli();
	}

	@Test
	void tabCompletesTheFolderNames(@TempDir final Path dir) throws IOException {
		Files.createDirectories(dir.resolve("Documents"));
		Files.createDirectories(dir.resolve("Downloads"));
		Files.createDirectories(dir.resolve("Desktop/Projects"));
		Files.writeString(dir.resolve("Dossier.txt"), "x");
		final String root = dir.toString();
		assertEquals(root + "/Desktop/", PathCompletion.complete(root + "/De", dir, null));
		assertEquals(root + "/Do", PathCompletion.complete(root + "/Do", dir, null));
		assertEquals(root + "/Documents/", PathCompletion.complete(root + "/Doc", dir, null));
		assertEquals(root + "/Downloads/", PathCompletion.complete(root + "/dow", dir, null));
		assertEquals("Desktop/Projects/", PathCompletion.complete("Desktop/P", dir, null));
		assertEquals("~/Desktop/", PathCompletion.complete("~/Des", Path.of("/"), dir));
		assertEquals(root + "/zzz", PathCompletion.complete(root + "/zzz", dir, null));
	}
}
