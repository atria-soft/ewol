package org.atriasoft.ewol.widget.qr;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Encodes a text or bytes into a QR code (Model 2 of ISO/IEC 18004, versions 1 to 40), written from the standard: one
 * segment in the narrowest mode that holds the whole text (numeric, alphanumeric, else the UTF-8 bytes without an ECI
 * header), Reed-Solomon over GF(256), the blocks and their interleaving, the function patterns, the format and version
 * information, and the mask of lowest penalty. Pure Java, no ewol type.
 *
 * <pre>
 * QrMatrix code = QrEncoder.encode("https://example.org", QrErrorCorrection.MEDIUM);
 * QrMatrix fixed = QrEncoder.create().errorCorrection(QrErrorCorrection.HIGH).minVersion(5).mask(3).encode("HELLO");
 * </pre>
 *
 * Not written: the Kanji mode, ECI, mixed segments, structured append, Micro QR, FNC1.
 */
public final class QrEncoder {
	/** The smallest version. */
	public static final int MIN_VERSION = 1;
	/** The largest version. */
	public static final int MAX_VERSION = 40;

	/** The weights of the four penalty rules (ISO/IEC 18004, 7.8.3, Table 11). */
	static final int PENALTY_N1 = 3;
	static final int PENALTY_N2 = 3;
	static final int PENALTY_N3 = 40;
	static final int PENALTY_N4 = 10;

	/** The 45 characters of the alphanumeric mode, in the order of their values (Table 5). */
	static final String ALPHANUMERIC_SET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ $%*+-./:";

	/** The generator polynomial of the format information, x^10 + x^8 + x^5 + x^4 + x^2 + x + 1 (Annex C). */
	private static final int FORMAT_GENERATOR = 0x537;
	/** The mask applied to the format information, so that it is never all light (Annex C). */
	private static final int FORMAT_MASK = 0x5412;
	/** The generator polynomial of the version information, x^12 + x^11 + x^10 + x^9 + x^8 + x^5 + x^2 + 1 (Annex D). */
	private static final int VERSION_GENERATOR = 0x1F25;
	/** The primitive polynomial of GF(256), x^8 + x^4 + x^3 + x^2 + 1. */
	private static final int FIELD_POLYNOMIAL = 0x11D;

	/**
	 * Table 9 of the standard, one row per level (L, M, Q, H) and one column per version (index 0 unused): the error
	 * correction code words of each block.
	 */
	private static final int[][] EC_CODEWORDS_PER_BLOCK = {
			{ 0, 7, 10, 15, 20, 26, 18, 20, 24, 30, 18, 20, 24, 26, 30, 22, 24, 28, 30, 28, 28, 28, 28, 30, 30, 26, 28, 30, 30, 30, 30, 30, 30,
					30, 30, 30, 30, 30, 30, 30, 30 },
			{ 0, 10, 16, 26, 18, 24, 16, 18, 22, 22, 26, 30, 22, 22, 24, 24, 28, 28, 26, 26, 26, 26, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28,
					28, 28, 28, 28, 28, 28, 28, 28 },
			{ 0, 13, 22, 18, 26, 18, 24, 18, 22, 20, 24, 28, 26, 24, 20, 30, 24, 28, 28, 26, 30, 28, 30, 30, 30, 30, 28, 30, 30, 30, 30, 30, 30,
					30, 30, 30, 30, 30, 30, 30, 30 },
			{ 0, 17, 28, 22, 16, 22, 28, 26, 26, 24, 28, 24, 28, 22, 24, 24, 30, 28, 28, 26, 28, 30, 24, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30,
					30, 30, 30, 30, 30, 30, 30, 30 } };

