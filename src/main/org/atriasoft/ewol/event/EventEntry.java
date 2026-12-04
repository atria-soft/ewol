package org.atriasoft.ewol.event;

import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;

public record EventEntry(
	KeySpecial specialKey, //!< input key status (prevent change in time..)
	KeyKeyboard type, //!< type of hardware event
	KeyStatus status, //!< status of hardware event
	Character unicodeData, //!< Unicode data (in some case)
	boolean repeat //!< the key is held down: this "down" is an auto-repeat, not a new press
	){

	/**
	 * An event that is a real press (not an auto-repeat).
	 */
	public EventEntry(final KeySpecial specialKey, final KeyKeyboard type, final KeyStatus status, final Character unicodeData) {
		this(specialKey, type, status, unicodeData, false);
	}

	public Character getChar() {
		return this.unicodeData;
	}

	/**
	 * Whether this event is the press of Enter: a typed character, down, that is {@code '\r'} or {@code '\n'} (AWT
	 * sends the line feed, other backends the carriage return).
	 * @return true for an Enter press
	 */
	public boolean isEnter() {
		return this.type == KeyKeyboard.CHARACTER && this.status == KeyStatus.down && this.unicodeData != null
				&& (this.unicodeData == '\r' || this.unicodeData == '\n');
	}

	@Override
	public String toString() {
		return "EventEntry [type=" + this.type + ", status=" + this.status + ", unicodeData=" + this.unicodeData + ", specialKey=" + this.specialKey + ", repeat=" + this.repeat + "]";
	}
}
