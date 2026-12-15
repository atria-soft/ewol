package org.atriasoft.ewol.widget.qr;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * The encoder against golden matrices of an independent encoder (Nayuki's qrcodegen, through
 * {@code tools/qr-golden}, files in {@code src/testResources/qr}), compared bit for bit, and against the tables and the
 * worked example of the standard.
 */
class QrEncoderTest {
	/** The tables of the reference encoder, in the folder of the golden matrices (not one of them). */
	private static final String TABLES = "tables.txt";

	/** One golden file: what was asked, what the reference encoder made. */
	private record Golden(String name, String text, String mode, QrErrorCorrection askLevel, int minVersion, int maxVersion, int askMask,
			boolean boost, QrErrorCorrection level, int version, int mask, String rows) {}

	private static QrErrorCorrection level(final String letter) {
		return switch (letter) {
			case "L" -> QrErrorCorrection.LOW;
			case "M" -> QrErrorCorrection.MEDIUM;
			case "Q" -> QrErrorCorrection.QUARTILE;
			case "H" -> QrErrorCorrection.HIGH;
			default -> throw new IllegalArgumentException(letter);
		};
	}

	private static List<Golden> goldens() throws IOException, URISyntaxException {
		final URL url = QrEncoderTest.class.getClassLoader().getResource("qr");
		assertTrue(url != null, "the golden matrices are missing from the test resources");
		final List<Path> files = new ArrayList<>();
		try (Stream<Path> list = Files.list(Path.of(url.toURI()))) {
			list.filter(path -> path.getFileName().toString().endsWith(".txt") && !path.getFileName().toString().equals(TABLES))
					.sorted().forEach(files::add);
		}
		final List<Golden> out = new ArrayList<>();
		for (final Path file : files) {
			final String content = Files.readString(file, StandardCharsets.UTF_8);
			final int endOfHeader = content.indexOf('\n');
			final String header = content.substring(0, endOfHeader);
			final int textAt = header.indexOf(" text=");
			final Map<String, String> fields = new HashMap<>();
			for (final String field : header.substring(0, textAt).split(" ")) {
				final int equal = field.indexOf('=');
				fields.put(field.substring(0, equal), field.substring(equal + 1));
			}
			final String name = file.getFileName().toString().replace(".txt", "");
			out.add(new Golden(name, header.substring(textAt + 6), fields.get("mode"), level(fields.get("askLevel")),
					Integer.parseInt(fields.get("minVersion")), Integer.parseInt(fields.get("maxVersion")), Integer.parseInt(fields.get("askMask")),
					Boolean.parseBoolean(fields.get("boost")), level(fields.get("level")), Integer.parseInt(fields.get("version")),
					Integer.parseInt(fields.get("mask")), content.substring(endOfHeader + 1)));
		}
		return out;
	}

	private static QrMatrix encode(final Golden golden) {
		return QrEncoder.create().errorCorrection(golden.askLevel()).minVersion(golden.minVersion()).maxVersion(golden.maxVersion())
				.mask(golden.askMask()).boostErrorCorrection(golden.boost()).encode(golden.text());
	}

	@Test
	void everyGoldenMatrixIsMadeBitForBit() throws IOException, URISyntaxException {
		final List<Golden> goldens = goldens();
		assertTrue(goldens.size() >= 60, "golden files: " + goldens.size());
		final List<String> failures = new ArrayList<>();
		for (final Golden golden : goldens) {
			final QrMatrix matrix = encode(golden);
			final String made = golden.name() + ": " + matrix.getVersion() + "-" + matrix.getErrorCorrection().getLetter() + " mask " + matrix.getMask();
			final String expected = golden.name() + ": " + golden.version() + "-" + golden.level().getLetter() + " mask " + golden.mask();
			if (!made.equals(expected)) {
				failures.add(made + " (expected " + expected + ")");
			} else if (!matrix.toString().equals(golden.rows())) {
				failures.add(golden.name() + ": the modules differ");
			}
		}
		assertEquals(List.of(), failures);
	}

