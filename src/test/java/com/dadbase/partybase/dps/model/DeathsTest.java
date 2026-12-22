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
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.google.gson.Gson;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Before;
import org.junit.Test;

public class DeathsTest
{
	private static final String BOSS = "301:10";
	private static final List<Death.Hit> HITS = Arrays.asList(new Death.Hit(52, "Vorkath", false, 0),
			new Death.Hit(31, "Venom", false, 1800));

	private FightTracker tracker;

	@Before
	public void setUp()
	{
		tracker = new FightTracker();
	}

	private void hit(long t, String who, PlayerKind kind)
	{
		tracker.playerHit(t, who, kind, BOSS, 1, "Vorkath", true, 10, false);
	}

	private FightReport report(Fight f, long now)
	{
		return FightReport.of(f, false, now);
	}

	@Test
	public void aDeathHasItsTimeAndLastHits()
	{
		hit(1000, "Me", PlayerKind.LOCAL);
		tracker.playerDied(7000, "Me", PlayerKind.LOCAL, HITS);

		FightReport r = report(tracker.getCurrent(), 8000);
		assertEquals(1, r.getDeaths().size());
		FightReport.DeathRow d = r.getDeaths().get(0);
		assertEquals("Me", d.player);
		assertEquals(6000, d.clockMs);
		assertEquals("Vorkath", d.hits.get(0).source);
		assertFalse("alone is not a wipe", d.wipe);
		assertEquals(1, r.row("Me").deaths);
	}

	@Test
	public void everyoneDeadIsAWipe()
	{
		hit(1000, "Me", PlayerKind.LOCAL);
		hit(1000, "Bob", PlayerKind.PARTY);
		tracker.playerDied(5000, "Bob", PlayerKind.PARTY, HITS);
		tracker.playerDied(20_000, "Me", PlayerKind.LOCAL, HITS);

		FightReport r = report(tracker.getCurrent(), 21_000);
		assertFalse(r.getDeaths().get(0).wipe);
		assertTrue(r.getDeaths().get(1).wipe);
		assertEquals(1, r.getWipes());
	}

	@Test
	public void noWipeWhenSomeoneCameBack()
	{
		hit(1000, "Me", PlayerKind.LOCAL);
		hit(1000, "Bob", PlayerKind.PARTY);
		tracker.playerDied(5000, "Bob", PlayerKind.PARTY, HITS);
		hit(30_000, "Bob", PlayerKind.PARTY);
		tracker.playerDied(40_000, "Me", PlayerKind.LOCAL, HITS);
		assertEquals(0, report(tracker.getCurrent(), 41_000).getWipes());
	}

	@Test
	public void aHitStillInTheAirDoesNotBringYouBack()
	{
		hit(1000, "Me", PlayerKind.LOCAL);
		hit(1000, "Bob", PlayerKind.PARTY);
		tracker.playerDied(5000, "Bob", PlayerKind.PARTY, HITS);
		hit(6800, "Bob", PlayerKind.PARTY);
		tracker.playerDied(9000, "Me", PlayerKind.LOCAL, HITS);
		assertEquals(1, report(tracker.getCurrent(), 9000).getWipes());
	}

	@Test
	public void seenAndSentIsOneDeath()
	{
		hit(1000, "Me", PlayerKind.LOCAL);
		hit(1000, "Bob", PlayerKind.PARTY);
		tracker.playerDied(5000, "Bob", PlayerKind.ESTIMATE, Collections.emptyList());
		tracker.playerDied(5600, "Bob", PlayerKind.PARTY, HITS);
		FightReport r = report(tracker.getCurrent(), 6000);
		assertEquals(1, r.getDeaths().size());
		assertEquals(52, r.getDeaths().get(0).hits.get(0).amount);
	}

	@Test
	public void passersByDoNotCount()
	{
		hit(1000, "Me", PlayerKind.LOCAL);
		tracker.playerDied(2000, "Stranger", PlayerKind.ESTIMATE, Collections.emptyList());
		assertTrue(report(tracker.getCurrent(), 3000).getDeaths().isEmpty());
		assertNull(report(tracker.getCurrent(), 3000).row("Stranger"));
	}

	@Test
	public void dyingWithTheBossCountsForThatFight()
	{
		hit(1000, "Me", PlayerKind.LOCAL);
		tracker.npcDied(5000, BOSS, true);
		tracker.playerDied(6200, "Me", PlayerKind.LOCAL, HITS);
		assertEquals(1, tracker.getHistory().get(0).deaths.size());
		tracker.playerDied(60_000, "Me", PlayerKind.LOCAL, HITS);
		assertEquals("no fight to put it in", 1, tracker.getHistory().get(0).deaths.size());
	}

	@Test
	public void aRaidDeathShowsInTheRaidAndItsBoss()
	{
		tracker.startRaid(0, "Theatre of Blood");
		hit(1000, "Me", PlayerKind.LOCAL);
		tracker.playerDied(4000, "Me", PlayerKind.LOCAL, HITS);
		assertEquals(1, tracker.getCurrent().deaths.size());
		assertEquals(1, tracker.getBossPart().deaths.size());
	}

	@Test
	public void theSessionTotalAddsDeaths()
	{
		hit(1000, "Me", PlayerKind.LOCAL);
		tracker.playerDied(4000, "Me", PlayerKind.LOCAL, HITS);
		tracker.npcDied(9000, BOSS, true);
		hit(20_000, "Me", PlayerKind.LOCAL);
		tracker.playerDied(24_000, "Me", PlayerKind.LOCAL, HITS);
		assertEquals(2, report(tracker.getSessionTotal(25_000), 25_000).row("Me").deaths);
	}

	@Test
	public void deathsAreSavedAndOldSavesStillLoad()
	{
		hit(1000, "Me", PlayerKind.LOCAL);
		tracker.playerDied(4000, "Me", PlayerKind.LOCAL, HITS);
		Gson gson = new Gson();
		Fight back = gson.fromJson(gson.toJson(tracker.getCurrent().copy()), Fight.class);
		assertEquals("Venom", back.deaths.get(0).hits.get(1).source);

		Fight old = gson.fromJson("{\"id\":\"a\",\"startMs\":1}", Fight.class);
		assertTrue(report(old, 10).getDeaths().isEmpty());
	}
}
