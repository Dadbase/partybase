/*
 * Copyright (c) 2026, Dadbase <370457152+Dadbase@users.noreply.github.com>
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
package com.dadbase.partybase.ui.theme;

import java.util.EnumMap;
import java.util.Map;

/** The looks the sidebar can take: a set of colours, and a shape for its tabs, cards and buttons. */
public enum Theme
{
	/** RuneLite's own colours: the sidebar as it was before themes. */
	RUNELITE("RuneLite", Shape.FLAT,
		0x282828, 0x1E1E1E, 0x3C3C3C, 0x4D4D4D, 0xFFFFFF, 0xC6C6C6, 0xA5A5A5, 0xFFC400, 0x1E1E1E,
		0x1E1E1E, 0x171717, 0x575040, 0x3E3529, 0x20242A, 0x3C2D00),
	/** The game's own stone interface, with orange titles and red selected tabs. */
	OLD_SCHOOL("Old School", Shape.STONE,
		0x3E3529, 0x2E281F, 0x4A4032, 0x6B5F4A, 0xFFFFFF, 0xE0D2B0, 0xCDBE9F, 0xFF981F, 0x74201A,
		0x544938, 0x1C1812, 0x6B5F4A, 0x3E3529, 0x1F1B15, 0x5A3F12),
	/** Dark blue with rounded corners. */
	MIDNIGHT("Midnight", Shape.ROUND,
		0x14181F, 0x1D232D, 0x2A3340, 0x364152, 0xFFFFFF, 0xC5CFDE, 0x9AA8BC, 0x5CC8FF, 0x1F5C85,
		0x222A36, 0x364152, 0x364152, 0x1A2029, 0x0F1319, 0x14405C),
	/** Theatre of Blood. */
	BLOOD("Theatre of Blood", Shape.STRIPE,
		0x1A1113, 0x26171A, 0x3A2226, 0x4D2B30, 0xFFFFFF, 0xD9C7C8, 0xB9A1A3, 0xFF6B70, 0x5E1720,
		0x33191E, 0x5E2B32, 0x5E1720, 0x24171A, 0x120B0C, 0x5E1720),
	/** Chambers of Xeric. */
	XERIC("Chambers of Xeric", Shape.STRIPE,
		0x141A16, 0x1D2620, 0x2B3930, 0x3A4D40, 0xFFFFFF, 0xC8D6CB, 0x9DB0A2, 0x6FD08C, 0x23563A,
		0x22332A, 0x3A5545, 0x2F5540, 0x1B241E, 0x0E1310, 0x1D4A32),
	/** Tombs of Amascut. */
	AMASCUT("Tombs of Amascut", Shape.STONE,
		0x2B2419, 0x1F1A12, 0x40361F, 0x6E5A32, 0xFFFFFF, 0xDCCFAE, 0xBDAD8A, 0x3FD0C0, 0x1C5E5A,
		0x4A3D24, 0x120E08, 0x8A6D34, 0x2B2419, 0x15110B, 0x1C4F4C);

	/** How tabs, cards and buttons are drawn. */
	enum Shape
	{
		/** Plain cards, and tabs with a line under them. */
		FLAT,
		/** Raised edges, like the game's stone buttons. */
		STONE,
		/** Rounded cards, and the selected tab as a filled pill. */
		ROUND,
		/** Cards and tabs with an accent stripe on their left edge. */
		STRIPE
	}

	/** What a colour is for; the constructor takes them in this order. */
	enum Role
	{
		BACKGROUND, CARD, HOVER, LINE, TITLE, TEXT, MUTED, ACCENT, SELECTED,
		BUTTON, BUTTON_LINE, FRAME, SLOTS, MODEL, METER_HEADER
	}

	private final String label;
	final Shape shape;
	private final Map<Role, Integer> colors = new EnumMap<>(Role.class);

	Theme(String label, Shape shape, int... rgb)
	{
		this.label = label;
		this.shape = shape;
		for (Role role : Role.values())
		{
			// the meter's header lets a little of the panel through, as the overlay does with the game
			colors.put(role, (role == Role.METER_HEADER ? 210 : 255) << 24 | rgb[role.ordinal()]);
		}
	}

	int argb(Role role)
	{
		return colors.get(role);
	}

	@Override
	public String toString()
	{
		return label;
	}
}
