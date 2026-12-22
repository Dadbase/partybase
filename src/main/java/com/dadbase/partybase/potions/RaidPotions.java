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

import com.google.common.collect.ImmutableSet;
import java.util.Set;
import net.runelite.api.gameval.ItemID;

/** The raid supplies Party Potion Tracker follows: potions, brews and the Tombs of Amascut supplies. */
final class RaidPotions
{
	private static final Set<Integer> IDS = ImmutableSet.of(
			// Prayer Potion
			ItemID._4DOSEPRAYERRESTORE, ItemID._3DOSEPRAYERRESTORE, ItemID._2DOSEPRAYERRESTORE, ItemID._1DOSEPRAYERRESTORE,
			// Super Restore
			ItemID._4DOSE2RESTORE, ItemID._3DOSE2RESTORE, ItemID._2DOSE2RESTORE, ItemID._1DOSE2RESTORE,
			// Saradomin Brew
			ItemID._4DOSEPOTIONOFSARADOMIN, ItemID._3DOSEPOTIONOFSARADOMIN, ItemID._2DOSEPOTIONOFSARADOMIN, ItemID._1DOSEPOTIONOFSARADOMIN,
			// Sanfew Serum
			ItemID.SANFEW_SALVE_4_DOSE, ItemID.SANFEW_SALVE_3_DOSE, ItemID.SANFEW_SALVE_2_DOSE, ItemID.SANFEW_SALVE_1_DOSE,
			// Ranging Potion
			ItemID._4DOSERANGERSPOTION, ItemID._3DOSERANGERSPOTION, ItemID._2DOSERANGERSPOTION, ItemID._1DOSERANGERSPOTION,
			// Super Combat Potion
			ItemID._4DOSE2COMBAT, ItemID._3DOSE2COMBAT, ItemID._2DOSE2COMBAT, ItemID._1DOSE2COMBAT,
			// Stamina Potion
			ItemID._4DOSESTAMINA, ItemID._3DOSESTAMINA, ItemID._2DOSESTAMINA, ItemID._1DOSESTAMINA,
			// Revitalisation Potion
			ItemID.RAIDS_VIAL_REVITALISATION_4, ItemID.RAIDS_VIAL_REVITALISATION_3, ItemID.RAIDS_VIAL_REVITALISATION_2, ItemID.RAIDS_VIAL_REVITALISATION_1,
			// Bastion Potion
			ItemID._4DOSEBASTION, ItemID._3DOSEBASTION, ItemID._2DOSEBASTION, ItemID._1DOSEBASTION,
			// Menaphite Remedy
			ItemID._4DOSESTATRENEWAL, ItemID._3DOSESTATRENEWAL, ItemID._2DOSESTATRENEWAL, ItemID._1DOSESTATRENEWAL,
			// Divine Super Combat Potion
			ItemID._4DOSEDIVINECOMBAT, ItemID._3DOSEDIVINECOMBAT, ItemID._2DOSEDIVINECOMBAT, ItemID._1DOSEDIVINECOMBAT,
			// Divine Ranging Potion
			ItemID._4DOSEDIVINERANGE, ItemID._3DOSEDIVINERANGE, ItemID._2DOSEDIVINERANGE, ItemID._1DOSEDIVINERANGE,
			// Nectar
			ItemID.TOA_SUPPLY_HEAL_4, ItemID.TOA_SUPPLY_HEAL_3, ItemID.TOA_SUPPLY_HEAL_2, ItemID.TOA_SUPPLY_HEAL_1,
			// Blessed Crystal Scarab
			ItemID.TOA_SUPPLY_PRAYER_OVERTIME_2, ItemID.TOA_SUPPLY_PRAYER_OVERTIME_1,
			// Tears Of Elidinis
			ItemID.TOA_SUPPLY_PRAYER_4, ItemID.TOA_SUPPLY_PRAYER_3, ItemID.TOA_SUPPLY_PRAYER_2, ItemID.TOA_SUPPLY_PRAYER_1,
			// Ambrosia
			ItemID.TOA_SUPPLY_PANICHEAL_2, ItemID.TOA_SUPPLY_PANICHEAL_1,
			// Silk Dressing
			ItemID.TOA_SUPPLY_HEAL_OVERTIME_2, ItemID.TOA_SUPPLY_HEAL_OVERTIME_1
		);

	/** Map regions of the raids (Chambers of Xeric, Theatre of Blood, Tombs of Amascut, The Fractured Archive). */
	private static final Set<Integer> RAID_REGIONS = ImmutableSet.of(
			// Chambers of Xeric, including Challenge Mode rooms
			12889, 13136, 13137, 13138, 13139, 13140, 13141, 13145, 13393, 13394, 13395, 13396, 13397, 13401,
			// Theatre of Blood, including the entry and Hard Mode rooms
			12611, 12612, 12613, 12867, 12869, 13122, 13123, 13125, 13379,
			// Tombs of Amascut, including the lobby and chest rooms
			14160, 14162, 14164, 14672, 14674, 14676, 15184, 15186, 15188, 15696, 15698, 15700,
			// The Fractured Archive
			16214, 16726, 16215, 16727, 16216, 16728, 16471, 16472, 16474);

	private RaidPotions()
	{
	}

	static boolean isPotion(int itemId)
	{
		return IDS.contains(itemId);
	}

	/** @param regionId the region of the instance template, see WorldPoint.fromLocalInstance */
	static boolean isRaidRegion(int regionId)
	{
		return RAID_REGIONS.contains(regionId);
	}
}
