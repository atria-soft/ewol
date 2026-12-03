/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.filechooser;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etranslate.ETranslate;

/**
 * One segment of the path bar: a folder the user may click.
 *
 * @param label what is written ("Home", "Documents")
 * @param path  the folder
 * @param icon  the icon drawn before the label (the first segment), null for none
 */
public record PathCrumb(
		String label,
		Path path,
		String icon) {

	/**
	 * Cut a folder in segments: "Home" first when it is in the home folder, else the root of the
	 * file system ("Computer" for "/", "C:\" on Windows), then one segment per folder.
	 * @param folder the folder shown
	 * @param home   the home folder, null for none
	 * @return the segments, the folder last
	 */
	public static List<PathCrumb> split(final Path folder, final Path home) {
		final Path path = folder.toAbsolutePath().normalize();
		final List<PathCrumb> out = new ArrayList<>();
		Path base;
		if (home != null && path.startsWith(home.toAbsolutePath().normalize())) {
			base = home.toAbsolutePath().normalize();
			out.add(new PathCrumb(ETranslate.tr("ewol.filechooser.place.home"), base, "home"));
		} else {
			base = path.getRoot();
			if (base == null) {
				out.add(new PathCrumb(path.toString(), path, null));
				return out;
			}
			out.add(new PathCrumb(rootLabel(base), base, "computer"));
		}
		for (final Path name : base.relativize(path)) {
			if (name.toString().isEmpty()) {
				continue;
			}
			base = base.resolve(name);
			out.add(new PathCrumb(name.toString(), base, null));
		}
		return out;
	}

	/**
	 * @param root the root of a file system
	 * @return what the user reads for it: "Computer" for "/", the drive ("C:\") else
	 */
	public static String rootLabel(final Path root) {
		final String text = root.toString();
		return "/".equals(text) ? ETranslate.tr("ewol.filechooser.place.computer") : text;
	}
}
