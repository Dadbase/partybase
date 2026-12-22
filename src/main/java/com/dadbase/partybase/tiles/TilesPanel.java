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
package com.dadbase.partybase.tiles;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/**
 * The Tiles tab, top to bottom: this party's tiles (leader's marks and shared packs), your own short list of Tile
 * Packs packs to share, and a lookup to add more packs to that list. Swing thread only.
 */
class TilesPanel extends JPanel
{
	private static final Color GOLD = new Color(255, 196, 0);
	private static final int MAX_RESULTS = 30;
	/** Width that wrapped notes break at: the sidebar less the tab's and the rows' borders and the scroll bar. */
	private static final int TEXT_WIDTH = 170;

	private final TileModule tiles;
	private final JPanel sessionList = new JPanel();
	private final JPanel chosenList = new JPanel();
	private final JPanel resultList = new JPanel();
	private final JLabel status = small("", ColorScheme.LIGHT_GRAY_COLOR);
	private final JTextField search = new JTextField();
	private final JButton shareAll = button("Share all", "Share every pack in your list with the party");
	private final JButton clearShared = button("Clear shared packs", "Leader: take every shared pack off the party");
	/** Every pack from Tile Packs, by id. */
	private Map<Integer, TilePackInfo> all = new HashMap<>();

	TilesPanel(TileModule tiles)
	{
		this.tiles = tiles;
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setBorder(new EmptyBorder(8, 8, 8, 8));
		setBackground(ColorScheme.DARK_GRAY_COLOR);
		for (JPanel list : new JPanel[] {sessionList, chosenList, resultList})
		{
			list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
			list.setOpaque(false);
		}

		clearShared.addActionListener(e ->
		{
			if (JOptionPane.showConfirmDialog(this, "Take every shared tile pack off the party?", "Partybase",
				JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION)
			{
				tiles.clearSharedFromParty();
			}
		});
		shareAll.addActionListener(e -> shareAllChosen());
		search.setMaximumSize(new Dimension(Integer.MAX_VALUE, search.getPreferredSize().height));
		search.setToolTipText("Type part of a pack's name, for example \"hydra\" or \"sepulchre\"");
		search.getDocument().addDocumentListener(new DocumentListener()
		{
			@Override
			public void insertUpdate(DocumentEvent e)
			{
				listResults();
			}

			@Override
			public void removeUpdate(DocumentEvent e)
			{
				listResults();
			}

			@Override
			public void changedUpdate(DocumentEvent e)
			{
				listResults();
			}
		});

		add(heading("This party"));
		add(note("Cleared when you leave or switch parties."));
		add(Box.createVerticalStrut(4));
		add(sessionList);
		add(Box.createVerticalStrut(4));
		add(wide(clearShared));
		add(Box.createVerticalStrut(12));
		add(heading("My tile packs"));
		add(Box.createVerticalStrut(4));
		add(chosenList);
		add(Box.createVerticalStrut(4));
		add(wide(shareAll));
		add(Box.createVerticalStrut(12));
		add(heading("Look up tile packs"));
		add(Box.createVerticalStrut(4));
		add(status);
		add(Box.createVerticalStrut(4));
		add(search);
		add(Box.createVerticalStrut(4));
		add(resultList);
		for (Component c : getComponents())
		{
			((JComponent) c).setAlignmentX(LEFT_ALIGNMENT);
		}
		refreshShared();
	}

	/** Reads the packs again (they may have changed in Tile Packs). */
	void reload()
	{
		Map<Integer, TilePackInfo> byId = new HashMap<>();
		for (TilePackInfo p : tiles.yourPacks())
		{
			byId.put(p.id, p);
		}
		all = byId;
		status.setText(!tiles.isTilePacksInstalled()
			? wrap("Tile Packs is not installed: only packs saved in its settings can be found.")
			: all.size() + " packs in Tile Packs");
		listChosen();
		listResults();
		refreshShared();
	}

	// ---- this party: party tiles and shared packs ----

	void refreshShared()
	{
		sessionList.removeAll();
		addRow(sessionList, partyTilesRow());
		List<TileModule.SharedPack> packs = tiles.sharedPacks();
		if (packs.isEmpty())
		{
			addRow(sessionList, small("No tile packs shared yet.", ColorScheme.LIGHT_GRAY_COLOR));
		}
		for (TileModule.SharedPack p : packs)
		{
			addRow(sessionList, sharedRow(p));
		}
		clearShared.setVisible(tiles.canMarkTiles() && tiles.canShare());
		clearShared.setEnabled(!packs.isEmpty());
		sessionList.revalidate();
		sessionList.repaint();
		listChosen();
	}

	/** The leader's party tiles: show or hide, save, and (for the leader) clear. */
	private JComponent partyTilesRow()
	{
		int count = tiles.partyTileCount();
		JCheckBox show = checkBox("Party tiles (" + count + ")", tiles.isPartyTilesVisible());
		show.setToolTipText("Tiles the leader marked: shift right-click a tile to mark one (leader or solo)");
		show.addActionListener(e -> tiles.setPartyTilesVisible(show.isSelected()));

		JButton save = button("Save", "Add the party tiles to Tile Packs as one custom pack");
		save.setEnabled(count > 0);
		save.addActionListener(e -> savedMessage("the party tiles", tiles.savePartyTiles()));
		JButton clear = button("Clear", tiles.canMarkTiles() ? "Remove every party tile, for the whole party"
			: "Only the party leader can clear party tiles; untick to hide them");
		clear.setEnabled(count > 0 && tiles.canMarkTiles());
		clear.addActionListener(e ->
		{
			if (JOptionPane.showConfirmDialog(this, "Remove all " + count + " party tiles for the whole party?", "Partybase",
				JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION)
			{
				tiles.clearPartyTiles();
			}
		});
		return row(show, "marked by the leader", save, clear);
	}

	private JComponent sharedRow(TileModule.SharedPack p)
	{
		JCheckBox show = checkBox(p.name, p.visible);
		show.setToolTipText("Show " + p.name + " (" + p.points.size() + " tiles, from " + p.fromName + ")");
		show.addActionListener(e -> tiles.setVisible(p, show.isSelected()));

		JButton save = button("Save", "Add it to Tile Packs as a custom pack (shows there after Tile Packs restarts)");
		save.addActionListener(e -> savedMessage(p.name, tiles.saveToTilePacks(p)));
		JButton remove;
		if (tiles.canRemoveFromParty(p))
		{
			remove = button("Unshare", "Take " + p.name + " off the party, for everyone");
			remove.addActionListener(e -> tiles.removeFromParty(p));
		}
		else
		{
			remove = button("x", "Remove it from your list (others keep it)");
			remove.addActionListener(e -> tiles.remove(p));
		}
		return row(show, "from " + p.fromName, save, remove);
	}

	// ---- my tile packs ----

	private void listChosen()
	{
		chosenList.removeAll();
		boolean inParty = tiles.canShare();
		int count = 0;
		for (Integer id : tiles.chosenIds())
		{
			TilePackInfo pack = all.get(id);
			if (pack == null)
			{
				continue;
			}
			count++;
			JButton share = button("Share", inParty ? "Share " + pack.name + " with the party" : "Join a party first");
			share.setEnabled(inParty);
			share.addActionListener(e -> tiles.share(pack));
			JButton drop = button("-", "Take it off your list (it stays in Tile Packs)");
			drop.addActionListener(e ->
			{
				tiles.unchoose(pack);
				listChosen();
				listResults();
			});
			addRow(chosenList, row(small(pack.name, Color.WHITE), null, share, drop));
		}
		if (count == 0)
		{
			addRow(chosenList, note("Your list is empty: look up packs below and press + to add them."));
		}
		shareAll.setText("Share all (" + count + ")");
		shareAll.setEnabled(inParty && count > 0);
		chosenList.revalidate();
		chosenList.repaint();
	}

	private void shareAllChosen()
	{
		for (Integer id : tiles.chosenIds())
		{
			TilePackInfo pack = all.get(id);
			if (pack != null)
			{
				tiles.share(pack);
			}
		}
	}

	// ---- look up ----

	private void listResults()
	{
		resultList.removeAll();
		String q = search.getText().trim().toLowerCase(Locale.ROOT);
		if (q.isEmpty())
		{
			addRow(resultList, small("Type to find a pack.", ColorScheme.LIGHT_GRAY_COLOR));
		}
		else
		{
			List<Integer> chosen = tiles.chosenIds();
			List<TilePackInfo> matches = new ArrayList<>();
			for (TilePackInfo p : all.values())
			{
				if (p.name.toLowerCase(Locale.ROOT).contains(q))
				{
					matches.add(p);
				}
			}
			matches.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
			int shown = 0;
			for (TilePackInfo pack : matches)
			{
				if (shown++ >= MAX_RESULTS)
				{
					addRow(resultList, note((matches.size() - MAX_RESULTS) + " more: type more of the name."));
					break;
				}
				boolean added = chosen.contains(pack.id);
				JButton add = button(added ? "Added" : "+", added ? "Already in your list" : "Add to your list");
				add.setEnabled(!added);
				add.addActionListener(e ->
				{
					tiles.choose(pack);
					listChosen();
					listResults();
				});
				JLabel name = small(pack.name, Color.WHITE);
				name.setToolTipText(pack.builtIn ? "Comes with Tile Packs" : "Your own pack in Tile Packs");
				addRow(resultList, row(name, pack.enabled ? "turned on in Tile Packs" : null, add));
			}
			if (matches.isEmpty())
			{
				addRow(resultList, note("No pack matches \"" + q + "\"."));
			}
		}
		resultList.revalidate();
		resultList.repaint();
	}

	// ---- widgets ----

	private void savedMessage(String what, int id)
	{
		if (id < 0)
		{
			return;
		}
		JOptionPane.showMessageDialog(this, "Added " + what + " to Tile Packs (pack " + id + ").\n"
			+ "Restart Tile Packs (or the client) to see them there.", "Partybase", JOptionPane.INFORMATION_MESSAGE);
	}

	private static void addRow(JPanel list, JComponent c)
	{
		c.setAlignmentX(LEFT_ALIGNMENT);
		list.add(c);
		list.add(Box.createVerticalStrut(2));
	}

	/**
	 * A row. With one button and no note it is one line: the main part, cut off with "..." when it is long, and the
	 * button on the right. Otherwise the main part gets the full first line and the second line has the grey note on
	 * the left and the buttons on the right, so a long pack name never pushes the buttons off the pane.
	 */
	private static JComponent row(JComponent main, String note, JButton... buttons)
	{
		JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 0));
		right.setOpaque(false);
		for (JButton b : buttons)
		{
			right.add(b);
		}
		JPanel row = new JPanel(new BorderLayout(4, 2));
		row.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		row.setBorder(new EmptyBorder(3, 4, 3, 4));
		if (note == null && buttons.length <= 1)
		{
			row.add(main, BorderLayout.CENTER);
			row.add(right, BorderLayout.EAST);
			return row;
		}
		JPanel second = new JPanel(new BorderLayout(4, 0));
		second.setOpaque(false);
		if (note != null)
		{
			second.add(small(note, ColorScheme.LIGHT_GRAY_COLOR), BorderLayout.CENTER);
		}
		second.add(right, BorderLayout.EAST);
		row.add(main, BorderLayout.NORTH);
		row.add(second, BorderLayout.SOUTH);
		return row;
	}

