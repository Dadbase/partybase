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
package com.dadbase.partybase.ui.theme;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JButton;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.FontManager;

/** One of the sidebar's tabs, drawn in the theme's shape. */
public class TabButton extends JButton
{
	private boolean shown;

	public TabButton(String text)
	{
		super(text);
		setFocusable(false);
		setContentAreaFilled(false);
		setFont(FontManager.getRunescapeBoldFont());
		// two more at the bottom, for the line of the flat shape
		setBorder(new EmptyBorder(4, 0, 6, 0));
		setShown(false);
	}

	/** Marks this as the tab that is on screen. */
	public final void setShown(boolean shown)
	{
		this.shown = shown;
		repaint();
	}

	/** The colour depends on the theme's shape too, so it is worked out when asked for. */
	@Override
	public Color getForeground()
	{
		if (!shown)
		{
			return Themes.MUTED;
		}
		return Themes.shape() == Theme.Shape.FLAT ? Themes.ACCENT : Themes.TITLE;
	}

	@Override
	protected void paintComponent(Graphics g)
	{
		Graphics2D g2 = (Graphics2D) g.create();
		try
		{
			paintShape(g2, getWidth(), getHeight());
		}
		finally
		{
			g2.dispose();
		}
		super.paintComponent(g);
	}

	private void paintShape(Graphics2D g, int w, int h)
	{
		switch (Themes.shape())
		{
			case STONE:
				Color stone = shown ? Themes.SELECTED : Themes.BUTTON;
				g.setColor(stone);
				g.fillRect(0, 0, w, h);
				CardBorder.paintStone(g, 0, 0, w, h, stone, shown);
				break;
			case ROUND:
				if (shown)
				{
					g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
					g.setColor(Themes.SELECTED);
					g.fillRoundRect(1, 1, w - 2, h - 2, h - 2, h - 2);
				}
				break;
			case STRIPE:
				g.setColor(shown ? Themes.SELECTED : Themes.CARD);
				g.fillRect(1, 1, w - 2, h - 2);
				g.setColor(shown ? Themes.ACCENT : Themes.LINE);
				g.fillRect(1, 1, 2, h - 2);
				break;
			default:
				g.setColor(shown ? Themes.ACCENT : Themes.LINE);
				g.fillRect(0, h - 2, w, 2);
				break;
		}
	}
}
