// Golden matrices of the QR codes of ewol (package org.atriasoft.ewol.widget.qr), from an independent encoder:
// Nayuki's qrcodegen (C++, Arch package qrcodegencpp-cmake). Built and run by ./generate.sh (next to this file),
// which writes one text file per case into src/testResources/qr/. Never needed by the build or the tests: its
// outputs are committed.
//
// File format (read by QrGolden in the tests):
//   line 1: level=M version=1 mask=2 mode=NUMERIC askLevel=M minVersion=1 maxVersion=40 askMask=-1 boost=false text=...
//           (level, version, mask: the code made; ask*, minVersion, maxVersion, boost: what was asked; text: to the end
//           of the line, UTF-8; mode: the mode of the single segment, NONE for the empty text)
//   then one row per line, '#' for a dark module and '.' for a light one, the quiet zone left out.
//
// Also writes tables.txt (not a golden matrix: the tests skip it): Nayuki's tables for the versions 1 to 40, one line
// each, "version total dataL dataM dataQ dataH ecL ecM ecQ ecH blocksL blocksM blocksQ blocksH" (total: the code words
// of the version, data and error correction; data*: the data code words at each level; ec*: the error correction code
// words of one block; blocks*: the number of blocks), after comment lines starting with '#'.
//
// The tables are private static members of QrCode, and the encoder offers no public access to them: only here, the
// header is included with 'private' turned into 'public' (the standard headers it needs come first, so that the
// trick touches nothing else).
#include <array>
#include <cstdint>
#include <cstdio>
#include <fstream>
#include <iostream>
#include <stdexcept>
#include <string>
#include <vector>

#define private public
#include <qrcodegencpp/qrcodegen.hpp>
#undef private

using qrcodegen::QrCode;
using qrcodegen::QrSegment;

