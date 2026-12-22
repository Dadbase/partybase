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

import com.dadbase.partybase.PartybaseConfig;
import com.dadbase.partybase.PartybaseModule;
import com.dadbase.partybase.PartybasePlugin;
import com.dadbase.partybase.party.PartyLink;
import com.dadbase.partybase.party.events.PartybasePartyChanged;
import java.awt.Color;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Tile;
import net.runelite.api.TileItem;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.ItemDespawned;
import net.runelite.api.events.ItemSpawned;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.gameval.InventoryID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.outline.ModelOutlineRenderer;

/**
 * Raid potions on the ground, highlighted by who dropped them, and a chat line when someone else picks one up
 * (ported from Party Potion Tracker, BSD 2-Clause, Copyright (c) 2025, DTKBRS). Only inside raids.
 * <p>
 * Changes from the original: members get a colour from their name (Partybase has no RuneLite party colours), and
 * the pickup line can be turned off. Client thread only.
 */
@Singleton
public class PotionModule implements PartybaseModule
{
	@Inject
	private Client client;

	@Inject
	private PartyLink party;

	@Inject
	private PartybaseConfig config;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private ModelOutlineRenderer outlines;

	@Inject
	private ChatMessageManager chatMessageManager;

	@Inject
	private ClientThread clientThread;

	private PotionPickups pickups;
	private PotionOverlay overlay;
	private volatile boolean inRaid;
	/**
	 * Raid potions on the ground now, and their tile; kept up to date from spawn and despawn events so the overlay
	 * draws only these instead of looking at every tile each frame.
	 */
	private final Map<TileItem, Tile> groundPotions = new ConcurrentHashMap<>();

	@Override
	public void startUp(PartybasePlugin plugin)
	{
		pickups = new PotionPickups(client, party, this::chat);
		overlay = new PotionOverlay(client, this, config, outlines);
		overlayManager.add(overlay);
		party.registerMessage(PartybasePotionDrop.class);
		party.registerMessage(PartybasePotionPickup.class);
		// turned on with potions already on the ground: their spawn events are past
		clientThread.invokeLater(this::scanScene);
	}

	@Override
	public void shutDown()
	{
		party.unregisterMessage(PartybasePotionPickup.class);
		party.unregisterMessage(PartybasePotionDrop.class);
		overlayManager.remove(overlay);
		pickups.clear();
		groundPotions.clear();
		inRaid = false;
	}

	@Subscribe
	public void onGameTick(GameTick e)
	{
		boolean was = inRaid;
		LocalPoint lp = client.getLocalPlayer() == null ? null : client.getLocalPlayer().getLocalLocation();
		WorldPoint template = lp == null ? null : WorldPoint.fromLocalInstance(client, lp);
		inRaid = template != null && RaidPotions.isRaidRegion(template.getRegionID());
		if (was && !inRaid)
		{
			pickups.clear();
		}
		if (inRaid)
		{
			pickups.tick();
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged e)
	{
		if (e.getGameState() == GameState.LOADING)
		{
			pickups.clear();
			// the new scene sends a spawn for every item in it
			groundPotions.clear();
		}
	}

	@Subscribe
	public void onPartybasePartyChanged(PartybasePartyChanged e)
	{
		pickups.clear();
	}

	@Subscribe
	public void onItemSpawned(ItemSpawned e)
	{
		TileItem item = e.getItem();
		if (RaidPotions.isPotion(item.getId()))
		{
			groundPotions.put(item, e.getTile());
		}
		if (!inRaid || !RaidPotions.isPotion(item.getId()) || item.getOwnership() != TileItem.OWNERSHIP_SELF
			|| client.getLocalPlayer() == null || e.getTile().getWorldLocation() == null)
		{
			return;
		}
		String me = client.getLocalPlayer().getName();
		WorldPoint point = e.getTile().getWorldLocation();
		pickups.track(new PotionPickups.Drop(item.getId(), point, me));
		if (party.isInParty())
		{
			party.send(new PartybasePotionDrop(item.getId(), point, me));
		}
	}

	@Subscribe
	public void onItemDespawned(ItemDespawned e)
	{
		groundPotions.remove(e.getItem());
		if (inRaid)
		{
			pickups.despawned(e.getItem().getId(), e.getTile().getWorldLocation());
		}
	}

	@Subscribe
	public void onMenuOptionClicked(MenuOptionClicked e)
	{
		if (inRaid)
		{
			pickups.menuClicked(e);
		}
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged e)
	{
		if (inRaid && e.getContainerId() == InventoryID.INV)
		{
			pickups.inventoryChanged(e.getItemContainer());
		}
	}

	@Subscribe
	public void onPartybasePotionDrop(PartybasePotionDrop m)
	{
		if (inRaid && m.getPoint() != null)
		{
			pickups.track(new PotionPickups.Drop(m.getItemId(), m.getPoint(), m.getOwner()));
		}
	}

	@Subscribe
	public void onPartybasePotionPickup(PartybasePotionPickup m)
	{
		if (inRaid)
		{
			pickups.pickedUp(m);
		}
	}

	private void chat(String text)
	{
		if (config.potionsPickupChat())
		{
			chatMessageManager.queue(QueuedMessage.builder().type(ChatMessageType.GAMEMESSAGE).value(text).build());
		}
	}

	boolean isInRaid()
	{
		return inRaid;
	}

	/** The raid potions on the ground now, with their tiles; read by the overlay. */
	Map<TileItem, Tile> groundPotions()
	{
		return groundPotions;
	}

	private void scanScene()
	{
		WorldView wv = client.getTopLevelWorldView();
		if (wv == null || wv.getScene() == null)
		{
			return;
		}
		for (Tile[][] plane : wv.getScene().getTiles())
		{
			if (plane == null)
			{
				continue;
			}
			for (Tile[] row : plane)
			{
				if (row == null)
				{
					continue;
				}
				for (Tile tile : row)
				{
					if (tile == null || tile.getGroundItems() == null)
					{
						continue;
					}
					for (TileItem item : tile.getGroundItems())
					{
						if (RaidPotions.isPotion(item.getId()))
						{
							groundPotions.put(item, tile);
						}
					}
				}
			}
		}
	}

	PotionPickups pickups()
	{
		return pickups;
	}

	/** A colour for a player, the same on every client: from the hash of their name. */
	static Color colorOf(String name)
	{
		if (name == null)
		{
			return Color.LIGHT_GRAY;
		}
		return COLORS.computeIfAbsent(name.toLowerCase(),
			n -> Color.getHSBColor((n.hashCode() & 0xffff) / 65536f, 0.75f, 1f));
	}

	/** Colours by lower-case name; the overlay asks every frame. */
	private static final Map<String, Color> COLORS = new ConcurrentHashMap<>();
}
