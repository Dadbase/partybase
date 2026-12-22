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
package com.dadbase.partybase.targets;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;

/**
 * Every monster's stats by NPC id: levels, hitpoints, max hits, attack styles and speed, defence bonuses and
 * weakness. The data file comes from the Monster Stats plugin (Koitere, BSD 2-Clause), built from the Old School
 * RuneScape Wiki (CC BY-NC-SA 3.0).
 */
@Slf4j
public final class MonsterData
{
	/** One monster (or one form of it). Unknown values are "?". */
	public static final class Monster
	{
		public String name;
		/** The form, after "#" in the file ("Hard Mode"), or null. */
		public String form;
		public String weakness;
		public String weaknessPercent;
		public String hitpoints;
		public String attack;
		public String strength;
		public String defence;
		public String magic;
		public String ranged;
		public String attackSpeed;
		public List<String> maxHits = new ArrayList<>();
		public List<String> attackStyles = new ArrayList<>();
		public String stabDefence;
		public String slashDefence;
		public String crushDefence;
		public String magicDefence;
		public String lightDefence;
		public String standardDefence;
		public String heavyDefence;
		public String flatArmour;
	}

	private static final String FILE = "monsterdata.csv";
	private static final int FIELDS = 21;

	private final Map<Integer, Monster> byId;

	private MonsterData(Map<Integer, Monster> byId)
	{
		this.byId = byId;
	}

	public static MonsterData load()
	{
		try (InputStream in = MonsterData.class.getResourceAsStream(FILE))
		{
			if (in == null)
			{
				return new MonsterData(Collections.emptyMap());
			}
			List<String> lines = new ArrayList<>();
			try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)))
			{
				for (String line = r.readLine(); line != null; line = r.readLine())
				{
					lines.add(line);
				}
			}
			return parse(lines);
		}
		catch (IOException e)
		{
			log.warn("Partybase: could not read the monster data", e);
			return new MonsterData(Collections.emptyMap());
		}
	}

	static MonsterData parse(List<String> lines)
	{
		Map<Integer, Monster> byId = new HashMap<>();
		for (String line : lines)
		{
			List<String> f = split(line);
			while (f.size() < FIELDS)
			{
				f.add("");
			}
			Monster m = new Monster();
			String name = clean(f.get(0));
			int hash = name.indexOf('#');
			m.name = hash < 0 ? name : name.substring(0, hash);
			m.form = hash < 0 ? null : name.substring(hash + 1);
			m.weakness = f.get(1).trim().isEmpty() ? "None" : clean(f.get(1));
			m.weaknessPercent = clean(f.get(2));
			m.magicDefence = clean(f.get(3));
			m.crushDefence = clean(f.get(4));
			m.stabDefence = clean(f.get(5));
			m.slashDefence = clean(f.get(6));
			m.standardDefence = clean(f.get(7));
			m.heavyDefence = clean(f.get(8));
			m.lightDefence = clean(f.get(9));
			m.maxHits = list(f.get(11));
			m.attackStyles = list(f.get(12));
			m.flatArmour = clean(f.get(13));
			m.hitpoints = clean(f.get(14));
			m.attack = clean(f.get(15));
			m.strength = clean(f.get(16));
			m.defence = clean(f.get(17));
			m.magic = clean(f.get(18));
			m.ranged = clean(f.get(19));
			m.attackSpeed = clean(f.get(20));
			for (String id : f.get(10).split(","))
			{
				try
				{
					byId.putIfAbsent(Integer.parseInt(id.trim()), m);
				}
				catch (NumberFormatException ignored)
				{
					// rows without an NPC id can't be looked up
				}
			}
		}
		return new MonsterData(byId);
	}

	/** A level from the data as a number; -1 when unknown ("?"). */
	public static int level(String value)
	{
		try
		{
			return Integer.parseInt(value.trim());
		}
		catch (NumberFormatException | NullPointerException e)
		{
			return -1;
		}
	}

	/** The monster with this NPC id, or null. */
	public Monster get(int npcId)
	{
		return byId.get(npcId);
	}

	public int size()
	{
		return byId.size();
	}

	/** Splits one CSV line; commas inside quotes stay in the field. */
	static List<String> split(String line)
	{
		List<String> out = new ArrayList<>();
		StringBuilder sb = new StringBuilder();
		boolean quoted = false;
		for (char c : line.toCharArray())
		{
			if (c == '"')
			{
				quoted = !quoted;
			}
			else if (c == ',' && !quoted)
			{
				out.add(sb.toString());
				sb.setLength(0);
			}
			else
			{
				sb.append(c);
			}
		}
		out.add(sb.toString());
		return out;
	}

	private static String clean(String s)
	{
		String t = s == null ? "" : s.trim();
		if (t.contains(","))
		{
			t = t.split(",")[0].trim();
		}
		return t.isEmpty() ? "?" : t;
	}

	private static List<String> list(String s)
	{
		List<String> out = new ArrayList<>();
		for (String part : s.split(","))
		{
			if (!part.trim().isEmpty())
			{
				out.add(part.trim());
			}
		}
		return out;
	}
}