	/**
	 * Table 9 of the standard: the number of blocks (both groups together) for each level and version. The two groups
	 * follow: the blocks share the code words as evenly as they can, the longer ones (one more data code word) last.
	 */
	private static final int[][] BLOCKS = {
			{ 0, 1, 1, 1, 1, 1, 2, 2, 2, 2, 4, 4, 4, 4, 4, 6, 6, 6, 6, 7, 8, 8, 9, 9, 10, 12, 12, 12, 13, 14, 15, 16, 17, 18, 19, 19, 20, 21,
					22, 24, 25 },
			{ 0, 1, 1, 1, 2, 2, 4, 4, 4, 5, 5, 5, 8, 9, 9, 10, 10, 11, 13, 14, 16, 17, 17, 18, 20, 21, 23, 25, 26, 28, 29, 31, 33, 35, 37, 38,
					40, 43, 45, 47, 49 },
			{ 0, 1, 1, 2, 2, 4, 4, 6, 6, 8, 8, 8, 10, 12, 16, 12, 17, 16, 18, 21, 20, 23, 23, 25, 27, 29, 34, 34, 35, 38, 40, 43, 45, 48, 51,
					53, 56, 59, 62, 65, 68 },
			{ 0, 1, 1, 2, 4, 4, 4, 5, 6, 8, 8, 11, 11, 16, 16, 18, 16, 19, 21, 25, 25, 25, 34, 30, 32, 35, 37, 40, 42, 45, 48, 51, 54, 57, 60,
					63, 66, 70, 74, 77, 81 } };

	/** exp and log of GF(256), the generator alpha = 2. */
	private static final int[] EXP = new int[512];
	private static final int[] LOG = new int[256];
	/** The code words of each version (data and error correction), counted from the modules left by the patterns. */
	private static final int[] TOTAL_CODEWORDS = new int[MAX_VERSION + 1];

	static {
		int value = 1;
		for (int i = 0; i < 255; i++) {
			EXP[i] = value;
			LOG[value] = i;
			value <<= 1;
			if (value >= 0x100) {
				value ^= FIELD_POLYNOMIAL;
			}
		}
		for (int i = 255; i < EXP.length; i++) {
			EXP[i] = EXP[i - 255];
		}
		for (int version = MIN_VERSION; version <= MAX_VERSION; version++) {
			final Grid grid = new Grid(version);
			grid.drawFunctionPatterns();
			int free = 0;
			for (final boolean function : grid.function) {
				if (!function) {
					free++;
				}
			}
			TOTAL_CODEWORDS[version] = free / 8;
		}
	}

	private QrErrorCorrection errorCorrection = QrErrorCorrection.MEDIUM;
	private int minVersion = MIN_VERSION;
	private int maxVersion = MAX_VERSION;
	private int mask = -1;
	private boolean boostErrorCorrection = true;

	private QrEncoder() {}

	/**
	 * An encoder to set: level MEDIUM, versions 1 to 40, the mask by penalty, the boost on.
	 * @return a new encoder
	 */
	public static QrEncoder create() {
		return new QrEncoder();
	}

	/**
	 * Encodes a text in the smallest version that holds it, with the mask of lowest penalty, the level raised while the
	 * data still fits that version.
	 * @param text the text (UTF-8 in byte mode when it is not only digits or alphanumerics); empty is valid
	 * @param level the error correction level asked, at least
	 * @return the code
	 * @throws QrDataTooLongException when the text does not fit version 40 at that level
	 */
	public static QrMatrix encode(final String text, final QrErrorCorrection level) {
		return create().errorCorrection(level).encode(text);
	}

	/**
	 * @param level the error correction level asked (MEDIUM by default); the boost may raise it
	 * @return this encoder
	 */
	public QrEncoder errorCorrection(final QrErrorCorrection level) {
		this.errorCorrection = Objects.requireNonNull(level, "level");
		return this;
	}

	/**
	 * @param version the smallest version allowed, 1 to 40 (1 by default)
	 * @return this encoder
	 */
	public QrEncoder minVersion(final int version) {
		checkVersion(version);
		this.minVersion = version;
		return this;
	}

	/**
	 * @param version the largest version allowed, 1 to 40 (40 by default)
	 * @return this encoder
	 */
	public QrEncoder maxVersion(final int version) {
		checkVersion(version);
		this.maxVersion = version;
		return this;
	}