namespace {

struct Case {
	std::string name;
	std::string text;
	QrCode::Ecc level;
	int minVersion;
	int maxVersion;
	int mask;
	bool boost;
};

const char *levelName(const QrCode::Ecc level) {
	switch (level) {
		case QrCode::Ecc::LOW: return "L";
		case QrCode::Ecc::MEDIUM: return "M";
		case QrCode::Ecc::QUARTILE: return "Q";
		default: return "H";
	}
}

std::string modeName(const std::vector<QrSegment> &segs) {
	if (segs.empty()) {
		return "NONE";
	}
	switch (segs[0].getMode().getModeBits()) {
		case 1: return "NUMERIC";
		case 2: return "ALPHANUMERIC";
		case 4: return "BYTE";
		default: return "OTHER";
	}
}

// A deterministic text of 'length' characters taken from 'alphabet' (a small LCG: the same text on every run).
std::string pseudoText(const std::string &alphabet, const size_t length, std::uint32_t seed) {
	std::string out;
	out.reserve(length);
	for (size_t i = 0; i < length; i++) {
		seed = seed * 1103515245u + 12345u;
		out.push_back(alphabet[(seed >> 16) % alphabet.size()]);
	}
	return out;
}

const std::string DIGITS = "0123456789";
const std::string ALNUM = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ $%*+-./:";
// Printable ASCII without the space (no trailing space in a committed file) and with lower case letters (byte mode).
const std::string BYTES = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-_.~:/?#[]@!$&'()*+,;=";

bool fits(const std::string &text, const QrCode::Ecc level, const int version) {
	try {
		const std::vector<QrSegment> segs = QrSegment::makeSegments(text.c_str());
		QrCode::encodeSegments(segs, level, version, version, -1, false);
		return true;
	} catch (const qrcodegen::data_too_long &) {
		return false;
	}
}

// The longest text of 'alphabet' that still fits 'version' at 'level'.
std::string fullText(const std::string &alphabet, const QrCode::Ecc level, const int version, const std::uint32_t seed) {
	size_t length = 1;
	while (fits(pseudoText(alphabet, length * 2, seed), level, version)) {
		length *= 2;
	}
	size_t low = length;
	size_t high = length * 2;
	while (high - low > 1) {
		const size_t mid = (low + high) / 2;
		if (fits(pseudoText(alphabet, mid, seed), level, version)) {
			low = mid;
		} else {
			high = mid;
		}
	}
	return pseudoText(alphabet, low, seed);
}

void write(const std::string &dir, const Case &c) {
	const std::vector<QrSegment> segs = QrSegment::makeSegments(c.text.c_str());
	const QrCode qr = QrCode::encodeSegments(segs, c.level, c.minVersion, c.maxVersion, c.mask, c.boost);
	std::ofstream out(dir + "/" + c.name + ".txt", std::ios::binary);
	out << "level=" << levelName(qr.getErrorCorrectionLevel()) << " version=" << qr.getVersion() << " mask=" << qr.getMask()
	    << " mode=" << modeName(segs) << " askLevel=" << levelName(c.level) << " minVersion=" << c.minVersion
	    << " maxVersion=" << c.maxVersion << " askMask=" << c.mask << " boost=" << (c.boost ? "true" : "false")
	    << " text=" << c.text << "\n";
	for (int y = 0; y < qr.getSize(); y++) {
		std::string row;
		for (int x = 0; x < qr.getSize(); x++) {
			row.push_back(qr.getModule(x, y) ? '#' : '.');
		}
		out << row << "\n";
	}
	std::cout << c.name << ": " << qr.getVersion() << "-" << levelName(qr.getErrorCorrectionLevel()) << " mask "
	          << qr.getMask() << "\n";
}

void writeTables(const std::string &dir) {
	const QrCode::Ecc levels[] = {QrCode::Ecc::LOW, QrCode::Ecc::MEDIUM, QrCode::Ecc::QUARTILE, QrCode::Ecc::HIGH};
	std::ofstream out(dir + "/tables.txt", std::ios::binary);
	out << "# Nayuki's qrcodegen tables, versions 1 to 40 (written by tools/qr-golden, not a golden matrix)\n"
	    << "# version total dataL dataM dataQ dataH ecL ecM ecQ ecH blocksL blocksM blocksQ blocksH\n";
	for (int version = 1; version <= 40; version++) {
		out << version << " " << QrCode::getNumRawDataModules(version) / 8;
		for (int i = 0; i < 4; i++) {
			out << " " << QrCode::getNumDataCodewords(version, levels[i]);
		}
		for (int i = 0; i < 4; i++) {
			out << " " << static_cast<int>(QrCode::ECC_CODEWORDS_PER_BLOCK[i][version]);
		}
		for (int i = 0; i < 4; i++) {
			out << " " << static_cast<int>(QrCode::NUM_ERROR_CORRECTION_BLOCKS[i][version]);
		}
		out << "\n";
	}
}

} // namespace

