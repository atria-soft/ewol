package org.atriasoft.ewol.widget.qr;

/**
 * The four error correction levels of a QR code (ISO/IEC 18004, 6.5.1): the share of the code words a reader can
 * restore, about 7 %, 15 %, 25 % and 30 %.
 */
public enum QrErrorCorrection {
	/** About 7 % of the code words can be restored. */
	LOW(1),
	/** About 15 % of the code words can be restored. */
	MEDIUM(0),
	/** About 25 % of the code words can be restored. */
	QUARTILE(3),
	/** About 30 % of the code words can be restored. */
	HIGH(2);

	private final int formatBits;

	QrErrorCorrection(final int formatBits) {
		this.formatBits = formatBits;
	}

	/**
	 * The two bits of the level in the format information (Table 25 of the standard: L 01, M 00, Q 11, H 10).
	 * @return the two bits of the level
	 */
	public int getFormatBits() {
		return this.formatBits;
	}

	/**
	 * The letter of the level, as the standard writes it in a version name ("1-M").
	 * @return L, M, Q or H
	 */
	public char getLetter() {
		return name().charAt(0);
	}
}
