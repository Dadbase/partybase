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
package com.dadbase.partybase.defence;

/**
 * One target's Defence by the defence tracker's rules, for the Targets tab and the spec planner. Live values for a
 * target the tracker follows; otherwise the starting values it would use (raid scaling included).
 */
public final class DefenceLevels
{
	public final int base;
	public final int current;
	/** The lowest it can go. */
	public final int floor;
	public final boolean demon;
	/** The Accursed sceptre's Condemn already landed: it applies once. */
	public final boolean accursedApplied;
	/** The tracker follows this target, so specs that landed are counted. */
	public final boolean live;
	/** Magic level now; the Tonalztics of Ralos drains by it. 0 when unknown. */
	public final int magic;

	public DefenceLevels(int base, int current, int floor, boolean demon, boolean accursedApplied, boolean live,
		int magic)
	{
		this.magic = magic;
		this.base = base;
		this.current = current;
		this.floor = floor;
		this.demon = demon;
		this.accursedApplied = accursedApplied;
		this.live = live;
	}

	static DefenceLevels of(CombatStats s, boolean live)
	{
		return new DefenceLevels((int) s.startDefence, (int) s.defence, (int) s.minDefence, s.demon,
			s.accursedApplied, live, (int) s.magicLevel);
	}
}