	/**
	 * @param mask the mask to apply, 0 to 7, or -1 for the mask of lowest penalty (the default)
	 * @return this encoder
	 */
	public QrEncoder mask(final int mask) {
		if (mask < -1 || mask > 7) {
			throw new IllegalArgumentException("mask must be -1 to 7: " + mask);
		}
		this.mask = mask;
		return this;
	}

	/**
	 * @param boost true (the default) to raise the level while the data still fits the version chosen
	 * @return this encoder
	 */
	public QrEncoder boostErrorCorrection(final boolean boost) {
		this.boostErrorCorrection = boost;
		return this;
	}

	/**
	 * Encodes a text: one segment in the narrowest mode that holds it (only digits: numeric; only the 45 characters of
	 * the alphanumeric set: alphanumeric; else byte, the UTF-8 of the text without an ECI header).
	 * @param text the text; empty is valid (no segment at all)
	 * @return the code
	 * @throws QrDataTooLongException when the text does not fit the largest version allowed at the level asked
	 */
	public QrMatrix encode(final String text) {
		Objects.requireNonNull(text, "text");
		return encodeSegment(Segment.of(text));
	}

	/**
	 * Encodes raw bytes in one byte segment.
	 * @param data the bytes
	 * @return the code
	 * @throws QrDataTooLongException when the bytes do not fit the largest version allowed at the level asked
	 */
	public QrMatrix encode(final byte[] data) {
		Objects.requireNonNull(data, "data");
		return encodeSegment(Segment.bytes(data));
	}

	private QrMatrix encodeSegment(final Segment segment) {
		if (this.minVersion > this.maxVersion) {
			throw new IllegalArgumentException("minVersion " + this.minVersion + " is above maxVersion " + this.maxVersion);
		}
		int version = -1;
		int usedBits = -1;
		for (int v = this.minVersion; v <= this.maxVersion; v++) {
			final int bits = segment.totalBits(v);
			if (bits <= dataCodewords(v, this.errorCorrection) * 8) {
				version = v;
				usedBits = bits;
				break;
			}
		}
		if (version < 0) {
			throw new QrDataTooLongException(segment.sizeBits(this.maxVersion), dataCodewords(this.maxVersion, this.errorCorrection) * 8);
		}
		QrErrorCorrection level = this.errorCorrection;
		if (this.boostErrorCorrection) {
			for (final QrErrorCorrection higher : QrErrorCorrection.values()) {
				if (higher.ordinal() > level.ordinal() && usedBits <= dataCodewords(version, higher) * 8) {
					level = higher;
				}
			}
		}
		final int[] codewords = codewords(segment, version, level);
		final Grid grid = new Grid(version);
		grid.drawFunctionPatterns();
		grid.placeCodewords(codewords);
		int chosen = this.mask;
		if (chosen < 0) {
			int best = Integer.MAX_VALUE;
			for (int m = 0; m < 8; m++) {
				final boolean[] masked = grid.masked(m, level);
				final int penalty = penalty(masked, grid.size);
				// On a tie the lowest mask stays.
				if (penalty < best) {
					best = penalty;
					chosen = m;
				}
			}
		}
		return new QrMatrix(version, level, chosen, grid.masked(chosen, level));
	}

	private static void checkVersion(final int version) {
		if (version < MIN_VERSION || version > MAX_VERSION) {
			throw new IllegalArgumentException("version must be 1 to 40: " + version);
		}
	}

	/**
	 * @param version 1 to 40
	 * @return the code words of the version, data and error correction (26 for version 1, 3706 for version 40)
	 */
	static int totalCodewords(final int version) {
		return TOTAL_CODEWORDS[version];
	}

	/**
	 * @param version 1 to 40
	 * @param level the level
	 * @return the data code words of the version at that level
	 */
	static int dataCodewords(final int version, final QrErrorCorrection level) {
		return TOTAL_CODEWORDS[version] - EC_CODEWORDS_PER_BLOCK[level.ordinal()][version] * BLOCKS[level.ordinal()][version];
	}

