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

import com.dadbase.partybase.data.GameItem;
import com.dadbase.partybase.data.PartyPlayer;
import com.dadbase.partybase.defence.DefencePlanner;
import com.google.common.base.Strings;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.client.plugins.specialcounter.SpecialWeapon;

/**
 * Which defence-lowering spec weapons each party member carries (inventory or worn), and their spec energy, from the
 * same party data the Party info tab shows. Solo, from your own inventory and equipment. Client thread.
 */
final class PartyGear
{
	/** Item id to planner weapon, from RuneLite's Special Attack Counter weapon list. */
	private static final Map<Integer, DefencePlanner.Weapon> WEAPONS = new HashMap<>();

	static
	{
		for (SpecialWeapon w : SpecialWeapon.values())
		{
			DefencePlanner.Weapon planned = planned(w);
			if (planned != null)
			{
				for (int id : w.getItemID())
				{
					WEAPONS.put(id, planned);
				}
			}
		}
	}

	private PartyGear()
	{
	}

	static DefencePlanner.Weapon planned(SpecialWeapon w)
	{
		switch (w)
		{
			case DRAGON_WARHAMMER:
				return DefencePlanner.Weapon.DRAGON_WARHAMMER;
			case ELDER_MAUL:
				return DefencePlanner.Weapon.ELDER_MAUL;
			case BANDOS_GODSWORD:
				return DefencePlanner.Weapon.BANDOS_GODSWORD;
			case ARCLIGHT:
				return DefencePlanner.Weapon.ARCLIGHT;
			case DARKLIGHT:
				return DefencePlanner.Weapon.DARKLIGHT;
			case EMBERLIGHT:
				return DefencePlanner.Weapon.EMBERLIGHT;
			case ACCURSED_SCEPTRE:
				return DefencePlanner.Weapon.ACCURSED_SCEPTRE;
			case TONALZTICS_OF_RALOS:
				return DefencePlanner.Weapon.RALOS;
			default:
				return null;
		}
	}

	static DefencePlanner.Weapon weapon(int itemId)
	{
		return WEAPONS.get(itemId);
	}

	/** Party members (you included) with their spec weapons and energy. */
	static List<DefencePlanner.Member> fromParty(Collection<PartyPlayer> players)
	{
		List<DefencePlanner.Member> out = new ArrayList<>();
		for (PartyPlayer p : players)
		{
			Set<DefencePlanner.Weapon> weapons = EnumSet.noneOf(DefencePlanner.Weapon.class);
			add(weapons, p.getInventory());
			add(weapons, p.getEquipment());
			String name = Strings.isNullOrEmpty(p.getUsername()) ? "Party member" : p.getUsername();
			int energy = p.getStats() == null ? 0 : p.getStats().getSpecialPercent();
			out.add(new DefencePlanner.Member(name, new ArrayList<>(weapons), energy));
		}
		return out;
	}

	/** Just you, from the game: for solo play. */
	static List<DefencePlanner.Member> fromClient(Client client)
	{
		Set<DefencePlanner.Weapon> weapons = EnumSet.noneOf(DefencePlanner.Weapon.class);
		for (int container : new int[] {InventoryID.INV, InventoryID.WORN})
		{
			ItemContainer c = client.getItemContainer(container);
			if (c != null)
			{
				for (Item item : c.getItems())
				{
					DefencePlanner.Weapon w = item == null ? null : WEAPONS.get(item.getId());
					if (w != null)
					{
						weapons.add(w);
					}
				}
			}
		}
		String name = client.getLocalPlayer() == null ? "You" : client.getLocalPlayer().getName();
		List<DefencePlanner.Member> out = new ArrayList<>();
		out.add(new DefencePlanner.Member(name, new ArrayList<>(weapons), client.getVarpValue(VarPlayerID.SA_ENERGY) / 10));
		return out;
	}

	private static void add(Set<DefencePlanner.Weapon> weapons, GameItem[] items)
	{
		if (items == null)
		{
			return;
		}
		for (GameItem item : items)
		{
			DefencePlanner.Weapon w = item == null ? null : WEAPONS.get(item.getId());
			if (w != null)
			{
				weapons.add(w);
			}
		}
	}
}
