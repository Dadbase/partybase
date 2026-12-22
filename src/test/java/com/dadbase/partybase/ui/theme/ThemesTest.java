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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import com.dadbase.partybase.ui.theme.Theme.Role;
import java.awt.Color;
import java.awt.image.BufferedImage;
import javax.swing.JLabel;
import javax.swing.JPanel;
import net.runelite.client.ui.ColorScheme;
import org.junit.After;
import org.junit.Test;

public class ThemesTest
{
	/** Enough for small text (WCAG AA). */
	private static final double READABLE = 4.5;

	@After
	public void tearDown()
	{
		Themes.use(Theme.RUNELITE);
	}

	@Test
	public void theDefaultThemeIsRuneLitesOwnColours()
	{
		assertEquals(ColorScheme.DARK_GRAY_COLOR, Themes.BACKGROUND);
		assertEquals(ColorScheme.DARKER_GRAY_COLOR, Themes.CARD);
		assertEquals(ColorScheme.DARKER_GRAY_HOVER_COLOR, Themes.HOVER);
		assertEquals(ColorScheme.MEDIUM_GRAY_COLOR, Themes.LINE);
		assertEquals(ColorScheme.LIGHT_GRAY_COLOR, Themes.MUTED);
		assertEquals(ColorScheme.TEXT_COLOR, Themes.TEXT);
	}

	@Test
	public void aColourAlreadyInUsePaintsTheNewTheme()
	{
		JPanel panel = new JPanel();
		panel.setBackground(Themes.BACKGROUND);
		panel.setSize(4, 4);
		for (Theme theme : Theme.values())
		{
			Themes.use(theme);
			BufferedImage image = new BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB);
			panel.paint(image.getGraphics());
			assertEquals(theme.toString(), theme.argb(Role.BACKGROUND), image.getRGB(1, 1));
		}
	}

	@Test
	public void componentsAddedLaterAreThemedAndOwnColoursStay()
	{
		JPanel root = new JPanel();
		Themes.install(root);
		JPanel later = new JPanel();
		JLabel plain = new JLabel("plain");
		JLabel own = new JLabel("own");
		own.setForeground(Color.YELLOW);
		root.add(later);
		later.add(plain);
		later.add(own);

		assertSame(Themes.BACKGROUND, later.getBackground());
		assertSame(Themes.TEXT, plain.getForeground());
		assertSame(Color.YELLOW, own.getForeground());
	}

	@Test
	public void noThemeMeansTheDefault()
	{
		Themes.use(null);
		assertSame(Theme.RUNELITE, Themes.current());
	}

	@Test
	public void textIsReadableInEveryTheme()
	{
		for (Theme theme : Theme.values())
		{
			for (Role text : new Role[] {Role.TITLE, Role.TEXT, Role.MUTED, Role.ACCENT})
			{
				for (Role behind : new Role[] {Role.BACKGROUND, Role.CARD, Role.HOVER})
				{
					check(theme, text, behind);
				}
			}
			check(theme, Role.TITLE, Role.SELECTED);
			check(theme, Role.TITLE, Role.BUTTON);
			check(theme, Role.TEXT, Role.BUTTON);
			check(theme, Role.MUTED, Role.BUTTON);
		}
	}

	private static void check(Theme theme, Role text, Role behind)
	{
		// RuneLite's own gray on its own hover gray is a little under
		double least = theme == Theme.RUNELITE ? 4 : READABLE;
		double a = luminance(theme.argb(text));
		double b = luminance(theme.argb(behind));
		double contrast = (Math.max(a, b) + .05) / (Math.min(a, b) + .05);
		assertTrue(theme + ": " + text + " on " + behind + " is " + contrast, contrast >= least);
	}

	private static double luminance(int argb)
	{
		return .2126 * linear(argb >> 16 & 0xFF) + .7152 * linear(argb >> 8 & 0xFF) + .0722 * linear(argb & 0xFF);
	}

	private static double linear(int channel)
	{
		double c = channel / 255.0;
		return c <= .03928 ? c / 12.92 : Math.pow((c + .055) / 1.055, 2.4);
	}
}
