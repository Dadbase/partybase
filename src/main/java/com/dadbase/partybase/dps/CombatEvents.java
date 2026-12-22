/*
 * Copyright (c) 2026, tjeerocka <https://github.com/tjeerocka>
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
import com.dadbase.partybase.dps.model.AttackSource;
import com.dadbase.partybase.dps.model.CannonHits;
import com.dadbase.partybase.dps.model.Fight;
import com.dadbase.partybase.dps.model.FightTracker;
import com.dadbase.partybase.dps.model.HitAttributor;
import com.dadbase.partybase.dps.model.PlayerKind;
import com.dadbase.partybase.dps.model.TargetMatcher;
import com.dadbase.partybase.party.PartyLink;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.runelite.api.Actor;
import net.runelite.api.Client;
import net.runelite.api.Hitsplat;
import net.runelite.api.HitsplatID;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Projectile;
import net.runelite.api.WorldView;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.SpotanimID;
import net.runelite.api.gameval.VarPlayerID;

/**
 * Turns hitsplats into damage for the fight, and attacks (animations, spell casts, special
 * attacks) into the source of your hits and the owner of other players' hits. Client thread only.
 */
class CombatEvents
{
	private static final int EAT_ANIMATION = 829;

	private final Client client;
	private final PartyLink partyLink;
	private final PartybaseConfig config;
	private final FightTracker tracker;
	private final Bosses bosses;
	private final TargetMatcher matcher;
	private final LocalHealing healing;
	private final BarrowsTracker barrows;
	private final PartyManager party;
	private final PartyUpdates partyUpdates;

	private final HitAttributor attributor = new HitAttributor();
	private final AttackSource attackSource = new AttackSource();
	/** DROPCANNON value while your cannon stands. */
	private static final int CANNON_SET_UP = 4;
	/** Client cycles (20 ms) per game tick. */
	private static final int CYCLES_PER_TICK = 30;

	private int lastSpecEnergy = -1;
	private final CannonHits cannon = new CannonHits();
	/** The spec orb at the last tick: it turns off when the spec is done. */
	private boolean specOrbOn;
	/** Projectiles already seen: a projectile moves many times. */
	private final Set<Projectile> seenProjectiles = Collections.newSetFromMap(new WeakHashMap<>());
	private final MarkedTarget marked;

	CombatEvents(Client client, PartyLink partyLink, PartybaseConfig config, FightTracker tracker, Bosses bosses,
		TargetMatcher matcher, LocalHealing healing, BarrowsTracker barrows, PartyManager party,
		PartyUpdates partyUpdates, MarkedTarget marked)
	{
		this.marked = marked;
		this.client = client;
		this.partyLink = partyLink;
		this.config = config;
		this.tracker = tracker;
		this.bosses = bosses;
		this.matcher = matcher;
		this.healing = healing;
		this.barrows = barrows;
		this.party = party;
		this.partyUpdates = partyUpdates;
	}

	void hitsplatApplied(Actor actor, Hitsplat hitsplat)
	{
		long now = System.currentTimeMillis();
		if (actor instanceof NPC)
		{
			npcHit((NPC) actor, hitsplat, now);
		}
		else if (actor == client.getLocalPlayer())
		{
			localPlayerHit(hitsplat, now);
		}
		else if (actor instanceof Player && config.estimateOthers() && isGroupMode())
		{
			otherPlayerHit((Player) actor, hitsplat, now);
		}
	}

	private void npcHit(NPC npc, Hitsplat hitsplat, long now)
	{
		int type = hitsplat.getHitsplatType();
		int amount = hitsplat.getAmount();
		String key = TargetMatcher.key(client.getWorld(), npc.getIndex());
		String name = Names.clean(npc.getName());
		// the leader's marked target counts as a boss: the boss meter follows it and its death ends the fight
		boolean boss = bosses.isBoss(npc.getId(), name) || marked.is(key);
		WorldPoint pos = npc.getWorldLocation();
		if (pos != null)
		{
			matcher.seen(key, pos.getX(), pos.getY(), pos.getPlane());
		}

		if (hitsplat.isMine())
		{
			int tick = client.getTickCount();
			boolean miss = type == HitsplatID.BLOCK_ME || amount <= 0;
			boolean onYourTarget = client.getLocalPlayer() != null && client.getLocalPlayer().getInteracting() == npc;
			String source = cannon.isCannonHit(key, tick) ? CannonHits.CANNON
				: attackSource.sourceForHit(tick, healing.weaponName(), onYourTarget);
			// playerHit before seenHit, so the first hit of a fight is also seen
			tracker.playerHit(now, Names.localName(client), PlayerKind.LOCAL, key, npc.getId(), name, boss, amount, miss,
				source);
			tracker.seenHit(now, key, npc.getId(), name, boss, amount);
			barrows.hit(now, name);
			if (boss)
			{
				party.bossHit();
			}
			if (!miss)
			{
				healing.youHit(npc, amount, tick);
			}
			PartybaseDpsUpdate.Hit sent = new PartybaseDpsUpdate.Hit(npc.getIndex(), npc.getId(), name, amount, miss, boss, pos);
			sent.source = source;
			partyUpdates.addHit(sent);
		}
		else if (hitsplat.isOthers() && config.estimateOthers() && isGroupMode())
		{
			// party members send their own hits; without this setting other players are left out entirely
			tracker.seenHit(now, key, npc.getId(), name, boss, amount);
			String who = attributor.assign(client.getTickCount(), key);
			if (who != null && !party.isReporter(who, now) && !who.equals(Names.localName(client)))
			{
				tracker.estimateHit(now, who, key, amount, type == HitsplatID.BLOCK_OTHER || amount <= 0);
			}
		}
		else if (isEffect(type))
		{
			tracker.effectHit(now, key, npc.getId(), name, boss, amount);
		}
	}

