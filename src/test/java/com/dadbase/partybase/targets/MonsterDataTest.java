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
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import java.util.Arrays;
import org.junit.Test;

public class MonsterDataTest
{
	@Test
	public void readsQuotedListsAndForms()
	{
		MonsterData d = MonsterData.parse(Arrays.asList(
			"Vorkath#Post-quest,Fire,50,240,0,26,108,108,108,108,\"8059,8061\",\"32,72,121\",\"Melee, Ranged, Magic\",0,750,560,308,214,150,308,5"));
		MonsterData.Monster v = d.get(8061);
		assertEquals("Vorkath", v.name);
		assertEquals("Post-quest", v.form);
		assertEquals("750", v.hitpoints);
		assertEquals("214", v.defence);
		assertEquals(Arrays.asList("32", "72", "121"), v.maxHits);
		assertEquals(Arrays.asList("Melee", "Ranged", "Magic"), v.attackStyles);
		assertEquals("5", v.attackSpeed);
		assertEquals("Fire", v.weakness);
		assertNull(d.get(1));
	}

	@Test
	public void theBundledFileLoads()
	{
		MonsterData d = MonsterData.load();
		assertTrue("thousands of NPC ids", d.size() > 3000);
	}
}
