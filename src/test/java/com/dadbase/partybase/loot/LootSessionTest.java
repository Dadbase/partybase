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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class LootSessionTest
{
	private final LootSession session = new LootSession(1, 0);

	static LootDrop drop(String id, String owner, long value, String... sharers)
	{
		LootDrop d = new LootDrop();
		d.id = id;
		d.owner = owner;
		d.itemName = "Item " + id;
		d.quantity = 1;
		d.value = value;
		d.split = sharers.length > 0;
		d.sharers = new ArrayList<>(Arrays.asList(sharers));
		return d;
	}

	static LootPayment payment(String id, String from, String to, long amount)
	{
		LootPayment p = new LootPayment();
		p.id = id;
		p.from = from;
		p.to = to;
		p.amount = amount;
		return p;
	}

	private String debts()
	{
		List<String> out = new ArrayList<>();
		session.debts().forEach(d -> out.add(d.from + ">" + d.to + " " + d.amount));
		return String.join(", ", out);
	}

	@Test
	public void theOwnerPaysEveryoneTheirShare()
	{
		session.put(drop("a", "Al", 300, "Al", "Bob", "Cat"));
		assertEquals("Al>Bob 100, Al>Cat 100", debts());
	}

	@Test
	public void dropsAreSetOffAgainstEachOther()
	{
		session.put(drop("a", "Al", 300, "Al", "Bob", "Cat"));
		session.put(drop("b", "Bob", 150, "Al", "Bob", "Cat"));
		// Al owes 200 and is owed 50; Bob owes 100 and is owed 100
		assertEquals("Al>Cat 150", debts());
	}

	@Test
	public void unsplitDropsAreKept()
	{
		session.put(drop("a", "Al", 300));
		session.putSmall("Bob", 40);
		assertEquals("", debts());
		assertEquals(340, session.total());
		assertEquals(0, session.splitTotal());
	}

	@Test
	public void anOwnerWhoDoesNotShareOwesAllOfIt()
	{
		session.put(drop("a", "Al", 200, "Bob", "Cat"));
		assertEquals("Al>Bob 100, Al>Cat 100", debts());
	}

	@Test
	public void coinsThatDoNotDivideStayWithTheOwner()
	{
		session.put(drop("a", "Al", 100, "Al", "Bob", "Cat"));
		assertEquals("Al>Bob 33, Al>Cat 33", debts());
	}

	@Test
	public void paymentsSettleAndCanBeUndone()
	{
		session.put(drop("a", "Al", 200, "Al", "Bob"));
		LootPayment p = payment("p", "Al", "Bob", 100);
		assertTrue(session.put(p));
		assertEquals("", debts());
		LootPayment undo = p.copy();
		undo.undone = true;
		assertTrue(session.put(undo));
		assertEquals("Al>Bob 100", debts());
		assertFalse("an undone payment stays undone", session.put(p));
	}

	@Test
	public void aLowerSalePriceAfterPayingIsPaidBack()
	{
		session.put(drop("a", "Al", 200, "Al", "Bob"));
		session.put(payment("p", "Al", "Bob", 100));
		LootDrop sold = drop("a", "Al", 160, "Al", "Bob");
		sold.revision = 1;
		session.put(sold);
		assertEquals("Bob>Al 20", debts());
	}

	@Test
	public void balancesAlwaysAddUpToNothing()
	{
		String[] who = {"Al", "Bob", "Cat", "Dee", "Eve"};
		for (int i = 0; i < 60; i++)
		{
			String[] sharers = Arrays.copyOfRange(who, i % 3, 3 + i % 3);
			session.put(drop("d" + i, who[i * 7 % 5], 1_000_003L * (i + 1), sharers));
		}
		assertEquals(0, session.balances().values().stream().mapToLong(Long::longValue).sum());
		int n = 0;
		for (LootSession.Debt d : session.debts())
		{
			assertTrue(d.amount > 0);
			session.put(payment("p" + n++, d.from, d.to, d.amount));
		}
		assertTrue("at most one payment less than there are members", n <= 4);
		assertTrue(session.balances().isEmpty());
	}

	@Test
	public void survivesJson()
	{
		session.put(drop("a", "Al", 200, "Al", "Bob"));
		session.put(payment("p", "Al", "Bob", 40));
		session.putSmall("Al", 5);
		Gson gson = new Gson();
		LootSession back = gson.fromJson(gson.toJson(session), LootSession.class);
		assertEquals(60, back.debts().get(0).amount);
		assertEquals(205, back.total());
	}

	@Test
	public void amountsAreWrittenAndRead()
	{
		assertEquals("950", Gp.format(950));
		assertEquals("12.3k", Gp.format(12_345));
		assertEquals("2m", Gp.format(2_000_000));
		assertEquals("1.23b", Gp.format(1_239_000_000));
		assertEquals(1_200_000_000, Gp.parse("1.2b"));
		assertEquals(950_000_000, Gp.parse("950 M gp"));
		assertEquals(1_250_000, Gp.parse("1,250,000"));
		for (String bad : new String[] {null, "", "m", "-5", "1.2.3", "lots", "999999b"})
		{
			assertEquals(-1, Gp.parse(bad));
		}
	}

	@Test
	public void taxIsTwoPercentAndAtMostFiveMillionEach()
	{
		assertEquals(980_000, Gp.afterTax(1_000_000, 1));
		assertEquals(1_195_000_000, Gp.afterTax(1_200_000_000, 1));
		assertEquals("cheap items are not taxed", 4900, Gp.afterTax(49, 100));
	}
}