	private void localPlayerHit(Hitsplat hitsplat, long now)
	{
		int amount = hitsplat.getAmount();
		if (amount <= 0 || !isDamageOnPlayer(hitsplat))
		{
			return;
		}
		healing.damageOnYou(amount);
		if (tracker.getCurrent() != null)
		{
			tracker.damageTaken(now, Names.localName(client), PlayerKind.LOCAL, amount);
			partyUpdates.addDamageTaken(amount);
		}
	}

	/** Damage on players without Partybase, seen from your client. */
	private void otherPlayerHit(Player player, Hitsplat hitsplat, long now)
	{
		String who = Names.clean(player.getName());
		if (who != null && hitsplat.getAmount() > 0 && isDamageOnPlayer(hitsplat) && !party.isReporter(who, now))
		{
			tracker.seenDamageTaken(now, who, hitsplat.getAmount());
		}
	}

	void animationChanged(Actor actor)
	{
		if (actor == null)
		{
			return;
		}
		int animation = actor.getAnimation();
		Actor target = actor.getInteracting();
		if (animation == -1 || animation == EAT_ANIMATION || !(target instanceof NPC))
		{
			return;
		}
		if (actor == client.getLocalPlayer())
		{
			int tick = client.getTickCount();
			String weapon = healing.weaponName();
			attackSource.attack(tick, weapon);
			boolean spec = specOrbOn || client.getVarpValue(VarPlayerID.SA_ATTACK) == 1;
			if (spec && weapon != null && weapon.startsWith("Soulreaper axe"))
			{
				// its spec costs no energy, so the energy drop below does not see it
				attackSource.specUsed(tick, weapon);
			}
		}
		else if (actor instanceof Player && config.estimateOthers() && isGroupMode())
		{
			String who = Names.clean(actor.getName());
			if (who != null)
			{
				attributor.attack(client.getTickCount(), who, TargetMatcher.key(client.getWorld(), ((NPC) target).getIndex()));
			}
		}
	}

	/** A "Cast" menu click on a target, such as "Ice Barrage -> Vorkath". */
	void spellCastClicked(int tick, String target)
	{
		attackSource.castClicked(tick, target);
	}

	/** A drop in special attack energy means a special attack was used. Drained stats come back slowly. */
	void tick(int tick)
	{
		specOrbOn = client.getVarpValue(VarPlayerID.SA_ATTACK) == 1;
		int spec = client.getVarpValue(VarPlayerID.SA_ENERGY);
		if (lastSpecEnergy >= 0 && spec < lastSpecEnergy)
		{
			attackSource.specUsed(tick, healing.weaponName());
		}
		lastSpecEnergy = spec;
	}

	void reset()
	{
		attributor.clear();
		attackSource.reset();
		lastSpecEnergy = -1;
		cannon.clear();
		seenProjectiles.clear();
	}

	/**
	 * A cannonball from your cannon: remember when it lands, so its hit counts as the cannon's.
	 */
	void projectileMoved(Projectile p)
	{
		if (!isCannonball(p.getId()) || !seenProjectiles.add(p) || !(p.getTargetActor() instanceof NPC)
			|| client.getVarpValue(VarPlayerID.DROPCANNON) != CANNON_SET_UP)
		{
			return;
		}
		// other players' cannons fire the same balls; yours stands on the 3x3 tiles from this corner
		WorldPoint corner = WorldPoint.fromCoord(client.getVarpValue(VarPlayerID.OWNEDMCANNON));
		WorldPoint from = p.getSourcePoint();
		if (from == null || from.getPlane() != corner.getPlane() || from.getX() - corner.getX() < 0
			|| from.getX() - corner.getX() > 2 || from.getY() - corner.getY() < 0 || from.getY() - corner.getY() > 2)
		{
			return;
		}
		NPC target = (NPC) p.getTargetActor();
		int landTick = client.getTickCount() + (p.getRemainingCycles() + CYCLES_PER_TICK - 1) / CYCLES_PER_TICK;
		cannon.fired(TargetMatcher.key(client.getWorld(), target.getIndex()), landTick);
	}

	private static boolean isCannonball(int projectileId)
	{
		return projectileId == SpotanimID.CANNONBALL_TRAVEL || projectileId == SpotanimID.CANNONBALL_TRAVEL_GRANITE
			|| projectileId == SpotanimID.CANNONBALL_TRAVEL_LEAGUE
			|| projectileId == SpotanimID.CANNONBALL_TRAVEL_GRANITE_LEAGUE;
	}

	/**
	 * Other players count in an instance, and in a party while you fight a boss
	 * (or always in a party when "others only when together" is off).
	 */
	private boolean isGroupMode()
	{
		WorldView wv = client.getTopLevelWorldView();
		if (wv != null && wv.isInstance())
		{
			return true;
		}
		if (!partyLink.isInParty())
		{
			return false;
		}
		Fight current = tracker.getCurrent();
		return !config.othersOnlyTogether() || (current != null && current.hasBossTarget());
	}

	/** Damage over time; the game does not say who caused it. */
	private static boolean isEffect(int type)
	{
		return type == HitsplatID.POISON || type == HitsplatID.VENOM || type == HitsplatID.DISEASE
			|| type == HitsplatID.BURN || type == HitsplatID.BLEED;
	}

	private static boolean isDamageOnPlayer(Hitsplat hitsplat)
	{
		int type = hitsplat.getHitsplatType();
		return hitsplat.isMine() || hitsplat.isOthers() || isEffect(type) || type == HitsplatID.DOOM;
	}
}
