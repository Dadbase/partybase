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

import com.dadbase.partybase.PartybaseConfig;
import com.dadbase.partybase.PartybaseModule;
import com.dadbase.partybase.PartybasePlugin;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.Player;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.Keybind;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.input.KeyManager;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.HotkeyListener;

/**
 * Tombs of Amascut, Kephri: whose turn it is to take the dung attack (ported from Who's Gonna Poop, BSD 2-Clause,
 * Copyright (c) 2023, ElOsoGroso). The poopers' party orbs turn brown and a panel names them; the hotkey moves on to
 * the next ones each phase. Every client follows the party orb order, so everyone sees the same poopers.
 * <p>
 * Changes from the original: the rotation is its own tested class, the 1 or 2 poopers choice is a setting instead of
 * a sidebar tab, the orbs get their look back when you leave the room, and members come from the raid's own party
 * names rather than the number of players in view. Client thread only, apart from {@link #poopers}.
 */
@Singleton
public class KephriModule implements PartybaseModule
{
	/** Template regions: the nexus between paths, the Scabaras puzzle, Kephri's room. */
	private static final int NEXUS_REGION = 14160;
	private static final int PUZZLE_REGION = 14162;
	private static final int KEPHRI_REGION = 14164;
	private static final int MAX_PARTY = 8;
	/** The orb widgets: a container every 4 ids, its sprite +1 and two fillers +2 and +3. */
	private static final int ORB_STEP = 4;
	private static final int POOPER_SPRITE = 1990;
	private static final int NORMAL_SPRITE = 1697;

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private PartybaseConfig config;

	@Inject
	private KeyManager keyManager;

	@Inject
	private OverlayManager overlayManager;

	private final PoopRotation rotation = new PoopRotation();
	private final HotkeyListener hotkey = new HotkeyListener(this::hotkeyConfig)
	{
		@Override
		public void hotkeyPressed()
		{
			clientThread.invoke(() -> rotation.advance());
		}
	};
	private PoopPanelOverlay panel;
	private boolean hotkeyOn;
	/** Orb sprites we changed, so they can be put back. */
	private final Map<Integer, Integer> changedSprites = new HashMap<>();
	private volatile List<String> poopers = new ArrayList<>();

	@Override
	public void startUp(PartybasePlugin plugin)
	{
		rotation.setCount(config.kephriPoopers());
		panel = new PoopPanelOverlay(this, config);
		overlayManager.add(panel);
	}

	@Override
	public void shutDown()
	{
		overlayManager.remove(panel);
		setHotkey(false);
		clientThread.invoke(this::restoreOrbs);
		poopers = new ArrayList<>();
	}

	private Keybind hotkeyConfig()
	{
		return config.kephriNextHotkey();
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged e)
	{
		if (PartybaseConfig.GROUP.equals(e.getGroup()) && "kephriPoopers".equals(e.getKey()))
		{
			clientThread.invoke(() -> rotation.setCount(config.kephriPoopers()));
		}
	}

	@Subscribe
	public void onGameTick(GameTick e)
	{
		int region = region();
		boolean inKephri = config.kephriEnabled() && region == KEPHRI_REGION;
		setHotkey(inKephri);
		if (!config.kephriEnabled() || (region != KEPHRI_REGION && region != PUZZLE_REGION && region != NEXUS_REGION))
		{
			restoreOrbs();
			poopers = new ArrayList<>();
			return;
		}
		List<String> names = partyNames();
		if (!names.isEmpty() && !names.equals(rotation.members()))
		{
			rotation.setMembers(names);
			rotation.setCount(config.kephriPoopers());
		}
		if (inKephri)
		{
			poopers = rotation.poopers();
			if (config.kephriOrbs())
			{
				highlightOrbs();
			}
			else
			{
				restoreOrbs();
			}
		}
		else
		{
			restoreOrbs();
			poopers = new ArrayList<>();
		}
	}

	@Subscribe
	public void onActorDeath(ActorDeath e)
	{
		if (e.getActor() instanceof Player && region() == KEPHRI_REGION && e.getActor().getName() != null)
		{
			rotation.died(clean(e.getActor().getName()));
		}
	}

	@Subscribe
	public void onWidgetClosed(WidgetClosed e)
	{
		// the party list closes as a new raid starts
		if (e.getGroupId() == InterfaceID.TOA_PARTYLIST)
		{
			rotation.setMembers(new ArrayList<>());
		}
	}

	/** The current poopers' names; read by the panel. */
	List<String> poopers()
	{
		return poopers;
	}

	private int region()
	{
		Player me = client.getLocalPlayer();
		if (me == null || me.getLocalLocation() == null)
		{
			return -1;
		}
		return WorldPoint.fromLocalInstance(client, me.getLocalLocation()).getRegionID();
	}

	/** The raid's party names in orb order. */
	private List<String> partyNames()
	{
		List<String> out = new ArrayList<>();
		for (int i = 0; i < MAX_PARTY; i++)
		{
			String name = client.getVarcStrValue(VarClientID.TOA_CLIENT_NAME0 + i);
			if (name == null || name.isEmpty())
			{
				break;
			}
			out.add(clean(name));
		}
		return out;
	}

	private static String clean(String name)
	{
		return name.replace('\u00a0', ' ').trim();
	}

	private void highlightOrbs()
	{
		for (int i = 0; i < rotation.members().size(); i++)
		{
			int base = InterfaceID.ToaHud._0_CONTAINER + i * ORB_STEP;
			Widget sprite = client.getWidget(base + 1);
			if (sprite == null)
			{
				continue;
			}
			boolean pooper = rotation.isPooper(i);
			changedSprites.putIfAbsent(base + 1, sprite.getSpriteId());
			sprite.setSpriteId(pooper ? POOPER_SPRITE : NORMAL_SPRITE);
			for (int filler = 2; filler <= 3; filler++)
			{
				Widget w = client.getWidget(base + filler);
				if (w != null)
				{
					w.setHidden(pooper);
				}
			}
		}
	}

	private void restoreOrbs()
	{
		if (changedSprites.isEmpty())
		{
			return;
		}
		for (Map.Entry<Integer, Integer> e : changedSprites.entrySet())
		{
			Widget sprite = client.getWidget(e.getKey());
			if (sprite != null)
			{
				sprite.setSpriteId(e.getValue());
			}
			for (int filler = 1; filler <= 2; filler++)
			{
				Widget w = client.getWidget(e.getKey() + filler);
				if (w != null)
				{
					w.setHidden(false);
				}
			}
		}
		changedSprites.clear();
	}

	private void setHotkey(boolean on)
	{
		if (on != hotkeyOn)
		{
			hotkeyOn = on;
			if (on)
			{
				keyManager.registerKeyListener(hotkey);
			}
			else
			{
				keyManager.unregisterKeyListener(hotkey);
			}
		}
	}
}
