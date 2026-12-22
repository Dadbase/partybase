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
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import javax.swing.border.EmptyBorder;

/** Draws a card's edge in the theme's shape. The room it takes is the same in every theme, so nothing moves. */
class CardBorder extends EmptyBorder
{
	private static final int ARC = 8;

	CardBorder(int top, int left, int bottom, int right)
	{
		super(top, left, bottom, right);
	}

	@Override
	public void paintBorder(Component c, Graphics g, int x, int y, int w, int h)
	{
		switch (Themes.shape())
		{
			case STONE:
				paintStone(g, x, y, w, h, c.getBackground(), true);
				break;
			case STRIPE:
				g.setColor(Themes.ACCENT);
				g.fillRect(x, y, 2, h);
				break;
			case ROUND:
				paintRound((Graphics2D) g.create(), x, y, w, h);
				break;
			default:
				break;
		}
	}

	private static void paintRound(Graphics2D g, int x, int y, int w, int h)
	{
		try
		{
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			// the card is a filled rectangle: paint the panel's colour back over its corners
			Area corners = new Area(new Rectangle2D.Float(x, y, w, h));
			corners.subtract(new Area(new RoundRectangle2D.Float(x, y, w, h, ARC, ARC)));
			g.setColor(Themes.BACKGROUND);
			g.fill(corners);
			g.setColor(Themes.LINE);
			g.draw(new RoundRectangle2D.Float(x + .5f, y + .5f, w - 1, h - 1, ARC, ARC));
		}
		finally
		{
			g.dispose();
		}
	}

	/** A dark outline with a lit and a shaded edge inside it; {@code sunken} swaps the two. */
	static void paintStone(Graphics g, int x, int y, int w, int h, Color fill, boolean sunken)
	{
		Color lit = mix(fill, Color.WHITE, .22f);
		Color shaded = mix(fill, Color.BLACK, .4f);
		g.setColor(mix(fill, Color.BLACK, .65f));
		g.drawRect(x, y, w - 1, h - 1);
		g.setColor(sunken ? shaded : lit);
		g.drawLine(x + 1, y + 1, x + w - 2, y + 1);
		g.drawLine(x + 1, y + 1, x + 1, y + h - 2);
		g.setColor(sunken ? lit : shaded);
		g.drawLine(x + 1, y + h - 2, x + w - 2, y + h - 2);
		g.drawLine(x + w - 2, y + 1, x + w - 2, y + h - 2);
	}

	private static Color mix(Color a, Color b, float part)
	{
		return new Color(
			Math.round(a.getRed() + (b.getRed() - a.getRed()) * part),
			Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * part),
			Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * part));
	}
}