int main(const int argc, const char **argv) {
	if (argc != 2) {
		std::cerr << "usage: qr-golden OUTPUT_DIR\n";
		return 2;
	}
	const std::string dir = argv[1];
	const QrCode::Ecc L = QrCode::Ecc::LOW;
	const QrCode::Ecc M = QrCode::Ecc::MEDIUM;
	const QrCode::Ecc Q = QrCode::Ecc::QUARTILE;
	const QrCode::Ecc H = QrCode::Ecc::HIGH;
	std::vector<Case> cases;
	// The worked example of the standard (annex I): "01234567" in 1-M.
	cases.push_back({"example-01234567-1M", "01234567", M, 1, 40, -1, false});
	// Each mode, the version and the mask chosen by the encoder, the level boosted.
	cases.push_back({"mode-numeric", "3141592653589793238462643383279", M, 1, 40, -1, true});
	cases.push_back({"mode-alphanumeric", "HELLO WORLD $%*+-./:", M, 1, 40, -1, true});
	cases.push_back({"mode-byte", "Hello, world! 123 abc", M, 1, 40, -1, true});
	cases.push_back({"utf8", "Grüße de Lyon : été, naïve ☃ 日本語", M, 1, 40, -1, true});
	cases.push_back({"empty", "", M, 1, 40, -1, true});
	// Each level, without the boost.
	const std::string url = "https://github.com/atria-soft/ewol";
	cases.push_back({"level-L", url, L, 1, 40, -1, false});
	cases.push_back({"level-M", url, M, 1, 40, -1, false});
	cases.push_back({"level-Q", url, Q, 1, 40, -1, false});
	cases.push_back({"level-H", url, H, 1, 40, -1, false});
	// The boost: asked L, raised while the data fits the version chosen.
	cases.push_back({"boost-L", url, L, 1, 40, -1, true});
	// Versions forced, each full at its level (the last bit of capacity), the mask by penalty.
	const int versions[] = {1, 2, 6, 7, 10, 14, 27, 40};
	const QrCode::Ecc versionLevels[] = {M, Q, H, L, M, Q, H, L};
	for (size_t i = 0; i < sizeof(versions) / sizeof(versions[0]); i++) {
		const int v = versions[i];
		const QrCode::Ecc level = versionLevels[i];
		cases.push_back({"version-" + std::to_string(v) + "-byte", fullText(BYTES, level, v, 1000u + v), level, v, v, -1, false});
	}
	cases.push_back({"version-7-numeric", fullText(DIGITS, Q, 7, 7u), Q, 7, 7, -1, false});
	cases.push_back({"version-14-alphanumeric", fullText(ALNUM, M, 14, 14u), M, 14, 14, -1, false});
	// The 12-bit count of the numeric mode (versions 10 to 26), and its edges: version 9 (10 bits) is full and one digit
	// more goes to version 10, versions 10 and 26 forced and full, one digit more than 26 goes to version 27 (14 bits).
	const std::string full9 = fullText(DIGITS, L, 9, 91u);
	cases.push_back({"numeric-v9-full", full9, L, 9, 9, -1, false});
	cases.push_back({"numeric-v9-over", pseudoText(DIGITS, full9.size() + 1, 91u), L, 1, 40, -1, false});
	cases.push_back({"numeric-v10-full", fullText(DIGITS, L, 10, 101u), L, 10, 10, -1, false});
	cases.push_back({"numeric-v10-short", pseudoText(DIGITS, 100, 102u), M, 10, 10, -1, false});
	cases.push_back({"numeric-v26-full", fullText(DIGITS, H, 26, 261u), H, 26, 26, -1, false});
	const std::string full26 = fullText(DIGITS, L, 26, 262u);
	cases.push_back({"numeric-v26-fullL", full26, L, 26, 26, -1, false});
	cases.push_back({"numeric-v26-over", pseudoText(DIGITS, full26.size() + 1, 262u), L, 26, 40, -1, false});
	// The capacities of 40-L: 7089 digits, 4296 alphanumerics, 2953 bytes.
	cases.push_back({"capacity-40L-numeric", pseudoText(DIGITS, 7089, 40u), L, 1, 40, -1, false});
	cases.push_back({"capacity-40L-alphanumeric", pseudoText(ALNUM, 4296, 41u), L, 1, 40, -1, false});
	cases.push_back({"capacity-40L-byte", pseudoText(BYTES, 2953, 42u), L, 1, 40, -1, false});
	// Each of the 8 masks fixed, on a version 2 and on a version 7 (version information).
	for (int m = 0; m < 8; m++) {
		cases.push_back({"mask-" + std::to_string(m) + "-v2", "MASK TEST 0123456789", Q, 2, 40, m, false});
		cases.push_back({"mask-" + std::to_string(m) + "-v7", fullText(BYTES, M, 7, 700u + m), M, 7, 7, m, false});
	}
	// The mask chosen by penalty on many small codes: each must agree with the encoder of ewol.
	const QrCode::Ecc levels[] = {L, M, Q, H};
	for (int i = 0; i < 24; i++) {
		const std::string &alphabet = i % 3 == 0 ? DIGITS : (i % 3 == 1 ? ALNUM : BYTES);
		const std::string text = pseudoText(alphabet, 5 + i * 7, 3000u + i);
		cases.push_back({"auto-" + std::to_string(i), text, levels[i % 4], 1, 40, -1, i % 2 == 0});
	}
	for (const Case &c : cases) {
		write(dir, c);
	}
	writeTables(dir);
	return 0;
}
