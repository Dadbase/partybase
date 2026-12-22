/*
 * Copyright (c) 2020, TheStonedTurtle <https://github.com/TheStonedTurtle>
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

import com.dadbase.partybase.data.PartyPlayer;
import com.dadbase.partybase.ui.ControlsPanel;
import com.dadbase.partybase.ui.PlayerPanel;
import com.dadbase.partybase.ui.theme.TabButton;
import com.dadbase.partybase.ui.theme.Themes;
import com.google.common.base.Strings;
import com.google.inject.Inject;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.stream.Collectors;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import javax.swing.Scrollable;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import lombok.Getter;
import net.runelite.client.ui.DynamicGridLayout;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;

class PartybasePanel extends PluginPanel
{
	private static final String TAB_OVERVIEW = "Overview";
	private static final String TAB_PARTY = "Party info";
	private static final String TAB_DPS = "DPS";
	private static final String TAB_TILES = "Tiles";
	private static final String TAB_METRONOME = "Metronome";
	private static final String TAB_TARGETS = "Targets";
	private static final String TAB_LOOT = "Loot";

	private final PartybasePlugin plugin;
	private final CardLayout cardLayout = new CardLayout();
	private final JPanel cards = new JPanel(cardLayout);
	private final TabButton overviewTab = new TabButton(TAB_OVERVIEW);
	private final TabButton partyTab = new TabButton(TAB_PARTY);
	private final TabButton dpsTab = new TabButton(TAB_DPS);
	private final TabButton tilesTab = new TabButton(TAB_TILES);
	private final TabButton metronomeTab = new TabButton(TAB_METRONOME);
	private final TabButton targetsTab = new TabButton(TAB_TARGETS);
	private final TabButton lootTab = new TabButton(TAB_LOOT);
	private final JLabel partyTimer = new JLabel();
	private final JLabel leaderLabel = new JLabel();
	private final Timer clock = new Timer(1000, e -> updateHeader());
	private String shownTab = TAB_OVERVIEW;
	private OverviewPanel overview;
	private boolean active;
	@Getter
	private final HashMap<Long, PlayerPanel> playerPanelMap = new HashMap<>();
	private final JPanel basePanel = new JPanel();
	private final JPanel passphrasePanel = new JPanel();
	private final JLabel passphraseLabel = new JLabel();
	@Getter
	private final ControlsPanel controlsPanel;

	@Inject
	PartybasePanel(final PartybasePlugin plugin)
	{
		super(false);
		this.plugin = plugin;
		this.setLayout(new BorderLayout());

		basePanel.setBorder(new EmptyBorder(BORDER_OFFSET, BORDER_OFFSET, BORDER_OFFSET, BORDER_OFFSET));
		basePanel.setLayout(new DynamicGridLayout(0, 1, 0, 5));

		final JPanel topPanel = new JPanel();
		topPanel.setBorder(new EmptyBorder(BORDER_OFFSET, 2, BORDER_OFFSET, 2));
		topPanel.setLayout(new BoxLayout(topPanel, BoxLayout.Y_AXIS));

		passphrasePanel.setBorder(new EmptyBorder(4, 0, 0, 0));
		passphrasePanel.setLayout(new DynamicGridLayout(0, 1, 0, 5));

		final JLabel passphraseTopLabel = new JLabel("Party Passphrase");
		passphraseTopLabel.setForeground(Themes.TITLE);
		passphraseTopLabel.setHorizontalTextPosition(JLabel.CENTER);
		passphraseTopLabel.setHorizontalAlignment(JLabel.CENTER);

		final JMenuItem copyOpt = new JMenuItem("Copy Passphrase");
		copyOpt.addActionListener(e ->
		{
			final Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
			clipboard.setContents(new StringSelection(passphraseLabel.getText()), null);
		});

		final JPopupMenu copyPopup = new JPopupMenu();
		copyPopup.setBorder(new EmptyBorder(5, 5, 5, 5));
		copyPopup.add(copyOpt);

		passphraseLabel.setText(plugin.getPartyPassphrase());
		passphraseLabel.setHorizontalTextPosition(JLabel.CENTER);
		passphraseLabel.setHorizontalAlignment(JLabel.CENTER);
		passphraseLabel.setComponentPopupMenu(copyPopup);

		passphrasePanel.add(passphraseTopLabel);
		passphrasePanel.add(passphraseLabel);
		syncPartyPassphraseVisibility();

		controlsPanel = new ControlsPanel(plugin);
		topPanel.add(controlsPanel);
		topPanel.add(passphrasePanel);

		final JPanel partyCard = new JPanel(new BorderLayout());
		partyCard.add(topPanel, BorderLayout.NORTH);

		// Wrap content to anchor to top and prevent expansion
		final JPanel northPanel = new ViewportWidthPanel();
		northPanel.add(basePanel, BorderLayout.NORTH);
		final JScrollPane scrollPane = new JScrollPane(northPanel);
		scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		partyCard.add(scrollPane, BorderLayout.CENTER);

		// as wide as the sidebar, never wider: long rows shrink and end in "..." instead of being cut off
		final JPanel dpsWrap = new ViewportWidthPanel();
		dpsWrap.add(plugin.getDps().getPanel(), BorderLayout.NORTH);
		final JScrollPane dpsScroll = new JScrollPane(dpsWrap);
		dpsScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		dpsScroll.getVerticalScrollBar().setUnitIncrement(16);

		overview = new OverviewPanel(plugin.getDps(), plugin.getDefence());
		final JPanel overviewWrap = new ViewportWidthPanel();
		overviewWrap.add(overview, BorderLayout.NORTH);
		final JScrollPane overviewScroll = new JScrollPane(overviewWrap);
		overviewScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		cards.add(overviewScroll, TAB_OVERVIEW);
		cards.add(partyCard, TAB_PARTY);
		cards.add(dpsScroll, TAB_DPS);

		final JPanel tilesWrap = new ViewportWidthPanel();
		tilesWrap.add(plugin.getTiles().getPanel(), BorderLayout.NORTH);
		final JScrollPane tilesScroll = new JScrollPane(tilesWrap);
		tilesScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		tilesScroll.getVerticalScrollBar().setUnitIncrement(16);
		cards.add(tilesScroll, TAB_TILES);

		final JPanel metronomeWrap = new JPanel(new BorderLayout());
		metronomeWrap.add(plugin.getMetronome().getPanel(), BorderLayout.NORTH);
		cards.add(metronomeWrap, TAB_METRONOME);

		final JPanel targetsWrap = new ViewportWidthPanel();
		targetsWrap.add(plugin.getTargets().getPanel(), BorderLayout.NORTH);
		final JScrollPane targetsScroll = new JScrollPane(targetsWrap);
		targetsScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		targetsScroll.getVerticalScrollBar().setUnitIncrement(16);
		cards.add(targetsScroll, TAB_TARGETS);

		final JPanel lootWrap = new ViewportWidthPanel();
		lootWrap.add(plugin.getLoot().getPanel(), BorderLayout.NORTH);
		final JScrollPane lootScroll = new JScrollPane(lootWrap);
		lootScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		lootScroll.getVerticalScrollBar().setUnitIncrement(16);
		cards.add(lootScroll, TAB_LOOT);

		this.add(header(), BorderLayout.NORTH);
		this.add(cards, BorderLayout.CENTER);
		showTab(TAB_OVERVIEW);
		updateHeader();
		Themes.install(this);
	}

	/** The theme setting changed. */
	void updateTheme()
	{
		Themes.use(plugin.getConfig().sidebarTheme());
		Themes.refresh(this);
	}

	/** How long the party has been active, the leader, and the tab buttons. */
	private JPanel header()
	{
		partyTimer.setForeground(Themes.TITLE);
		partyTimer.setFont(FontManager.getRunescapeBoldFont());
		partyTimer.setHorizontalAlignment(JLabel.CENTER);
		partyTimer.setToolTipText("Time since the longest-standing member of this party joined it");
		leaderLabel.setForeground(Themes.MUTED);
		leaderLabel.setFont(FontManager.getRunescapeSmallFont());
		leaderLabel.setHorizontalAlignment(JLabel.CENTER);
		leaderLabel.setToolTipText("The leader marks targets (shift right-click a monster). "
			+ "The leader can right-click a member below to make them the leader.");

		final JPanel status = new JPanel(new GridLayout(0, 1, 0, 2));
		status.setOpaque(false);
		status.add(partyTimer);
		status.add(leaderLabel);

		overviewTab.addActionListener(e -> showTab(TAB_OVERVIEW));
		partyTab.addActionListener(e -> showTab(TAB_PARTY));
		dpsTab.addActionListener(e -> showTab(TAB_DPS));
		tilesTab.addActionListener(e -> showTab(TAB_TILES));
		metronomeTab.addActionListener(e -> showTab(TAB_METRONOME));
		targetsTab.addActionListener(e -> showTab(TAB_TARGETS));
		lootTab.addActionListener(e -> showTab(TAB_LOOT));
		// three rows of two, Overview first, and Loot across the bottom
		final JPanel tabs = new JPanel(new GridLayout(0, 2, 0, 0));
		tabs.setOpaque(false);
		tabs.add(overviewTab);
		tabs.add(partyTab);
		tabs.add(dpsTab);
		tabs.add(targetsTab);
		tabs.add(tilesTab);
		tabs.add(metronomeTab);
		final JPanel allTabs = new JPanel(new BorderLayout());
		allTabs.setOpaque(false);
		allTabs.add(tabs, BorderLayout.CENTER);
		allTabs.add(lootTab, BorderLayout.SOUTH);

		final JPanel header = new JPanel(new BorderLayout(0, 6));
		header.setBorder(new EmptyBorder(BORDER_OFFSET, BORDER_OFFSET, 0, BORDER_OFFSET));
		header.add(status, BorderLayout.NORTH);
		header.add(allTabs, BorderLayout.CENTER);
		return header;
	}

	private void showTab(String tab)
	{
		shownTab = tab;
		cardLayout.show(cards, tab);
		overviewTab.setShown(TAB_OVERVIEW.equals(tab));
		partyTab.setShown(TAB_PARTY.equals(tab));
		dpsTab.setShown(TAB_DPS.equals(tab));
		tilesTab.setShown(TAB_TILES.equals(tab));
		metronomeTab.setShown(TAB_METRONOME.equals(tab));
		targetsTab.setShown(TAB_TARGETS.equals(tab));
		lootTab.setShown(TAB_LOOT.equals(tab));
		if (TAB_TILES.equals(tab))
		{
			plugin.getTiles().onTabShown();
		}
		plugin.getDps().setPanelVisible(active && TAB_DPS.equals(tab));
		overview.setShown(active && TAB_OVERVIEW.equals(tab));
		plugin.getMetronome().setPanelVisible(active && TAB_METRONOME.equals(tab));
		plugin.getTargets().setPanelVisible(active && TAB_TARGETS.equals(tab));
		plugin.getLoot().setPanelVisible(active && TAB_LOOT.equals(tab));
	}

	@Override
	public void onActivate()
	{
		active = true;
		clock.start();
		updateHeader();
		plugin.getDps().setPanelVisible(TAB_DPS.equals(shownTab));
		overview.setShown(TAB_OVERVIEW.equals(shownTab));
		plugin.getMetronome().setPanelVisible(TAB_METRONOME.equals(shownTab));
		plugin.getTargets().setPanelVisible(TAB_TARGETS.equals(shownTab));
		plugin.getLoot().setPanelVisible(TAB_LOOT.equals(shownTab));
	}

	@Override
	public void onDeactivate()
	{
		active = false;
		clock.stop();
		overview.setShown(false);
		plugin.getDps().setPanelVisible(false);
		plugin.getMetronome().setPanelVisible(false);
		plugin.getTargets().setPanelVisible(false);
		plugin.getLoot().setPanelVisible(false);
	}

	private void updateHeader()
	{
		final long start = plugin.getDps().partyStartMs();
		if (start <= 0 || !plugin.isInParty())
		{
			partyTimer.setText("Not in a party");
			leaderLabel.setText(" ");
			return;
		}
		partyTimer.setText("Party active " + formatDuration(System.currentTimeMillis() - start));
		final String leader = plugin.getDps().leaderName();
		leaderLabel.setText(plugin.getDps().youLead() ? "You are the leader"
			: leader != null ? "Leader: " + leader : "Leader: working it out...");
	}

	/** 0:05, 12:34 or 1:02:03. */
	static String formatDuration(long ms)
	{
		final long total = Math.max(0, ms / 1000);
		final long h = total / 3600;
		final long m = total / 60 % 60;
		final long sec = total % 60;
		return h > 0 ? String.format("%d:%02d:%02d", h, m, sec) : String.format("%d:%02d", m, sec);
	}

	void clearSidebar()
	{
		basePanel.removeAll();
		playerPanelMap.clear();

		basePanel.revalidate();
		basePanel.repaint();
	}

	/**
	 * Shows all members of the party, excluding the local player. See {@link com.dadbase.partybase.ui.PlayerBanner )
	 */
	void renderSidebar()
	{
		// Sort by their RSN first; If it doesn't exist sort by their Discord name instead
		// you first, then the others by name
		final List<PartyPlayer> players = plugin.getPartyMembers().values()
			.stream()
			.sorted(Comparator.<PartyPlayer, Boolean>comparing(o -> !plugin.isLocalPlayer(o.getMember().getMemberId()))
			.thenComparing(o -> Strings.isNullOrEmpty(o.getUsername()) ? o.getMember().getDisplayName() : o.getUsername()))
			.collect(Collectors.toList());

		for (final PartyPlayer player : players)
		{
			// a full refresh (party or settings changed): rebuild every banner
			drawPlayerPanel(player, true);
		}

		if (getComponentCount() == 0)
		{
			basePanel.add(new JLabel("There are no members in your party"));
		}

		basePanel.revalidate();
		basePanel.repaint();
	}

	void drawPlayerPanel(PartyPlayer player, boolean hasBreakingBannerChange)
	{
		PlayerPanel panel = playerPanelMap.get(player.getMember().getMemberId());
		if (panel != null)
		{
			// rebuild the banner only when what it shows changed (name, combat level, world, spellbook); HP, prayer,
			// spec and run update in place, which matters with a full party sending changes every tick
			panel.updatePlayerData(player, hasBreakingBannerChange);
			return;
		}

		panel = new PlayerPanel(player, plugin.getConfig(), plugin.spriteManager, plugin.itemManager);
		final long memberId = player.getMember().getMemberId();
		final boolean you = plugin.isLocalPlayer(memberId);
		if (you)
		{
			panel.setExpandable(false);
		}
		playerPanelMap.put(memberId, panel);
		panel.updatePlayerData(player, hasBreakingBannerChange);
		if (you)
		{
			// you go at the top
			basePanel.add(panel, 0);
		}
		else
		{
			basePanel.add(panel);
		}
		basePanel.revalidate();
		basePanel.repaint();
		if (you)
		{
			return;
		}
		panel.addBannerMouseListener(new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				maybeShowLeaderMenu(e, memberId);
			}

			@Override
			public void mouseReleased(MouseEvent e)
			{
				maybeShowLeaderMenu(e, memberId);
			}
		});
	}

	/** The leader right-clicks a member: "Make party leader". */
	private void maybeShowLeaderMenu(MouseEvent e, long memberId)
	{
		if (!e.isPopupTrigger() || !plugin.getDps().youLead())
		{
			return;
		}
		final JMenuItem item = new JMenuItem("Make party leader");
		item.addActionListener(a -> plugin.getDps().makeLeader(memberId));
		final JPopupMenu menu = new JPopupMenu();
		menu.add(item);
		menu.show(e.getComponent(), e.getX(), e.getY());
	}

	void removePartyPlayer(final PartyPlayer player)
	{
		if (player != null)
		{
			final PlayerPanel p = playerPanelMap.remove(player.getMember().getMemberId());
			if (p != null)
			{
				basePanel.remove(p);
				renderSidebar();
			}
		}
	}

	void updatePartyMembersExpand(boolean expand)
	{
		for (PlayerPanel panel : playerPanelMap.values())
		{
			if (!panel.isExpandable())
			{
				continue;
			}
			panel.setShowInfo(expand);
			panel.getBanner().setExpandIcon(expand);
			panel.updatePanel();
		}
	}

	public void updatePartyControls()
	{
		controlsPanel.setVisible(plugin.getConfig().showPartyControls());
	}

	public void syncPartyPassphraseVisibility()
	{
		passphraseLabel.setText(plugin.getPartyPassphrase());
		passphrasePanel.setVisible(plugin.getConfig().showPartyPassphrase() && plugin.isInParty());
	}

	public void updateParty()
	{
		controlsPanel.updateControls();
		syncPartyPassphraseVisibility();
	}

	public void updateDisplayVirtualLevels()
	{
		playerPanelMap.values().forEach(PlayerPanel::updateDisplayVirtualLevels);
	}

	public void updateDisplayPlayerWorlds()
	{
		playerPanelMap.values().forEach(PlayerPanel::updateDisplayPlayerWorlds);
	}

	/**
	 * A scroll pane view as wide as the scroll pane, never wider, so long rows shrink (and labels cut off with
	 * "...") instead of running past the sidebar's right edge.
	 */
	private static final class ViewportWidthPanel extends JPanel implements Scrollable
	{
		ViewportWidthPanel()
		{
			super(new BorderLayout());
		}

		@Override
		public Dimension getPreferredScrollableViewportSize()
		{
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction)
		{
			return 16;
		}

		@Override
		public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction)
		{
			return visible.height;
		}

		@Override
		public boolean getScrollableTracksViewportWidth()
		{
			return true;
		}

		@Override
		public boolean getScrollableTracksViewportHeight()
		{
			return false;
		}
	}
}