	/** The error correction code words of each block, for the tests. */
	static int ecCodewordsPerBlock(final int version, final QrErrorCorrection level) {
		return EC_CODEWORDS_PER_BLOCK[level.ordinal()][version];
	}

	/** The number of blocks, for the tests. */
	static int blockCount(final int version, final QrErrorCorrection level) {
		return BLOCKS[level.ordinal()][version];
	}

	/**
	 * The final sequence of code words of a text (data then error correction, the blocks interleaved), for the tests.
	 * @param text the text
	 * @param version the version
	 * @param level the level (no boost)
	 * @return the code words, each 0 to 255
	 */
	static int[] codewords(final String text, final int version, final QrErrorCorrection level) {
		return codewords(Segment.of(text), version, level);
	}

	/**
	 * The data code words of a segment in a version at a level: mode, count, data, terminator, padding to a byte, then
	 * the pad code words 11101100 and 00010001 in turn (7.4.10).
	 */
	static int[] dataCodewordsOf(final Segment segment, final int version, final QrErrorCorrection level) {
		final int capacity = dataCodewords(version, level) * 8;
		final BitWriter bits = new BitWriter();
		segment.writeTo(bits, version);
		if (bits.length() > capacity) {
			throw new QrDataTooLongException(bits.length(), capacity);
		}
		bits.append(0, Math.min(4, capacity - bits.length()));
		bits.append(0, (8 - bits.length() % 8) % 8);
		for (int pad = 0xEC; bits.length() < capacity; pad ^= 0xEC ^ 0x11) {
			bits.append(pad, 8);
		}
		return bits.toBytes();
	}

	private static int[] codewords(final Segment segment, final int version, final QrErrorCorrection level) {
		final int[] data = dataCodewordsOf(segment, version, level);
		final int blocks = BLOCKS[level.ordinal()][version];
		final int ecPerBlock = EC_CODEWORDS_PER_BLOCK[level.ordinal()][version];
		final int total = TOTAL_CODEWORDS[version];
		// The short blocks first, then the long ones with one more data code word (Table 9: two groups).
		final int longBlocks = total % blocks;
		final int shortBlocks = blocks - longBlocks;
		final int shortData = total / blocks - ecPerBlock;
		final int[] generator = generator(ecPerBlock);
		final int[][] dataBlocks = new int[blocks][];
		final int[][] ecBlocks = new int[blocks][];
		int offset = 0;
		for (int b = 0; b < blocks; b++) {
			final int length = shortData + (b < shortBlocks ? 0 : 1);
			dataBlocks[b] = Arrays.copyOfRange(data, offset, offset + length);
			ecBlocks[b] = remainder(dataBlocks[b], generator);
			offset += length;
		}
		final int[] out = new int[total];
		int index = 0;
		for (int column = 0; column <= shortData; column++) {
			for (int b = 0; b < blocks; b++) {
				if (column < dataBlocks[b].length) {
					out[index++] = dataBlocks[b][column];
				}
			}
		}
		for (int column = 0; column < ecPerBlock; column++) {
			for (int b = 0; b < blocks; b++) {
				out[index++] = ecBlocks[b][column];
			}
		}
		return out;
	}

	private static int multiply(final int a, final int b) {
		if (a == 0 || b == 0) {
			return 0;
		}
		return EXP[LOG[a] + LOG[b]];
	}

	/**
	 * The generator polynomial of degree n, (x - a^0)(x - a^1)...(x - a^(n-1)), its coefficients from the highest
	 * power (always 1) down.
	 */
	static int[] generator(final int degree) {
		int[] poly = { 1 };
		for (int i = 0; i < degree; i++) {
			final int root = EXP[i];
			final int[] next = new int[poly.length + 1];
			for (int j = 0; j < poly.length; j++) {
				next[j] ^= poly[j];
				next[j + 1] ^= multiply(poly[j], root);
			}
			poly = next;
		}
		return poly;
	}

