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

import com.google.gson.annotations.SerializedName;
import java.util.List;
import java.util.Map;
import net.runelite.client.party.messages.PartyMemberMessage;

/**
 * Loot news: new or changed drops and payments, small totals and, from the leader, the session and its split rules.
 * The party server identifies messages by class name, which must therefore never change.
 */
public class PartybaseLootMessage extends PartyMemberMessage
{
	/** The loot session this belongs to; null when the sender has not heard the leader's yet. */
	@SerializedName("s")
	String session;
	/** The sender's character name. */
	@SerializedName("n")
	String name;
	@SerializedName("d")
	List<LootDrop> drops;
	@SerializedName("p")
	List<LootPayment> payments;
	/** Total value of drops too small to list, by member. */
	@SerializedName("l")
	Map<String, Long> small;
	/** From the leader: drops worth at least this are split. Null from others. */
	@SerializedName("m")
	Long splitMin;
	/** From the leader: values are after Grand Exchange tax. */
	@SerializedName("x")
	boolean afterTax;
}
