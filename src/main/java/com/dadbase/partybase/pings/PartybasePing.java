/*
 * Copyright (c) 2026, willzero123 <willzerodev@gmail.com> (instance template tile, from Instance Party Pings)
 * Copyright (c) 2026, ocean <https://github.com/oshaunbeck>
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

import lombok.EqualsAndHashCode;
import lombok.Value;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.party.messages.PartyMemberMessage;

/**
 * Party message carrying a semantic ping. Only party members who also run
 * this plugin will understand it; other clients silently ignore it.
 */
@Value
@EqualsAndHashCode(callSuper = true)
public class PartybasePing extends PartyMemberMessage
{
	// NOTE: must not be named "type" - the party protocol's Gson type adapter
	// reserves that field name for its message discriminator and refuses to
	// serialize messages that redefine it.
	// pingType deserializes to null on clients that don't know a (future) enum value
	private final PingType pingType;
	private final WorldPoint point;
	/**
	 * The tile in instance template coordinates, or null outside instances. Lets a ping line up in another copy of
	 * the same instance (Colosseum, Inferno, raids). Older Partybase versions ignore it and use {@link #point}.
	 */
	private final WorldPoint template;
}
