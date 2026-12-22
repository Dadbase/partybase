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

import com.dadbase.partybase.defence.DefenceModule;
import com.dadbase.partybase.defence.DefenceTracker;
import com.dadbase.partybase.dps.DpsModule;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GridLayout;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/**
 * The Overview tab: only the DPS meter and the defence of the monster the defence tracker follows now. The other
 * tabs hold the details. Swing thread only.
 */
class OverviewPanel extends JPanel
{
	private static final Color GOLD = new Color(255, 196, 0);
	private static final int REFRESH_MS = 600;

	private final DpsModule dps;
	private final DefenceModule defence;
	private final JLabel monster = label("", Color.WHITE, true);
	private final JLabel defenceLine = label("", Color.WHITE, false);
	private final JLabel floorLine = label("", ColorScheme.LIGHT_GRAY_COLOR, false);
	private final JLabel magicLine = label("", ColorScheme.LIGHT_GRAY_COLOR, false);
	private final Timer timer = new Timer(REFRESH_MS, e -> refreshDefence());
	private String lastShown;

	OverviewPanel(DpsModule dps, DefenceModule defence)
	{
		super(new BorderLayout(0, 8));
		this.dps = dps;
		this.defence = defence;
		setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
		setBackground(ColorScheme.DARK_GRAY_COLOR);

		JPanel meter = new JPanel(new BorderLayout(0, 4));
		meter.setOpaque(false);
		meter.add(label("DPS", GOLD, true), BorderLayout.NORTH);
		JComponent m = dps.getOverviewMeter();
		if (m != null)
		{
			meter.add(m, BorderLayout.CENTER);
		}

		JPanel def = new JPanel(new GridLayout(0, 1, 0, 2));
		def.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		def.setBorder(BorderFactory.createEmptyBorder(5, 6, 5, 6));
		def.add(monster);
		def.add(defenceLine);
		def.add(floorLine);
		def.add(magicLine);
		JPanel defWrap = new JPanel(new BorderLayout(0, 4));
		defWrap.setOpaque(false);
		defWrap.add(label("Monster defence", GOLD, true), BorderLayout.NORTH);
		defWrap.add(def, BorderLayout.CENTER);

		add(meter, BorderLayout.NORTH);
		add(defWrap, BorderLayout.CENTER);
		timer.setInitialDelay(0);
		refreshDefence();
	}

	/** The tab came on or went off screen: it only refreshes while shown. */
	void setShown(boolean shown)
	{
		dps.setOverviewVisible(shown);
		if (shown)
		{
			timer.start();
		}
		else
		{
			timer.stop();
		}
	}

	private void refreshDefence()
	{
		DefenceTracker.DefenceState s = defence.currentState();
		String name = s == null ? "No tracked boss right now" : s.getName();
		String def = s == null ? "" : "Defence " + s.getCurrent() + " / " + s.getBase();
		String floor = s == null ? "" : s.getCurrent() <= s.getMin() ? "Fully drained" : "Lowest it can go: " + s.getMin();
		String magic = s == null || s.getMagicLevel() >= s.getMagicBaseLevel() ? ""
			: "Magic " + s.getMagicLevel() + " / " + s.getMagicBaseLevel();
		String shown = name + "|" + def + "|" + floor + "|" + magic;
		if (shown.equals(lastShown))
		{
			return;
		}
		lastShown = shown;
		monster.setText(name);
		monster.setForeground(s == null ? ColorScheme.LIGHT_GRAY_COLOR : Color.WHITE);
		defenceLine.setText(def);
		defenceLine.setForeground(s != null && s.getCurrent() < s.getBase() ? GOLD : Color.WHITE);
		defenceLine.setVisible(s != null);
		floorLine.setText(floor);
		floorLine.setVisible(s != null);
		magicLine.setText(magic);
		magicLine.setVisible(!magic.isEmpty());
		revalidate();
	}

	private static JLabel label(String text, Color color, boolean bold)
	{
		JLabel l = new JLabel(text);
		l.setFont(bold ? FontManager.getRunescapeBoldFont() : FontManager.getRunescapeSmallFont());
		l.setForeground(color);
		return l;
	}
}
