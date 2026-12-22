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

import com.dadbase.partybase.PartybaseModule;
import com.dadbase.partybase.PartybasePlugin;
import com.dadbase.partybase.defence.DefenceLevels;
import com.dadbase.partybase.defence.DefenceModule;
import com.dadbase.partybase.defence.DefencePlanner;
import com.dadbase.partybase.dps.DpsModule;
import com.dadbase.partybase.dps.model.TargetMeters;
import com.dadbase.partybase.party.PartyLink;
import java.awt.Color;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.GameTick;
import net.runelite.client.eventbus.Subscribe;

/**
 * The Targets tab: the party's targets as cards (marked NPCs, the leader's current target, and the other monsters
 * of the fight, which covers fights with several bosses at once). The tab opens on the newest of the latest mark
 * and the leader's target; clicking a card focuses it. The focused target's 3D model is drawn at the top.
 */
@Singleton
public class TargetsModule implements PartybaseModule
{
	/** Cards shown at most. */
	static final int MAX_CARDS = 12;
	/** Model copies per second while the tab is shown. */
	private static final int MODEL_FPS = 20;

	/** Everything one card shows, built on the client thread. */
	static final class Card
	{
		String key;
		int npcId;
		String name;
		ImageIcon icon;
		Color color;
		boolean marked;
		/** Removing the card also unmarks it, for the party: it is marked and you lead (or play solo). */
		boolean unmarks;
		boolean leaders;
		MonsterData.Monster stats;
		int defenceBase = -1;
		int defenceNow = -1;
		int floor;
		DefencePlanner.Plan best;
		DefencePlanner.Plan allAtOnce;
		Map<DefencePlanner.Weapon, List<String>> carriers = new LinkedHashMap<>();
		List<TargetMeters.Meter> meters = new ArrayList<>();
	}

	@Inject
	private Client client;

	@Inject
	private DpsModule dps;

	@Inject
	private DefenceModule defence;

	@Inject
	private PartyLink partyLink;

	private PartybasePlugin plugin;
	private MonsterData monsters;
	private TargetModelCapture capture;
	private TargetsPanel panel;
	private volatile boolean shown;
	/** The focused card; changed by a click, or when a newer mark or leader target appears. */
	private volatile String focus;
	private volatile boolean refreshPending;
	private String lastAuto;
	private long lastCaptureNanos;
	private final Map<String, Card> lastCards = new LinkedHashMap<>();
	/** Cards removed by hand, with when; one comes back when it is marked or hit after that. */
	private final Map<String, Long> removed = new ConcurrentHashMap<>();

	@Override
	public void startUp(PartybasePlugin plugin)
	{
		this.plugin = plugin;
		monsters = MonsterData.load();
		capture = new TargetModelCapture(client);
		panel = new TargetsPanel(this);
	}

	@Override
	public void shutDown()
	{
		shown = false;
		if (panel != null)
		{
			panel.shutDown();
		}
		panel = null;
		capture = null;
		lastCards.clear();
		removed.clear();
	}

	/** The Targets tab; null while stopped. */
	public JComponent getPanel()
	{
		return panel;
	}

	/** The tab came on or went off screen. Swing thread. */
	public void setPanelVisible(boolean visible)
	{
		shown = visible;
		if (visible)
		{
			refreshSoon();
		}
	}

	/** A card was clicked. Swing thread. */
	void focus(String key)
	{
		focus = key;
	}

	/**
	 * The card's x was clicked: the card leaves the tab until its monster is marked or hit again, and a mark you may
	 * change is removed too. Swing thread.
	 */
	void remove(Card c)
	{
		removed.put(c.key, System.currentTimeMillis());
		if (c.unmarks)
		{
			dps.clearMark(c.key);
		}
		if (c.key.equals(focus))
		{
			focus = null;
		}
		refreshSoon();
	}

	/** The focused card's target key, or null. */
	String focusKey()
	{
		return focus;
	}

	/** Rebuilds the cards on the next client tick, after a click or when the tab opens. */
	void refreshSoon()
	{
		refreshPending = true;
	}

	@Subscribe
	public void onGameTick(GameTick e)
	{
		if (!shown || panel == null || client.getTickCount() % 2 != 0)
		{
			return;
		}
		refresh();
	}

	private void refresh()
	{
		refreshPending = false;
		List<Card> cards = buildCards();
		TargetsPanel p = panel;
		String f = focus;
		SwingUtilities.invokeLater(() -> p.update(cards, f));
	}

	/** Copies the focused target's model a few times a second while the tab is shown. */
	@Subscribe
	public void onClientTick(ClientTick e)
	{
		if (!shown || panel == null || capture == null)
		{
			return;
		}
		if (refreshPending)
		{
			refresh();
		}
		long now = System.nanoTime();
		if (now - lastCaptureNanos < 1_000_000_000L / MODEL_FPS)
		{
			return;
		}
		lastCaptureNanos = now;
		String key = focus;
		Card card = key == null ? null : lastCards.get(key);
		TargetModelCapture.Frame frame = card == null ? null : capture.capture(card.key, card.npcId, card.name);
		if (frame == TargetModelCapture.UNCHANGED)
		{
			return;
		}
		TargetsPanel p = panel;
		SwingUtilities.invokeLater(() -> p.showModel(key, frame));
	}