	/** The remainder of data × x^n divided by the generator: the n error correction code words of a block. */
	static int[] remainder(final int[] data, final int[] generator) {
		final int degree = generator.length - 1;
		final int[] rest = new int[degree];
		for (final int value : data) {
			final int factor = value ^ rest[0];
			System.arraycopy(rest, 1, rest, 0, degree - 1);
			rest[degree - 1] = 0;
			for (int j = 0; j < degree; j++) {
				rest[j] ^= multiply(generator[j + 1], factor);
			}
		}
		return rest;
	}

	/**
	 * A BCH code: the data followed by the remainder of data × x^degree divided by the generator.
	 */
	private static int bch(final int data, final int generator, final int degree) {
		int rest = data << degree;
		for (int bit = 31 - Integer.numberOfLeadingZeros(rest); bit >= degree; bit--) {
			if ((rest >>> bit & 1) != 0) {
				rest ^= generator << bit - degree;
			}
		}
		return data << degree | rest;
	}

	/**
	 * @param level the level
	 * @param mask 0 to 7
	 * @return the 15 bits of the format information: BCH (15,5) of the level and the mask, xor 101010000010010
	 */
	static int formatBits(final QrErrorCorrection level, final int mask) {
		return bch(level.getFormatBits() << 3 | mask, FORMAT_GENERATOR, 10) ^ FORMAT_MASK;
	}

	/**
	 * @param version 7 to 40
	 * @return the 18 bits of the version information: BCH (18,6) of the version
	 */
	static int versionBits(final int version) {
		return bch(version, VERSION_GENERATOR, 12);
	}

	/** Whether the mask inverts the module at column x, row y (Table 10: i is the row, j the column). */
	static boolean maskInverts(final int mask, final int x, final int y) {
		return switch (mask) {
			case 0 -> (y + x) % 2 == 0;
			case 1 -> y % 2 == 0;
			case 2 -> x % 3 == 0;
			case 3 -> (y + x) % 3 == 0;
			case 4 -> (y / 2 + x / 3) % 2 == 0;
			case 5 -> y * x % 2 + y * x % 3 == 0;
			case 6 -> (y * x % 2 + y * x % 3) % 2 == 0;
			case 7 -> ((y + x) % 2 + y * x % 3) % 2 == 0;
			default -> throw new IllegalArgumentException("mask " + mask);
		};
	}

	/**
	 * The centres of the alignment patterns on each axis (Annex E): 6, then evenly spaced up to size - 7, the step even
	 * and rounded up, except version 32 (step 26, as Table E.1 gives it).
	 */
	static int[] alignmentPositions(final int version) {
		if (version == 1) {
			return new int[0];
		}
		final int count = version / 7 + 2;
		final int size = 17 + 4 * version;
		final int last = size - 7;
		int step;
		if (version == 32) {
			step = 26;
		} else {
			step = (last - 6 + count - 2) / (count - 1);
			step += step % 2;
		}
		final int[] out = new int[count];
		out[0] = 6;
		for (int i = count - 1; i >= 1; i--) {
			out[i] = last - (count - 1 - i) * step;
		}
		return out;
	}

