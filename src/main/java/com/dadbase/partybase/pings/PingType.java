/*
 * Copyright (c) 2026, ocean <https://github.com/oshaunbeck>
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.dadbase.partybase.pings;

import java.awt.Color;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * The semantic ping types, coloured like League of Legends pings where there is one: the plain ping blue, Danger
 * red, Question yellow. The prayers use combat-triangle colours (melee red, ranged green, magic blue).
 * {@link #WHEEL} is the wheel order, from the top segment clockwise; the plain ping is the quick click, not a
 * segment. New values go at the end: older clients read an unknown type as null and skip it.
 */
@Getter
@RequiredArgsConstructor
public enum PingType
{
	DANGER("Danger", "Danger!", new Color(0xF0, 0x45, 0x3A)),
	PRAY_MELEE("Pray melee", "Pray melee!", new Color(0xE5, 0x39, 0x35)),
	PRAY_MAGIC("Pray magic", "Pray magic!", new Color(0x1E, 0x88, 0xE5)),
	PRAY_RANGED("Pray ranged", "Pray ranged!", new Color(0x43, 0xA0, 0x47)),
	// added by Partybase; older clients read it as an unknown type and skip it
	QUESTION("Question", "?", new Color(0xF5, 0xC5, 0x2B)),
	// the plain League ping: no chat line, like League
	PING("Ping", "Ping", new Color(0x3C, 0xB4, 0xFF));

	/** The wheel's segments, from the top clockwise. */
	public static final PingType[] WHEEL = {DANGER, PRAY_MELEE, PRAY_MAGIC, PRAY_RANGED, QUESTION};

	private final String label;
	private final String chatText;
	private final Color color;
}
