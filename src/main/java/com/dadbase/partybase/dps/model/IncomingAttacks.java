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

/**
 * Works out what a hit on you came from. The game shows the damage but not who dealt it, so this remembers the
 * attacks aimed at you: projectiles with the tick they land, and attack animations. Pure Java, for tests.
 */
public class IncomingAttacks
{
	/** An attack animation can be this many ticks older than its hit. */
	private static final int REMEMBER_TICKS = 8;
	/** A melee hit shows on the tick of the animation or the one after. */
	private static final int MELEE_TICKS = 1;
	/** Ground attacks also hit the tiles around where they land. */
	private static final int SPLASH_TILES = 1;

	/** Where a hit came from. */
	public static final class Source
	{
		public final String name;
		public final boolean guess;

		Source(String name, boolean guess)
		{
			this.name = name;
			this.guess = guess;
		}
	}

	private static final class Attack
	{
		final String name;
		final int tick;
		final boolean projectile;
		/** A projectile aimed at a tile and not at you. */
		final boolean ground;
		final int x;
		final int y;

		Attack(String name, int tick, boolean projectile, boolean ground, int x, int y)
		{
			this.name = name;
			this.tick = tick;
			this.projectile = projectile;
			this.ground = ground;
			this.x = x;
			this.y = y;
		}
	}

	private final List<Attack> attacks = new ArrayList<>();

	/** Something facing you played an attack animation. */
	public void animation(int tick, String name)
	{
		add(tick, new Attack(name, tick, false, false, 0, 0));
	}

	/** A projectile aimed at you. */
	public void projectile(int tick, int landTick, String name)
	{
		add(tick, new Attack(name, landTick, true, false, 0, 0));
	}

	/** A projectile aimed at a tile. */
	public void groundProjectile(int tick, int landTick, String name, int x, int y)
	{
		add(tick, new Attack(name, landTick, true, true, x, y));
	}

	private void add(int tick, Attack a)
	{
		attacks.removeIf(old -> tick - old.tick > REMEMBER_TICKS);
		if (a.name != null)
		{
			attacks.add(a);
		}
	}

	/**
	 * @param x your tile, for attacks that land on the ground
	 * @param fallback the boss you are fighting, or null; used when no attack fits
	 * @return null when nothing fits
	 */
	public Source sourceOf(int tick, int x, int y, String fallback)
	{
		Source landed = pick(tick, x, y, true);
		if (landed != null)
		{
			return landed;
		}
		Source melee = pick(tick, x, y, false);
		if (melee != null)
		{
			return melee;
		}
		// nothing lands now: the attacker seen last, or else the boss
		Attack latest = null;
		for (Attack a : attacks)
		{
			if (!a.projectile && a.tick <= tick && tick - a.tick <= REMEMBER_TICKS && (latest == null || a.tick >= latest.tick))
			{
				latest = a;
			}
		}
		String name = latest != null ? latest.name : fallback;
		return name == null ? null : new Source(name, true);
	}

	/** The attack that lands on this tick; a guess when attacks of different monsters do. */
	private Source pick(int tick, int x, int y, boolean projectiles)
	{
		Attack best = null;
		boolean several = false;
		for (Attack a : attacks)
		{
			boolean fits = a.projectile == projectiles
				&& (projectiles ? Math.abs(tick - a.tick) <= 1 : a.tick <= tick && tick - a.tick <= MELEE_TICKS)
				&& (!a.ground || Math.max(Math.abs(a.x - x), Math.abs(a.y - y)) <= SPLASH_TILES);
			if (!fits)
			{
				continue;
			}
			several |= best != null && !best.name.equals(a.name);
			if (best == null || Math.abs(tick - a.tick) < Math.abs(tick - best.tick))
			{
				best = a;
			}
		}
		return best == null ? null : new Source(best.name, several);
	}

	public void clear()
	{
		attacks.clear();
	}
}
