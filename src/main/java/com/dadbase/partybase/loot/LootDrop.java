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
import java.util.ArrayList;
import java.util.List;

/** One stack of items a party member got. Sent to the party and saved as JSON, so field names are short. */
class LootDrop
{
	@SerializedName("i")
	String id;
	/** Who holds the item. */
	@SerializedName("o")
	String owner;
	@SerializedName("it")
	int itemId;
	@SerializedName("n")
	String itemName;
	@SerializedName("q")
	int quantity;
	/** The monster, raid or chest it came from. */
	@SerializedName("s")
	String source;
	@SerializedName("t")
	long atMs;
	/** What the whole stack is worth to the party: the price, less tax, or what it was sold for. */
	@SerializedName("v")
	long value;
	@SerializedName("sp")
	boolean split;
	/** Who shares it when it is split. */
	@SerializedName("w")
	List<String> sharers = new ArrayList<>();
	/** Goes up with every change, so the newest version wins. */
	@SerializedName("r")
	int revision;

	LootDrop copy()
	{
		LootDrop c = new LootDrop();
		c.id = id;
		c.owner = owner;
		c.itemId = itemId;
		c.itemName = itemName;
		c.quantity = quantity;
		c.source = source;
		c.atMs = atMs;
		c.value = value;
		c.split = split;
		c.sharers = new ArrayList<>(sharers);
		c.revision = revision;
		return c;
	}

	/** What each sharer gets, 0 when it is not split. Coins that don't divide stay with the owner. */
	long share()
	{
		return split && !sharers.isEmpty() ? value / sharers.size() : 0;
	}
}
