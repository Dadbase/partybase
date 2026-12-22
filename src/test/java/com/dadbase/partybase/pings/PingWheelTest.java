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
package com.dadbase.partybase.pings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import java.awt.Point;
import java.util.Arrays;
import org.junit.Test;

public class PingWheelTest
{
	private static final Point CENTER = new Point(100, 100);

	private static PingType at(double degreesClockwiseFromTop)
	{
		double r = Math.toRadians(degreesClockwiseFromTop);
		int x = (int) Math.round(CENTER.x + 60 * Math.sin(r));
		int y = (int) Math.round(CENTER.y - 60 * Math.cos(r));
		return PingModule.hoveredType(CENTER, new Point(x, y));
	}

	@Test
	public void fiveSlicesClockwiseFromTheTop()
	{
		assertEquals(5, PingType.WHEEL.length);
		assertFalse("the plain ping is the quick click, not a segment", Arrays.asList(PingType.WHEEL).contains(PingType.PING));
		assertEquals(PingType.DANGER, at(0));
		assertEquals(PingType.PRAY_MELEE, at(72));
		assertEquals(PingType.PRAY_MAGIC, at(144));
		assertEquals(PingType.PRAY_RANGED, at(216));
		assertEquals(PingType.QUESTION, at(288));
		assertNull("dead zone in the middle", PingModule.hoveredType(CENTER, new Point(105, 100)));
	}

	@Test
	public void questionCanBeTheQuickPing()
	{
		assertEquals(PingType.QUESTION, QuickPing.QUESTION.getPingType());
		assertEquals("?", PingType.QUESTION.getChatText());
	}

	@Test
	public void iconDropsInWithABounceAndLands()
	{
		assertEquals(0, PingSceneOverlay.dropIn(0), 1e-9);
		assertTrue("overshoots near the end", PingSceneOverlay.dropIn(0.8) > 1);
		assertEquals(1, PingSceneOverlay.dropIn(1), 1e-9);
		assertEquals(1, PingSceneOverlay.dropIn(5), 1e-9);
	}

	@Test
	public void quickPingDefaultsToThePlainPing()
	{
		assertEquals(PingType.PING, QuickPing.PING.getPingType());
		assertEquals("ping.wav", PingSounds.customFileName(PingType.PING));
		assertEquals("pray_magic.wav", PingSounds.customFileName(PingType.PRAY_MAGIC));
	}
}
