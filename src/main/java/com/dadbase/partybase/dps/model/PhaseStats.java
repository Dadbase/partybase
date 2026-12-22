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
package com.dadbase.partybase.dps.model;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Damage on one NPC while it had one NPC id. Bosses that change form keep their NPC index but get a new id per
 * phase (Verzik P1, P2, P3; Alchemical Hydra; Nightmare), so each id is a phase. Plain fields for Gson.
 */
public class PhaseStats
{
	public String key;
	public int npcId;
	public String name;
	public long firstMs;
	public long lastMs;
	public boolean died;
	public long diedMs;
	/** Damage per player name. */
	public Map<String, TargetDamage> byPlayer = new LinkedHashMap<>();

	public PhaseStats()
	{
	}

	PhaseStats(String key, int npcId, String name)
	{
		this.key = key;
		this.npcId = npcId;
		this.name = name;
	}

	/** Fight key: the NPC's target key and id. */
	static String id(String key, int npcId)
	{
		return key + "#" + npcId;
	}

	void hit(long now, String player, int amount, boolean miss)
	{
		if (firstMs == 0)
		{
			firstMs = now;
		}
		lastMs = Math.max(lastMs, now);
		byPlayer.computeIfAbsent(player, p -> new TargetDamage()).add(amount, miss);
	}

	PhaseStats copy()
	{
		PhaseStats c = new PhaseStats(key, npcId, name);
		c.firstMs = firstMs;
		c.lastMs = lastMs;
		c.died = died;
		c.diedMs = diedMs;
		byPlayer.forEach((k, v) -> c.byPlayer.put(k, v.copy()));
		return c;
	}
}
