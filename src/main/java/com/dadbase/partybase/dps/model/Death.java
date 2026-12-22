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

import java.util.ArrayList;
import java.util.List;

/** One player's death in a fight. Plain fields for Gson. */
public class Death
{
	/** Hits kept from before a death. */
	public static final int MAX_HITS = 5;

	/** One hit the player took before dying. */
	public static class Hit
	{
		public int amount;
		/** The monster or effect, or null when it could not be told. */
		public String source;
		/** The source is worked out from who was attacking, not known for sure. */
		public boolean guess;
		/** How long before the death it landed. */
		public long beforeMs;

		public Hit()
		{
		}

		public Hit(int amount, String source, boolean guess, long beforeMs)
		{
			this.amount = amount;
			this.source = source;
			this.guess = guess;
			this.beforeMs = beforeMs;
		}
	}

	public String player;
	public long atMs;
	/** When the player was hitting things again, 0 = not yet. */
	public long backMs;
	/** Everyone in the fight was dead after this death. */
	public boolean wipe;
	/** The last hits taken, newest first. Empty for players without Partybase. */
	public List<Hit> hits = new ArrayList<>();

	public Death()
	{
	}

	Death(String player, long atMs, List<Hit> hits)
	{
		this.player = player;
		this.atMs = atMs;
		this.hits = new ArrayList<>(hits.subList(0, Math.min(MAX_HITS, hits.size())));
	}

	Death copy()
	{
		Death d = new Death(player, atMs, hits);
		d.backMs = backMs;
		d.wipe = wipe;
		return d;
	}
}