	/**
	 * The penalty of a masked code (7.8.3): N1 runs of 5 or more modules of one colour in a row or a column, N2 blocks of
	 * 2 × 2 modules of one colour, N3 the pattern 1:1:3:1:1 beside 4 light modules, N4 the share of dark modules away
	 * from half.
	 * <p>
	 * N3 is read as Nayuki's qrcodegen reads it (the standard is short there): the outside of the code counts as light
	 * (the quiet zone), the pattern may be scaled (n:n:3n:n:n, with 4n light on one side and n on the other), and a
	 * pattern with 4n light on both sides counts twice. N2 counts every 2 × 2 block, overlapping ones included.
	 */
	static int penalty(final boolean[] modules, final int size) {
		int total = 0;
		final int[] runs = new int[size + 2];
		for (int line = 0; line < size; line++) {
			for (int pass = 0; pass < 2; pass++) {
				// Runs of the line, the first and the last light ones widened by the size (the light outside).
				int count = 0;
				runs[0] = 0;
				boolean colour = false;
				for (int i = 0; i < size; i++) {
					final boolean dark = pass == 0 ? modules[line * size + i] : modules[i * size + line];
					if (dark != colour) {
						count++;
						runs[count] = 0;
						colour = dark;
					}
					runs[count]++;
				}
				for (int r = 0; r <= count; r++) {
					if (runs[r] >= 5) {
						total += PENALTY_N1 + runs[r] - 5;
					}
				}
				if (colour) {
					count++;
					runs[count] = 0;
				}
				runs[0] += size;
				runs[count] += size;
				// runs[0], [2], ... are light, runs[1], [3], ... dark.
				for (int r = 1; r + 5 <= count; r += 2) {
					final int n = runs[r];
					if (runs[r + 1] == n && runs[r + 2] == 3 * n && runs[r + 3] == n && runs[r + 4] == n) {
						final int before = runs[r - 1];
						final int after = runs[r + 5];
						if (before >= 4 * n && after >= n) {
							total += PENALTY_N3;
						}
						if (after >= 4 * n && before >= n) {
							total += PENALTY_N3;
						}
					}
				}
			}
		}
		for (int y = 0; y + 1 < size; y++) {
			for (int x = 0; x + 1 < size; x++) {
				final boolean colour = modules[y * size + x];
				if (modules[y * size + x + 1] == colour && modules[(y + 1) * size + x] == colour && modules[(y + 1) * size + x + 1] == colour) {
					total += PENALTY_N2;
				}
			}
		}
		int dark = 0;
		for (final boolean module : modules) {
			if (module) {
				dark++;
			}
		}
		// 10 points for each full step of 5 % away from 50 %: k = ceil(|dark / all × 20 - 10|) - 1.
		final long all = (long) size * size;
		final long deviation = Math.abs(dark * 20L - all * 10L);
		final int steps = (int) ((deviation + all - 1) / all) - 1;
		total += Math.max(0, steps) * PENALTY_N4;
		return total;
	}

	/** The modes of a segment (Table 2) and the bits of their character count (Table 3). */
	enum Mode {
		NONE(0, 0, 0, 0),
		NUMERIC(0b0001, 10, 12, 14),
		ALPHANUMERIC(0b0010, 9, 11, 13),
		BYTE(0b0100, 8, 16, 16);

		final int indicator;
		private final int[] countBits;

		Mode(final int indicator, final int small, final int medium, final int large) {
			this.indicator = indicator;
			this.countBits = new int[] { small, medium, large };
		}

		int countBits(final int version) {
			return this.countBits[version <= 9 ? 0 : version <= 26 ? 1 : 2];
		}
	}

	/** One segment: its mode, its count of characters (or bytes) and its data bits. */
	static final class Segment {
		final Mode mode;
		final int count;
		final BitWriter data;

		private Segment(final Mode mode, final int count, final BitWriter data) {
			this.mode = mode;
			this.count = count;
			this.data = data;
		}