	private static JComponent wide(JButton b)
	{
		JPanel p = new JPanel(new GridLayout(1, 1));
		p.setOpaque(false);
		p.add(b);
		return p;
	}

	private static JCheckBox checkBox(String text, boolean selected)
	{
		JCheckBox box = new JCheckBox(text, selected);
		box.setOpaque(false);
		box.setFocusable(false);
		box.setForeground(Color.WHITE);
		return box;
	}

	private static JLabel heading(String text)
	{
		JLabel l = new JLabel(text);
		l.setFont(FontManager.getRunescapeBoldFont());
		l.setForeground(GOLD);
		return l;
	}

	private static JLabel small(String text, Color color)
	{
		JLabel l = new JLabel(text);
		l.setFont(FontManager.getRunescapeSmallFont());
		l.setForeground(color);
		return l;
	}

	/** Grey text that wraps to the pane's width. */
	private static JLabel note(String text)
	{
		return small(wrap(text), ColorScheme.LIGHT_GRAY_COLOR);
	}

	private static String wrap(String text)
	{
		return "<html><body style='width:" + TEXT_WIDTH + "px'>" + text.replace("<", "&lt;") + "</body></html>";
	}

	private static JButton button(String text, String tip)
	{
		JButton b = new JButton(text);
		b.setFocusable(false);
		b.setToolTipText(tip);
		b.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));
		return b;
	}
}
