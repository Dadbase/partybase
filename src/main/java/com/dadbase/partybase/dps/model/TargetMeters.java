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
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A damage meter per NPC the party hit, split by phase: an NPC that changes form (a new NPC id, like Verzik's
 * three phases) gets a meter per form, named "P1", "P2", ... in the order they were fought. DPS for a phase runs
 * from its first hit to its death, to its last hit when it changed form, or to now while it is the live phase.
 */
public final class TargetMeters
{
	public static final class Row
	{
		public final String name;
		public final long damage;
		public final double dps;
		public final double percent;
		public final boolean estimate;

		Row(String name, long damage, double dps, double percent, boolean estimate)
		{
			this.name = name;
			this.damage = damage;
			this.dps = dps;
			this.percent = percent;
			this.estimate = estimate;
		}
	}

	public static final class Meter
	{
		/** Unique per fight, NPC and phase: keeps a meter open or closed across panel updates. */
		public final String id;
		/** The NPC's target key (world:index). */
		public final String key;
		/** "Verzik Vitur P2", or just the name for an NPC with one phase. */
		public final String title;
		/** The meter belongs to the running fight. */
		public final boolean live;
		public final boolean dead;
		public final long startMs;
		public final long durationMs;
		public final long total;
		/** Biggest damage first. */
		public final List<Row> rows;

		Meter(String id, String key, String title, boolean live, boolean dead, long startMs, long durationMs, long total,
			List<Row> rows)
		{
			this.id = id;
			this.key = key;
			this.title = title;
			this.live = live;
			this.dead = dead;
			this.startMs = startMs;
			this.durationMs = durationMs;
			this.total = total;
			this.rows = rows;
		}

		/** The party's DPS on this phase. */
		public double totalDps()
		{
			return rows.isEmpty() ? 0 : rows.stream().mapToDouble(r -> r.dps).sum();
		}
	}

	private TargetMeters()
	{
	}

	/**
	 * The newest meters: the running fight first, then saved fights newest first.
	 *
	 * @param running the fight going on now, or null
	 * @param history saved fights, newest first
	 */
	public static List<Meter> recent(Fight running, List<Fight> history, long now, int max)
	{
		List<Meter> out = new ArrayList<>();
		Set<String> seen = new HashSet<>();
		if (running != null)
		{
			addFight(out, seen, running, true, now, max);
		}
		for (Fight f : history)
		{
			// boss parts of a raid repeat what the raid fight holds
			if (out.size() >= max || f == running || f.partOf != null || f.mergedFights > 0)
			{
				continue;
			}
			addFight(out, seen, f, false, now, max);
		}
		return out;
	}

	/** The fight's meters, newest phase first. */
	public static List<Meter> ofFight(Fight fight, boolean running, long now)
	{
		List<Meter> out = new ArrayList<>();
		addFight(out, new HashSet<>(), fight, running, now, Integer.MAX_VALUE);
		return out;
	}

	private static void addFight(List<Meter> out, Set<String> seen, Fight fight, boolean running, long now, int max)
	{
		List<PhaseStats> phases = phasesOf(fight);
		// phase numbers per NPC, in the order its forms were fought
		Map<String, List<PhaseStats>> byNpc = new LinkedHashMap<>();
		for (PhaseStats p : phases)
		{
			byNpc.computeIfAbsent(p.key, k -> new ArrayList<>()).add(p);
		}
		byNpc.values().forEach(list -> list.sort((a, b) -> Long.compare(a.firstMs, b.firstMs)));

		List<Meter> meters = new ArrayList<>();
		for (List<PhaseStats> list : byNpc.values())
		{
			PhaseStats latest = list.get(list.size() - 1);
			for (int i = 0; i < list.size(); i++)
			{
				PhaseStats p = list.get(i);
				String title = (p.name == null ? "Unknown" : p.name) + (list.size() > 1 ? " P" + (i + 1) : "");
				Meter m = meter(fight, p, title, running, running && p == latest && !p.died, now);
				if (m != null)
				{
					meters.add(m);
				}
			}
		}
		meters.sort((a, b) -> Long.compare(b.startMs, a.startMs));
		for (Meter m : meters)
		{
			if (out.size() >= max)
			{
				return;
			}
			if (seen.add(m.key + "#" + m.title + "@" + m.startMs))
			{
				out.add(m);
			}
		}
	}

	private static Meter meter(Fight fight, PhaseStats p, String title, boolean running, boolean ongoing, long now)
	{
		if (p.firstMs == 0)
		{
			return null;
		}
		long end = p.died ? p.diedMs : ongoing ? Math.max(now, p.lastMs) : p.lastMs;
		long durationMs = Math.max(0, end - p.firstMs);
		// at least one tick, so a one-hit kill doesn't divide by zero
		double seconds = Math.max(0.6, durationMs / 1000.0);
		long total = 0;
		for (TargetDamage d : p.byPlayer.values())
		{
			total += Math.max(0, d.damage);
		}
		if (total <= 0)
		{
			return null;
		}
		List<Row> rows = new ArrayList<>();
		for (Map.Entry<String, TargetDamage> e : p.byPlayer.entrySet())
		{
			long damage = e.getValue().damage;
			if (damage <= 0)
			{
				continue;
			}
			PlayerStats ps = fight.players.get(e.getKey());
			boolean estimate = ps != null && ps.kind == PlayerKind.ESTIMATE;
			rows.add(new Row(e.getKey(), damage, damage / seconds, 100.0 * damage / total, estimate));
		}
		rows.sort((a, b) -> Long.compare(b.damage, a.damage));
		String id = fight.id + "|" + PhaseStats.id(p.key, p.npcId) + "|" + p.firstMs;
		return new Meter(id, p.key, title, running, p.died, p.firstMs, durationMs, total, rows);
	}

	/** The fight's phases; fights saved before phases existed get one phase per NPC from their targets. */
	private static List<PhaseStats> phasesOf(Fight fight)
	{
		if (fight.phases != null && !fight.phases.isEmpty())
		{
			return new ArrayList<>(fight.phases.values());
		}
		if (fight.targets == null || fight.targets.isEmpty())
		{
			return Collections.emptyList();
		}
		List<PhaseStats> out = new ArrayList<>();
		for (TargetStats t : fight.targets.values())
		{
			PhaseStats p = new PhaseStats(t.key, t.npcId, t.name);
			p.firstMs = t.firstMs;
			p.lastMs = t.lastMs;
			p.died = t.died;
			p.diedMs = t.diedMs;
			for (PlayerStats ps : fight.players.values())
			{
				TargetDamage d = (ps.kind == PlayerKind.ESTIMATE ? ps.estByTarget : ps.byTarget).get(t.key);
				if (d != null)
				{
					p.byPlayer.put(ps.name, d);
				}
			}
			out.add(p);
		}
		return out;
	}
}
