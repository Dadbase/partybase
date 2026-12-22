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
package com.dadbase.partybase.loot;

import static com.dadbase.partybase.loot.LootSessionTest.drop;
import static com.dadbase.partybase.loot.LootSessionTest.payment;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import com.dadbase.partybase.loot.LootBook.Result;
import com.google.gson.Gson;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Before;
import org.junit.Test;

public class LootBookTest
{
	private final LootBook book = new LootBook();

	@Before
	public void setUp()
	{
		book.joined(1, 0);
	}

	private static PartybaseLootMessage message(String session, LootDrop... drops)
	{
		PartybaseLootMessage m = new PartybaseLootMessage();
		m.session = session;
		m.drops = Arrays.asList(drops);
		return m;
	}

	private static LootDrop newer(LootDrop d, long value)
	{
		LootDrop c = d.copy();
		c.value = value;
		c.revision++;
		return c;
	}

	@Test
	public void membersSpeakForTheirOwnDrops()
	{
		LootDrop a = drop("a", "Al", 100, "Al", "Bob");
		assertEquals(Result.CHANGED, book.receive(message(null, a), "Al", false, 1));
		assertEquals("Bob can't change Al's", Result.NOTHING, book.receive(message(null, newer(a, 5)), "Bob", false, 2));
		assertEquals("or add one for Al", Result.NOTHING, book.receive(message(null, drop("b", "Al", 9)), "Bob", false, 2));
		LootDrop stolen = newer(a, 100);
		stolen.owner = "Bob";
		assertEquals("or take it over", Result.NOTHING, book.receive(message(null, stolen), "Bob", false, 2));
		assertEquals("an old version does nothing", Result.NOTHING, book.receive(message(null, a), "Al", false, 3));
		assertEquals(Result.CHANGED, book.receive(message(null, newer(a, 80)), "Al", false, 4));
		assertEquals(80, book.current().drops.get("a").value);
	}

	@Test
	public void theLeaderCanChangeEveryonesDrops()
	{
		LootDrop a = drop("a", "Al", 100, "Al", "Bob");
		book.receive(message(null, a), "Al", false, 1);
		book.receive(message("s", newer(a, 70)), "Lea", true, 2);
		assertEquals(70, book.current().drops.get("a").value);
	}

	@Test
	public void theFirstWordFromTheLeaderKeepsYourDrops()
	{
		book.current().put(drop("mine", "Me", 100));
		assertEquals(Result.JOINED_SESSION, book.receive(message("s"), "Lea", true, 1));
		assertEquals("s", book.current().id);
		assertEquals(1, book.current().drops.size());
	}

	@Test
	public void theLeadersNewSessionStartsEmptyAndKeepsTheOldOne()
	{
		book.receive(message("s", drop("a", "Lea", 100)), "Lea", true, 1);
		book.receive(message("t", drop("b", "Lea", 50)), "Lea", true, 2);
		assertEquals(2, book.sessions.size());
		assertEquals(50, book.current().total());
		assertEquals("late news of the old session", Result.NOTHING,
			book.receive(message("s", drop("c", "Al", 100)), "Al", false, 3));
		assertEquals("only the leader starts sessions", Result.NOTHING,
			book.receive(message("u", drop("c", "Al", 100)), "Al", false, 3));
		assertEquals("t", book.current().id);
	}

	@Test
	public void eitherSideMarksAPayment()
	{
		PartybaseLootMessage m = new PartybaseLootMessage();
		m.payments = Collections.singletonList(payment("p", "Al", "Bob", 5));
		assertEquals(Result.NOTHING, book.receive(m, "Cat", false, 1));
		assertEquals(Result.CHANGED, book.receive(m, "Bob", false, 1));
	}

	@Test
	public void smallTotalsAreYourOwn()
	{
		PartybaseLootMessage m = new PartybaseLootMessage();
		m.small = Collections.singletonMap("Al", 50L);
		assertEquals(Result.NOTHING, book.receive(m, "Bob", false, 1));
		assertEquals(Result.CHANGED, book.receive(m, "Al", false, 1));
		assertEquals("the same total again adds nothing", Result.NOTHING, book.receive(m, "Al", false, 1));
		assertEquals(50, book.current().total());
	}

	@Test
	public void oddMessagesAreLeftOut()
	{
		LootDrop html = drop("a", "Al", 100);
		html.itemName = "<html><b>x";
		LootDrop twice = drop("b", "Al", 100, "Al", "Al");
		LootDrop negative = drop("c", "Al", -100);
		LootDrop noList = drop("d", "Al", 100);
		noList.sharers = null;
		assertEquals(Result.NOTHING, book.receive(message(null, html, twice, negative, noList, null), "Al", false, 1));
		assertTrue(book.current().isEmpty());
	}

	@Test
	public void aFullSessionReachesALateJoinerThroughTheLeader()
	{
		LootBook leader = new LootBook();
		leader.joined(1, 0);
		assertTrue(leader.nameSession());
		assertFalse(leader.nameSession());
		leader.receive(message(null, drop("x", "Al", 7)), "Al", false, 1);
		leader.receive(message(leader.current().id, drop("a", "Al", 100, "Al", "Lea")), "Al", false, 1);
		Gson gson = new Gson();
		PartybaseLootMessage m = message(leader.current().id, leader.current().drops.values().toArray(new LootDrop[0]));
		book.receive(gson.fromJson(gson.toJson(m), PartybaseLootMessage.class), "Lea", true, 2);
		assertEquals(leader.current().total(), book.current().total());
		assertEquals(leader.current().debts().get(0).amount, book.current().debts().get(0).amount);
	}

	@Test
	public void theSamePartyGoesOnAndAnotherOneStartsAgain()
	{
		book.current().put(drop("a", "Al", 100));
		book.joined(1, 1000);
		assertEquals(1, book.current().drops.size());
		book.joined(2, 2000);
		assertTrue(book.current().isEmpty());
		book.joined(1, 3000);
		assertEquals("back in the first party", 1, book.current().drops.size());
		book.joined(1, 4000 + LootBook.RESUME_MS);
		assertTrue("the next day is a new session", book.current().isEmpty());
		assertNotNull(book.sessions.get(1).drops.get("a"));
	}
}
