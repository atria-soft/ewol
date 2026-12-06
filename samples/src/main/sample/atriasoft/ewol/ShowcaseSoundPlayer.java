package sample.atriasoft.ewol;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineUnavailableException;

import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.theme.SoundPlayer;

/**
 * The sound player of the Showcase: ewol plays nothing itself, an application plugs its own audio stack in
 * ({@code ThemeManager.setSoundPlayer}). This one is the smallest that works, on {@code javax.sound}: each file is
 * loaded once into a {@link Clip}, played from its start on a thread of its own (the UI thread never waits for the
 * sound device). Each call is logged ({@code [sound] play ...}), so a run without speakers shows what would be heard;
 * a machine without an audio device logs it once and stays silent.
 */
final class ShowcaseSoundPlayer implements SoundPlayer {
	private final ExecutorService worker = Executors.newSingleThreadExecutor(runnable -> {
		final Thread thread = new Thread(runnable, "showcase-sound");
		thread.setDaemon(true);
		return thread;
	});
	private final Map<String, Clip> clips = new HashMap<>();
	/** The files that did not play (not found, a format not read): skipped from then on. */
	private final Set<String> broken = new HashSet<>();
	private boolean noDevice = false;

	@Override
	public void play(final Uri sound) {
		System.out.println("[sound] play " + sound);
		this.worker.execute(() -> playNow(sound));
	}

	private void playNow(final Uri sound) {
		if (this.noDevice) {
			return;
		}
		final String name = sound.toString();
		if (this.broken.contains(name)) {
			return;
		}
		try {
			Clip clip = this.clips.get(name);
			if (clip == null) {
				final byte[] data = Uri.getAllData(sound);
				if (data == null) {
					skip(name, "not found");
					return;
				}
				clip = newClip();
				if (clip == null) {
					return;
				}
				try (AudioInputStream stream = AudioSystem
						.getAudioInputStream(new BufferedInputStream(new ByteArrayInputStream(data)))) {
					clip.open(stream);
				} catch (final Throwable ex) {
					clip.close();
					throw ex;
				}
				this.clips.put(name, clip);
			}
			clip.stop();
			clip.setFramePosition(0);
			clip.start();
		} catch (final LineUnavailableException ex) {
			noDevice(ex);
		} catch (final Throwable ex) {
			// a file that does not read (its format, its data): that sound only is skipped
			skip(name, ex.toString());
		}
	}

	/** A line to play on, null when the machine has no audio device (then silent from now on). */
	private Clip newClip() {
		try {
			return AudioSystem.getClip();
		} catch (final LineUnavailableException | IllegalArgumentException | SecurityException ex) {
			// no sound card, no mixer that plays a clip (a virtual display, a server)
			noDevice(ex);
			return null;
		}
	}

	/** No audio device: say it once, then stay silent. */
	private void noDevice(final Exception ex) {
		this.noDevice = true;
		System.out.println("[sound] WARNING no audio device, silent from now on: " + ex);
	}

	/** A sound that does not play: say it once, then skip it. */
	private void skip(final String name, final String why) {
		this.broken.add(name);
		System.out.println("[sound] WARNING skipped " + name + ": " + why);
	}
}
