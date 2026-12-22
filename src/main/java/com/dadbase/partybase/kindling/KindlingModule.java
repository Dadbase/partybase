/*
 * Copyright (c) 2026, Zootum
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
package com.dadbase.partybase.kindling;

import com.dadbase.partybase.PartybaseConfig;
import com.dadbase.partybase.PartybaseModule;
import com.dadbase.partybase.PartybasePlugin;
import com.dadbase.partybase.party.PartyLink;
import com.dadbase.partybase.party.PartybaseMember;
import com.dadbase.partybase.party.events.PartybasePartyChanged;
import com.dadbase.partybase.party.events.PartybaseUserPart;
import com.dadbase.partybase.party.events.PartybaseUserSync;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.NPC;
import net.runelite.api.ObjectComposition;
import net.runelite.api.Player;
import net.runelite.api.Tile;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.HitsplatApplied;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.Text;

/**
 * Chambers of Xeric, Ice Demon room: how much kindling the team has put in each brazier, and who still carries
 * kindling (ported from Team Kindling Tracker, BSD 2-Clause, Copyright (c) 2026, Zootum). Kindling that leaves your
 * inventory counts for the brazier nearest you, unless you just dropped it. Client thread only, apart from the
 * getters the overlays read.
 */
@Singleton
public class KindlingModule implements PartybaseModule
{
	/** The Ice Demon room has four braziers. */
	static final int MAX_BRAZIERS = 4;
	/** A kindling decrease this many ticks after a Drop click is a drop, not a feed. */
	private static final int DROP_WINDOW_TICKS = 2;

	@Inject
	private Client client;

	@Inject
	private PartyLink party;

	@Inject
	private PartybaseConfig config;

	@Inject
	private OverlayManager overlayManager;

	private BrazierOverlay brazierOverlay;
	private KindlingPanelOverlay panelOverlay;
	private KindlingHeadOverlay headOverlay;

	private volatile boolean inRoom;
	private NPC iceDemon;
	/** The demon thawed (took damage) or died: the kindling counts over heads stop showing. */
	private volatile boolean kindlingOver;
	/** Brazier template tiles, sorted; the index is the same on every client. */
	private final List<WorldPoint> brazierTiles = new ArrayList<>();
	/** The live brazier objects by template tile, for drawing. */
	private final Map<WorldPoint, GameObject> brazierObjects = new ConcurrentHashMap<>();
	private final int[] localCounts = new int[MAX_BRAZIERS];
	private final Map<Long, int[]> remoteCounts = new ConcurrentHashMap<>();
	private volatile int localKindling;
	private final Map<Long, Integer> remoteKindling = new ConcurrentHashMap<>();
	private int lastDropTick = -100;
	private final Map<Integer, Boolean> kindlingIds = new HashMap<>();

	@Override
	public void startUp(PartybasePlugin plugin)
	{
		brazierOverlay = new BrazierOverlay(this, config);
		panelOverlay = new KindlingPanelOverlay(this, config);
		headOverlay = new KindlingHeadOverlay(client, this, config);
		overlayManager.add(brazierOverlay);
		overlayManager.add(panelOverlay);
		overlayManager.add(headOverlay);
		party.registerMessage(PartybaseKindlingBraziers.class);
		party.registerMessage(PartybaseKindlingInventory.class);
	}

	@Override
	public void shutDown()
	{
		party.unregisterMessage(PartybaseKindlingInventory.class);
		party.unregisterMessage(PartybaseKindlingBraziers.class);
		overlayManager.remove(brazierOverlay);
		overlayManager.remove(panelOverlay);
		overlayManager.remove(headOverlay);
		leaveRoom();
		remoteCounts.clear();
		remoteKindling.clear();
	}

	// ---- the room ----

	private boolean inRaid()
	{
		return client.getVarbitValue(VarbitID.RAIDS_CLIENT_INDUNGEON) == 1;
	}

	private static boolean isIceDemon(NPC npc)
	{
		return npc.getName() != null && npc.getName().toLowerCase().contains("ice demon");
	}

	private boolean isBrazier(int objectId)
	{
		ObjectComposition c = client.getObjectDefinition(objectId);
		if (c == null)
		{
			return false;
		}
		// lit and unlit braziers are impostors of one object
		String name = c.getImpostorIds() != null && c.getImpostor() != null ? c.getImpostor().getName() : c.getName();
		return name != null && name.toLowerCase().contains("brazier");
	}

	@Subscribe
	public void onNpcSpawned(NpcSpawned e)
	{
		if (config.kindlingEnabled() && isIceDemon(e.getNpc()))
		{
			iceDemon = e.getNpc();
			if (!inRoom)
			{
				enterRoom();
			}
			scanScene();
		}
	}

