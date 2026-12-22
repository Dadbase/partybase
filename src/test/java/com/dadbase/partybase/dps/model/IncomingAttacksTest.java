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
import org.junit.Test;

public class IncomingAttacksTest
{
	private final IncomingAttacks attacks = new IncomingAttacks();

	private void check(int tick, String name, boolean guess)
	{
		IncomingAttacks.Source s = attacks.sourceOf(tick, 50, 50, "Boss");
		assertEquals(name, s.name);
		assertEquals(guess, s.guess);
	}

	@Test
	public void aProjectileHitsWhenItLands()
	{
		attacks.projectile(10, 14, "Mage");
		attacks.animation(13, "Fighter");
		check(14, "Mage", false);
	}

	@Test
	public void meleeHitsWithItsAnimation()
	{
		attacks.animation(20, "Fighter");
		check(21, "Fighter", false);
	}

	@Test
	public void twoAttackersAtOnceIsAGuess()
	{
		attacks.animation(20, "Fighter");
		attacks.animation(20, "Brute");
		assertTrue(attacks.sourceOf(20, 50, 50, null).guess);
	}

	@Test
	public void groundAttacksOnlyHitNearWhereTheyLand()
	{
		attacks.groundProjectile(10, 14, "Olm", 51, 50);
		check(14, "Olm", false);
		assertNull(attacks.sourceOf(14, 60, 50, null));
	}

	@Test
	public void otherwiseTheLastAttackerOrTheBoss()
	{
		check(5, "Boss", true);
		attacks.animation(10, "Fighter");
		check(15, "Fighter", true);
		assertFalse(attacks.sourceOf(40, 50, 50, "Boss").name.equals("Fighter"));
	}
}
