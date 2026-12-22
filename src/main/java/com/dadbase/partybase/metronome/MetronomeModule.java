/*
 * Copyright (c) 2020, vincent0955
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
package com.dadbase.partybase.metronome;

import com.dadbase.partybase.PartybaseConfig;
import com.dadbase.partybase.PartybaseModule;
import com.dadbase.partybase.PartybasePlugin;
import com.dadbase.partybase.dps.DpsModule;
import com.dadbase.partybase.metronome.fullresizableoverlay.Cycle2MetronomeOverlay;
import com.dadbase.partybase.metronome.fullresizableoverlay.Cycle3MetronomeOverlay;
import com.dadbase.partybase.metronome.fullresizableoverlay.DefaultCycleMetronomeOverlay;
import com.dadbase.partybase.party.PartyLink;
import com.dadbase.partybase.party.events.PartybasePartyChanged;
import com.google.inject.Injector;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.event.KeyEvent;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.events.GameTick;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.input.KeyListener;
import net.runelite.client.input.KeyManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginInstantiationException;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayManager;

/**
 * A visual cue every game tick (ported from Visual Metronome). Instead of syncing to a typed-in name, members
 * follow the party leader: the leader's client sends its metronome every tick (PartybaseMetronomeSync) while it
 * shows one, and followers with "Sync with party leader" copy it. Works on RuneLite's party and on a relay server.
 */
@Slf4j
@Singleton
public class MetronomeModule implements PartybaseModule, KeyListener
{
	/** The standalone Visual Metronome plugin, which "Take over Visual Metronome" stops while you are in a party. */
	public static final String VISUAL_METRONOME = "com.visualmetronome.VisualMetronomePlugin";
	/** Visual Metronome's settings group. Its look and behaviour settings use the same key names as ours. */
	static final String VISUAL_METRONOME_GROUP = "visualmetronome";
	/** The settings copied from Visual Metronome: all of them but its own on/off and its name-based party sync. */
	static final String[] COPIED_KEYS =
	{
		"boxWidth", "changeFillColor", "changeFillColorOpacity", "colorCycle", "countColor",
		"currentTileBorderWidth", "currentTileCornersOnly", "currentTileFillColor", "cycle2Color", "cycle3Color",
		"decreaseTickCountHotkey", "disableFontScaling", "fontSize", "fontType", "highlightCurrentTile",
		"increaseTickCountHotkey", "mouseFollowingTick", "mouseOffsetX", "mouseOffsetY", "overheadCyclesGapDistance",
		"overheadHeight", "overheadUseCurrentColor", "overheadXCenterOffset", "showCycle2Overhead",
		"showCycle2Overlay", "showCycle3Overhead", "showCycle3Overlay", "showHideHotkey", "showPlayerTick",
		"showSecondCycle", "showThirdCycle", "showTick", "tick10Color", "tick3Color", "tick4Color", "tick5Color",
		"tick6Color", "tick7Color", "tick8Color", "tick9Color", "tickColor", "tickCount", "tickCount2", "tickCount3",
		"tickResetHotkey", "tickResetStartTick", "tockColor", "trueTileFadeout", "trueTileFadeoutTime"
	};

	@Inject
	private PluginManager pluginManager;

	/** We stopped Visual Metronome and owe it a restart. Swing thread. */
	private Plugin tookOver;

	private static final String[] SYNCED_KEYS = {"tickCount", "tickCount2", "tickCount3", "colorCycle"};
	/** Set by the leader while you follow them: not copied in a party, where the leader's counts win. */
	private static final java.util.Set<String> LEADER_KEYS = new java.util.HashSet<>(java.util.Arrays.asList(SYNCED_KEYS));

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private ConfigManager configManager;

	@Inject
	private PartybaseConfig config;

	@Inject
	private KeyManager keyManager;

	@Inject
	private ClientThread clientThread;

	@Inject
	private PartyLink partyLink;

	@Inject
	private DpsModule dps;

	/** Makes the overlays in startUp: they need this module, so they can't be injected into it. */
	@Inject
	private Injector injector;