	@Test
	void theModeIsTheNarrowestThatHoldsTheText() throws IOException, URISyntaxException {
		for (final Golden golden : goldens()) {
			assertEquals(golden.mode(), QrEncoder.Segment.of(golden.text()).mode.name(), golden.name());
		}
		assertEquals(QrEncoder.Mode.NUMERIC, QrEncoder.Segment.of("0123").mode);
		assertEquals(QrEncoder.Mode.ALPHANUMERIC, QrEncoder.Segment.of("AB-12").mode);
		assertEquals(QrEncoder.Mode.BYTE, QrEncoder.Segment.of("ab").mode);
		assertEquals(QrEncoder.Mode.NONE, QrEncoder.Segment.of("").mode);
	}

	@Test
	void theMaskChosenByPenaltyAgreesWithTheReference() throws IOException, URISyntaxException {
		int compared = 0;
		for (final Golden golden : goldens()) {
			if (golden.askMask() < 0) {
				assertEquals(golden.mask(), encode(golden).getMask(), golden.name());
				compared++;
			}
		}
		assertTrue(compared >= 40, "cases with the mask by penalty: " + compared);
	}

	@Test
	void eachFixedMaskGivesTheReferenceMatrix() throws IOException, URISyntaxException {
		int masks = 0;
		for (final Golden golden : goldens()) {
			if (golden.askMask() >= 0) {
				assertEquals(golden.rows(), encode(golden).toString(), golden.name());
				masks |= 1 << golden.askMask();
			}
		}
		assertEquals(0xFF, masks, "each of the 8 masks has a case");
	}

	/** Annex I of the standard: "01234567" in 1-M. */
	@Test
	void theCodeWordsOfTheWorkedExample() {
		final int[] expected = { 0b00010000, 0b00100000, 0b00001100, 0b01010110, 0b01100001, 0b10000000, 0b11101100, 0b00010001, 0b11101100,
				0b00010001, 0b11101100, 0b00010001, 0b11101100, 0b00010001, 0b11101100, 0b00010001,
				// error correction
				0b10100101, 0b00100100, 0b11010100, 0b11000001, 0b11101101, 0b00110110, 0b11000111, 0b10000111, 0b00101100, 0b01010101 };
		assertArrayEquals(expected, QrEncoder.codewords("01234567", 1, QrErrorCorrection.MEDIUM));
	}

	/** Table C.1 of the standard: the 32 format words, after the mask 101010000010010. */
	@Test
	void theThirtyTwoFormatWords() {
		final String[][] table = {
				{ "111011111000100", "111001011110011", "111110110101010", "111100010011101", "110011000101111", "110001100011000", "110110001000001",
						"110100101110110" },
				{ "101010000010010", "101000100100101", "101111001111100", "101101101001011", "100010111111001", "100000011001110", "100111110010111",
						"100101010100000" },
				{ "011010101011111", "011000001101000", "011111100110001", "011101000000110", "010010010110100", "010000110000011", "010111011011010",
						"010101111101101" },
				{ "001011010001001", "001001110111110", "001110011100111", "001100111010000", "000011101100010", "000001001010101", "000110100001100",
						"000100000111011" } };
		final List<Integer> words = new ArrayList<>();
		for (final QrErrorCorrection level : QrErrorCorrection.values()) {
			for (int mask = 0; mask < 8; mask++) {
				final int word = QrEncoder.formatBits(level, mask);
				assertEquals(Integer.parseInt(table[level.ordinal()][mask], 2), word, level + " mask " + mask);
				words.add(word);
			}
		}
		// A BCH (15,5) code: any two words differ in 7 bits at least.
		for (int i = 0; i < words.size(); i++) {
			for (int j = i + 1; j < words.size(); j++) {
				assertTrue(Integer.bitCount(words.get(i) ^ words.get(j)) >= 7);
			}
		}
	}

