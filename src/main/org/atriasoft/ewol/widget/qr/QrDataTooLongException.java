package org.atriasoft.ewol.widget.qr;

/**
 * Thrown when the data does not fit the largest version allowed at the error correction level asked.
 */
public class QrDataTooLongException extends IllegalArgumentException {
	private static final long serialVersionUID = 1L;

	private final int bitsNeeded;
	private final int bitsAvailable;

	/**
	 * @param bitsNeeded the bits of the data (mode, count and content) in the largest version allowed
	 * @param bitsAvailable the data bits of that version at the level asked
	 */
	public QrDataTooLongException(final int bitsNeeded, final int bitsAvailable) {
		super("QR code data too long: " + bitsNeeded + " bits needed, " + bitsAvailable + " available");
		this.bitsNeeded = bitsNeeded;
		this.bitsAvailable = bitsAvailable;
	}

	/**
	 * @return the bits of the data in the largest version allowed
	 */
	public int getBitsNeeded() {
		return this.bitsNeeded;
	}

	/**
	 * @return the data bits of the largest version allowed at the level asked
	 */
	public int getBitsAvailable() {
		return this.bitsAvailable;
	}
}
