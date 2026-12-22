/*
 * Copyright (c) 2026, Heisty <https://github.com/Falsary>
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

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import com.dadbase.partybase.defence.boss.BossLifecycle;
import java.util.HashSet;
import java.util.Set;
import net.runelite.api.NPC;
import net.runelite.api.NPCComposition;
import org.junit.Test;

/** Current Jagex 21 October TFA caps, distinct same-name actors, and phase transitions. */
public class TfaBossDefenceTest
{
	private static NPC npc(String name, int id, int combat)
	{
		NPC n = mock(NPC.class);
		when(n.getName()).thenReturn(name);
		when(n.getId()).thenReturn(id);
		when(n.getCombatLevel()).thenReturn(combat);
		return n;
	}

	@Test
	public void defenceFloorsMatchJagexOctober21Hotfix()
	{
		Object[][] cases =
		{
			{BossDefence.TFA_ARCHIVE_GUARDIAN, 260, 156},
			{BossDefence.TFA_EZEKIEL, 130, 78},
			{BossDefence.TFA_BORK, 300, 180},
			{BossDefence.TFA_SMORKS, 220, 0},
			{BossDefence.TFA_MOIA, 195, 117},
			{BossDefence.TFA_DREADNOTH, 125, 0},
			{BossDefence.TFA_XARTH, 170, 102},
			{BossDefence.TFA_DAGONHAI_ELDER, 100, 0},
			{BossDefence.TFA_DAGONHAI_MONK_16645, 100, 0},
			{BossDefence.TFA_DAGONHAI_MONK_16646, 100, 0},
			{BossDefence.TFA_OCELLUS_P1, 215, 129},
			{BossDefence.TFA_OCELLUS_P2, 250, 0},
			{BossDefence.TFA_OCELLUS_P3, 250, 150}
		};
		for (Object[] entry : cases)
		{
			BossDefence boss = (BossDefence) entry[0];
			int base = (Integer) entry[1];
			int floor = (Integer) entry[2];
			assertTrue(boss.name(), boss.has(BossDefence.Flag.TFA));
			assertEquals(boss.name(), base, boss.getBaseDef());
			assertEquals(boss.name(), floor, boss.getMinDef());
			assertTrue(boss.getMinDef() >= 0 && boss.getMinDef() <= boss.getBaseDef());
		}
	}

	@Test
	public void allDagonhaiTrioActorsAreIndependent()
	{
		BossDefence elder = BossDefence.matchingNpc(npc("Dagon'hai Elder", 16643, 427));
		BossDefence monkA = BossDefence.matchingNpc(npc("Dagon'hai Monk", 16645, 427));
		BossDefence monkB = BossDefence.matchingNpc(npc("Dagon'hai Monk", 16646, 427));
		Set<BossDefence> distinct = new HashSet<>();
		distinct.add(elder);
		distinct.add(monkA);
		distinct.add(monkB);
		assertEquals(3, distinct.size());
		assertNull(BossDefence.matchingNpc(npc("Dagon'hai Monk", 16699, 427)));
		assertNull(BossDefence.matchingNpcName("Dagon'hai Monk"));
	}

	@Test
	public void ocellusPhaseOneThreeAndIdleActorAreDistinct()
	{
		assertNull(BossDefence.matchingNpc(npc("Ocellus", 16672, 0)));
		assertEquals(BossDefence.TFA_OCELLUS_P1,
			BossDefence.matchingNpc(npc("Ocellus", 16673, 1121)));
		assertEquals(BossDefence.TFA_OCELLUS_P1,
			BossDefence.matchingNpc(npc("Ocellus", 16674, 1121)));
		assertEquals(BossDefence.TFA_OCELLUS_P3,
			BossDefence.matchingNpc(npc("Ocellus", 16677, 1197)));
		assertEquals(BossDefence.TFA_OCELLUS_P3,
			BossDefence.matchingNpc(npc("Ocellus", 16677, 1601)));
		assertNull(BossDefence.matchingNpc(npc("Ocellus", 16675, 0)));
		assertEquals(BossDefence.TFA_OCELLUS_P2,
			BossDefence.matchingNpc(npc("Ocellus", 16676, 1200))); // exact NPC ID
		assertNull(BossDefence.matchingNpc(npc("The Blade", 16683, 0)));
		assertNull(BossDefence.matchingNpc(npc("The Blade", 62706, 0)));
		assertNull(BossDefence.matchingNpc(npc("The Blade", 16684, 0)));
		assertNull(BossDefence.matchingNpcName("The Blade"));
		assertNull(BossDefence.matchingNpcName("Ocellus"));
	}

	private static NPC actorWithActions(int id, String... actions)
	{
		NPC n = npc("Ocellus", id, 1200);
		NPCComposition comp = mock(NPCComposition.class);
		when(comp.getActions()).thenReturn(actions);
		when(n.getTransformedComposition()).thenReturn(comp);
		return n;
	}

