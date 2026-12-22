/*
 * Copyright (c) 2023, ElOsoGroso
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
package com.dadbase.partybase.kephri;

import static org.junit.Assert.assertEquals;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public class PoopRotationTest
{
	private static PoopRotation party(int poopers, String... names)
	{
		PoopRotation r = new PoopRotation();
		r.setMembers(Arrays.asList(names));
		r.setCount(poopers);
		return r;
	}

	@Test
	public void onePooperGoesRoundTheOrbs()
	{
		PoopRotation r = party(1, "A", "B", "C");
		assertEquals(Collections.singletonList("A"), r.poopers());
		r.advance();
		assertEquals(Collections.singletonList("B"), r.poopers());
		r.advance();
		r.advance();
		assertEquals("wraps round", Collections.singletonList("A"), r.poopers());
	}

	@Test
	public void twoPoopersMoveOnInPairs()
	{
		PoopRotation r = party(2, "A", "B", "C", "D", "E");
		assertEquals(Arrays.asList("A", "B"), r.poopers());
		r.advance();
		assertEquals(Arrays.asList("C", "D"), r.poopers());
		r.advance();
		assertEquals(Arrays.asList("E", "A"), r.poopers());
	}

	@Test
	public void aDeadPoopersTurnPassesOnAndTheDeadAreSkipped()
	{
		PoopRotation r = party(1, "A", "B", "C");
		r.died("A");
		assertEquals(Collections.singletonList("B"), r.poopers());
		r.advance();
		r.advance();
		assertEquals("A is skipped", Collections.singletonList("B"), r.poopers());
	}

	@Test
	public void nothingMovesWhenEveryonePoops()
	{
		PoopRotation r = party(2, "A", "B");
		r.advance();
		assertEquals(Arrays.asList("A", "B"), r.poopers());
	}

	@Test
	public void everyoneDeadStartsAgain()
	{
		PoopRotation r = party(1, "A", "B");
		r.advance();
		r.died("A");
		r.died("B");
		assertEquals(Collections.singletonList("A"), r.poopers());
	}

	@Test
	public void switchingToTwoPoopersAddsTheNextOne()
	{
		PoopRotation r = party(1, "A", "B", "C");
		r.advance();
		r.setCount(2);
		assertEquals(Arrays.asList("B", "C"), r.poopers());
		r.setCount(1);
		assertEquals(Collections.singletonList("B"), r.poopers());
	}
}