	/** Table D.1 of the standard: the version words of the versions 7 to 40. */
	@Test
	void theVersionWords() {
		final int[] table = { 0x07C94, 0x085BC, 0x09A99, 0x0A4D3, 0x0BBF6, 0x0C762, 0x0D847, 0x0E60D, 0x0F928, 0x10B78, 0x1145D, 0x12A17, 0x13532,
				0x149A6, 0x15683, 0x168C9, 0x177EC, 0x18EC4, 0x191E1, 0x1AFAB, 0x1B08E, 0x1CC1A, 0x1D33F, 0x1ED75, 0x1F250, 0x209D5, 0x216F0, 0x228BA,
				0x2379F, 0x24B0B, 0x2542E, 0x26A64, 0x27541, 0x28C69 };
		for (int version = 7; version <= 40; version++) {
			assertEquals(table[version - 7], QrEncoder.versionBits(version), "version " + version);
			assertEquals(version, QrEncoder.versionBits(version) >>> 12);
		}
	}

	@Test
	void theCodeWordsOfEachVersion() {
		assertEquals(26, QrEncoder.totalCodewords(1));
		assertEquals(44, QrEncoder.totalCodewords(2));
		assertEquals(196, QrEncoder.totalCodewords(7));
		assertEquals(3706, QrEncoder.totalCodewords(40));
		assertEquals(19, QrEncoder.dataCodewords(1, QrErrorCorrection.LOW));
		assertEquals(16, QrEncoder.dataCodewords(1, QrErrorCorrection.MEDIUM));
		assertEquals(13, QrEncoder.dataCodewords(1, QrErrorCorrection.QUARTILE));
		assertEquals(9, QrEncoder.dataCodewords(1, QrErrorCorrection.HIGH));
		assertEquals(2956, QrEncoder.dataCodewords(40, QrErrorCorrection.LOW));
		assertEquals(2334, QrEncoder.dataCodewords(40, QrErrorCorrection.MEDIUM));
		assertEquals(1666, QrEncoder.dataCodewords(40, QrErrorCorrection.QUARTILE));
		assertEquals(1276, QrEncoder.dataCodewords(40, QrErrorCorrection.HIGH));
		assertArrayEquals(new int[] { 6, 22, 38 }, QrEncoder.alignmentPositions(7));
		assertArrayEquals(new int[] { 6, 34, 60, 86, 112, 138 }, QrEncoder.alignmentPositions(32));
		assertArrayEquals(new int[] { 6, 30, 58, 86, 114, 142, 170 }, QrEncoder.alignmentPositions(40));
	}

	/** 40-L holds 7089 digits, 4296 alphanumerics, 2953 bytes; one more throws. */
	@Test
	void theCapacitiesOfVersion40AtLevelL() {
		assertCapacity("7", 7089);
		assertCapacity("A", 4296);
		assertCapacity("a", 2953);
		final byte[] bytes = new byte[2953];
		assertEquals(40, QrEncoder.create().errorCorrection(QrErrorCorrection.LOW).encode(bytes).getVersion());
		assertThrows(QrDataTooLongException.class, () -> QrEncoder.create().errorCorrection(QrErrorCorrection.LOW).encode(new byte[2954]));
	}

	private static void assertCapacity(final String unit, final int count) {
		final QrMatrix full = QrEncoder.encode(unit.repeat(count), QrErrorCorrection.LOW);
		assertEquals(40, full.getVersion());
		assertEquals(QrErrorCorrection.LOW, full.getErrorCorrection());
		final QrDataTooLongException error = assertThrows(QrDataTooLongException.class, () -> QrEncoder.encode(unit.repeat(count + 1), QrErrorCorrection.LOW));
		assertEquals(2956 * 8, error.getBitsAvailable());
		assertTrue(error.getBitsNeeded() > error.getBitsAvailable());
		assertTrue(error.getMessage().contains(String.valueOf(error.getBitsNeeded())));
	}

