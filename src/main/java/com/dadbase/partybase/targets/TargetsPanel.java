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

import com.dadbase.partybase.defence.DefencePlanner;
import com.dadbase.partybase.dps.model.Format;
import com.dadbase.partybase.dps.model.TargetMeters;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/** The Targets tab. Swing thread only. */
class TargetsPanel extends JPanel
{
	private static final Color GOLD = new Color(255, 196, 0);

	private final TargetsModule module;
	private final ModelView model = new ModelView();
	private final JLabel modelTitle = bold("No target", GOLD);
	private final JPanel cardList = new JPanel();
	/** Cards opened by hand; the focused one is open unless folded. */
	private final Set<String> open = new HashSet<>();
	/** The focused card was folded by a click (its model still shows). */
	private final Set<String> folded = new HashSet<>();
	private String lastShown = "";
	/** Sections folded on every card ("DPS", "Defence", "Stats"); Stats starts folded. This session only. */
	private final Set<String> foldedSections = new HashSet<>(java.util.Collections.singleton("Stats"));

	TargetsPanel(TargetsModule module)
	{
		this.module = module;
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setBorder(new EmptyBorder(8, 8, 8, 8));
		setBackground(ColorScheme.DARK_GRAY_COLOR);
		cardList.setLayout(new BoxLayout(cardList, BoxLayout.Y_AXIS));
		cardList.setOpaque(false);

		add(modelTitle);
		add(Box.createVerticalStrut(4));
		add(model);
		add(Box.createVerticalStrut(8));
		add(cardList);
		for (Component c : getComponents())
		{
			((JComponent) c).setAlignmentX(LEFT_ALIGNMENT);
		}
		cardList.add(note("No targets yet. Mark a monster, or start fighting."));
	}

	void showModel(String key, TargetModelCapture.Frame frame)
	{
		model.show(key, frame);
	}

	void shutDown()
	{
		model.shutDown();
	}

	void update(List<TargetsModule.Card> next, String focus)
	{
		// most refreshes change nothing on screen: don't rebuild the cards then
		String shown = signature(next, focus);
		if (shown.equals(lastShown))
		{
			return;
		}
		lastShown = shown;
		cardList.removeAll();
		if (next.isEmpty())
		{
			cardList.add(note("No targets yet. Mark a monster, or start fighting."));
			modelTitle.setText("No target");
			model.clear();
		}
		for (TargetsModule.Card c : next)
		{
			boolean focused = c.key.equals(focus);
			if (focused)
			{
				modelTitle.setText(c.name);
				modelTitle.setIcon(c.icon);
			}
			JComponent card = card(c, focused, focused ? !folded.contains(c.key) : open.contains(c.key));
			card.setAlignmentX(LEFT_ALIGNMENT);
			cardList.add(card);
			cardList.add(Box.createVerticalStrut(4));
		}
		cardList.revalidate();
		cardList.repaint();
	}

	/** Everything the cards show, as text: equal text means an equal screen. */
	private String signature(List<TargetsModule.Card> next, String focus)
	{
		StringBuilder sb = new StringBuilder(focus == null ? "-" : focus).append(open).append(folded).append(foldedSections);
		for (TargetsModule.Card c : next)
		{
			sb.append('|').append(c.key).append(c.name).append(c.marked).append(c.leaders).append(c.defenceNow)
			.append(c.icon != null);
			if (c.best != null)
			{
				sb.append(c.best.count).append(c.best.end).append(c.allAtOnce.count).append(c.carriers);
			}
			for (TargetMeters.Meter m : c.meters)
			{
				// whole seconds: the time ticks on, but redrawing every frame for it is not worth it
				sb.append(m.id).append(m.total).append(m.durationMs / 1000).append(m.dead);
			}
		}
		return sb.toString();
	}

