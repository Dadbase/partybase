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
package com.dadbase.partybase.loot;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * The current loot session, the ones before it, and the rules for what may change them. No RuneLite types, for tests.
 * Client thread only.
 */
class LootBook
{
	/** Sessions kept, the current one included. */
	static final int MAX_SESSIONS = 20;
	/** Coming back to the same party within this time goes on with its session. */
	static final long RESUME_MS = 12 * 60 * 60_000L;
	private static final int MAX_TEXT = 60;
	private static final int MAX_SHARERS = 100;

	/** Newest first; the first one is the current session. */
	List<LootSession> sessions = new ArrayList<>();

	LootSession current()
	{
		return sessions.isEmpty() ? null : sessions.get(0);
	}

	/** Joined a party: goes on with its session, or starts one. */
	void joined(long partyId, long now)
	{
		for (LootSession s : sessions)
		{
			if (s.partyId == partyId && now - s.lastMs <= RESUME_MS)
			{
				sessions.remove(s);
				sessions.add(0, s);
				return;
			}
		}
		start(partyId, null, now);
	}

	/** Starts an empty session; the old one stays in the list. */
	void start(long partyId, String id, long now)
	{
		sessions.removeIf(LootSession::isEmpty);
		LootSession s = new LootSession(partyId, now);
		s.id = id;
		sessions.add(0, s);
		while (sessions.size() > MAX_SESSIONS)
		{
			sessions.remove(sessions.size() - 1);
		}
	}

	/** You lead: the session needs an id for everyone. Returns true when it got one. */
	boolean nameSession()
	{
		LootSession s = current();
		if (s == null || s.id != null)
		{
			return false;
		}
		s.id = UUID.randomUUID().toString();
		return true;
	}

	/** What a message did. */
	enum Result
	{
		NOTHING,
		CHANGED,
		/** You heard the leader's session for the first time: the party needs your drops again. */
		JOINED_SESSION
	}

	/**
	 * Takes in a member's message. Members speak for their own drops and payments; the leader for everyone's.
	 *
	 * @param sender the member's name
	 */
	Result receive(PartybaseLootMessage m, String sender, boolean fromLeader, long now)
	{
		LootSession s = current();
		if (s == null)
		{
			return Result.NOTHING;
		}
		Result result = Result.NOTHING;
		if (fromLeader && m.session != null && !m.session.equals(s.id))
		{
			if (s.id == null)
			{
				s.id = m.session;
			}
			else
			{
				start(s.partyId, m.session, now);
				s = current();
			}
			result = Result.JOINED_SESSION;
		}
		else if (s.id != null && !Objects.equals(s.id, m.session))
		{
			// from before the leader's new session, or from someone who has not heard of it
			return Result.NOTHING;
		}
		boolean changed = false;
		if (m.drops != null)
		{
			for (LootDrop d : m.drops)
			{
				changed |= usable(d) && maySend(s, d, sender, fromLeader) && s.put(d);
			}
		}
		if (m.payments != null)
		{
			for (LootPayment p : m.payments)
			{
				changed |= usable(p) && (fromLeader || sender.equals(p.from) || sender.equals(p.to)) && maySend(s, p, sender, fromLeader)
					&& s.put(p);
			}
		}
		if (m.small != null)
		{
			for (Map.Entry<String, Long> e : m.small.entrySet())
			{
				boolean known = fromLeader || sender.equals(e.getKey());
				changed |= known && name(e.getKey()) && e.getValue() != null && e.getValue() <= Gp.MAX
					&& s.small.size() < MAX_SHARERS && s.putSmall(e.getKey(), e.getValue());
			}
		}
		if (changed)
		{
			s.lastMs = now;
		}
		return result != Result.NOTHING ? result : changed ? Result.CHANGED : Result.NOTHING;
	}

	private static boolean maySend(LootSession s, LootDrop d, String sender, boolean fromLeader)
	{
		LootDrop old = s.drops.get(d.id);
		// a change never moves a drop to someone else
		return old == null ? fromLeader || sender.equals(d.owner)
			: old.owner.equals(d.owner) && (fromLeader || sender.equals(old.owner));
	}

	private static boolean maySend(LootSession s, LootPayment p, String sender, boolean fromLeader)
	{
		LootPayment old = s.payments.get(p.id);
		return old == null || fromLeader || sender.equals(old.from) || sender.equals(old.to);
	}

	private static boolean usable(LootDrop d)
	{
		if (d == null || !text(d.id) || !name(d.owner) || !text(d.itemName) || d.quantity <= 0 || d.value < 0 || d.value > Gp.MAX
			|| d.sharers == null || d.sharers.size() > MAX_SHARERS || (d.source != null && !text(d.source)))
		{
			return false;
		}
		return d.sharers.stream().allMatch(LootBook::name) && d.sharers.stream().distinct().count() == d.sharers.size();
	}

	private static boolean usable(LootPayment p)
	{
		return p != null && text(p.id) && name(p.from) && name(p.to) && !p.from.equals(p.to) && p.amount > 0 && p.amount <= Gp.MAX;
	}

	private static boolean name(String s)
	{
		return text(s);
	}

	/** Short, and no HTML: labels in the sidebar would draw it. */
	private static boolean text(String s)
	{
		return s != null && !s.isEmpty() && s.length() <= MAX_TEXT && s.indexOf('<') < 0;
	}
}