	/** The code words of the 40 versions and the error correction tables, against the reference encoder's. */
	@Test
	void theTablesOfAllVersionsAreTheReferenceEncoders() throws IOException, URISyntaxException {
		final URL url = QrEncoderTest.class.getClassLoader().getResource("qr/" + TABLES);
		assertTrue(url != null, "the tables are missing from the test resources");
		final List<String> lines = Files.readAllLines(Path.of(url.toURI()), StandardCharsets.UTF_8);
		final QrErrorCorrection[] levels = QrErrorCorrection.values();
		int versions = 0;
		for (final String line : lines) {
			if (line.startsWith("#")) {
				continue;
			}
			final String[] fields = line.split(" ");
			assertEquals(14, fields.length, line);
			final int version = Integer.parseInt(fields[0]);
			assertEquals(Integer.parseInt(fields[1]), QrEncoder.totalCodewords(version), "total, version " + version);
			for (final QrErrorCorrection level : levels) {
				final int at = level.ordinal();
				final String where = "version " + version + ", " + level;
				assertEquals(Integer.parseInt(fields[2 + at]), QrEncoder.dataCodewords(version, level), "data, " + where);
				assertEquals(Integer.parseInt(fields[6 + at]), QrEncoder.ecCodewordsPerBlock(version, level), "ec per block, " + where);
				assertEquals(Integer.parseInt(fields[10 + at]), QrEncoder.blockCount(version, level), "blocks, " + where);
			}
			versions++;
		}
		assertEquals(40, versions);
	}

	@Test
	void aCountThatDoesNotFitItsFieldReportsTheRealSize() {
		// 300 characters in a byte segment: the 8 bit count of versions 1 to 9 holds 255, so a sentinel must not leak
		final QrDataTooLongException text = assertThrows(QrDataTooLongException.class,
				() -> QrEncoder.create().errorCorrection(QrErrorCorrection.MEDIUM).maxVersion(9).encode("a".repeat(300)));
		assertEquals(4 + 8 + 300 * 8, text.getBitsNeeded());
		assertEquals(QrEncoder.dataCodewords(9, QrErrorCorrection.MEDIUM) * 8, text.getBitsAvailable());
		// 65536 bytes: the 16 bit count of versions 10 to 40 holds 65535
		final QrDataTooLongException bytes = assertThrows(QrDataTooLongException.class,
				() -> QrEncoder.create().errorCorrection(QrErrorCorrection.LOW).encode(new byte[65536]));
		assertEquals(4 + 16 + 65536 * 8, bytes.getBitsNeeded());
		assertEquals(QrEncoder.dataCodewords(40, QrErrorCorrection.LOW) * 8, bytes.getBitsAvailable());
	}

	@Test
	void theTooLongErrorIsCheckedBeforeTheBoostAndAgainstMaxVersion() {
		// 17 digits fit 1-H, 18 do not; at level L, 41 digits fit version 1.
		assertEquals(1, QrEncoder.create().maxVersion(1).errorCorrection(QrErrorCorrection.HIGH).encode("12345678901234567").getVersion());
		final QrDataTooLongException error = assertThrows(QrDataTooLongException.class,
				() -> QrEncoder.create().maxVersion(1).errorCorrection(QrErrorCorrection.HIGH).encode("123456789012345678"));
		assertEquals(72, error.getBitsAvailable());
		assertEquals(4 + 10 + 60, error.getBitsNeeded());
		assertTrue(error instanceof IllegalArgumentException);
	}

	@Test
	void theBoostRaisesTheLevelWhileTheDataFitsTheVersion() {
		final QrMatrix boosted = QrEncoder.encode("01234567", QrErrorCorrection.LOW);
		assertEquals(1, boosted.getVersion());
		assertEquals(QrErrorCorrection.HIGH, boosted.getErrorCorrection());
		final QrMatrix plain = QrEncoder.create().errorCorrection(QrErrorCorrection.LOW).boostErrorCorrection(false).encode("01234567");
		assertEquals(QrErrorCorrection.LOW, plain.getErrorCorrection());
		// 20 digits: 1-M holds 34, 1-Q 27, 1-H 17: the boost stops at Q.
		assertEquals(QrErrorCorrection.QUARTILE, QrEncoder.encode("01234567890123456789", QrErrorCorrection.LOW).getErrorCorrection());
		// The version is chosen at the level asked, never raised by the boost.
		assertEquals(1, QrEncoder.encode("01234567890123456789", QrErrorCorrection.LOW).getVersion());
	}

