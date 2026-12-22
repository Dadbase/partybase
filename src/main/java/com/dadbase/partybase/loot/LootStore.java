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

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import net.runelite.client.util.Filepath;

/** The loot sessions as JSON in loot.json, so debts outlive a restart. */
class LootStore
{
	private static final String FILE = "loot.json";

	static class SaveFile
	{
		int version = 1;
		/** Newest first. */
		List<LootSession> sessions = new ArrayList<>();
	}

	private final Gson gson;
	private final Filepath dir;

	LootStore(Gson gson, Filepath dir)
	{
		this.gson = gson;
		this.dir = dir;
	}

	void save(List<LootSession> sessions) throws IOException
	{
		SaveFile data = new SaveFile();
		data.sessions = sessions;
		dir.createDirectories();
		// a temporary file first, so a crash never leaves a half-written one
		Filepath tmp = dir.joinSegment(FILE + ".tmp");
		Filepath target = dir.joinSegment(FILE);
		try (Writer w = tmp.openBufferedWriter())
		{
			gson.toJson(data, w);
		}
		try
		{
			tmp.moveTo(target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		}
		catch (AtomicMoveNotSupportedException e)
		{
			tmp.moveTo(target, StandardCopyOption.REPLACE_EXISTING);
		}
	}

	/** Saved sessions, newest first. A broken file is kept aside and an empty list returned. */
	List<LootSession> load() throws IOException
	{
		Filepath file = dir.joinSegment(FILE);
		if (!file.exists())
		{
			return new ArrayList<>();
		}
		SaveFile data;
		try (Reader r = file.openBufferedReader())
		{
			data = gson.fromJson(r, SaveFile.class);
		}
		catch (JsonParseException e)
		{
			file.moveTo(dir.joinSegment("loot.broken-" + System.currentTimeMillis() + ".json"),
				StandardCopyOption.REPLACE_EXISTING);
			return new ArrayList<>();
		}
		List<LootSession> out = new ArrayList<>(data == null || data.sessions == null ? new ArrayList<>() : data.sessions);
		out.removeIf(s -> s == null || s.drops == null || s.small == null || s.payments == null);
		return out;
	}
}
