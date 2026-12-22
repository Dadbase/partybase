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
package com.dadbase.partybase;

import com.dadbase.partybase.metronome.MetronomeModule;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.ChatMessageType;
import net.runelite.api.GameState;
import net.runelite.api.events.GameStateChanged;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.PluginChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginManager;

/**
 * Warns in the chatbox when a plugin whose feature Partybase already has is also running, since both would draw
 * the same overlays or use the same hotkeys. Once per plugin per client session; setting "Warn about overlapping
 * plugins".
 */
@Singleton
public class OverlapCheck implements PartybaseModule
{
	/** A plugin Partybase overlaps with: its main class, its name, and what both do. */
	static final class Known
	{
		final String className;
		final String name;
		final String overlap;

		Known(String className, String name, String overlap)
		{
			this.className = className;
			this.name = name;
			this.overlap = overlap;
		}
	}

	static final List<Known> KNOWN = Arrays.asList(
			new Known("thestonedturtle.partypanel.PartyPanelPlugin", "Hub Party Panel", "a party side panel"),
			new Known("com.goldendps.GoldenDpsPlugin", "GoldenDPS", "a DPS meter overlay and side panel"),
			new Known("net.runelite.client.plugins.dpscounter.DpsCounterPlugin", "DPS Counter", "a party DPS overlay"),
			new Known("net.betterpartydefence.BetterPartyDefencePlugin", "Better Party Defence", "defence readouts over bosses"),
			new Known("com.partydefencetracker.DefenceTrackerPlugin", "Party Defence Tracker", "defence readouts over bosses"),
			new Known("com.visualmetronome.VisualMetronomePlugin", "Visual Metronome", "metronome overlays and hotkeys"),
			new Known("com.leaguepings.LeaguePingsPlugin", "Better Pings", "an Alt+click ping wheel"),
			new Known("com.instancepartypings.InstancePartyPingsPlugin", "Instance Party Pings",
				"pings shown across instances"),
			new Known("com.PartyPotionTracker.PotionTrackerPlugin", "Party Potion Tracker",
				"raid potion highlights and pickup messages"),
			new Known("com.sirtowliee.vengeguard.VengeGuardPlugin", "VengeGuard", "hiding Cast Vengeance Other"),
			new Known("com.teamkindlingtracker.TeamKindlingTrackerPlugin", "Team Kindling Tracker",
				"Ice Demon kindling counts"),
			new Known("com.whosgonnapoop.WhosGonnaPoop", "Who's Gonna Poop", "Kephri pooper orbs"));

	@Inject
	private PluginManager pluginManager;

	@Inject
	private ChatMessageManager chat;

	@Inject
	private PartybaseConfig config;

	/** Plugins already warned about this client session. */
	private final Set<String> warned = new HashSet<>();

	@Override
	public void startUp(PartybasePlugin plugin)
	{
		// the first check waits for the login, so the warning is seen
	}

	@Override
	public void shutDown()
	{
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged e)
	{
		if (e.getGameState() == GameState.LOGGED_IN)
		{
			for (Plugin p : pluginManager.getPlugins())
			{
				check(p);
			}
		}
	}

	/** Someone turns on an overlapping plugin while Partybase runs. */
	@Subscribe
	public void onPluginChanged(PluginChanged e)
	{
		if (e.isLoaded())
		{
			check(e.getPlugin());
		}
	}

	private void check(Plugin p)
	{
		Known k = known(p.getClass().getName());
		// with "Take over Visual Metronome" the two are meant to run side by side, one solo and one in a party
		boolean takenOver = MetronomeModule.VISUAL_METRONOME.equals(k == null ? null : k.className)
			&& config.metronomeTakeOver();
		if (k == null || takenOver || !config.warnOverlappingPlugins() || !pluginManager.isPluginActive(p)
			|| !warned.add(k.className))
		{
			return;
		}
		chat.queue(QueuedMessage.builder()
			.type(ChatMessageType.CONSOLE)
			.runeLiteFormattedMessage(message(k))
			.build());
	}

	static Known known(String className)
	{
		for (Known k : KNOWN)
		{
			if (k.className.equals(className))
			{
				return k;
			}
		}
		return null;
	}

	static String message(Known k)
	{
		return "Partybase: " + k.name + " is also on. Both add " + k.overlap
			+ ", so you may see them twice. Turn one off in the plugin list.";
	}
}
