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

import com.dadbase.partybase.PartybaseConfig;
import com.dadbase.partybase.dps.model.Death;
import com.dadbase.partybase.dps.model.Fight;
import com.dadbase.partybase.dps.model.FightTracker;
import com.dadbase.partybase.dps.model.IncomingAttacks;
import com.dadbase.partybase.dps.model.PlayerKind;
import com.dadbase.partybase.dps.model.TargetStats;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import net.runelite.api.Actor;
import net.runelite.api.Client;
import net.runelite.api.Hitsplat;
import net.runelite.api.HitsplatID;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Projectile;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.VarbitID;

/**
 * Watches for deaths. Your own comes with your last hits and is sent to the party; players without Partybase are
 * only seen dying. Client thread only.
 */
class DeathWatch
{
	/** Client cycles (20 ms) per game tick. */
	private static final int CYCLES_PER_TICK = 30;
	/** Older hits have nothing to do with the death. */
	private static final int HIT_TICKS = 50;

	private static final class Taken
	{
		final int tick;
		final int amount;
		final String source;
		final boolean guess;

		Taken(int tick, int amount, String source, boolean guess)
		{
			this.tick = tick;
			this.amount = amount;
			this.source = source;
			this.guess = guess;
		}
	}

	private final Client client;
	private final PartybaseConfig config;
	private final FightTracker tracker;
	private final PartyManager party;
	private final PartyUpdates partyUpdates;

	private final IncomingAttacks incoming = new IncomingAttacks();
	/** Your last hits taken, newest first. */
	private final Deque<Taken> taken = new ArrayDeque<>();
	/** Projectiles already seen: a projectile moves many times. */
	private final Set<Projectile> seenProjectiles = Collections.newSetFromMap(new WeakHashMap<>());
	/** You died this tick; counted at the end of it, when all its hits are in. */
	private boolean died;

	DeathWatch(Client client, PartybaseConfig config, FightTracker tracker, PartyManager party, PartyUpdates partyUpdates)
	{
		this.client = client;
		this.config = config;
		this.tracker = tracker;
		this.party = party;
		this.partyUpdates = partyUpdates;
	}

	void animationChanged(Actor actor)
	{
		Player me = client.getLocalPlayer();
		if (actor == null || actor == me || me == null || actor.getAnimation() == -1 || actor.getInteracting() != me
			|| !canHurtYou(actor))
		{
			return;
		}
		incoming.animation(client.getTickCount(), Names.clean(actor.getName()));
	}

	void projectileMoved(Projectile p)
	{
		Actor source = p.getSourceActor();
		Player me = client.getLocalPlayer();
		if (source == null || source == me || me == null || !canHurtYou(source) || !seenProjectiles.add(p))
		{
			return;
		}
		int tick = client.getTickCount();
		int landTick = tick + (p.getRemainingCycles() + CYCLES_PER_TICK - 1) / CYCLES_PER_TICK;
		String name = Names.clean(source.getName());
		Actor target = p.getTargetActor();
		WorldPoint tile = p.getTargetPoint();
		if (target == me)
		{
			incoming.projectile(tick, landTick, name);
		}
		else if (target == null && tile != null)
		{
			incoming.groundProjectile(tick, landTick, name, tile.getX(), tile.getY());
		}
	}

	/** Other players only hurt you in the Wilderness; elsewhere they are healing you or casting Vengeance. */
	private boolean canHurtYou(Actor actor)
	{
		return actor instanceof NPC || client.getVarbitValue(VarbitID.INSIDE_WILDERNESS) == 1;
	}

	void hitsplatApplied(Actor actor, Hitsplat hitsplat)
	{
		if (actor == null || actor != client.getLocalPlayer() || hitsplat.getAmount() <= 0
			|| !CombatEvents.isDamageOnPlayer(hitsplat))
		{
			return;
		}
		int tick = client.getTickCount();
		String effect = effectName(hitsplat.getHitsplatType());
		if (effect != null)
		{
			add(new Taken(tick, hitsplat.getAmount(), effect, false));
			return;
		}
		WorldPoint at = actor.getWorldLocation();
		IncomingAttacks.Source source = incoming.sourceOf(tick, at == null ? 0 : at.getX(), at == null ? 0 : at.getY(),
				onlyBoss());
		add(new Taken(tick, hitsplat.getAmount(), source == null ? null : source.name, source != null && source.guess));
	}

	private void add(Taken t)
	{
		taken.addFirst(t);
		if (taken.size() > Death.MAX_HITS)
		{
			taken.removeLast();
		}
	}

	/** The living boss of the running fight when there is just one, else null. */
	private String onlyBoss()
	{
		Fight fight = tracker.getCurrent();
		String name = null;
		if (fight != null)
		{
			for (TargetStats t : fight.targets.values())
			{
				if (!t.boss || !t.engaged || t.died || t.gone)
				{
					continue;
				}
				if (name != null && !name.equals(t.name))
				{
					return null;
				}
				name = t.name;
			}
		}
		return name;
	}

	private static String effectName(int type)
	{
		switch (type)
		{
			case HitsplatID.POISON:
				return "Poison";
			case HitsplatID.VENOM:
				return "Venom";
			case HitsplatID.DISEASE:
				return "Disease";
			case HitsplatID.BURN:
				return "Burn";
			case HitsplatID.BLEED:
				return "Bleed";
			case HitsplatID.DOOM:
				return "Doom";
			default:
				return null;
		}
	}

	void actorDied(Actor actor)
	{
		if (!(actor instanceof Player))
		{
			return;
		}
		if (actor == client.getLocalPlayer())
		{
			died = true;
			return;
		}
		// party members send their own death, with the hits
		long now = System.currentTimeMillis();
		String who = Names.clean(actor.getName());
		if (who != null && config.estimateOthers() && !party.isReporter(who, now))
		{
			tracker.playerDied(now, who, PlayerKind.ESTIMATE, Collections.emptyList());
		}
	}

	/** The end of a game tick, before the party update is sent. */
	void tick(long now, int tick)
	{
		if (!died)
		{
			return;
		}
		died = false;
		List<Death.Hit> hits = new ArrayList<>();
		for (Taken t : taken)
		{
			if (tick - t.tick <= HIT_TICKS)
			{
				hits.add(new Death.Hit(t.amount, t.source, t.guess, Math.max(0, tick - t.tick) * Fight.TICK_MS));
			}
		}
		taken.clear();
		incoming.clear();
		tracker.playerDied(now, Names.localName(client), PlayerKind.LOCAL, hits);
		partyUpdates.addDeath(hits);
	}

	void reset()
	{
		died = false;
		taken.clear();
		incoming.clear();
		seenProjectiles.clear();
	}
}