	@Subscribe
	public void onNpcDespawned(NpcDespawned e)
	{
		if (e.getNpc() != iceDemon)
		{
			return;
		}
		// dead: the room is done, so nothing lingers into later rooms; alive: just a scene reload
		if (e.getNpc().isDead())
		{
			leaveRoom();
		}
		else
		{
			iceDemon = null;
		}
	}

	@Subscribe
	public void onHitsplatApplied(HitsplatApplied e)
	{
		// the demon is frozen until thawed: its first damage ends the kindling part
		if (iceDemon != null && e.getActor() == iceDemon && e.getHitsplat().getAmount() > 0)
		{
			kindlingOver = true;
		}
	}

	@Subscribe
	public void onGameObjectSpawned(GameObjectSpawned e)
	{
		// other rooms have braziers too: only track them once the Ice Demon is here
		if (inRoom && isBrazier(e.getGameObject().getId()))
		{
			addBrazier(e.getGameObject());
		}
	}

	@Subscribe
	public void onGameObjectDespawned(GameObjectDespawned e)
	{
		LocalPoint lp = e.getGameObject().getLocalLocation();
		if (lp != null)
		{
			WorldPoint tile = WorldPoint.fromLocalInstance(client, lp);
			brazierObjects.remove(tile, e.getGameObject());
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged e)
	{
		if (e.getGameState() == GameState.LOADING)
		{
			brazierObjects.clear();
		}
		else if (e.getGameState() == GameState.LOGGED_IN)
		{
			scanScene();
		}
	}

	@Subscribe
	public void onGameTick(GameTick e)
	{
		if (inRoom && !inRaid())
		{
			leaveRoom();
			return;
		}
		if (!config.kindlingEnabled())
		{
			return;
		}
		if (!inRoom && inRaid())
		{
			// enabled or reloaded inside the room: the demon spawned before we looked
			findDemon();
		}
		if (inRoom && brazierObjects.isEmpty())
		{
			scanScene();
		}
		if (inRoom && !kindlingOver && iceDemon == null)
		{
			findDemon();
		}
	}

	private void findDemon()
	{
		WorldView wv = client.getTopLevelWorldView();
		if (wv == null)
		{
			return;
		}
		for (NPC npc : wv.npcs())
		{
			if (npc != null && isIceDemon(npc))
			{
				iceDemon = npc;
				if (!inRoom)
				{
					enterRoom();
					scanScene();
				}
				return;
			}
		}
	}

	private void scanScene()
	{
		WorldView wv = client.getTopLevelWorldView();
		if (!inRoom || client.getGameState() != GameState.LOGGED_IN || wv == null || wv.getScene() == null)
		{
			return;
		}
		for (Tile[] row : wv.getScene().getTiles()[wv.getPlane()])
		{
			for (Tile tile : row)
			{
				if (tile == null)
				{
					continue;
				}
				for (GameObject obj : tile.getGameObjects())
				{
					if (obj != null && isBrazier(obj.getId()))
					{
						addBrazier(obj);
					}
				}
			}
		}
	}

	private void addBrazier(GameObject obj)
	{
		LocalPoint lp = obj.getLocalLocation();
		if (lp == null)
		{
			return;
		}
		WorldPoint tile = WorldPoint.fromLocalInstance(client, lp);
		brazierObjects.put(tile, obj);
		synchronized (brazierTiles)
		{
			if (!brazierTiles.contains(tile) && brazierTiles.size() < MAX_BRAZIERS)
			{
				brazierTiles.add(tile);
				brazierTiles.sort(Comparator.comparingInt(WorldPoint::getY).thenComparingInt(WorldPoint::getX));
			}
		}
	}

	private void enterRoom()
	{
		inRoom = true;
		kindlingOver = false;
		// a new attempt: everyone starts at zero
		Arrays.fill(localCounts, 0);
		remoteCounts.clear();
		sendCounts();
	}

	private void leaveRoom()
	{
		inRoom = false;
		synchronized (brazierTiles)
		{
			brazierTiles.clear();
		}
		brazierObjects.clear();
		iceDemon = null;
		kindlingOver = false;
	}

	// ---- kindling ----

	private boolean isKindling(int itemId)
	{
		return kindlingIds.computeIfAbsent(itemId, id ->
		{
			ItemComposition c = client.getItemDefinition(id);
			return c != null && "Kindling".equalsIgnoreCase(c.getName());
		});
	}

	@Subscribe
	public void onMenuOptionClicked(MenuOptionClicked e)
	{
		// teams drop kindling for someone else to pick up: a drop is not a feed
		if (inRoom && "Drop".equalsIgnoreCase(e.getMenuOption()) && e.getMenuTarget() != null
			&& Text.removeTags(e.getMenuTarget()).toLowerCase().contains("kindling"))
		{
			lastDropTick = client.getTickCount();
		}
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged e)
	{
		if (e.getContainerId() != InventoryID.INV)
		{
			return;
		}
		ItemContainer inv = e.getItemContainer();
		int count = 0;
		for (Item item : inv.getItems())
		{
			if (item.getId() > 0 && isKindling(item.getId()))
			{
				count += item.getQuantity();
			}
		}
		int change = count - localKindling;
		if (change == 0)
		{
			return;
		}
		localKindling = count;
		if (change < 0 && inRoom && client.getTickCount() - lastDropTick > DROP_WINDOW_TICKS)
		{
			int brazier = nearestBrazier();
			if (brazier >= 0)
			{
				localCounts[brazier] += -change;
				sendCounts();
			}
		}
		if (inRaid())
		{
			sendInventory();
		}
	}

	private int nearestBrazier()
	{
		Player me = client.getLocalPlayer();
		if (me == null || me.getLocalLocation() == null)
		{
			return -1;
		}
		WorldPoint here = WorldPoint.fromLocalInstance(client, me.getLocalLocation());
		int best = -1;
		int bestDistance = Integer.MAX_VALUE;
		synchronized (brazierTiles)
		{
			for (int i = 0; i < brazierTiles.size(); i++)
			{
				int d = brazierTiles.get(i).distanceTo(here);
				if (d < bestDistance)
				{
					bestDistance = d;
					best = i;
				}
			}
		}
		return best;
	}

	// ---- the party ----

	private void sendCounts()
	{
		if (party.isInParty())
		{
			party.send(new PartybaseKindlingBraziers(localCounts.clone()));
		}
	}

	private void sendInventory()
	{
		if (party.isInParty())
		{
			party.send(new PartybaseKindlingInventory(localKindling));
		}
	}

	private boolean isSelf(long memberId)
	{
		PartybaseMember local = party.getLocalMember();
		return local != null && local.getMemberId() == memberId;
	}

	@Subscribe
	public void onPartybaseKindlingBraziers(PartybaseKindlingBraziers m)
	{
		if (!isSelf(m.getMemberId()) && m.getCounts() != null)
		{
			remoteCounts.put(m.getMemberId(), Arrays.copyOf(m.getCounts(), MAX_BRAZIERS));
		}
	}

	@Subscribe
	public void onPartybaseKindlingInventory(PartybaseKindlingInventory m)
	{
		if (!isSelf(m.getMemberId()))
		{
			remoteKindling.put(m.getMemberId(), m.getCount());
		}
	}

	@Subscribe
	public void onPartybaseUserSync(PartybaseUserSync e)
	{
		// someone joined: send them our counts
		if (inRoom)
		{
			sendCounts();
			sendInventory();
		}
	}

	@Subscribe
	public void onPartybaseUserPart(PartybaseUserPart e)
	{
		remoteCounts.remove(e.getMemberId());
		remoteKindling.remove(e.getMemberId());
	}

	@Subscribe
	public void onPartybasePartyChanged(PartybasePartyChanged e)
	{
		remoteCounts.clear();
		remoteKindling.clear();
	}

	// ---- read by the overlays (any thread) ----

	boolean isInRoom()
	{
		return inRoom;
	}

	/** The kindling counts over heads and in the panel show until the demon thaws. */
	boolean isKindlingPhase()
	{
		return inRoom && !kindlingOver;
	}

	/** Each brazier object on screen with the party's total in it. */
	Map<GameObject, Integer> brazierTotals()
	{
		Map<GameObject, Integer> out = new HashMap<>();
		synchronized (brazierTiles)
		{
			for (int i = 0; i < brazierTiles.size(); i++)
			{
				GameObject obj = brazierObjects.get(brazierTiles.get(i));
				if (obj != null)
				{
					int total = localCounts[i];
					for (int[] counts : remoteCounts.values())
					{
						total += counts[i];
					}
					out.put(obj, total);
				}
			}
		}
		return out;
	}

	/** Player name to the kindling they carry, you and party members. */
	Map<String, Integer> kindlingByName()
	{
		Map<String, Integer> out = new HashMap<>();
		Player me = client.getLocalPlayer();
		if (me != null && me.getName() != null)
		{
			out.put(Text.sanitize(me.getName()), localKindling);
		}
		for (Map.Entry<Long, Integer> e : remoteKindling.entrySet())
		{
			PartybaseMember m = party.getMemberById(e.getKey());
			if (m != null && m.getDisplayName() != null)
			{
				out.put(Text.sanitize(m.getDisplayName()), e.getValue());
			}
		}
		return out;
	}
}