	/** Client thread. */
	List<Card> buildCards()
	{
		long now = System.currentTimeMillis();
		Map<String, Card> cards = new LinkedHashMap<>();
		List<DpsModule.TargetRef> marked = shown(dps.markedTargets());
		DpsModule.TargetRef leader = dps.leaderTarget();
		if (leader != null && !shown(leader))
		{
			leader = null;
		}

		// the tab opens on whichever is newer: the latest mark or the leader's target
		DpsModule.TargetRef auto = marked.isEmpty() ? leader
			: leader == null || marked.get(0).atMs >= leader.atMs ? marked.get(0) : leader;
		String autoKey = auto == null ? null : auto.key;
		if (autoKey != null && !autoKey.equals(lastAuto))
		{
			focus = autoKey;
		}
		lastAuto = autoKey;

		boolean canMark = dps.canMark();
		for (DpsModule.TargetRef r : marked)
		{
			Card c = card(cards, r);
			c.marked = true;
			c.unmarks = canMark && r.icon != null;
		}
		if (leader != null)
		{
			card(cards, leader).leaders = true;
		}
		for (DpsModule.TargetRef r : shown(dps.fightTargets(MAX_CARDS)))
		{
			card(cards, r);
		}
		List<DefencePlanner.Member> party = partyLink.isInParty()
			? PartyGear.fromParty(plugin.getPartyMembers().values()) : PartyGear.fromClient(client);
		// one pass over the fight for every card's meters
		Map<String, List<TargetMeters.Meter>> meters = dps.metersByTarget(now);
		List<Card> out = new ArrayList<>();
		for (Card c : cards.values())
		{
			if (out.size() >= MAX_CARDS)
			{
				break;
			}
			fill(c, party, meters);
			out.add(c);
		}
		if (focus == null && !out.isEmpty())
		{
			focus = out.get(0).key;
		}
		lastCards.clear();
		out.forEach(c -> lastCards.put(c.key, c));
		return out;
	}

	/** False while the target was removed by hand and has not been marked or hit since. */
	private boolean shown(DpsModule.TargetRef r)
	{
		Long at = removed.get(r.key);
		if (at == null)
		{
			return true;
		}
		if (r.atMs > at)
		{
			removed.remove(r.key);
			return true;
		}
		return false;
	}

	private List<DpsModule.TargetRef> shown(List<DpsModule.TargetRef> refs)
	{
		List<DpsModule.TargetRef> out = new ArrayList<>();
		for (DpsModule.TargetRef r : refs)
		{
			if (shown(r))
			{
				out.add(r);
			}
		}
		return out;
	}

	private static Card card(Map<String, Card> cards, DpsModule.TargetRef r)
	{
		Card c = cards.get(r.key);
		if (c == null)
		{
			c = new Card();
			c.key = r.key;
			c.npcId = r.npcId;
			c.name = r.name == null ? "Unknown" : r.name;
			cards.put(r.key, c);
		}
		if (c.icon == null && r.icon != null)
		{
			c.icon = r.icon;
			c.color = r.color;
		}
		return c;
	}

	private void fill(Card c, List<DefencePlanner.Member> party, Map<String, List<TargetMeters.Meter>> meters)
	{
		c.stats = monsters.get(c.npcId);
		DefenceLevels levels = defenceOf(c);
		if (levels != null)
		{
			c.defenceBase = levels.base;
			c.floor = levels.floor;
			c.defenceNow = levels.current;
			DefencePlanner planner = DefencePlanner.of(c.name, levels);
			c.best = planner.best(c.defenceNow, party);
			c.allAtOnce = planner.allAtOnce(c.defenceNow, party);
			c.carriers = DefencePlanner.carriers(party);
		}
		c.meters = meters.getOrDefault(c.key, new ArrayList<>());
	}

	/**
	 * The card's defence from the defence tracker (live for bosses it follows); for other monsters their Defence
	 * level from the monster data, with no floor. Null when neither knows it.
	 */
	private DefenceLevels defenceOf(Card c)
	{
		int colon = c.key.indexOf(':');
		try
		{
			int world = Integer.parseInt(c.key.substring(0, colon));
			int npcIndex = Integer.parseInt(c.key.substring(colon + 1));
			DefenceLevels tracked = defence.levelsOf(world, npcIndex, c.name);
			if (tracked != null)
			{
				return tracked;
			}
		}
		catch (NumberFormatException | IndexOutOfBoundsException ignored)
		{
			// not a world:npcIndex key: use the monster data
		}
		int level = c.stats == null ? -1 : MonsterData.level(c.stats.defence);
		int magic = c.stats == null ? 0 : Math.max(0, MonsterData.level(c.stats.magic));
		return level < 0 ? null : new DefenceLevels(level, level, 0, false, false, false, magic);
	}
}
