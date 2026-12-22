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
package com.dadbase.partybase.defence;

import static com.dadbase.partybase.defence.DefencePlanner.Weapon.ACCURSED_SCEPTRE;
import static com.dadbase.partybase.defence.DefencePlanner.Weapon.ARCLIGHT;
import static com.dadbase.partybase.defence.DefencePlanner.Weapon.BANDOS_GODSWORD;
import static com.dadbase.partybase.defence.DefencePlanner.Weapon.DRAGON_WARHAMMER;
import static com.dadbase.partybase.defence.DefencePlanner.Weapon.ELDER_MAUL;
import static com.dadbase.partybase.defence.DefencePlanner.Weapon.RALOS;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class DefencePlannerTest
{
	private final DefencePlanner boss = new DefencePlanner("Boss", 246, false, 0);

	private static DefencePlanner.Member m(String name, int energy, DefencePlanner.Weapon... w)
	{
		return new DefencePlanner.Member(name, Arrays.asList(w), energy);
	}

	@Test
	public void bestPlanUsesTheBiggestDrainFirstThenBgsFinishes()
	{
		List<DefencePlanner.Member> party = Arrays.asList(m("Alice", 100, DRAGON_WARHAMMER), m("Bob", 100, BANDOS_GODSWORD));
		DefencePlanner.Plan p = boss.best(246, party);
		assertEquals(3, p.count);
		assertEquals("246 * 30%", 73, p.steps.get(0).drain);
		assertEquals(173, p.steps.get(0).after);
		assertEquals("Alice's second DWH", 122, p.steps.get(1).after);
		assertTrue(p.steps.get(2).isFinisher());
		assertEquals("BGS damage needed", 122, p.steps.get(2).after);
		assertTrue(p.reachesFloor);
	}

	@Test
	public void bestPlanPicksElderMaulOverDwh()
	{
		DefencePlanner.Plan p = boss.best(246, Arrays.asList(m("Alice", 50, DRAGON_WARHAMMER), m("Bob", 50, ELDER_MAUL)));
		assertEquals("Bob", p.steps.get(0).member);
		assertEquals(86, p.steps.get(0).drain);
		assertEquals("then Alice", 160 - 48, p.steps.get(1).after);
		assertFalse("no BGS: it can't reach the floor", p.reachesFloor);
	}

	@Test
	public void allAtOnceIsOneRoundWhenTheBgsFinishes()
	{
		DefencePlanner.Plan p = boss.allAtOnce(246, Arrays.asList(m("Alice", 100, DRAGON_WARHAMMER),
			m("Bob", 100, BANDOS_GODSWORD), m("Cat", 100, ELDER_MAUL)));
		assertEquals(1, p.count);
		assertEquals("percentage drains land first, BGS last", BANDOS_GODSWORD, p.steps.get(2).weapon);
		assertTrue(p.reachesFloor);
	}

	@Test
	public void allAtOnceRunsOutOfEnergy()
	{
		DefencePlanner.Plan p = boss.allAtOnce(246, Collections.singletonList(m("Alice", 100, ARCLIGHT)));
		assertEquals("two specs in a full bar", 2, p.count);
		assertEquals("5% of base + 1 each", 246 - 2 * 13, p.end);
		assertFalse(p.reachesFloor);
	}

	@Test
	public void respectsTheFloorAndDemons()
	{
		DefencePlanner nex = new DefencePlanner("Nex", 260, false, 250);
		DefencePlanner.Plan p = nex.best(260, Collections.singletonList(m("Alice", 100, DRAGON_WARHAMMER)));
		assertEquals(1, p.count);
		assertEquals(250, p.end);
		assertTrue(p.reachesFloor);

		DefencePlanner demon = new DefencePlanner("Demon", 200, true, 0);
		assertEquals("10% of base + 1 on demons", 21, demon.drain(ARCLIGHT, 200));
	}

	@Test
	public void theAccursedSceptreCountsOnce()
	{
		DefencePlanner.Plan p = boss.best(246, Collections.singletonList(m("Alice", 100, ACCURSED_SCEPTRE)));
		assertEquals("Condemn keeps 85%, then drains nothing more", 1, p.steps.size());
		assertEquals(246 * 85 / 100, p.end);

		DefencePlanner condemned = new DefencePlanner("Boss", 246, false, 0, true, 0);
		assertEquals(0, condemned.drain(ACCURSED_SCEPTRE, 200));
	}

	@Test
	public void theRalosDrainsByTheMagicLevel()
	{
		// two glaives, each an eighth of the magic level: 2 * (200 / 8) = 50
		DefencePlanner boss = new DefencePlanner("Boss", 246, false, 0, false, 200);
		assertEquals(50, boss.drain(RALOS, 246));
		DefencePlanner.Plan p = boss.best(246, Collections.singletonList(m("Alice", 100, RALOS)));
		assertEquals("two specs in a full bar", 2, p.count);
		assertEquals(246 - 100, p.end);
	}

	@Test
	public void condemnLowersTheMagicTheRalosDrainsBy()
	{
		DefencePlanner boss = new DefencePlanner("Boss", 300, false, 0, false, 200);
		// the best plan would pick the Ralos first (50 off); all at once, Alice's Condemn lands first
		assertEquals(RALOS, boss.best(300, Arrays.asList(m("Alice", 50, ACCURSED_SCEPTRE), m("Bob", 50, RALOS)))
			.steps.get(0).weapon);
		DefencePlanner.Plan p = boss.allAtOnce(300, Arrays.asList(m("Alice", 50, ACCURSED_SCEPTRE), m("Bob", 50, RALOS)));
		// Condemn (45 off 300), then the Ralos on magic 170: 2 * 21 = 42
		assertEquals(ACCURSED_SCEPTRE, p.steps.get(0).weapon);
		assertEquals(42, p.steps.get(1).drain);
	}

	@Test
	public void carriersListWhoHasWhat()
	{
		assertEquals(Arrays.asList("Alice", "Cat"), DefencePlanner.carriers(Arrays.asList(m("Alice", 0, DRAGON_WARHAMMER),
			m("Bob", 0, BANDOS_GODSWORD), m("Cat", 0, DRAGON_WARHAMMER))).get(DRAGON_WARHAMMER));
	}
}