	/** The leader resends at least this often (6 seconds). */
	static final int RESYNC_TICKS = 10;

	/** A leader sync was applied this recently (they come at least every RESYNC_TICKS): you are following. */
	private static final long FOLLOWING_MS = RESYNC_TICKS * 600L + 2_000;

	private Overlay[] overlays = new Overlay[0];
	private PartybaseMetronomeSync lastSent;
	private int ticksSinceSent;
	private MetronomePanel panel;
	private volatile long lastSyncMs;
	private boolean shown;

	protected int currentColorIndex = 0;
	protected int tickCounter = 0;
	protected int tickCounter2 = 0;
	protected int tickCounter3 = 0;
	protected Color currentColor = Color.WHITE;

	public int getCurrentColorIndex()
	{
		return currentColorIndex;
	}

	public int getTickCounter()
	{
		return tickCounter;
	}

	public int getTickCounter2()
	{
		return tickCounter2;
	}

	public int getTickCounter3()
	{
		return tickCounter3;
	}

	public Color getCurrentColor()
	{
		return currentColor;
	}

	@Override
	public void startUp(PartybasePlugin plugin)
	{
		DefaultCycleMetronomeOverlay defaultOverlay = injector.getInstance(DefaultCycleMetronomeOverlay.class);
		Cycle2MetronomeOverlay cycle2Overlay = injector.getInstance(Cycle2MetronomeOverlay.class);
		Cycle3MetronomeOverlay cycle3Overlay = injector.getInstance(Cycle3MetronomeOverlay.class);
		final Dimension defaultSize = new Dimension(config.boxWidth(), config.boxWidth());
		defaultOverlay.setPreferredSize(defaultSize);
		cycle2Overlay.setPreferredSize(defaultSize);
		cycle3Overlay.setPreferredSize(defaultSize);
		overlays = new Overlay[] {defaultOverlay, cycle2Overlay, cycle3Overlay,
			injector.getInstance(MetronomeTileOverlay.class), injector.getInstance(MetronomeNumberOverlay.class),
			injector.getInstance(MouseFollowingOverlay.class)
		};

		updateOverlaysShown();
		updateTakeOver();
		keyManager.registerKeyListener(this);
		partyLink.registerMessage(PartybaseMetronomeSync.class);
		panel = new MetronomePanel(this);
	}

	@Override
	public void shutDown()
	{
		setOverlaysShown(false);
		SwingUtilities.invokeLater(this::giveBack);
		overlays = new Overlay[0];

		tickCounter = 0;
		tickCounter2 = 0;
		tickCounter3 = 0;
		currentColorIndex = 0;
		currentColor = config.getTickColor();

		keyManager.unregisterKeyListener(this);
		partyLink.unregisterMessage(PartybaseMetronomeSync.class);
		if (panel != null)
		{
			panel.setShown(false);
		}
		panel = null;
		lastSyncMs = 0;
		lastSent = null;
	}

	// ---- the Metronome tab (Swing thread) ----

	/** The Metronome tab; null while stopped. */
	public JComponent getPanel()
	{
		return panel;
	}

	/** The tab came on or went off screen. */
	public void setPanelVisible(boolean visible)
	{
		if (panel != null)
		{
			panel.setShown(visible);
		}
	}

	/**
	 * Copies Visual Metronome's settings into ours, so the party metronome looks and behaves like your own. Only
	 * settings Visual Metronome has saved are copied (unchanged ones are at the same defaults anyway). While you follow
	 * a party leader, tick counts and colour cycles are left alone: the leader's win.
	 * @param onlyKey one key, or null for all
	 * @return how many settings changed
	 */
	int copyFromVisualMetronome(String onlyKey)
	{
		boolean following = config.metronomeSyncLeader() && partyLink.isInParty() && !dps.youLead();
		int changed = 0;
		for (String key : COPIED_KEYS)
		{
			if ((onlyKey != null && !onlyKey.equals(key)) || (following && LEADER_KEYS.contains(key)))
			{
				continue;
			}
			String value = configManager.getConfiguration(VISUAL_METRONOME_GROUP, key);
			if (value != null && !value.equals(configManager.getConfiguration(PartybaseConfig.GROUP, key)))
			{
				configManager.setConfiguration(PartybaseConfig.GROUP, key, value);
				changed++;
			}
		}
		return changed;
	}