	@Test
	public void ocellusPhaseTwoTracksOnlyConfirmed16676CombatTarget()
	{
		NPC attackable = actorWithActions(16676, null, "Attack", "Examine");
		when(attackable.getHealthRatio()).thenReturn(0); // no visible health bar yet
		assertTrue(BossDefence.isAttackableOcellusPhaseTwo(attackable));
		assertEquals(BossDefence.TFA_OCELLUS_P2, BossDefence.matchingNpc(attackable));
		assertTrue(BossDefence.isLiveNpc(attackable));

		NPC actionsMissing = actorWithActions(16676, "Examine");
		assertTrue(BossDefence.isAttackableOcellusPhaseTwo(actionsMissing));
		assertEquals(BossDefence.TFA_OCELLUS_P2, BossDefence.matchingNpc(actionsMissing));

		NPC transition = actorWithActions(16675, "Attack", "Examine");
		assertFalse(BossDefence.isAttackableOcellusPhaseTwo(transition));
		assertNull(BossDefence.matchingNpc(transition));
		assertFalse(BossDefence.isLiveNpc(transition));

		assertNull(BossDefence.matchingNpc(npc("The Blade", 16683, 0)));
		assertNull(BossDefence.matchingNpcName("The Blade"));
		assertNull(BossDefence.matchingNpc(npc("Ocellus", 16672, 0)));
	}

	@Test
	public void ocellusPhaseTwoIdentificationDoesNotDependOnCompositionActions()
	{
		NPC n = npc("Ocellus", 16676, 1200);
		NPCComposition transformed = mock(NPCComposition.class);
		when(transformed.getActions()).thenReturn(new String[] {"Examine"});
		when(n.getTransformedComposition()).thenReturn(transformed);
		assertEquals(BossDefence.TFA_OCELLUS_P2, BossDefence.matchingNpc(n));

		when(n.getTransformedComposition()).thenReturn(null);
		assertEquals(BossDefence.TFA_OCELLUS_P2, BossDefence.matchingNpc(n));
	}

	@Test
	public void quadrantTransitionsCannotResetOcellusPhaseThree()
	{
		BossLifecycle m = BossLifecycle.forBoss(BossDefence.TFA_OCELLUS_P3);
		assertTrue(m.isPhasePersistent());
		assertTrue(m.preserveStateAtZeroHp(16677));
		assertFalse(m.resetsStatsOnActorEntry(16677));
		assertFalse(m.endsEncounterOnActorEntry(16677));
		assertFalse(BossLifecycle.forBoss(BossDefence.TFA_OCELLUS_P1)
			.resetsStatsOnActorEntry(16674));
	}
	@Test
	public void ocellusP2MatchesVerifiedActorIdRegardlessOfName()
	{
		NPC sword = npc("The Blade", 16676, 1200);
		when(sword.getHealthRatio()).thenReturn(0);
		assertEquals(BossDefence.TFA_OCELLUS_P2, BossDefence.matchingNpc(sword));
		assertTrue(BossDefence.isAttackableOcellusPhaseTwo(sword));
		assertTrue(BossDefence.isLiveNpc(sword));
		assertTrue(TfaEncounterMechanics.isOcellusPhaseTwoActor(sword));

		NPC ocellus = npc("Ocellus", 16676, 1200);
		assertEquals(BossDefence.TFA_OCELLUS_P2, BossDefence.matchingNpc(ocellus));

		NPC otherName = npc("Charged Blade", 16676, 1200);
		assertEquals(BossDefence.TFA_OCELLUS_P2, BossDefence.matchingNpc(otherName));

		assertNull(BossDefence.matchingNpc(npc("Ocellus", 16675, 1200)));
		assertNull(BossDefence.matchingNpc(npc("The Blade", 16683, 0)));
		assertEquals(BossDefence.TFA_OCELLUS_P1,
			BossDefence.matchingNpc(npc("Ocellus", 16673, 1121)));
		assertEquals(BossDefence.TFA_OCELLUS_P3,
			BossDefence.matchingNpc(npc("Ocellus", 16677, 1601)));
	}


	@Test
	public void ocellusTransitionMarkersDoNotOwnDefenceState()
	{
		NPC transition = npc("<col=ff0000>Ocellus</col>", 16675, 1601);
		NPC prop = npc("The Blade", 16683, 0);
		NPC missingName = npc(null, 16676, 0);

		assertTrue(TfaEncounterMechanics.isOcellusPhaseTwoActor(transition));
		assertTrue(TfaEncounterMechanics.isOcellusPhaseTwoActor(prop));
		assertNull(BossDefence.matchingNpc(transition));
		assertNull(BossDefence.matchingNpc(prop));
		assertTrue(TfaEncounterMechanics.isOcellusPhaseTwoActor(missingName));
		assertEquals(BossDefence.TFA_OCELLUS_P2, BossDefence.matchingNpc(missingName));
	}
}
