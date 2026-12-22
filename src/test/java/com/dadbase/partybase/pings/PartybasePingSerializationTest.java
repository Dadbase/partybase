/*
 * Copyright (c) 2026, ocean <https://github.com/oshaunbeck>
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
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import com.google.gson.Gson;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

/**
 * Guards against the party protocol's reserved "type" discriminator: a party
 * message with a serialized field named "type" throws JsonParseException on
 * every send, silently breaking pings for the whole party.
 */
public class PartybasePingSerializationTest
{
	@Test
	public void messageMustNotShadowThePartyTypeDiscriminator()
	{
		for (Class<?> c = PartybasePing.class; c != null && c != Object.class; c = c.getSuperclass())
		{
			for (Field field : c.getDeclaredFields())
			{
				if (Modifier.isStatic(field.getModifiers()) || Modifier.isTransient(field.getModifiers()))
				{
					continue;
				}
				assertNotEquals("the party protocol reserves the field name \"type\" for its message discriminator",
					"type", field.getName());
			}
		}
	}

	@Test
	public void leaguePingRoundTripsThroughGson()
	{
		Gson gson = new Gson();
		PartybasePing ping = new PartybasePing(PingType.PRAY_MAGIC, new WorldPoint(3222, 3218, 0),
			new WorldPoint(1824, 3104, 0));

		PartybasePing back = gson.fromJson(gson.toJson(ping), PartybasePing.class);
		assertEquals(PingType.PRAY_MAGIC, back.getPingType());
		assertEquals(ping.getPoint(), back.getPoint());
		assertEquals("the instance template tile", ping.getTemplate(), back.getTemplate());
	}

	@Test
	public void aPingFromAnOlderVersionHasNoTemplate()
	{
		PartybasePing back = new Gson().fromJson(
			"{\"pingType\":\"DANGER\",\"point\":{\"x\":3222,\"y\":3218,\"plane\":0}}", PartybasePing.class);
		assertEquals(new WorldPoint(3222, 3218, 0), back.getPoint());
		assertNull(back.getTemplate());
	}
}
