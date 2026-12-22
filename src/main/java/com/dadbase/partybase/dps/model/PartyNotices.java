/*
 * Copyright (c) 2026, tjeerocka <https://github.com/tjeerocka>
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Chat notices when someone joins or leaves your party.
 * Names come a few seconds after a member connects, so we wait for the name.
 * Right after you join a party, the people already in it are not announced ({@link #QUIET_MS}).
 * A member who is back within {@link #BACK_MS} (a world hop, a reconnect) is not announced at all.
 */
public class PartyNotices
{
	public static final long QUIET_MS = 5000;
	/** A hop or reconnect drops a member's name or id for a few seconds; only a longer absence is leaving. */
	public static final long BACK_MS = 15_000;

	public static final class Notice
	{
		public final String name;
		public final boolean joined;

		Notice(String name, boolean joined)
		{
			this.name = name;
			this.joined = joined;
		}
	}

	/** Member id → name, of members we know. */
	private final Map<Long, String> known = new HashMap<>();
	/** Name → when they went: told as "left" only when they are not back by {@link #BACK_MS}. */
	private final Map<String, Long> gone = new HashMap<>();
	private long partyKey = Long.MIN_VALUE;
	private long quietUntil;
	private boolean welcomed;

	/**
	 * Call every tick while in a party.
	 *
	 * @param localId your member id (a new id = a new party)
	 * @param named   other members that have a name now (member id → name)
	 */
	public List<Notice> tick(long now, long localId, Map<Long, String> named)
	{
		List<Notice> out = new ArrayList<>();
		if (localId != partyKey)
		{
			partyKey = localId;
			known.clear();
			gone.clear();
			quietUntil = now + QUIET_MS;
			welcomed = false;
		}
		boolean quiet = now < quietUntil;
		for (Map.Entry<Long, String> e : named.entrySet())
		{
			if (!known.containsKey(e.getKey()))
			{
				known.put(e.getKey(), e.getValue());
				boolean back = gone.remove(e.getValue()) != null;
				if (!quiet && !back)
				{
					out.add(new Notice(e.getValue(), true));
				}
			}
		}
		known.entrySet().removeIf(e ->
		{
			if (named.containsKey(e.getKey()))
			{
				return false;
			}
			gone.put(e.getValue(), now);
			return true;
		});
		gone.entrySet().removeIf(e ->
		{
			if (now - e.getValue() < BACK_MS)
			{
				return false;
			}
			out.add(new Notice(e.getKey(), false));
			return true;
		});
		return out;
	}

	/**
	 * Once per party, when the names are in ({@link #QUIET_MS} after you joined): who is in it with you.
	 * Null before that and after it was given. Call after {@link #tick}.
	 */
	public List<String> welcome(long now)
	{
		if (welcomed || partyKey == Long.MIN_VALUE || now < quietUntil)
		{
			return null;
		}
		welcomed = true;
		List<String> names = new ArrayList<>(known.values());
		names.sort(String.CASE_INSENSITIVE_ORDER);
		return names;
	}

	/** Text for {@link #welcome}. */
	public static String welcomeText(String party, List<String> others)
	{
		String in = "you are in the party \"" + party + "\"";
		if (others.isEmpty())
		{
			return in + ". Nobody else is in it yet.";
		}
		return in + " with " + String.join(", ", others) + ".";
	}

	/** You left the party. */
	public void reset()
	{
		partyKey = Long.MIN_VALUE;
		known.clear();
		gone.clear();
	}
}
