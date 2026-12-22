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

import static com.dadbase.partybase.dps.PanelWidgets.GOLD;
import static com.dadbase.partybase.dps.PanelWidgets.actionRow;
import static com.dadbase.partybase.dps.PanelWidgets.bold;
import static com.dadbase.partybase.dps.PanelWidgets.button;
import static com.dadbase.partybase.dps.PanelWidgets.clickable;
import static com.dadbase.partybase.dps.PanelWidgets.line;
import static com.dadbase.partybase.dps.PanelWidgets.section;
import static com.dadbase.partybase.dps.PanelWidgets.small;
import com.dadbase.partybase.ui.theme.Themes;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.DynamicGridLayout;
import net.runelite.client.ui.FontManager;

/** The Loot tab: who owes whom, what everyone got, and the drops. Swing thread only. */
class LootPanel extends JPanel
{
	/** What the panel shows, copied on the client thread. */
	static class Data
	{
		/** Newest first; the first one is the current session. */
		List<LootSession> sessions = new ArrayList<>();
		String you;
		boolean inParty;
		boolean youLead;
		/** The setting: your own drops are counted. */
		boolean on = true;
		/** Members in the party now. */
		List<String> members = new ArrayList<>();
		long splitMin;
	}

	private static final class Choice
	{
		final long startMs;
		final String label;

		Choice(long startMs, String label)
		{
			this.startMs = startMs;
			this.label = label;
		}

		@Override
		public String toString()
		{
			return label;
		}
	}

	private final LootModule module;
	private final ItemManager items;
	private final JComboBox<Choice> sessionBox = new JComboBox<>();
	private final JButton copy;
	private final JButton newSession;
	private final JPanel content = new JPanel();
	private Data data = new Data();
	/** The older session shown, or 0 for the current one. */
	private long selected;
	private boolean updating;
	/** Drops that show their options. */
	private final Set<String> open = new HashSet<>();

	LootPanel(LootModule module, ItemManager items)
	{
		this.module = module;
		this.items = items;
		setBorder(new EmptyBorder(8, 8, 8, 8));
		setBackground(Themes.BACKGROUND);
		setLayout(new BorderLayout(0, 8));

		sessionBox.setFocusable(false);
		sessionBox.addActionListener(e ->
		{
			Choice c = (Choice) sessionBox.getSelectedItem();
			if (!updating && c != null)
			{
				selected = c.startMs;
				rebuild();
			}
		});
		copy = button("Copy split", "Copy the split drops and who pays whom, to paste in a chat", this::copySummary);
		newSession = button("New session", "Start an empty session for the whole party; this one stays in the list",
				this::confirmNewSession);
		JPanel buttons = new JPanel(new GridLayout(1, 2, 4, 0));
		buttons.setOpaque(false);
		buttons.add(copy);
		buttons.add(newSession);
		JPanel top = new JPanel(new GridLayout(0, 1, 0, 4));
		top.setBackground(Themes.BACKGROUND);
		top.add(sessionBox);
		top.add(buttons);

		content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
		content.setBackground(Themes.BACKGROUND);
		add(top, BorderLayout.NORTH);
		add(content, BorderLayout.CENTER);
		rebuild();
	}

	void update(Data d)
	{
		data = d;
		if (!sessionBox.isPopupVisible())
		{
			updateChoices();
		}
		rebuild();
	}

	private void updateChoices()
	{
		updating = true;
		DefaultComboBoxModel<Choice> model = new DefaultComboBoxModel<>();
		Choice show = null;
		for (int i = 0; i < data.sessions.size(); i++)
		{
			LootSession s = data.sessions.get(i);
			String date = new SimpleDateFormat("dd MMM HH:mm").format(new Date(s.startMs));
			Choice c = new Choice(i == 0 ? 0 : s.startMs, i == 0 ? "This session" : date + "  " + Gp.format(s.total()));
			model.addElement(c);
			if (c.startMs == selected)
			{
				show = c;
			}
		}
		if (show == null)
		{
			selected = 0;
		}
		sessionBox.setModel(model);
		if (show != null)
		{
			sessionBox.setSelectedItem(show);
		}
		updating = false;
	}

	private LootSession shown()
	{
		for (LootSession s : data.sessions)
		{
			if (selected == 0 || s.startMs == selected)
			{
				return s;
			}
		}
		return null;
	}