		/** The narrowest mode that holds the whole text; the empty text gives no segment (mode NONE). */
		static Segment of(final String text) {
			if (text.isEmpty()) {
				return new Segment(Mode.NONE, 0, new BitWriter());
			}
			boolean numeric = true;
			boolean alphanumeric = true;
			for (int i = 0; i < text.length(); i++) {
				final char c = text.charAt(i);
				if (c < '0' || c > '9') {
					numeric = false;
				}
				if (ALPHANUMERIC_SET.indexOf(c) < 0) {
					alphanumeric = false;
				}
			}
			if (numeric) {
				final BitWriter bits = new BitWriter();
				for (int i = 0; i < text.length(); i += 3) {
					final int end = Math.min(i + 3, text.length());
					// 3 digits in 10 bits, 2 in 7, 1 in 4.
					bits.append(Integer.parseInt(text.substring(i, end)), (end - i) * 3 + 1);
				}
				return new Segment(Mode.NUMERIC, text.length(), bits);
			}
			if (alphanumeric) {
				final BitWriter bits = new BitWriter();
				int i = 0;
				for (; i + 1 < text.length(); i += 2) {
					bits.append(ALPHANUMERIC_SET.indexOf(text.charAt(i)) * 45 + ALPHANUMERIC_SET.indexOf(text.charAt(i + 1)), 11);
				}
				if (i < text.length()) {
					bits.append(ALPHANUMERIC_SET.indexOf(text.charAt(i)), 6);
				}
				return new Segment(Mode.ALPHANUMERIC, text.length(), bits);
			}
			return bytes(text.getBytes(StandardCharsets.UTF_8));
		}

		static Segment bytes(final byte[] data) {
			final BitWriter bits = new BitWriter();
			for (final byte value : data) {
				bits.append(value & 0xFF, 8);
			}
			return new Segment(Mode.BYTE, data.length, bits);
		}

		/** The bits of the segment in a version: mode, count and data; past any capacity when the count overflows. */
		int totalBits(final int version) {
			if (this.mode == Mode.NONE) {
				return 0;
			}
			final int countBits = this.mode.countBits(version);
			if (this.count >= 1 << countBits) {
				return Integer.MAX_VALUE / 2;
			}
			return 4 + countBits + this.data.length();
		}

		/** The real size in bits in a version, whether or not the count fits its field. */
		int sizeBits(final int version) {
			if (this.mode == Mode.NONE) {
				return 0;
			}
			return 4 + this.mode.countBits(version) + this.data.length();
		}

		void writeTo(final BitWriter out, final int version) {
			if (this.mode == Mode.NONE) {
				return;
			}
			out.append(this.mode.indicator, 4);
			out.append(this.count, this.mode.countBits(version));
			out.append(this.data);
		}
	}

	/** A growing sequence of bits, the most significant first. */
	static final class BitWriter {
		private final List<Boolean> bits = new ArrayList<>();

		void append(final int value, final int length) {
			for (int i = length - 1; i >= 0; i--) {
				this.bits.add((value >>> i & 1) != 0);
			}
		}

		void append(final BitWriter other) {
			this.bits.addAll(other.bits);
		}

		int length() {
			return this.bits.size();
		}

		int[] toBytes() {
			final int[] out = new int[this.bits.size() / 8];
			for (int i = 0; i < out.length * 8; i++) {
				if (this.bits.get(i)) {
					out[i / 8] |= 0x80 >>> i % 8;
				}
			}
			return out;
		}
	}

	/** The modules of a code being made, and which of them belong to the function patterns. */
	private static final class Grid {
		final int version;
		final int size;
		final boolean[] dark;
		final boolean[] function;

		Grid(final int version) {
			this.version = version;
			this.size = 17 + 4 * version;
			this.dark = new boolean[this.size * this.size];
			this.function = new boolean[this.size * this.size];
		}

		private void set(final int x, final int y, final boolean value) {
			this.dark[y * this.size + x] = value;
			this.function[y * this.size + x] = true;
		}

		/** The finder, separator, timing and alignment patterns, the areas of the format and version information. */
		void drawFunctionPatterns() {
			for (int i = 0; i < this.size; i++) {
				set(6, i, i % 2 == 0);
				set(i, 6, i % 2 == 0);
			}
			drawFinder(3, 3);
			drawFinder(this.size - 4, 3);
			drawFinder(3, this.size - 4);
			final int[] positions = alignmentPositions(this.version);
			for (int i = 0; i < positions.length; i++) {
				for (int j = 0; j < positions.length; j++) {
					final boolean onFinder = i == 0 && j == 0 || i == 0 && j == positions.length - 1 || i == positions.length - 1 && j == 0;
					if (!onFinder) {
						drawAlignment(positions[i], positions[j]);
					}
				}
			}
			drawFormat(0);
			if (this.version >= 7) {
				final int bits = versionBits(this.version);
				for (int i = 0; i < 18; i++) {
					final boolean bit = (bits >>> i & 1) != 0;
					final int a = this.size - 11 + i % 3;
					final int b = i / 3;
					set(a, b, bit);
					set(b, a, bit);
				}
			}
		}

