/*
 * Copyright (c) 2026, SirTowliee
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
package com.dadbase.partybase.vengeance;

import com.dadbase.partybase.PartybaseConfig;
import com.dadbase.partybase.PartybaseModule;
import com.dadbase.partybase.PartybasePlugin;
import com.dadbase.partybase.party.PartyLink;
import com.dadbase.partybase.party.PartybaseMember;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.IconID;
import net.runelite.api.MenuEntry;
import net.runelite.api.Player;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.util.Text;

/**
 * Hides "Cast Vengeance Other" on ironmen, who can't receive it, and on party members whose Vengeance is already
 * active (ported from VengeGuard, BSD 2-Clause, Copyright (c) 2026, SirTowliee). Party members' Vengeance comes from
 * Partybase's party data, so it also works on a relay server. Client thread only.
 */
@Singleton
public class VengeGuardModule implements PartybaseModule
{
	private static final String VENGEANCE_OTHER = "Cast Vengeance Other";
	private static final IconID[] IRONMAN_ICONS =
	{
		IconID.IRONMAN, IconID.ULTIMATE_IRONMAN, IconID.HARDCORE_IRONMAN, IconID.GROUP_IRONMAN,
		IconID.HARDCORE_GROUP_IRONMAN, IconID.UNRANKED_GROUP_IRONMAN
	};

	@Inject
	private Client client;

	@Inject
	private PartyLink party;

	@Inject
	private PartybaseConfig config;

	@Override
	public void startUp(PartybasePlugin plugin)
	{
	}

	@Override
	public void shutDown()
	{
	}

	@Subscribe
	public void onMenuEntryAdded(MenuEntryAdded e)
	{
		if (!VENGEANCE_OTHER.equalsIgnoreCase(e.getOption()))
		{
			return;
		}
		MenuEntry entry = e.getMenuEntry();
		// the target text carries the account type icon as an image tag
		if (config.vengeHideIronmen() && isIronman(e.getTarget()))
		{
			client.getMenu().removeMenuEntry(entry);
			return;
		}
		Player target = entry.getPlayer();
		if (config.vengeHideActive() && target != null && target.getName() != null && party.isInParty()
			&& hasVengeance(Text.removeTags(Text.toJagexName(target.getName()))))
		{
			client.getMenu().removeMenuEntry(entry);
		}
	}

	private boolean hasVengeance(String name)
	{
		for (PartybaseMember m : party.getMembers())
		{
			if (m.isVengeanceActive() && name.equalsIgnoreCase(Text.toJagexName(m.getDisplayName())))
			{
				return true;
			}
		}
		return false;
	}

	static boolean isIronman(String menuTarget)
	{
		if (menuTarget == null)
		{
			return false;
		}
		for (IconID icon : IRONMAN_ICONS)
		{
			if (menuTarget.contains(icon.toString()))
			{
				return true;
			}
		}
		return false;
	}
}