	/** You may change what this member holds or owes. In an older session, or after leaving, it only changes your copy. */
	private boolean mayChange(String member)
	{
		return selected != 0 || !data.inParty || data.youLead || member.equals(data.you);
	}

	private void rebuild()
	{
		LootSession s = shown();
		boolean empty = s == null || s.isEmpty();
		copy.setEnabled(!empty);
		newSession.setEnabled(selected == 0 && !empty && (!data.inParty || data.youLead));
		content.removeAll();
		if (!data.on)
		{
			hint("Your own drops are not counted: Track party loot is off in the settings.");
		}
		if (empty)
		{
			hint(data.inParty ? "No loot yet. Drops worth " + Gp.format(data.splitMin) + " or more are split."
				: "Join a party to track its loot.");
		}
		else
		{
			addDebts(s);
			addReceived(s);
			addDrops(s);
		}
		content.revalidate();
		content.repaint();
	}

	private void hint(String text)
	{
		JLabel l = small("<html>" + text + "</html>", Themes.MUTED);
		l.setBorder(new EmptyBorder(0, 0, 6, 0));
		content.add(l);
	}

	private void heading(String text)
	{
		content.add(Box.createVerticalStrut(content.getComponentCount() == 0 ? 0 : 10));
		content.add(actionRow(bold(text, GOLD), null, null, null));
		content.add(Box.createVerticalStrut(4));
	}

	private void addDebts(LootSession s)
	{
		heading("Who owes whom");
		JPanel card = section();
		List<LootSession.Debt> debts = s.debts();
		if (debts.isEmpty())
		{
			card.add(small(s.splitTotal() > 0 ? "All settled" : "Nothing to split yet", Themes.MUTED));
		}
		for (LootSession.Debt d : debts)
		{
			boolean yours = d.from.equals(data.you) || d.to.equals(data.you);
			card.add(line((d.from.equals(data.you) ? "You pay " : d.from + " pays ") + (d.to.equals(data.you) ? "you" : d.to),
				Gp.format(d.amount), yours ? GOLD : Themes.TITLE));
			if (mayChange(d.from) || mayChange(d.to))
			{
				card.add(actionRow(small("", Themes.MUTED), "mark paid", "They paid: take it off the list",
					() -> module.paid(s.startMs, d)));
			}
		}
		for (LootPayment p : s.payments.values())
		{
			if (p.undone)
			{
				continue;
			}
			card.add(line("Paid: " + p.from + " to " + p.to, Gp.format(p.amount)));
			if (mayChange(p.from) || mayChange(p.to))
			{
				card.add(actionRow(small("", Themes.MUTED), "undo", "They did not pay after all",
					() -> module.undoPaid(s.startMs, p)));
			}
		}
		content.add(card);
	}

	private void addReceived(LootSession s)
	{
		heading("Loot");
		JPanel card = section();
		for (Map.Entry<String, Long> e : s.received().entrySet())
		{
			card.add(line(e.getKey(), Gp.format(e.getValue()), e.getKey().equals(data.you) ? GOLD : null));
		}
		card.add(line("Total", Gp.format(s.total())));
		card.add(line("Split", Gp.format(s.splitTotal())));
		content.add(card);
	}

	private void addDrops(LootSession s)
	{
		if (s.drops.isEmpty())
		{
			return;
		}
		heading("Drops (" + s.drops.size() + ")");
		List<LootDrop> newest = new ArrayList<>(s.drops.values());
		newest.sort((a, b) -> Long.compare(b.atMs, a.atMs));
		for (LootDrop d : newest)
		{
			content.add(drop(s, d));
			content.add(Box.createVerticalStrut(4));
		}
	}

