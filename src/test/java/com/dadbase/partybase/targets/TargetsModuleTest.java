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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import com.dadbase.partybase.defence.DefenceLevels;
import com.dadbase.partybase.defence.DefenceModule;
import com.dadbase.partybase.dps.DpsModule;
import com.dadbase.partybase.party.PartyLink;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.runelite.api.Client;
import org.junit.Before;
import org.junit.Test;

public class TargetsModuleTest
{
	private final TargetsModule module = new TargetsModule();
	private final DpsModule dps = mock(DpsModule.class);
	private final DefenceModule defence = mock(DefenceModule.class);

	private static DpsModule.TargetRef ref(String key, String name, long at)
	{
		return new DpsModule.TargetRef(key, 1, name, at, null, null);
	}

	@Before
	public void setUp() throws Exception
	{
		PartyLink party = mock(PartyLink.class);
		when(party.isInParty()).thenReturn(false);
		when(dps.markedTargets()).thenReturn(Collections.emptyList());
		when(dps.fightTargets(anyInt())).thenReturn(Collections.emptyList());
		when(dps.metersByTarget(anyLong())).thenReturn(Collections.emptyMap());
		set("client", mock(Client.class));
		set("dps", dps);
		set("defence", defence);
		set("partyLink", party);
		set("monsters", MonsterData.parse(Collections.emptyList()));
	}

	@Test
	public void markedThenLeadersThenTheFightWithoutRepeats()
	{
		when(dps.markedTargets()).thenReturn(Arrays.asList(ref("1:2", "Prime", 300), ref("1:1", "Rex", 100)));
		when(dps.leaderTarget()).thenReturn(ref("1:3", "Supreme", 200));
		when(dps.fightTargets(anyInt())).thenReturn(Arrays.asList(ref("1:1", "Rex", 50), ref("1:4", "Spinolyp", 40)));

		List<TargetsModule.Card> cards = module.buildCards();
		List<String> names = new ArrayList<>();
		cards.forEach(c -> names.add(c.name));
		assertEquals(Arrays.asList("Prime", "Rex", "Supreme", "Spinolyp"), names);
		assertTrue(cards.get(0).marked);
		assertTrue(cards.get(2).leaders);
		assertEquals("the newest mark is newer than the leader's target", "1:2", module.focusKey());
	}

	@Test
	public void focusFollowsANewerLeaderTargetButKeepsAClick()
	{
		when(dps.leaderTarget()).thenReturn(ref("1:3", "Supreme", 200));
		module.buildCards();
		assertEquals("1:3", module.focusKey());

		module.focus("1:9");
		module.buildCards();
		assertEquals("a click sticks while the leader keeps the same target", "1:9", module.focusKey());

		when(dps.leaderTarget()).thenReturn(ref("1:5", "Rex", 400));
		module.buildCards();
		assertEquals("the leader switching target moves the focus", "1:5", module.focusKey());
	}

	@Test
	public void defenceComesFromTheTrackerThenTheMonsterData() throws Exception
	{
		// npc id 1: Defence level 150 in the monster data
		List<String> rows = Collections.singletonList(
				"Rex,,,0,0,0,0,0,0,0,1,0,Crush,0,255,255,255,150,0,0,4");
		set("monsters", MonsterData.parse(rows));
		when(defence.levelsOf(eq(1), anyInt(), anyString())).thenReturn(null);
		when(defence.levelsOf(1, 2, "Nex")).thenReturn(new DefenceLevels(260, 182, 250, false, false, true, 230));
		when(dps.fightTargets(anyInt())).thenReturn(Arrays.asList(ref("1:2", "Nex", 20), ref("1:3", "Rex", 10)));

		List<TargetsModule.Card> cards = module.buildCards();
		assertEquals("the tracker's live value", 182, cards.get(0).defenceNow);
		assertEquals(250, cards.get(0).floor);
		assertEquals("not tracked: its Defence level", 150, cards.get(1).defenceNow);
		assertEquals(150, cards.get(1).defenceBase);
		assertEquals(0, cards.get(1).floor);
	}

	@Test
	public void showsAtMostTwelve()
	{
		List<DpsModule.TargetRef> many = new ArrayList<>();
		for (int i = 0; i < 20; i++)
		{
			many.add(ref("1:" + i, "Goblin", i));
		}
		when(dps.fightTargets(anyInt())).thenReturn(many);
		assertEquals(TargetsModule.MAX_CARDS, module.buildCards().size());
	}

	private void set(String name, Object value) throws Exception
	{
		Field f = TargetsModule.class.getDeclaredField(name);
		f.setAccessible(true);
		f.set(module, value);
	}
}
