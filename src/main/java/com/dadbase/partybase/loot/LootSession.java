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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** The loot of one party session and who owes whom. Plain fields for Gson; no RuneLite types, for tests. */
class LootSession
{
	/** Most drops kept in one session; the ones after it only count in the totals. */
	static final int MAX_DROPS = 500;
	static final int MAX_PAYMENTS = 500;

	/** One line of the settlement: from pays to. */
	static final class Debt
	{
		final String from;
		final String to;
		final long amount;

		Debt(String from, String to, long amount)
		{
			this.from = from;
			this.to = to;
			this.amount = amount;
		}
	}

	/** Set by the party leader, the same for everyone; null until the leader's is heard. */
	String id;
	/** The party it belongs to. */
	long partyId;
	long startMs;
	long lastMs;
	/** Oldest first, by id. */
	Map<String, LootDrop> drops = new LinkedHashMap<>();
	/** Value of the drops too small to list, by member. */
	Map<String, Long> small = new TreeMap<>();
	Map<String, LootPayment> payments = new LinkedHashMap<>();

	LootSession()
	{
	}

	LootSession(long partyId, long now)
	{
		this.partyId = partyId;
		this.startMs = now;
		this.lastMs = now;
	}

	boolean isEmpty()
	{
		return drops.isEmpty() && small.isEmpty();
	}

	LootSession copy()
	{
		LootSession c = new LootSession(partyId, startMs);
		c.id = id;
		c.lastMs = lastMs;
		drops.forEach((k, v) -> c.drops.put(k, v.copy()));
		c.small.putAll(small);
		payments.forEach((k, v) -> c.payments.put(k, v.copy()));
		return c;
	}

	/** Adds a drop or a newer version of it. Returns false when nothing changed. */
	boolean put(LootDrop d)
	{
		LootDrop old = drops.get(d.id);
		if (old == null ? drops.size() >= MAX_DROPS : d.revision <= old.revision)
		{
			return false;
		}
		drops.put(d.id, d);
		return true;
	}

	/** Adds a payment, or takes one back. Returns false when nothing changed. */
	boolean put(LootPayment p)
	{
		LootPayment old = payments.get(p.id);
		if (old == null ? payments.size() >= MAX_PAYMENTS : old.undone || !p.undone)
		{
			return false;
		}
		payments.put(p.id, p);
		return true;
	}

	/** Small totals only grow, so the highest one is the newest. */
	boolean putSmall(String member, long value)
	{
		if (value <= small.getOrDefault(member, 0L))
		{
			return false;
		}
		small.put(member, value);
		return true;
	}

	/** What each member is owed (above 0) or owes (below 0) after payments. The sum is always 0. */
	Map<String, Long> balances()
	{
		Map<String, Long> out = new TreeMap<>();
		for (LootDrop d : drops.values())
		{
			long share = d.share();
			for (String sharer : d.sharers)
			{
				if (share > 0 && !sharer.equals(d.owner))
				{
					out.merge(sharer, share, Long::sum);
					out.merge(d.owner, -share, Long::sum);
				}
			}
		}
		for (LootPayment p : payments.values())
		{
			if (!p.undone)
			{
				out.merge(p.from, p.amount, Long::sum);
				out.merge(p.to, -p.amount, Long::sum);
			}
		}
		out.values().removeIf(v -> v == 0);
		return out;
	}

	/**
	 * Who pays whom, in few payments: what members owe each other is set off, and the biggest debt goes to whoever is
	 * owed most. The same on every client.
	 */
	List<Debt> debts()
	{
		Map<String, Long> left = balances();
		List<Debt> out = new ArrayList<>();
		while (!left.isEmpty())
		{
			String from = null;
			String to = null;
			for (Map.Entry<String, Long> e : left.entrySet())
			{
				if (from == null || e.getValue() < left.get(from))
				{
					from = e.getKey();
				}
				if (to == null || e.getValue() > left.get(to))
				{
					to = e.getKey();
				}
			}
			long amount = Math.min(-left.get(from), left.get(to));
			if (amount <= 0)
			{
				break;
			}
			out.add(new Debt(from, to, amount));
			left.merge(from, amount, Long::sum);
			left.merge(to, -amount, Long::sum);
			left.values().removeIf(v -> v == 0);
		}
		return out;
	}

	/** Everything each member got, small drops too, most first. */
	Map<String, Long> received()
	{
		Map<String, Long> sum = new TreeMap<>(small);
		drops.values().forEach(d -> sum.merge(d.owner, d.value, Long::sum));
		Map<String, Long> out = new LinkedHashMap<>();
		sum.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed())
		.forEachOrdered(e -> out.put(e.getKey(), e.getValue()));
		return out;
	}

	long total()
	{
		return received().values().stream().mapToLong(Long::longValue).sum();
	}

	/** Value of the drops that are split. */
	long splitTotal()
	{
		return drops.values().stream().filter(d -> d.split).mapToLong(d -> d.value).sum();
	}

	/** The settlement as text to paste in a chat. */
	String summary()
	{
		StringBuilder s = new StringBuilder("Party loot ").append(Gp.format(total())).append(", split ")
		.append(Gp.format(splitTotal())).append('.');
		List<LootDrop> split = drops.values().stream().filter(d -> d.split).collect(Collectors.toList());
		for (LootDrop d : split)
		{
			s.append('\n').append(d.itemName).append(d.quantity > 1 ? " x" + d.quantity : "").append(" (").append(d.owner)
			.append("): ").append(Gp.format(d.value)).append(", ").append(Gp.format(d.share())).append(" each for ")
			.append(String.join(", ", d.sharers));
		}
		for (Debt d : debts())
		{
			s.append('\n').append(d.from).append(" pays ").append(d.to).append(' ').append(Gp.format(d.amount));
		}
		return s.toString();
	}
}
