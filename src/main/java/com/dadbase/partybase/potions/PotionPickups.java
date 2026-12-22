/*
 * Copyright (c) 2025, DTKBRS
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
package com.dadbase.partybase.potions;

import com.dadbase.partybase.party.PartyLink;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Tile;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.MenuOptionClicked;

/**
 * Who dropped each raid potion on the ground, and who picked it up (ported from Party Potion Tracker's
 * PickupManager). A pickup is your Take click on a potion followed by that potion appearing in your inventory.
 * Client thread, apart from {@link #find}, which the overlay reads.
 */
class PotionPickups
{
	/** A Take click counts for an inventory change this many ticks later. */
	private static final int PICKUP_TIMEOUT_TICKS = 5;

	/** One potion on the ground and who dropped it. */
	static final class Drop
	{
		final int itemId;
		final WorldPoint point;
		final String owner;

		Drop(int itemId, WorldPoint point, String owner)
		{
			this.itemId = itemId;
			this.point = point;
			this.owner = owner;
		}

		boolean matches(int itemId, WorldPoint point)
		{
			return this.itemId == itemId && this.point.equals(point);
		}
	}

	private static final class Expected
	{
		final int itemId;
		final WorldPoint point;
		final String picker;
		final int tick;

		Expected(int itemId, WorldPoint point, String picker, int tick)
		{
			this.itemId = itemId;
			this.point = point;
			this.picker = picker;
			this.tick = tick;
		}
	}

	private final Client client;
	private final PartyLink party;
	/** Shown when someone other than the owner picks a potion up: "Bob picked up a Prayer potion(3) dropped by Al". */
	private final Consumer<String> chat;
	private final List<Drop> drops = new CopyOnWriteArrayList<>();
	/** Potions whose ground item despawned; checked next tick, since a scene rebuild despawns items that are still there. */
	private final List<Drop> pendingDespawns = new CopyOnWriteArrayList<>();
	private Map<Integer, Integer> lastInventory;
	private Expected expected;

	PotionPickups(Client client, PartyLink party, Consumer<String> chat)
	{
		this.client = client;
		this.party = party;
		this.chat = chat;
	}

	void clear()
	{
		drops.clear();
		pendingDespawns.clear();
		lastInventory = null;
		expected = null;
	}

	void tick()
	{
		if (expected != null && client.getTickCount() - expected.tick > PICKUP_TIMEOUT_TICKS)
		{
			expected = null;
		}
		for (Drop pending : pendingDespawns)
		{
			Tile tile = loadedTile(pending.point);
			if (tile == null)
			{
				// out of the scene: keep it, the player may walk back
				continue;
			}
			boolean there = tile.getGroundItems() != null
				&& tile.getGroundItems().stream().anyMatch(i -> i.getId() == pending.itemId);
			if (!there)
			{
				remove(pending.itemId, pending.point);
			}
			pendingDespawns.remove(pending);
		}
	}

	/** A drop, yours or a party member's. A different owner on the same tile replaces the earlier one. */
	void track(Drop drop)
	{
		if (drop.point == null || !RaidPotions.isPotion(drop.itemId))
		{
			return;
		}
		Drop existing = find(drop.itemId, drop.point);
		if (existing != null)
		{
			if (equalsIgnoreCase(existing.owner, drop.owner))
			{
				return;
			}
			drops.remove(existing);
		}
		drops.add(drop);
	}

	Drop find(int itemId, WorldPoint point)
	{
		if (point == null)
		{
			return null;
		}
		for (Drop d : drops)
		{
			if (d.matches(itemId, point))
			{
				return d;
			}
		}
		return null;
	}

	void despawned(int itemId, WorldPoint point)
	{
		Drop d = find(itemId, point);
		if (d != null && !pendingDespawns.contains(d))
		{
			pendingDespawns.add(d);
		}
	}

	void pickedUp(PartybasePotionPickup message)
	{
		Drop d = find(message.getItemId(), message.getPoint());
		if (d == null)
		{
			return;
		}
		remove(d.itemId, d.point);
		// the owner already knows they took their own potion back
		if (!equalsIgnoreCase(d.owner, message.getPicker()))
		{
			String item = client.getItemDefinition(d.itemId).getName();
			chat.accept(message.getPicker() + " picked up a " + item + " dropped by " + d.owner + "!");
		}
	}

	void menuClicked(MenuOptionClicked e)
	{
		if (!"Take".equalsIgnoreCase(e.getMenuOption()))
		{
			expected = null;
			return;
		}
		WorldPoint point = clickedTile(e);
		if (!RaidPotions.isPotion(e.getId()) || point == null || client.getLocalPlayer() == null)
		{
			return;
		}
		expected = new Expected(e.getId(), point, client.getLocalPlayer().getName(), client.getTickCount());
	}

	void inventoryChanged(ItemContainer inventory)
	{
		Map<Integer, Integer> now = snapshot(inventory);
		Expected pickup = expected;
		if (lastInventory != null && pickup != null
			&& now.getOrDefault(pickup.itemId, 0) > lastInventory.getOrDefault(pickup.itemId, 0))
		{
			remove(pickup.itemId, pickup.point);
			if (party.isInParty())
			{
				party.send(new PartybasePotionPickup(pickup.itemId, pickup.point, pickup.picker));
			}
			expected = null;
		}
		lastInventory = now;
	}

	private void remove(int itemId, WorldPoint point)
	{
		drops.removeIf(d -> d.matches(itemId, point));
		pendingDespawns.removeIf(d -> d.matches(itemId, point));
	}

	private WorldPoint clickedTile(MenuOptionClicked e)
	{
		WorldView wv = client.getTopLevelWorldView();
		if (wv == null || wv.getScene() == null)
		{
			return null;
		}
		Tile[][][] tiles = wv.getScene().getTiles();
		int plane = wv.getPlane();
		int x = e.getParam0();
		int y = e.getParam1();
		if (plane >= 0 && plane < tiles.length && x >= 0 && x < tiles[plane].length && y >= 0
			&& y < tiles[plane][x].length && tiles[plane][x][y] != null)
		{
			return tiles[plane][x][y].getWorldLocation();
		}
		Tile selected = wv.getSelectedSceneTile();
		return selected == null ? null : selected.getWorldLocation();
	}

	private Tile loadedTile(WorldPoint point)
	{
		WorldView wv = client.getTopLevelWorldView();
		LocalPoint lp = wv == null || wv.getScene() == null ? null : LocalPoint.fromWorld(wv, point);
		if (lp == null || !lp.isInScene())
		{
			return null;
		}
		Tile[][][] tiles = wv.getScene().getTiles();
		int plane = wv.getPlane();
		return plane >= 0 && plane < tiles.length ? tiles[plane][lp.getSceneX()][lp.getSceneY()] : null;
	}

	private static Map<Integer, Integer> snapshot(ItemContainer container)
	{
		Map<Integer, Integer> out = new HashMap<>();
		if (container != null)
		{
			for (Item item : container.getItems())
			{
				if (item.getId() >= 0)
				{
					out.merge(item.getId(), item.getQuantity(), Integer::sum);
				}
			}
		}
		return out;
	}

	static boolean equalsIgnoreCase(String a, String b)
	{
		return a == null ? b == null : a.equalsIgnoreCase(b);
	}
}