	private JComponent drop(LootSession s, LootDrop d)
	{
		JLabel icon = new JLabel();
		icon.setPreferredSize(new Dimension(36, 32));
		items.getImage(d.itemId, d.quantity, d.quantity > 1).addTo(icon);
		JLabel name = small(d.itemName, Themes.TITLE);
		name.setToolTipText(d.itemName + (d.quantity > 1 ? " x " + d.quantity : ""));
		JPanel title = new JPanel(new BorderLayout(4, 0));
		title.setOpaque(false);
		title.add(name, BorderLayout.CENTER);
		title.add(small(Gp.format(d.value), Themes.TITLE), BorderLayout.EAST);
		JPanel lines = new JPanel(new GridLayout(0, 1, 0, 1));
		lines.setOpaque(false);
		lines.add(title);
		lines.add(line(d.owner, d.split ? d.sharers.size() + " x " + Gp.format(d.share()) : "not split",
			d.owner.equals(data.you) ? GOLD : null));

		JPanel head = new JPanel(new BorderLayout(6, 0));
		head.setOpaque(false);
		head.add(icon, BorderLayout.WEST);
		head.add(lines, BorderLayout.CENTER);
		JPanel card = new JPanel(new BorderLayout(0, 4))
		{
			@Override
			public Dimension getMaximumSize()
			{
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		card.setBackground(Themes.CARD);
		card.setBorder(Themes.card(5, 6, 5, 6));
		card.setAlignmentX(LEFT_ALIGNMENT);
		card.add(head, BorderLayout.NORTH);
		clickable(head, () ->
		{
			if (!open.remove(d.id))
			{
				open.add(d.id);
			}
			rebuild();
		});
		if (open.contains(d.id))
		{
			card.add(options(s, d), BorderLayout.CENTER);
		}
		return card;
	}

	/** Where it came from and, if you may change it, the buttons and who shares it. */
	private JComponent options(LootSession s, LootDrop d)
	{
		JPanel p = new JPanel(new DynamicGridLayout(0, 1, 0, 2));
		p.setOpaque(false);
		String time = new SimpleDateFormat("HH:mm").format(new Date(d.atMs));
		p.add(line(d.source == null ? "Unknown" : d.source, time));
		if (!mayChange(d.owner))
		{
			p.add(line("Shared by", d.split ? String.join(", ", d.sharers) : "nobody"));
			return p;
		}
		JPanel buttons = new JPanel(new GridLayout(1, 2, 4, 0));
		buttons.setOpaque(false);
		buttons.add(button(d.split ? "Don't split" : "Split", d.split ? d.owner + " keeps it" : "Share its value",
			() -> module.change(s.startMs, d.id, x -> x.split = !d.split)));
		buttons.add(button("Set value", "What it sold for, after tax", () -> askValue(s, d)));
		p.add(buttons);
		if (d.split)
		{
			p.add(small("Shared by", Themes.MUTED));
			for (String member : everyone(s))
			{
				p.add(sharer(s, d, member));
			}
		}
		return p;
	}

	private JComponent sharer(LootSession s, LootDrop d, String member)
	{
		JCheckBox box = new JCheckBox(member, d.sharers.contains(member));
		box.setOpaque(false);
		box.setFocusable(false);
		box.setFont(FontManager.getRunescapeSmallFont());
		// the last one can't be taken off: that is what Don't split is for
		box.setEnabled(d.sharers.size() > 1 || !d.sharers.contains(member));
		box.addActionListener(e -> module.change(s.startMs, d.id, x ->
		{
			x.sharers.remove(member);
			if (box.isSelected())
			{
				x.sharers.add(member);
				Collections.sort(x.sharers);
			}
		}));
		return box;
	}

	/** Everyone who has been part of the session, and who is in the party now. */
	private Set<String> everyone(LootSession s)
	{
		Set<String> names = new TreeSet<>(s.small.keySet());
		for (LootDrop d : s.drops.values())
		{
			names.add(d.owner);
			names.addAll(d.sharers);
		}
		if (selected == 0)
		{
			names.addAll(data.members);
		}
		return names.stream().limit(20).collect(Collectors.toCollection(TreeSet::new));
	}

	private void askValue(LootSession s, LootDrop d)
	{
		String text = JOptionPane.showInputDialog(this, "What is " + d.itemName + " worth? For example 1.2b, 950m or 1,250,000",
				Gp.format(d.value));
		if (text == null || text.equals(Gp.format(d.value)))
		{
			return;
		}
		long value = Gp.parse(text);
		if (value < 0)
		{
			JOptionPane.showMessageDialog(this, "That is not an amount of coins.", "Partybase", JOptionPane.ERROR_MESSAGE);
			return;
		}
		module.change(s.startMs, d.id, x -> x.value = value);
	}

	private void copySummary()
	{
		LootSession s = shown();
		if (s != null)
		{
			Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(s.summary()), null);
		}
	}

	private void confirmNewSession()
	{
		if (JOptionPane.showConfirmDialog(this, "Start a new loot session" + (data.inParty ? " for the whole party" : "")
			+ "? This one stays in the list.", "Partybase", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION)
		{
			module.newSession();
		}
	}
}
