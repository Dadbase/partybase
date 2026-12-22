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
package com.dadbase.partybase.targets;

import com.dadbase.partybase.targets.render.ModelSnapshot;
import com.dadbase.partybase.targets.render.TextureClock;
import com.dadbase.partybase.targets.render.TextureSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.Model;
import net.runelite.api.ModelData;
import net.runelite.api.NPC;
import net.runelite.api.NPCComposition;
import net.runelite.api.WorldView;

/**
 * Copies the focused target's 3D model for the Targets tab (ported approach from Model Popout): the live, animated
 * model while the NPC is on screen, otherwise a still model built from its NPC definition. Client thread only.
 */
@Slf4j
final class TargetModelCapture
{
	/** A copied model, ready to draw on another thread. */
	static final class Frame
	{
		final ModelSnapshot model;
		final TextureSet textures;
		final double texturePhase;
		/** Copied from the NPC on screen (animated), not from its definition. */
		final boolean live;

		Frame(ModelSnapshot model, TextureSet textures, double texturePhase, boolean live)
		{
			this.model = model;
			this.textures = textures;
			this.texturePhase = texturePhase;
			this.live = live;
		}
	}

	/** Returned when the model looks exactly as last time: nothing to send or redraw. */
	static final Frame UNCHANGED = new Frame(null, TextureSet.EMPTY, 0, false);

	/** Still models are kept per NPC id; a few dozen is plenty. */
	private static final int MAX_CACHED = 32;

	private final Client client;
	private final Map<Integer, ModelSnapshot> stillModels = new HashMap<>();
	private final TextureClock clock = new TextureClock();
	private TextureSet textures = TextureSet.EMPTY;
	private String lastKey;
	private ModelSnapshot lastModel;

	TargetModelCapture(Client client)
	{
		this.client = client;
	}

	/**
	 * The target's model now; UNCHANGED when it looks exactly as last time (an idle pose, or a still model), or null
	 * when neither the NPC nor its definition has one.
	 */
	Frame capture(String key, int npcId, String name)
	{
		NPC npc = onScreen(key, npcId, name);
		ModelSnapshot snapshot = null;
		boolean live = false;
		try
		{
			Model model = npc == null ? null : npc.getModel();
			if (model != null)
			{
				snapshot = ModelSnapshot.capture(model, client.getTextureProvider());
				live = true;
			}
		}
		catch (RuntimeException e)
		{
			log.debug("Partybase: could not copy the target's live model", e);
		}
		if (snapshot == null)
		{
			snapshot = still(npc != null ? npc.getId() : npcId);
		}
		if (snapshot == null)
		{
			lastKey = key;
			lastModel = null;
			return null;
		}
		boolean sameTarget = key.equals(lastKey);
		if (sameTarget && !textures.animated() && (snapshot == lastModel || snapshot.sameAppearance(lastModel)))
		{
			return UNCHANGED;
		}
		lastKey = key;
		lastModel = snapshot;
		int cycle = client.getGameCycle();
		try
		{
			// only textured models need their textures copied
			textures = !snapshot.textured() ? TextureSet.EMPTY
				: TextureSet.capture(client.getTextureProvider(), snapshot, null, cycle, client.isGpu(), textures);
		}
		catch (RuntimeException e)
		{
			log.debug("Partybase: could not copy textures; using flat colours", e);
		}
		long now = System.nanoTime();
		clock.observe(cycle, now);
		return new Frame(snapshot, textures, clock.phase(now), live);
	}

	void clear()
	{
		stillModels.clear();
		textures = TextureSet.EMPTY;
		lastKey = null;
		lastModel = null;
	}

	/** The NPC for this target key, when it is on screen in your world. */
	private NPC onScreen(String key, int npcId, String name)
	{
		int colon = key.indexOf(':');
		WorldView wv = client.getTopLevelWorldView();
		if (colon < 0 || wv == null)
		{
			return null;
		}
		try
		{
			if (Integer.parseInt(key.substring(0, colon)) != client.getWorld())
			{
				return null;
			}
			NPC npc = wv.npcs().byIndex(Integer.parseInt(key.substring(colon + 1)));
			// NPC indexes are reused: make sure it is still the same monster
			if (npc == null || (npc.getId() != npcId && (name == null || !name.equals(npc.getName()))))
			{
				return null;
			}
			return npc;
		}
		catch (NumberFormatException e)
		{
			return null;
		}
	}

	/** A model from the NPC's definition: its parts merged and recoloured, standing still. */
	private ModelSnapshot still(int npcId)
	{
		if (npcId < 0)
		{
			return null;
		}
		ModelSnapshot cached = stillModels.get(npcId);
		if (cached != null)
		{
			return cached;
		}
		try
		{
			NPCComposition def = client.getNpcDefinition(npcId);
			if (def != null && def.getConfigs() != null)
			{
				NPCComposition transformed = def.transform();
				if (transformed != null)
				{
					def = transformed;
				}
			}
			int[] ids = def == null ? null : def.getModels();
			if (ids == null || ids.length == 0)
			{
				return null;
			}
			List<ModelData> parts = new ArrayList<>();
			for (int id : ids)
			{
				ModelData part = client.loadModelData(id);
				if (part != null)
				{
					parts.add(part);
				}
			}
			if (parts.isEmpty())
			{
				return null;
			}
			ModelData merged = client.mergeModels(parts.toArray(new ModelData[0]), parts.size()).cloneColors();
			short[] from = def.getColorToReplace();
			short[] to = def.getColorToReplaceWith();
			if (from != null && to != null)
			{
				for (int i = 0; i < Math.min(from.length, to.length); i++)
				{
					merged.recolor(from[i], to[i]);
				}
			}
			Model model = merged.light();
			ModelSnapshot snapshot = model == null ? null : ModelSnapshot.capture(model, client.getTextureProvider());
			if (snapshot != null)
			{
				if (stillModels.size() >= MAX_CACHED)
				{
					stillModels.clear();
				}
				stillModels.put(npcId, snapshot);
			}
			return snapshot;
		}
		catch (RuntimeException e)
		{
			log.debug("Partybase: could not build a model for NPC {}", npcId, e);
			return null;
		}
	}
}
