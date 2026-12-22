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
package com.dadbase.partybase.dps;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.inject.Singleton;

/**
 * The NPCs the party leader marked (shift right-click, "Mark target"), each with an icon. Marked NPCs count as
 * bosses, so the boss meter follows them and the fight ends (and the leader's boss report goes out) once all of
 * them are dead. A mark is removed when its NPC dies, or by hand; an NPC that walks out of range keeps its mark.
 * All marks go when the party changes.
 * Written on the client thread; the overlay and panel read snapshots.
 */
@Singleton
class MarkedTarget
{
	static final class Mark
	{
		final String key;
		final int npcId;
		final String name;
		final TargetIcon icon;
		/** When it was marked (or its icon changed). */
		final long markedMs = System.currentTimeMillis();

		Mark(String key, int npcId, String name, TargetIcon icon)
		{
			this.key = key;
			this.npcId = npcId;
			this.name = name;
			this.icon = icon;
		}
	}

	/** Most marked NPCs kept for their meters. */
	static final int MAX_HISTORY = 20;

	/** When each dead marked NPC died (epoch ms), by key; its meter goes after the expiry time. */
	private final Map<String, Long> diedMs = new java.util.concurrent.ConcurrentHashMap<>();

	/** Copy on write, in marking order; replaced as a whole so readers need no lock. */
	private volatile Map<String, Mark> marks = Collections.emptyMap();
	/**
	 * Every NPC marked in this party, dead ones included, so their DPS meters stay after they die. Only an explicit
	 * unmark, Clear all, or a party change removes them. Copy on write, like marks.
	 */
	private volatile Map<String, Mark> history = Collections.emptyMap();

	/** Marks the NPC, or changes its icon when it is marked already. */
	void set(String key, int npcId, String name, TargetIcon icon)
	{
		Map<String, Mark> next = new LinkedHashMap<>(marks);
		Mark mark = new Mark(key, npcId, name == null ? "Target" : name, icon);
		next.put(key, mark);
		marks = Collections.unmodifiableMap(next);
		Map<String, Mark> past = new LinkedHashMap<>(history);
		past.remove(key);
		past.put(key, mark);
		diedMs.remove(key);
		while (past.size() > MAX_HISTORY)
		{
			past.remove(past.keySet().iterator().next());
		}
		history = Collections.unmodifiableMap(past);
	}

	/** Removes the mark and its meter (an unmark by hand, not a death). */
	Mark unmark(String key)
	{
		diedMs.remove(key);
		Map<String, Mark> past = new LinkedHashMap<>(history);
		past.remove(key);
		history = Collections.unmodifiableMap(past);
		return remove(key);
	}

	/** Every NPC marked in this party, in marking order, including dead ones. */
	List<Mark> history()
	{
		return new ArrayList<>(history.values());
	}

	/** The marked NPC died: its mark goes now, its meter after the expiry time. */
	Mark died(String key, long now)
	{
		Mark m = remove(key);
		if (m != null)
		{
			diedMs.put(key, now);
		}
		return m;
	}

	/**
	 * Drops dead marks' meters from the history once they died more than {@code expiryMs} ago.
	 * @return true when something was dropped
	 */
	boolean expire(long now, long expiryMs)
	{
		boolean dropped = false;
		for (Map.Entry<String, Long> e : diedMs.entrySet())
		{
			if (now - e.getValue() >= expiryMs)
			{
				diedMs.remove(e.getKey());
				Map<String, Mark> past = new LinkedHashMap<>(history);
				dropped |= past.remove(e.getKey()) != null;
				history = Collections.unmodifiableMap(past);
			}
		}
		return dropped;
	}

	/** @return the removed mark, or null */
	Mark remove(String key)
	{
		Mark m = marks.get(key);
		if (m != null)
		{
			Map<String, Mark> next = new LinkedHashMap<>(marks);
			next.remove(key);
			marks = Collections.unmodifiableMap(next);
		}
		return m;
	}

	void clear()
	{
		diedMs.clear();
		marks = Collections.emptyMap();
		history = Collections.emptyMap();
	}

	boolean isEmpty()
	{
		return marks.isEmpty();
	}

	/** @param key world:npcIndex, see TargetMatcher.key */
	boolean is(String key)
	{
		return marks.containsKey(key);
	}

	/** The mark on this NPC, or null. */
	Mark get(String key)
	{
		return marks.get(key);
	}

	/** Every mark, in marking order. */
	List<Mark> all()
	{
		return new ArrayList<>(marks.values());
	}

	/** An icon no current mark uses, for the next one. */
	TargetIcon nextIcon()
	{
		List<TargetIcon> used = new ArrayList<>();
		for (Mark m : marks.values())
		{
			used.add(m.icon);
		}
		return TargetIcon.firstUnused(used);
	}
}