	boolean isEnabled()
	{
		return config.metronomeEnabled();
	}

	void setEnabled(boolean enabled)
	{
		configManager.setConfiguration(PartybaseConfig.GROUP, "metronomeEnabled", enabled);
	}

	boolean isSyncLeader()
	{
		return config.metronomeSyncLeader();
	}

	void setSyncLeader(boolean sync)
	{
		configManager.setConfiguration(PartybaseConfig.GROUP, "metronomeSyncLeader", sync);
	}

	int getTickCount()
	{
		return config.tickCount();
	}

	/** Ticks per cycle, 1-10 from the tab. A follower's choice is replaced by the leader's next sync. */
	void setTickCount(int count)
	{
		int ticks = Math.max(1, Math.min(MetronomePanel.MAX_TICKS, count));
		configManager.setConfiguration(PartybaseConfig.GROUP, "tickCount", ticks);
		// start the new cycle cleanly
		clientThread.invokeLater(() ->
		{
			if (tickCounter > ticks)
			{
				tickCounter = 0;
			}
		});
	}

	/** The leader's metronome arrived in the last few seconds and is being followed. */
	boolean isFollowingLeader()
	{
		return config.metronomeSyncLeader() && System.currentTimeMillis() - lastSyncMs < FOLLOWING_MS;
	}

	/** You lead a party of more than one and show a metronome, so the party follows yours. */
	boolean isLeading()
	{
		return isActive() && dps.youLead() && partyLink.getMembers().size() > 1;
	}

	@Subscribe
	public void onGameTick(GameTick tick)
	{
		if (tickCounter % config.tickCount() == 0)
		{
			tickCounter = 0;
			if (currentColorIndex == config.colorCycle())
			{
				currentColorIndex = 0;
			}
			setCurrentColorByColorIndex(++currentColorIndex);
		}
		tickCounter++;
		if (config.enableCycle2())
		{
			if (tickCounter2 % config.tickCount2() == 0)
			{
				tickCounter2 = 0;
			}
			tickCounter2++;
		}
		if (config.enableCycle3())
		{
			if (tickCounter3 % config.tickCount3() == 0)
			{
				tickCounter3 = 0;
			}
			tickCounter3++;
		}

		// the leader shares its metronome while it runs and someone could follow
		if (isLeading())
		{
			PartybaseMetronomeSync msg = syncMessage();
			if (shouldSend(msg))
			{
				partyLink.send(msg);
			}
		}
	}

	/**
	 * Followers count ticks themselves between syncs, so the leader only sends when a cycle starts, when its settings
	 * change, and every RESYNC_TICKS ticks to correct drift (a follower who joined late, or missed a message).
	 */
	boolean shouldSend(PartybaseMetronomeSync msg)
	{
		boolean settingsChanged = lastSent == null || msg.tickCount != lastSent.tickCount
			|| msg.tickCount2 != lastSent.tickCount2 || msg.tickCount3 != lastSent.tickCount3
			|| msg.colorCycle != lastSent.colorCycle;
		boolean cycleStart = msg.tickCounter == 1;
		if (settingsChanged || cycleStart || ++ticksSinceSent >= RESYNC_TICKS)
		{
			lastSent = msg;
			ticksSinceSent = 0;
			return true;
		}
		return false;
	}

	PartybaseMetronomeSync syncMessage()
	{
		PartybaseMetronomeSync msg = new PartybaseMetronomeSync();
		msg.tickCounter = tickCounter;
		msg.tickCounter2 = tickCounter2;
		msg.tickCounter3 = tickCounter3;
		msg.colorIndex = currentColorIndex;
		msg.colorCycle = config.colorCycle();
		msg.tickCount = config.tickCount();
		msg.tickCount2 = config.tickCount2();
		msg.tickCount3 = config.tickCount3();
		return msg;
	}