	@Test
	void theVersionBoundsAndTheFixedMask() {
		final QrMatrix matrix = QrEncoder.create().minVersion(5).mask(3).encode("HELLO");
		assertEquals(5, matrix.getVersion());
		assertEquals(37, matrix.getSize());
		assertEquals(3, matrix.getMask());
		assertThrows(IllegalArgumentException.class, () -> QrEncoder.create().minVersion(0));
		assertThrows(IllegalArgumentException.class, () -> QrEncoder.create().maxVersion(41));
		assertThrows(IllegalArgumentException.class, () -> QrEncoder.create().mask(8));
		assertThrows(IllegalArgumentException.class, () -> QrEncoder.create().mask(-2));
		assertThrows(IllegalArgumentException.class, () -> QrEncoder.create().minVersion(10).maxVersion(9).encode("1"));
		assertThrows(NullPointerException.class, () -> QrEncoder.create().errorCorrection(null));
	}

	@Test
	void anEmptyTextIsVersion1AndANullTextThrows() {
		final QrMatrix empty = QrEncoder.encode("", QrErrorCorrection.MEDIUM);
		assertEquals(1, empty.getVersion());
		assertEquals(21, empty.getSize());
		assertThrows(NullPointerException.class, () -> QrEncoder.encode(null, QrErrorCorrection.MEDIUM));
		assertThrows(NullPointerException.class, () -> QrEncoder.create().encode((byte[]) null));
	}

	@Test
	void aTextAndItsUtf8BytesGiveTheSameCode() {
		final String text = "été ☃";
		assertEquals(QrEncoder.encode(text, QrErrorCorrection.QUARTILE),
				QrEncoder.create().errorCorrection(QrErrorCorrection.QUARTILE).encode(text.getBytes(StandardCharsets.UTF_8)));
	}

	@Test
	void theMatrixReadsItsModulesAndDrawsAnImage() {
		final QrMatrix matrix = QrEncoder.encode("HELLO", QrErrorCorrection.MEDIUM);
		// The top left finder: a dark corner, the light separator.
		assertTrue(matrix.isDark(0, 0));
		assertFalse(matrix.isDark(7, 0));
		assertFalse(matrix.isDark(-1, 0));
		assertFalse(matrix.isDark(0, matrix.getSize()));
		// The dark module.
		assertTrue(matrix.isDark(8, matrix.getSize() - 8));
		final BufferedImage image = matrix.toImage(3, 4, 0xFF000000, 0xFFFFFFFF);
		assertEquals((21 + 8) * 3, image.getWidth());
		assertEquals(image.getWidth(), image.getHeight());
		assertEquals(0xFFFFFFFF, image.getRGB(0, 0));
		assertEquals(0xFF000000, image.getRGB(12, 12));
		assertEquals(0xFF000000, image.getRGB(14, 14));
		assertEquals(0xFFFFFFFF, image.getRGB(12 + 3, 12 + 3));
		assertThrows(IllegalArgumentException.class, () -> matrix.toImage(0, 4, 0, 0));
		assertThrows(IllegalArgumentException.class, () -> matrix.toImage(1, -1, 0, 0));
	}

	@Test
	void equalsHashCodeAndText() {
		final QrMatrix one = QrEncoder.encode("HELLO", QrErrorCorrection.MEDIUM);
		final QrMatrix two = QrEncoder.encode("HELLO", QrErrorCorrection.MEDIUM);
		assertEquals(one, two);
		assertEquals(one.hashCode(), two.hashCode());
		assertNotEquals(one, QrEncoder.create().mask((one.getMask() + 1) % 8).encode("HELLO"));
		final String text = one.toString();
		assertEquals(21 * 22, text.length());
		assertTrue(text.startsWith("#######."));
	}
}
