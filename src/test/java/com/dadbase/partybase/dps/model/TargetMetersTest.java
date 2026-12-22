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
package com.dadbase.partybase.dps.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class TargetMetersTest
{
	private static final String VERZIK = "302:7";

	/** Verzik: three forms (ids) on one NPC index, killed in P3. */
	private static Fight verzik()
	{
		Fight f = new Fight("f1", "s", 0);
		f.player("Alice", PlayerKind.LOCAL);
		f.player("Bob", PlayerKind.PARTY);
		f.phaseHit(1_000, VERZIK, 8370, "Verzik Vitur", "Alice", 100, false);
		f.phaseHit(11_000, VERZIK, 8370, "Verzik Vitur", "Bob", 300, false);
		f.phaseHit(20_000, VERZIK, 8372, "Verzik Vitur", "Alice", 50, false);
		f.phaseHit(30_000, VERZIK, 8372, "Verzik Vitur", "Alice", 50, false);
		f.phaseHit(40_000, VERZIK, 8374, "Verzik Vitur", "Bob", 90, false);
		f.phaseDied(43_000, VERZIK);
		return f;
	}

	@Test
	public void eachPhaseIsItsOwnMeterNewestFirst()
	{
		List<TargetMeters.Meter> meters = TargetMeters.ofFight(verzik(), false, 50_000);
		assertEquals(3, meters.size());
		assertEquals("Verzik Vitur P3", meters.get(0).title);
		assertEquals("Verzik Vitur P2", meters.get(1).title);
		assertEquals("Verzik Vitur P1", meters.get(2).title);

		TargetMeters.Meter p1 = meters.get(2);
		assertEquals(400, p1.total);
		assertEquals("biggest first", "Bob", p1.rows.get(0).name);
		assertEquals(75.0, p1.rows.get(0).percent, 0.01);
		assertEquals("300 over 10 s", 30.0, p1.rows.get(0).dps, 0.01);
		assertFalse(p1.dead);

		TargetMeters.Meter p3 = meters.get(0);
		assertTrue("died in P3", p3.dead);
		assertEquals(3_000, p3.durationMs);
	}

	@Test
	public void oneFormMeansNoPhaseNumber()
	{
		Fight f = new Fight("f", "s", 0);
		f.phaseHit(1_000, "302:1", 3029, "Goblin", "Alice", 5, false);
		assertEquals("Goblin", TargetMeters.ofFight(f, false, 2_000).get(0).title);
	}

	@Test
	public void theLivePhaseRunsToNow()
	{
		Fight f = new Fight("f", "s", 0);
		f.phaseHit(1_000, "302:1", 3029, "Goblin", "Alice", 5, false);
		TargetMeters.Meter m = TargetMeters.ofFight(f, true, 11_000).get(0);
		assertTrue(m.live);
		assertEquals(10_000, m.durationMs);
	}

	@Test
	public void keepsTheLast20RunningFightFirstWithoutRaidDuplicates()
	{
		List<Fight> history = new ArrayList<>();
		for (int i = 0; i < 30; i++)
		{
			Fight f = new Fight("old" + i, "s", 0);
			f.phaseHit(1_000 + i, "302:" + i, 3029, "Goblin " + i, "Alice", 5, false);
			history.add(f);
		}
		Fight raidBoss = verzik();
		raidBoss.partOf = "raid";
		history.add(0, raidBoss);
		Fight running = new Fight("now", "s", 0);
		running.phaseHit(60_000, "302:99", 3029, "Hill Giant", "Alice", 9, false);

		List<TargetMeters.Meter> meters = TargetMeters.recent(running, history, 70_000, 20);
		assertEquals(20, meters.size());
		assertEquals("Hill Giant", meters.get(0).title);
		assertTrue(meters.get(0).live);
		assertEquals("a raid's boss part is skipped", "Goblin 0", meters.get(1).title);
		assertFalse(meters.get(1).live);
	}

	@Test
	public void fightsSavedBeforePhasesStillGetMeters()
	{
		Fight f = new Fight("old", "s", 0);
		TargetStats t = f.target("302:1", 3029, "Goblin", false);
		t.hitAt(1_000);
		t.hitAt(5_000);
		f.player("Alice", PlayerKind.LOCAL).addHit("302:1", 40, false);
		f.phases = null;
		List<TargetMeters.Meter> meters = TargetMeters.recent(null, Collections.singletonList(f), 9_000, 20);
		assertEquals(1, meters.size());
		assertEquals(40, meters.get(0).total);
		assertEquals(10.0, meters.get(0).rows.get(0).dps, 0.01);
	}
}