	@Subscribe
	public void onPartybaseMetronomeSync(PartybaseMetronomeSync msg)
	{
		// arrives on the websocket thread; the leader is known on the client thread
		clientThread.invokeLater(() -> applySync(msg));
	}

	void applySync(PartybaseMetronomeSync msg)
	{
		if (!config.metronomeSyncLeader() || dps.youLead() || msg.getMemberId() != dps.leaderId())
		{
			return;
		}
		lastSyncMs = System.currentTimeMillis();
		tickCounter = msg.tickCounter;
		tickCounter2 = msg.tickCounter2;
		tickCounter3 = msg.tickCounter3;
		currentColorIndex = msg.colorIndex;
		setCurrentColorByColorIndex(currentColorIndex);

		// copy the leader's counts so the overlays and settings match; only write what changed
		int[] values = {msg.tickCount, msg.tickCount2, msg.tickCount3, msg.colorCycle};
		int[] current = {config.tickCount(), config.tickCount2(), config.tickCount3(), config.colorCycle()};
		for (int i = 0; i < SYNCED_KEYS.length; i++)
		{
			if (values[i] > 0 && values[i] != current[i])
			{
				configManager.setConfiguration(PartybaseConfig.GROUP, SYNCED_KEYS[i], values[i]);
			}
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (VISUAL_METRONOME_GROUP.equals(event.getGroup()))
		{
			if (config.metronomeKeepInSync())
			{
				copyFromVisualMetronome(event.getKey());
			}
			return;
		}
		if (!PartybaseConfig.GROUP.equals(event.getGroup()))
		{
			return;
		}
		if ("metronomeKeepInSync".equals(event.getKey()) && config.metronomeKeepInSync())
		{
			copyFromVisualMetronome(null);
		}
		if ("metronomeEnabled".equals(event.getKey()) || "metronomeHidden".equals(event.getKey())
			|| "metronomePartyOnly".equals(event.getKey()) || "metronomeTakeOver".equals(event.getKey()))
		{
			updateOverlaysShown();
			updateTakeOver();
		}
		MetronomePanel p = panel;
		if (p != null)
		{
			SwingUtilities.invokeLater(p::refresh);
		}
		if (currentColorIndex > config.colorCycle())
		{
			currentColorIndex = 0;
		}

		if (tickCounter > config.tickCount())
		{
			tickCounter = 0;
		}
		if (tickCounter2 > config.tickCount2())
		{
			tickCounter2 = 0;
		}
		if (tickCounter3 > config.tickCount3())
		{
			tickCounter3 = 0;
		}
	}

	//hotkey settings
	@Override
	public void keyTyped(KeyEvent e)
	{
	}

	@Override
	public void keyPressed(KeyEvent e)
	{
		if (!isActive())
		{
			return;
		}
		if (config.showHideHotkey().matches(e))
		{
			boolean hidden = !config.metronomeHidden();
			configManager.setConfiguration(PartybaseConfig.GROUP, "metronomeHidden", hidden);
		}

		if (config.increaseTickCountHotkey().matches(e))
		{
			configManager.setConfiguration(PartybaseConfig.GROUP, "tickCount", config.tickCount() + 1);
		}

		if (config.decreaseTickCountHotkey().matches(e))
		{
			configManager.setConfiguration(PartybaseConfig.GROUP, "tickCount", Math.max(1, config.tickCount() - 1));
		}

		if (config.tickResetHotkey().matches(e))
		{
			int resetValue;

			// Reset Cycle 1
			if (config.tickCount() > 1)
			{
				// Prevent out of bounds by setting to 0 if reset start is above tick count
				resetValue = (config.tickResetStartTick() >= config.tickCount()) ? 0 : config.tickResetStartTick();
				// If resetting to 0, set color index to 0 as well so that the color is set to the first color next
				// onGameTick
				currentColorIndex = resetValue == 0 ? 0 : 1;
			}
			else
			{
				resetValue = (config.tickResetStartTick() >= config.colorCycle()) ? 0 : config.tickResetStartTick();
				currentColorIndex = resetValue;
			}
			tickCounter = resetValue;
			setCurrentColorByColorIndex(currentColorIndex);

			// the party should see a reset straight away
			lastSent = null;
			tickCounter2 = (config.tickResetStartTick() >= config.tickCount2()) ? 0 : config.tickResetStartTick();
			tickCounter3 = (config.tickResetStartTick() >= config.tickCount3()) ? 0 : config.tickResetStartTick();
		}
	}

	@Override
	public void keyReleased(KeyEvent e)
	{
	}

	@Subscribe
	public void onPartybasePartyChanged(PartybasePartyChanged e)
	{
		updateOverlaysShown();
		updateTakeOver();
	}

	/**
	 * Shown: turned on (and with "Only in a party", in a party), or taking over from Visual Metronome in a party.
	 */
	private void updateOverlaysShown()
	{
		setOverlaysShown(!config.metronomeHidden() && isActive());
	}

	/**
	 * The metronome runs: turned on (and with "Only in a party", in a party), or taking over from Visual Metronome in
	 * a party. Its hotkeys work and a leader shares it while active, even when "Show metronome" is off.
	 */
	boolean isActive()
	{
		boolean inParty = partyLink.isInParty();
		boolean on = config.metronomeEnabled() && (!config.metronomePartyOnly() || inParty);
		return on || (config.metronomeTakeOver() && inParty);
	}

	/** In a party with "Take over Visual Metronome": stop Visual Metronome; otherwise give it back. */
	private void updateTakeOver()
	{
		boolean take = config.metronomeTakeOver() && partyLink.isInParty();
		SwingUtilities.invokeLater(() ->
		{
			if (take)
			{
				takeOver();
			}
			else
			{
				giveBack();
			}
		});
	}

	/** Stops Visual Metronome for this session; its enabled setting stays, so a restart brings it back anyway. */
	private void takeOver()
	{
		if (tookOver != null)
		{
			return;
		}
		for (Plugin p : pluginManager.getPlugins())
		{
			if (VISUAL_METRONOME.equals(p.getClass().getName()) && pluginManager.isPluginActive(p))
			{
				try
				{
					pluginManager.stopPlugin(p);
					tookOver = p;
				}
				catch (PluginInstantiationException ex)
				{
					log.warn("Partybase: could not stop Visual Metronome", ex);
				}
				return;
			}
		}
	}

	/** Restarts Visual Metronome if we stopped it and it is still turned on in the plugin list. */
	private void giveBack()
	{
		Plugin p = tookOver;
		tookOver = null;
		if (p == null || pluginManager.isPluginActive(p) || !pluginManager.isPluginEnabled(p))
		{
			return;
		}
		try
		{
			pluginManager.startPlugin(p);
		}
		catch (PluginInstantiationException ex)
		{
			log.warn("Partybase: could not restart Visual Metronome", ex);
		}
	}


	private void setOverlaysShown(boolean show)
	{
		if (show == shown)
		{
			return;
		}
		shown = show;
		for (Overlay overlay : overlays)
		{
			if (show)
			{
				overlayManager.add(overlay);
			}
			else
			{
				overlayManager.remove(overlay);
			}
		}
	}

	private void setCurrentColorByColorIndex(int currentColorIndex)
	{
		switch (currentColorIndex)
		{
			case 1:
				currentColor = config.getTickColor();
				break;
			case 2:
				currentColor = config.getTockColor();
				break;
			case 3:
				currentColor = config.getTick3Color();
				break;
			case 4:
				currentColor = config.getTick4Color();
				break;
			case 5:
				currentColor = config.getTick5Color();
				break;
			case 6:
				currentColor = config.getTick6Color();
				break;
			case 7:
				currentColor = config.getTick7Color();
				break;
			case 8:
				currentColor = config.getTick8Color();
				break;
			case 9:
				currentColor = config.getTick9Color();
				break;
			case 10:
				currentColor = config.getTick10Color();
				break;
			default:
				break;
		}
	}
}