		/** A finder pattern with its separator (the light ring around it), centred on (cx, cy). */
		private void drawFinder(final int cx, final int cy) {
			for (int dy = -4; dy <= 4; dy++) {
				for (int dx = -4; dx <= 4; dx++) {
					final int x = cx + dx;
					final int y = cy + dy;
					if (x >= 0 && y >= 0 && x < this.size && y < this.size) {
						final int ring = Math.max(Math.abs(dx), Math.abs(dy));
						set(x, y, ring != 2 && ring != 4);
					}
				}
			}
		}

		private void drawAlignment(final int cx, final int cy) {
			for (int dy = -2; dy <= 2; dy++) {
				for (int dx = -2; dx <= 2; dx++) {
					set(cx + dx, cy + dy, Math.max(Math.abs(dx), Math.abs(dy)) != 1);
				}
			}
		}

		/**
		 * The two copies of the format information (Figure 25), bit 0 the least significant: around the top left finder,
		 * bits 0 to 7 down the column 8 (skipping the timing row), bits 8 to 14 left along the row 8; the second copy,
		 * bits 0 to 7 along the row 8 from the right edge, bits 8 to 14 down the column 8 to the bottom; and the dark
		 * module above it.
		 */
		void drawFormat(final int bits) {
			for (int i = 0; i <= 5; i++) {
				set(8, i, bit(bits, i));
			}
			set(8, 7, bit(bits, 6));
			set(8, 8, bit(bits, 7));
			set(7, 8, bit(bits, 8));
			for (int i = 9; i < 15; i++) {
				set(14 - i, 8, bit(bits, i));
			}
			for (int i = 0; i < 8; i++) {
				set(this.size - 1 - i, 8, bit(bits, i));
			}
			for (int i = 8; i < 15; i++) {
				set(8, this.size - 15 + i, bit(bits, i));
			}
			set(8, this.size - 8, true);
		}

		private static boolean bit(final int value, final int index) {
			return (value >>> index & 1) != 0;
		}

		/**
		 * The code words placed in two module wide columns, from the bottom right corner, up then down in turn, right to
		 * left in each pair, skipping the column of the vertical timing pattern; the remainder bits stay light.
		 */
		void placeCodewords(final int[] codewords) {
			final int bitCount = codewords.length * 8;
			int index = 0;
			boolean upward = true;
			for (int right = this.size - 1; right >= 1; right -= 2) {
				if (right == 6) {
					right = 5;
				}
				for (int step = 0; step < this.size; step++) {
					final int y = upward ? this.size - 1 - step : step;
					for (int k = 0; k < 2; k++) {
						final int x = right - k;
						final int at = y * this.size + x;
						if (!this.function[at]) {
							if (index < bitCount) {
								this.dark[at] = (codewords[index / 8] >>> 7 - index % 8 & 1) != 0;
							}
							index++;
						}
					}
				}
				upward = !upward;
			}
		}

		/** A copy of the modules with a mask applied to the data and the format information of that mask drawn. */
		boolean[] masked(final int mask, final QrErrorCorrection level) {
			final boolean[] savedDark = this.dark.clone();
			drawFormat(formatBits(level, mask));
			final boolean[] out = this.dark.clone();
			System.arraycopy(savedDark, 0, this.dark, 0, savedDark.length);
			for (int y = 0; y < this.size; y++) {
				for (int x = 0; x < this.size; x++) {
					final int at = y * this.size + x;
					if (!this.function[at] && maskInverts(mask, x, y)) {
						out[at] = !out[at];
					}
				}
			}
			return out;
		}
	}
}