	private JComponent card(TargetsModule.Card c, boolean focused, boolean expanded)
	{
		JPanel card = new JPanel();
		card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
		card.setBackground(focused ? ColorScheme.DARKER_GRAY_HOVER_COLOR : ColorScheme.DARKER_GRAY_COLOR);
		card.setBorder(new EmptyBorder(4, 6, 4, 6));

		JLabel title = bold((expanded ? "- " : "+ ") + c.name, c.color != null ? c.color : Color.WHITE);
		title.setIcon(c.icon);
		title.setIconTextGap(4);
		String tags = (c.marked ? "marked " : "") + (c.leaders ? "leader's target" : "");
		JPanel head = new JPanel(new BorderLayout(4, 0));
		head.setOpaque(false);
		head.add(title, BorderLayout.CENTER);
		JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
		right.setOpaque(false);
		if (c.defenceBase >= 0)
		{
			right.add(small("Def " + c.defenceNow + " / " + c.defenceBase, c.defenceNow < c.defenceBase ? GOLD : Color.WHITE));
		}
		right.add(removeButton(c));
		head.add(right, BorderLayout.EAST);
		if (!tags.isEmpty())
		{
			head.add(small(tags.trim(), ColorScheme.LIGHT_GRAY_COLOR), BorderLayout.SOUTH);
		}
		head.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		head.setToolTipText("Click to show this target's model and details");
		head.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				if (focused)
				{
					// a click on the focused card folds or unfolds it; its model keeps showing
					if (!folded.remove(c.key))
					{
						folded.add(c.key);
					}
				}
				else
				{
					folded.remove(c.key);
					module.focus(c.key);
				}
				module.refreshSoon();
			}
		});
		card.add(left(head));
		if (expanded)
		{
			addMeters(card, c);
			addDefence(card, c);
			addStats(card, c);
		}
		return card;
	}

	private JButton removeButton(TargetsModule.Card c)
	{
		JButton x = new JButton("x");
		x.setFocusable(false);
		x.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 4));
		x.setToolTipText(c.unmarks ? "Unmark it, for the party, and take its card off this tab"
			: "Take its card off this tab until it is marked or hit again");
		x.addActionListener(e ->
		{
			open.remove(c.key);
			folded.remove(c.key);
			module.remove(c);
		});
		return x;
	}

	private void addMeters(JPanel card, TargetsModule.Card c)
	{
		if (!section(card, "DPS"))
		{
			return;
		}
		if (c.meters.isEmpty())
		{
			card.add(left(note("No damage on it in this fight yet.")));
		}
		for (TargetMeters.Meter m : c.meters)
		{
			card.add(left(row(m.title + (m.dead ? " (dead)" : ""), Format.preciseDuration(m.durationMs) + "  "
				+ Format.dps(m.totalDps()) + "/s", Color.WHITE)));
			for (TargetMeters.Row r : m.rows)
			{
				card.add(left(row("  " + (r.estimate ? "~" : "") + r.name, Format.amount(r.damage) + "  "
					+ Format.dps(r.dps) + "/s  " + Format.percent(r.percent), ColorScheme.LIGHT_GRAY_COLOR)));
			}
		}
	}

	private void addDefence(JPanel card, TargetsModule.Card c)
	{
		if (!section(card, "Defence"))
		{
			return;
		}
		if (c.defenceBase < 0)
		{
			card.add(left(note("No defence data for this monster.")));
			return;
		}
		card.add(left(row("Now / base", c.defenceNow + " / " + c.defenceBase, Color.WHITE)));
		card.add(left(row("Lowest it can go", String.valueOf(c.floor), Color.WHITE)));
		if (c.defenceNow <= c.floor)
		{
			card.add(left(note("Fully drained.")));
			return;
		}
		addPlan(card, "Best plan (fewest specs)", c.best, false);
		addPlan(card, "Everyone specs at once", c.allAtOnce, true);
		card.add(left(small("Who has what", GOLD)));
		if (c.carriers.isEmpty())
		{
			card.add(left(note("No one carries a defence-lowering spec weapon.")));
		}
		for (Map.Entry<DefencePlanner.Weapon, List<String>> e : c.carriers.entrySet())
		{
			card.add(left(row("  " + e.getKey().label, String.join(", ", e.getValue()), Color.WHITE)));
		}
		card.add(left(note("Plans assume every spec hits.")));
	}

	private void addPlan(JPanel card, String title, DefencePlanner.Plan plan, boolean rounds)
	{
		if (plan == null)
		{
			return;
		}
		String summary = plan.steps.isEmpty() ? "nothing to spec with"
			: (rounds ? plan.count + (plan.count == 1 ? " round" : " rounds") : plan.count + (plan.count == 1 ? " spec" : " specs"))
			+ (plan.reachesFloor ? "" : ", ends at " + plan.end);
		card.add(left(row(title, summary, GOLD)));
		for (DefencePlanner.Step s : plan.steps)
		{
			String who = s.member.isEmpty() ? "" : s.member + ": ";
			String what = s.isFinisher() ? s.weapon.label + " for " + s.after + " damage" : s.weapon.label + "  -" + s.drain
				+ " to " + s.after;
			card.add(left(small("  " + (rounds ? "R" + s.round + " " : s.round + ". ") + who + what, Color.WHITE)));
		}
	}

	private void addStats(JPanel card, TargetsModule.Card c)
	{
		if (!section(card, "Stats"))
		{
			return;
		}
		MonsterData.Monster m = c.stats;
		if (m == null)
		{
			card.add(left(note("No stats for this monster.")));
			return;
		}
		if (m.form != null)
		{
			card.add(left(row("Form", m.form, Color.WHITE)));
		}
		card.add(left(row("Hitpoints", m.hitpoints, Color.WHITE)));
		card.add(left(row("Att / Str / Def", m.attack + " / " + m.strength + " / " + m.defence, Color.WHITE)));
		card.add(left(row("Magic / Ranged", m.magic + " / " + m.ranged, Color.WHITE)));
		card.add(left(row("Attack speed", m.attackSpeed + " ticks", Color.WHITE)));
		if (!m.attackStyles.isEmpty())
		{
			card.add(left(row("Attack styles", String.join(", ", m.attackStyles), Color.WHITE)));
		}
		for (String hit : m.maxHits)
		{
			card.add(left(row("Max hit", hit, Color.WHITE)));
		}
		card.add(left(row("Weakness", m.weakness + ("?".equals(m.weaknessPercent) || "0".equals(m.weaknessPercent) ? ""
			: " " + m.weaknessPercent + "%"), Color.WHITE)));
		card.add(left(small("Defence bonuses", GOLD)));
		card.add(left(row("  Stab / Slash / Crush", m.stabDefence + " / " + m.slashDefence + " / " + m.crushDefence,
			Color.WHITE)));
		card.add(left(row("  Magic", m.magicDefence, Color.WHITE)));
		card.add(left(row("  Light / Std / Heavy", m.lightDefence + " / " + m.standardDefence + " / " + m.heavyDefence,
			Color.WHITE)));
		if (!"?".equals(m.flatArmour) && !"0".equals(m.flatArmour))
		{
			card.add(left(row("  Flat armour", m.flatArmour, Color.WHITE)));
		}
	}

	private static JComponent row(String key, String value, Color color)
	{
		JPanel row = new JPanel(new BorderLayout(4, 0));
		row.setOpaque(false);
		row.add(small(key, color == GOLD ? GOLD : ColorScheme.LIGHT_GRAY_COLOR), BorderLayout.WEST);
		JLabel v = small(value, color == GOLD ? Color.WHITE : color);
		v.setHorizontalAlignment(JLabel.RIGHT);
		row.add(v, BorderLayout.CENTER);
		return row;
	}

	private static JComponent left(JComponent c)
	{
		c.setAlignmentX(LEFT_ALIGNMENT);
		return c;
	}

	/**
	 * Adds a section heading that folds the section on every card when clicked.
	 * @return true when the section is open and its lines should follow
	 */
	private boolean section(JPanel card, String name)
	{
		boolean shown = !foldedSections.contains(name);
		JPanel p = new JPanel(new BorderLayout());
		p.setOpaque(false);
		p.setBorder(new EmptyBorder(6, 0, 2, 0));
		p.add(bold((shown ? "- " : "+ ") + name, GOLD), BorderLayout.CENTER);
		p.add(small(shown ? "hide" : "show", ColorScheme.LIGHT_GRAY_COLOR), BorderLayout.EAST);
		p.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		p.setToolTipText((shown ? "Hide " : "Show ") + name + " on every card");
		p.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				if (!foldedSections.remove(name))
				{
					foldedSections.add(name);
				}
				module.refreshSoon();
			}
		});
		card.add(left(p));
		return shown;
	}

	private static JLabel bold(String text, Color color)
	{
		JLabel l = new JLabel(text);
		l.setFont(FontManager.getRunescapeBoldFont());
		l.setForeground(color);
		return l;
	}

	private static JLabel small(String text, Color color)
	{
		JLabel l = new JLabel(text);
		l.setFont(FontManager.getRunescapeSmallFont());
		l.setForeground(color);
		return l;
	}

	private static JLabel note(String text)
	{
		return small("<html>" + text + "</html>", ColorScheme.LIGHT_GRAY_COLOR);
	}
}
