package sample.atriasoft.ewol.site;

import java.awt.Rectangle;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import javax.imageio.ImageIO;

/** Turns the pictures of a film into a looping GIF with {@code ffmpeg} (one palette for the whole film). */
final class GifMaker {
	/** How long the last picture stays, before the loop starts again, in milliseconds. */
	private static final long HOLD_MILLIS = 900;
	/** The shortest a picture may stay, in milliseconds. */
	private static final long MIN_MILLIS = 20;
	private static final long TIMEOUT_SECONDS = 90;

	private GifMaker() {
	}

	/** @return true when {@code ffmpeg} can be run */
	static boolean available() {
		try {
			final Process process = new ProcessBuilder("ffmpeg", "-version").redirectErrorStream(true).start();
			process.getInputStream().readAllBytes();
			return process.waitFor(10, TimeUnit.SECONDS) && process.exitValue() == 0;
		} catch (final IOException ex) {
			return false;
		} catch (final InterruptedException ex) {
			Thread.currentThread().interrupt();
			return false;
		}
	}

	/**
	 * Write the GIF of a film.
	 * @param shots the pictures and when each was drawn
	 * @param box the part of each picture to keep
	 * @param out the GIF file
	 * @param work an empty folder for the pictures of the film (emptied at the end)
	 * @return true when the GIF is written
	 * @throws IOException when a file can not be written
	 */
	static boolean make(final List<SiteDriver.Shot> shots, final Rectangle box, final Path out, final Path work)
			throws IOException {
		Files.createDirectories(work);
		final List<String> list = new ArrayList<>();
		final List<Path> files = new ArrayList<>();
		for (int iii = 0; iii < shots.size(); iii++) {
			final Path file = work.resolve(String.format(Locale.ROOT, "f%04d.png", iii));
			ImageIO.write(Trim.crop(shots.get(iii).image(), box), "png", file.toFile());
			files.add(file);
			final long next = iii + 1 < shots.size() ? shots.get(iii + 1).millis() : shots.get(iii).millis() + HOLD_MILLIS;
			final long millis = Math.max(MIN_MILLIS, next - shots.get(iii).millis());
			list.add("file '" + file.getFileName() + "'");
			list.add(String.format(Locale.ROOT, "duration %.3f", millis / 1000.0));
		}
		// the concat demuxer ignores the duration of the last file unless it is named twice
		list.add("file '" + files.get(files.size() - 1).getFileName() + "'");
		final Path concat = work.resolve("list.txt");
		Files.write(concat, list, StandardCharsets.UTF_8);
		Files.createDirectories(out.toAbsolutePath().getParent());
		final Path log = work.resolve("ffmpeg.log");
		final Process process = new ProcessBuilder("ffmpeg", "-y", "-loglevel", "error", "-f", "concat", "-safe", "0",
				"-i", concat.toString(), "-vf",
				"fps=" + SiteDriver.FPS + ",split[a][b];[a]palettegen=stats_mode=full[p];[b][p]paletteuse=dither=bayer:bayer_scale=4",
				"-loop", "0", out.toString())
				.redirectErrorStream(true).redirectOutput(log.toFile()).start();
		boolean done = false;
		try {
			done = process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS) && process.exitValue() == 0;
		} catch (final InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
		if (!done) {
			process.destroyForcibly();
			System.err.println("site: ffmpeg failed for " + out.getFileName() + ": " + Files.readString(log));
		}
		for (final Path file : files) {
			Files.deleteIfExists(file);
		}
		Files.deleteIfExists(concat);
		Files.deleteIfExists(log);
		Files.deleteIfExists(work);
		return done;
	}
}
