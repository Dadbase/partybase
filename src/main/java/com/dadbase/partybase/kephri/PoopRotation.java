/*
 * Copyright (c) 2023, ElOsoGroso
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
package com.dadbase.partybase.kephri;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Who should take the next Kephri dung attack ("who's gonna poop"), ported from Who's Gonna Poop. Members are in
 * the order of the Tombs of Amascut party orbs, which is the same on every client, so everyone works out the same
 * pooper without party messages. One or two members poop at a time; advancing moves on to the next living ones,
 * wrapping round. Pure Java, so it can be tested.
 */
class PoopRotation
{
	private final List<String> members = new ArrayList<>();
	private final Set<Integer> dead = new HashSet<>();
	/** Current poopers, as member indexes in rotation order. */
	private final List<Integer> current = new ArrayList<>();
	private int count = 1;

	/** A new member list (a new raid or a changed party): starts again from the first orb. */
	void setMembers(List<String> names)
	{
		members.clear();
		members.addAll(names);
		dead.clear();
		restart();
	}

	List<String> members()
	{
		return Collections.unmodifiableList(members);
	}

	/** 1 or 2 members poop at a time. */
	void setCount(int poopers)
	{
		count = Math.max(1, Math.min(2, poopers));
		while (current.size() > count)
		{
			current.remove(current.size() - 1);
		}
		while (current.size() < Math.min(count, alive()))
		{
			int next = nextAlive(current.isEmpty() ? -1 : current.get(current.size() - 1), current);
			if (next < 0)
			{
				break;
			}
			current.add(next);
		}
	}

	/** The next phase: the next living members after the current ones. Nothing changes when everyone already poops. */
	void advance()
	{
		if (current.isEmpty() || alive() <= count)
		{
			return;
		}
		int from = current.get(current.size() - 1);
		current.clear();
		for (int i = 0; i < count; i++)
		{
			int next = nextAlive(from, current);
			if (next < 0)
			{
				break;
			}
			current.add(next);
			from = next;
		}
	}

	/** A member died: a pooper's turn passes to the next living member. When everyone is dead it starts again. */
	void died(String name)
	{
		int index = indexOf(name);
		if (index < 0)
		{
			return;
		}
		dead.add(index);
		if (alive() == 0)
		{
			dead.clear();
			restart();
			return;
		}
		int at = current.indexOf(index);
		if (at >= 0)
		{
			current.remove(at);
			int next = nextAlive(index, current);
			if (next >= 0)
			{
				current.add(at, next);
			}
		}
	}

	/** The names of the current poopers. */
	List<String> poopers()
	{
		List<String> out = new ArrayList<>();
		for (int i : current)
		{
			out.add(members.get(i));
		}
		return out;
	}

	boolean isPooper(int memberIndex)
	{
		return current.contains(memberIndex);
	}

	private void restart()
	{
		current.clear();
		for (int i = 0; i < members.size() && current.size() < count; i++)
		{
			current.add(i);
		}
	}

	private int alive()
	{
		return members.size() - dead.size();
	}

	/** The first living member after {@code from} (wrapping) who isn't in {@code skip}, or -1. */
	private int nextAlive(int from, List<Integer> skip)
	{
		int n = members.size();
		for (int step = 1; step <= n; step++)
		{
			int i = ((from + step) % n + n) % n;
			if (!dead.contains(i) && !skip.contains(i))
			{
				return i;
			}
		}
		return -1;
	}

	private int indexOf(String name)
	{
		for (int i = 0; i < members.size(); i++)
		{
			if (members.get(i).equalsIgnoreCase(name))
			{
				return i;
			}
		}
		return -1;
	}
}
