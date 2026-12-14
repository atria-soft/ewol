package org.atriasoft.ewol.widget.map;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Loads the tiles of a map off the thread of the interface: the disk cache, then the server (at most
 * {@link #MAX_PER_HOST} requests at once to a host), a folder, or the tiles drawn by ewol. Each result goes to the
 * listener through the delivery executor ({@code Ewol::runLater} in a map). Its threads are daemons that end when idle;
 * {@link #shutdown()} stops everything.
 */
final class TileLoader {
	private static final Logger LOGGER = LoggerFactory.getLogger(TileLoader.class);
	/** The most requests in flight to one host. */
	static final int MAX_PER_HOST = 2;
	/** How long a tile stays in the disk cache when the server says nothing. */
	static final Duration DEFAULT_TTL = Duration.ofDays(7);
	/** The longest a tile stays in the disk cache, whatever the server says. */
	static final Duration MAX_TTL = Duration.ofDays(365);
	/** The waits before each new try of a tile that failed (then it is given up). */
	static final long[] RETRY_DELAYS_MS = { 1000, 2000, 4000, 8000 };
	private static final Pattern MAX_AGE = Pattern.compile("max-age\\s*=\\s*(\\d+)");
	private static final AtomicInteger THREADS = new AtomicInteger();

	/** What became of a tile. */
	enum Status {
		/** The picture is there. */
		LOADED,
		/** The server has no such tile (404): nothing to draw, nothing to ask again. */
		EMPTY,
		/** It failed, again and again: the map may ask later. */
		FAILED,
		/** Offline, and not in the cache. */
		MISSING
	}

	/**
	 * A tile loaded, or not.
	 * @param source the source asked
	 * @param key the tile
	 * @param status what became of it
	 * @param image the picture (LOADED only)
	 * @param stale the picture is an expired copy of the disk cache, given because the server could not be reached: the
	 * map asks the tile again later
	 */
	record Result(TileSource source, TileKey key, Status status, BufferedImage image, boolean stale) {
		Result(final TileSource source, final TileKey key, final Status status, final BufferedImage image) {
			this(source, key, status, image, false);
		}
	}

	/** A tile of a source: what is asked. */
	record JobKey(TileSource source, TileKey key) {
	}

	private static final class Job {
		final JobKey key;
		final URI uri;
		final String host;
		int attempt;
		CompletableFuture<HttpResponse<byte[]>> future;
		boolean inFlight;
		boolean cancelled;

		Job(final JobKey key, final URI uri) {
			this.key = key;
			this.uri = uri;
			this.host = uri == null ? "" : hostKey(key.source(), uri);
		}
	}

	/**
	 * The server a request counts against: the host, the subdomains {@code {s}} folded into one (a, b and c of a source
	 * are one server for the limit of {@link #MAX_PER_HOST}).
	 * @param source the source asked
	 * @param uri the address of the tile
	 * @return the key of the host
	 */
	static String hostKey(final TileSource source, final URI uri) {
		final String template = source.getTemplate();
		if (template != null && template.contains("{s}")) {
			final int start = template.indexOf("://") + 3;
			int end = template.indexOf('/', start);
			if (end < 0) {
				end = template.length();
			}
			final String authority = template.substring(start, end);
			if (authority.contains("{s}")) {
				return authority.replace("{s}", "*").toLowerCase(Locale.ROOT);
			}
		}
		final int port = uri.getPort() >= 0 ? uri.getPort() : "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
		return (uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT)) + ":" + port;
	}

	/** Requests in flight to each host, every loader together. */
	private static final Map<String, Integer> SHARED_IN_FLIGHT = new HashMap<>();
	private static final Object SHARED_LOCK = new Object();
	/** The loaders alive, to send what a freed place lets through. */
	private static final Set<TileLoader> LOADERS = Collections.newSetFromMap(new WeakHashMap<>());

	private static boolean acquire(final String hostKey) {
		synchronized (SHARED_LOCK) {
			final int now = SHARED_IN_FLIGHT.getOrDefault(hostKey, 0);
			if (now >= MAX_PER_HOST) {
				return false;
			}
			SHARED_IN_FLIGHT.put(hostKey, now + 1);
			return true;
		}
	}

	private static void release(final String hostKey) {
		synchronized (SHARED_LOCK) {
			final int now = SHARED_IN_FLIGHT.getOrDefault(hostKey, 0) - 1;
			if (now <= 0) {
				SHARED_IN_FLIGHT.remove(hostKey);
			} else {
				SHARED_IN_FLIGHT.put(hostKey, now);
			}
		}
	}

	/** Forget the requests counted (the tests only, with no loader running). */
	static void resetSharedLimiter() {
		synchronized (SHARED_LOCK) {
			SHARED_IN_FLIGHT.clear();
		}
	}

	/** @return the requests in flight to a host, every loader together (the tests) */
	static int sharedInFlight(final String hostKey) {
		synchronized (SHARED_LOCK) {
			return SHARED_IN_FLIGHT.getOrDefault(hostKey, 0);
		}
	}

	/** A place of a host is free: every loader sends what waits for it. */
	private static void pumpEverywhere(final String hostKey) {
		final List<TileLoader> all;
		synchronized (SHARED_LOCK) {
			all = new ArrayList<>(LOADERS);
		}
		for (final TileLoader loader : all) {
			loader.pump(hostKey);
		}
	}

	private static final class Host {
		final ArrayDeque<Job> queue = new ArrayDeque<>();
		int inFlight;
	}

	private final Executor delivery;
	private final Consumer<Result> listener;
	private final Object lock = new Object();
	private final Map<JobKey, Job> jobs = new HashMap<>();
	private final Map<String, Host> hosts = new HashMap<>();
	private ThreadPoolExecutor workers;
	private ScheduledThreadPoolExecutor scheduler;
	private HttpClient client;
	private volatile String userAgent = "ewol-mapview";
	private volatile Path diskCache;
	private volatile boolean offline;
	private volatile float scale = 1.0f;
	private volatile long[] retryDelays = RETRY_DELAYS_MS;
	private volatile DebugTiles.Palette palette;
	private boolean closed;
	private int maxInFlightSeen;
	private int sentCount;

	/**
	 * @param delivery where the results go to the listener (the thread of the interface)
	 * @param listener what receives each result
	 */
	TileLoader(final Executor delivery, final Consumer<Result> listener) {
		this.delivery = delivery;
		this.listener = listener;
		synchronized (SHARED_LOCK) {
			LOADERS.add(this);
		}
	}

	void setUserAgent(final String userAgent) {
		this.userAgent = userAgent;
	}

	void setDiskCache(final Path folder) {
		this.diskCache = folder;
	}

	void setOffline(final boolean offline) {
		this.offline = offline;
	}

	/** Other waits between the new tries of a tile (the tests). */
	void setRetryDelays(final long... delaysMs) {
		this.retryDelays = delaysMs.clone();
	}

	/** The colors of the debug tiles, read on the thread of the interface. */
	void setPalette(final DebugTiles.Palette palette) {
		this.palette = palette;
	}

	/** @return the most requests that were in flight to one host at once (for the tests) */
	int maxInFlightSeen() {
		synchronized (this.lock) {
			return this.maxInFlightSeen;
		}
	}

	/** @return the requests sent to a server so far, the new tries included (for the tests) */
	int sentCount() {
		synchronized (this.lock) {
			return this.sentCount;
		}
	}

	/** @return the tiles asked whose request is in flight now (for the tests) */
	List<TileKey> inFlightKeys() {
		synchronized (this.lock) {
			final List<TileKey> out = new ArrayList<>();
			for (final Job job : this.jobs.values()) {
				if (job.inFlight) {
					out.add(job.key.key());
				}
			}
			return out;
		}
	}

	/** @return the requests in flight now, every host together (for the tests) */
	int inFlightCount() {
		synchronized (this.lock) {
			int out = 0;
			for (final Host host : this.hosts.values()) {
				out += host.inFlight;
			}
			return out;
		}
	}

	/** @return the tiles asked and not delivered yet */
	int pendingCount() {
		synchronized (this.lock) {
			return this.jobs.size();
		}
	}

	/** @return whether the tile is asked and not delivered yet */
	boolean isPending(final TileSource source, final TileKey key) {
		synchronized (this.lock) {
			return this.jobs.containsKey(new JobKey(source, key));
		}
	}

	/**
	 * Ask for a tile; nothing when it is already asked.
	 * @param source the source (resolved: no theme source)
	 * @param key the tile
	 */
	void request(final TileSource source, final TileKey key) {
		final Job job;
		synchronized (this.lock) {
			if (this.closed) {
				return;
			}
			final JobKey jobKey = new JobKey(source, key);
			if (this.jobs.containsKey(jobKey)) {
				return;
			}
			// on the thread of the interface: a bad address (a subdomain with a space) fails the tile, not the frame
			URI uri = null;
			if (source.kind() == TileSource.Kind.REMOTE) {
				try {
					uri = URI.create(source.url(key, this.scale));
				} catch (final RuntimeException error) {
					LOGGER.warn("tile {} of {}: no address ({})", key, source.getId(), error.toString());
				}
			}
			job = new Job(jobKey, uri);
			this.jobs.put(jobKey, job);
		}
		workers().execute(() -> start(job));
	}

	/**
	 * Forget the tiles asked that a test does not keep: the queued ones leave the queue, the requests in flight are
	 * cancelled.
	 * @param keep the tiles to keep
	 */
	void retainOnly(final Set<JobKey> keep) {
		synchronized (this.lock) {
			final List<Job> dropped = new ArrayList<>();
			for (final Job job : List.copyOf(this.jobs.values())) {
				if (!keep.contains(job.key)) {
					dropLocked(job);
					dropped.add(job);
				}
			}
			abortLocked(dropped);
		}
	}

	/** Forget every tile asked. */
	void cancelAll() {
		retainOnly(Set.of());
	}

	/** Mark a job cancelled and take it out of the jobs and of the queue of its host. */
	private void dropLocked(final Job job) {
		job.cancelled = true;
		this.jobs.remove(job.key);
		final Host host = this.hosts.get(job.host);
		if (host != null) {
			host.queue.remove(job);
		}
	}

	/**
	 * Abort the requests in flight of jobs already dropped. Only once they are all out of the queues: an aborted request
	 * ends at once ({@link #done}) and pumps its host, which would send a queued job about to be dropped.
	 */
	private void abortLocked(final List<Job> dropped) {
		for (final Job job : dropped) {
			if (job.future != null) {
				job.future.cancel(true);
			}
		}
	}

	/** Stop the threads and the client; nothing is delivered any more. */
	void shutdown() {
		final HttpClient oldClient;
		synchronized (SHARED_LOCK) {
			LOADERS.remove(this);
		}
		synchronized (this.lock) {
			this.closed = true;
			final List<Job> dropped = List.copyOf(this.jobs.values());
			for (final Job job : dropped) {
				dropLocked(job);
			}
			abortLocked(dropped);
			this.hosts.clear();
			oldClient = this.client;
			this.client = null;
			if (this.workers != null) {
				this.workers.shutdownNow();
				this.workers = null;
			}
			if (this.scheduler != null) {
				this.scheduler.shutdownNow();
				this.scheduler = null;
			}
		}
		if (oldClient != null) {
			oldClient.shutdownNow();
		}
	}

	private ThreadPoolExecutor workers() {
		synchronized (this.lock) {
			if (this.workers == null) {
				this.workers = new ThreadPoolExecutor(4, 4, 5, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), daemons("ewol-map-tiles"));
				this.workers.allowCoreThreadTimeOut(true);
			}
			return this.workers;
		}
	}

	private ScheduledThreadPoolExecutor scheduler() {
		synchronized (this.lock) {
			if (this.scheduler == null) {
				this.scheduler = new ScheduledThreadPoolExecutor(1, daemons("ewol-map-retry"));
				this.scheduler.setKeepAliveTime(5, TimeUnit.SECONDS);
				this.scheduler.allowCoreThreadTimeOut(true);
				this.scheduler.setRemoveOnCancelPolicy(true);
			}
			return this.scheduler;
		}
	}

	private HttpClient client() {
		synchronized (this.lock) {
			if (this.client == null) {
				this.client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(10))
						.followRedirects(HttpClient.Redirect.NORMAL).executor(workers()).build();
			}
			return this.client;
		}
	}

	private static ThreadFactory daemons(final String name) {
		return runnable -> {
			final Thread thread = new Thread(runnable, name + "-" + THREADS.incrementAndGet());
			thread.setDaemon(true);
			return thread;
		};
	}

	private boolean alive(final Job job) {
		synchronized (this.lock) {
			return !this.closed && !job.cancelled;
		}
	}

	/** On a worker: the tile from the folder, the drawing, the cache, or a request queued for its host. */
	private void start(final Job job) {
		if (!alive(job)) {
			return;
		}
		final TileSource source = job.key.source();
		final TileKey key = job.key.key();
		try {
			switch (source.kind()) {
				case DEBUG -> {
					final DebugTiles.Palette colors = this.palette;
					finish(job, Status.LOADED, DebugTiles.render(key, source.getTileSize(), colors == null ? DebugTiles.palette() : colors));
				}
				case FOLDER -> finish(job, readFolder(source.getFolder(), key));
				default -> startRemote(job);
			}
		} catch (final Throwable error) {
			LOGGER.warn("tile {} of {}: {}", key, source.getId(), error.toString());
			finish(job, Status.FAILED, null);
		}
	}

	private Result readFolder(final Path folder, final TileKey key) throws IOException {
		final Path dir = folder.resolve(Integer.toString(key.z())).resolve(Integer.toString(key.x()));
		for (final String extension : List.of(".png", ".jpg", ".jpeg")) {
			final Path file = dir.resolve(key.y() + extension);
			if (Files.isRegularFile(file)) {
				final BufferedImage image = ImageIO.read(file.toFile());
				return new Result(null, key, image == null ? Status.FAILED : Status.LOADED, image);
			}
		}
		return new Result(null, key, Status.EMPTY, null);
	}

	/** @return the file of a tile in the disk cache, null without a cache */
	Path cacheFile(final TileSource source, final TileKey key) {
		final Path root = this.diskCache;
		if (root == null) {
			return null;
		}
		return root.resolve(source.getId()).resolve(Integer.toString(key.z())).resolve(Integer.toString(key.x())).resolve(key.y() + source.density(this.scale) + ".png");
	}

	/**
	 * Set the UI scale: a retina source asks for its {@code @2x} tiles from 1.5 (they have a file of their own in the cache).
	 * @param value the scale ({@code px(1)})
	 */
	void setScale(final float value) {
		this.scale = value;
	}

	private void startRemote(final Job job) throws IOException {
		if (job.uri == null) {
			throw new IOException("the source gives no address for this tile");
		}
		final Path file = cacheFile(job.key.source(), job.key.key());
		if (file != null && Files.isRegularFile(file)) {
			final boolean fresh = Files.getLastModifiedTime(file).toMillis() > System.currentTimeMillis();
			if (fresh || this.offline) {
				// the mtime of the file is its expiry; offline, an old tile is better than none
				if (Files.size(file) == 0) {
					finish(job, Status.EMPTY, null);
					return;
				}
				final BufferedImage image = ImageIO.read(file.toFile());
				if (image != null) {
					finish(job, Status.LOADED, image);
					return;
				}
			}
		}
		if (this.offline) {
			finish(job, Status.MISSING, null);
			return;
		}
		synchronized (this.lock) {
			if (this.closed || job.cancelled) {
				return;
			}
			this.hosts.computeIfAbsent(job.host, name -> new Host()).queue.add(job);
		}
		pump(job.host);
	}

	/** Send what the host may take now. */
	private void pump(final String hostName) {
		while (true) {
			final Job job;
			synchronized (this.lock) {
				final Host host = this.hosts.get(hostName);
				if (this.closed || host == null || host.queue.isEmpty() || !acquire(hostName)) {
					return;
				}
				job = host.queue.poll();
				host.inFlight++;
				job.inFlight = true;
				this.sentCount++;
				this.maxInFlightSeen = Math.max(this.maxInFlightSeen, host.inFlight);
			}
			final HttpRequest request = HttpRequest.newBuilder(job.uri).timeout(Duration.ofSeconds(20)).header("User-Agent", this.userAgent)
					.header("Accept", "image/png,image/jpeg,image/*;q=0.8").GET().build();
			final CompletableFuture<HttpResponse<byte[]>> future;
			try {
				future = client().sendAsync(request, HttpResponse.BodyHandlers.ofByteArray());
			} catch (final RuntimeException error) {
				done(job, null, error);
				continue;
			}
			synchronized (this.lock) {
				job.future = future;
				if (job.cancelled) {
					future.cancel(true);
				}
			}
			future.whenComplete((response, error) -> done(job, response, error));
		}
	}

	private void done(final Job job, final HttpResponse<byte[]> response, final Throwable error) {
		release(job.host);
		synchronized (this.lock) {
			final Host host = this.hosts.get(job.host);
			if (host != null) {
				host.inFlight = Math.max(0, host.inFlight - 1);
			}
			job.future = null;
			job.inFlight = false;
		}
		try {
			if (!alive(job) || error instanceof CancellationException
					|| error instanceof CompletionException && error.getCause() instanceof CancellationException) {
				return;
			}
			if (error == null && response.statusCode() == 200) {
				final BufferedImage image = ImageIO.read(new ByteArrayInputStream(response.body()));
				if (image != null) {
					store(job, response.body(), ttl(response));
					finish(job, Status.LOADED, image);
					return;
				}
			} else if (error == null && (response.statusCode() == 404 || response.statusCode() == 410)) {
				store(job, new byte[0], ttl(response));
				finish(job, Status.EMPTY, null);
				return;
			}
			retry(job, error != null ? error.toString() : "HTTP " + response.statusCode());
		} catch (final Throwable failure) {
			retry(job, failure.toString());
		} finally {
			pumpEverywhere(job.host);
		}
	}

	private void retry(final Job job, final String why) {
		final long[] delays = this.retryDelays;
		if (job.attempt >= delays.length) {
			LOGGER.warn("tile {} of {}: {} (given up)", job.key.key(), job.key.source().getId(), why);
			final BufferedImage stale = staleCopy(job);
			if (stale != null) {
				finish(job, Status.LOADED, stale, true);
			} else {
				finish(job, Status.FAILED, null);
			}
			return;
		}
		final long delay = delays[job.attempt];
		job.attempt++;
		synchronized (this.lock) {
			if (this.closed || job.cancelled) {
				return;
			}
			scheduler().schedule(() -> {
				synchronized (this.lock) {
					if (this.closed || job.cancelled) {
						return;
					}
					this.hosts.computeIfAbsent(job.host, name -> new Host()).queue.add(job);
				}
				pump(job.host);
			}, delay, TimeUnit.MILLISECONDS);
		}
	}

	/** @return the expired copy of the tile on the disk, null when there is none (or an empty one: a cached 404) */
	private BufferedImage staleCopy(final Job job) {
		final Path file = cacheFile(job.key.source(), job.key.key());
		try {
			if (file != null && Files.isRegularFile(file) && Files.size(file) > 0) {
				return ImageIO.read(file.toFile());
			}
		} catch (final IOException | RuntimeException error) {
			LOGGER.debug("tile cache {}: {}", file, error.toString());
		}
		return null;
	}

	private static Duration ttl(final HttpResponse<byte[]> response) {
		return ttl(response.headers().firstValue("Cache-Control").orElse(""));
	}

	/**
	 * @param cacheControl the header Cache-Control of the answer ("" when none)
	 * @return how long the tile stays in the disk cache: max-age (1 minute to {@link #MAX_TTL}), else
	 * {@link #DEFAULT_TTL}; null when the server says no-store
	 */
	static Duration ttl(final String cacheControl) {
		final String control = cacheControl.toLowerCase(Locale.ROOT);
		if (control.contains("no-store")) {
			return null;
		}
		final Matcher matcher = MAX_AGE.matcher(control);
		if (matcher.find()) {
			try {
				return Duration.ofSeconds(Math.min(MAX_TTL.toSeconds(), Math.max(60L, Long.parseLong(matcher.group(1)))));
			} catch (final NumberFormatException tooLong) {
				return MAX_TTL;
			}
		}
		return DEFAULT_TTL;
	}

	/**
	 * Write a tile in the disk cache, its expiry as the time of the file. With no ttl (no-store) nothing is written, and an
	 * old copy is deleted.
	 */
	private void store(final Job job, final byte[] bytes, final Duration ttl) {
		final Path file = cacheFile(job.key.source(), job.key.key());
		if (file == null) {
			return;
		}
		Path temp = null;
		try {
			if (ttl == null) {
				Files.deleteIfExists(file);
				return;
			}
			Files.createDirectories(file.getParent());
			temp = Files.createTempFile(file.getParent(), "tile", ".part");
			Files.write(temp, bytes);
			Files.setLastModifiedTime(temp, FileTime.fromMillis(System.currentTimeMillis() + ttl.toMillis()));
			Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			temp = null;
		} catch (final IOException | RuntimeException error) {
			LOGGER.debug("tile cache {}: {}", file, error.toString());
		} finally {
			if (temp != null) {
				try {
					Files.deleteIfExists(temp);
				} catch (final IOException ignored) {
					// a .part left behind is only a few bytes; the next write of the tile goes on
				}
			}
		}
	}

	private void finish(final Job job, final Result result) {
		finish(job, result.status(), result.image());
	}

	private void finish(final Job job, final Status status, final BufferedImage image) {
		finish(job, status, image, false);
	}

	private void finish(final Job job, final Status status, final BufferedImage image, final boolean stale) {
		synchronized (this.lock) {
			if (this.closed || job.cancelled) {
				return;
			}
		}
		final Result result = new Result(job.key.source(), job.key.key(), status, image, stale);
		// the job stays asked until the listener has the tile: removed sooner, the map would ask it again meanwhile
		this.delivery.execute(() -> {
			synchronized (this.lock) {
				if (this.closed || job.cancelled) {
					return;
				}
				this.jobs.remove(job.key);
			}
			this.listener.accept(result);
		});
	}

	/** @return the keys of a set of tiles of a source, for {@link #retainOnly(Set)} */
	static Set<JobKey> keysOf(final TileSource source, final Iterable<TileKey> keys) {
		final Set<JobKey> out = new HashSet<>();
		for (final TileKey key : keys) {
			out.add(new JobKey(source, key));
		}
		return out;
	}
}
