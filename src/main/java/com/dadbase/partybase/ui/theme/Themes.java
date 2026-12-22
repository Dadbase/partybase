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

import com.dadbase.partybase.ui.theme.Theme.Role;
import com.dadbase.partybase.ui.theme.Theme.Shape;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Font;
import java.awt.event.ContainerAdapter;
import java.awt.event.ContainerEvent;
import java.awt.event.ContainerListener;
import java.util.HashMap;
import java.util.Map;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JViewport;
import javax.swing.border.Border;
import javax.swing.plaf.UIResource;
import net.runelite.client.ui.components.materialtabs.MaterialTab;

/**
 * The sidebar's current theme. The colours here follow it by themselves. {@link #install} takes care of everything
 * that has no colour of its own (panels, plain labels, buttons, boxes, scroll bars), now and when it is added later.
 * Swing thread only.
 */
public final class Themes
{
	/** Behind everything. */
	public static final Color BACKGROUND = new ThemeColor(Role.BACKGROUND);
	/** Behind a card's lines. */
	public static final Color CARD = new ThemeColor(Role.CARD);
	/** A focused card, or a border that should barely show. */
	public static final Color HOVER = new ThemeColor(Role.HOVER);
	/** Thin lines, such as the one under a tab. */
	public static final Color LINE = new ThemeColor(Role.LINE);
	/** Names and values. */
	public static final Color TITLE = new ThemeColor(Role.TITLE);
	/** Text with no colour of its own. */
	public static final Color TEXT = new ThemeColor(Role.TEXT);
	/** Labels and hints. */
	public static final Color MUTED = new ThemeColor(Role.MUTED);
	/** Headings, the selected tab, and whatever should stand out. */
	public static final Color ACCENT = new ThemeColor(Role.ACCENT);
	/** Around a party member. */
	public static final Color FRAME = new ThemeColor(Role.FRAME);
	/** Behind a member's items, prayers and skills. */
	public static final Color SLOTS = new ThemeColor(Role.SLOTS);
	/** Behind the 3D model. */
	public static final Color MODEL = new ThemeColor(Role.MODEL);
	/** The overall DPS meter's title bar in the sidebar. */
	public static final Color METER_HEADER = new ThemeColor(Role.METER_HEADER);
	static final Color SELECTED = new ThemeColor(Role.SELECTED);
	static final Color BUTTON = new ThemeColor(Role.BUTTON);

	/** FlatLaf's per-component style; RuneLite's look and feel is built on FlatLaf. */
	private static final String FLATLAF_STYLE = "FlatLaf.style";
	private static final String INSTALLED = "partybase.themed";
	private static final String OWN_BORDER = "partybase.ownBorder";

	private static final ContainerListener ADDED = new ContainerAdapter()
	{
		@Override
		public void componentAdded(ContainerEvent e)
		{
			install(e.getChild());
		}
	};

	private static volatile Theme current = Theme.RUNELITE;

	private Themes()
	{
	}

	static Theme current()
	{
		return current;
	}

	static Shape shape()
	{
		return current.shape;
	}

	/** Sets the theme new components get; call {@link #refresh} for the ones already there. */
	public static void use(Theme theme)
	{
		current = theme == null ? Theme.RUNELITE : theme;
	}

	/** Themes a component and everything in it, and whatever is added to it later. */
	public static void install(Component c)
	{
		if (!(c instanceof JComponent))
		{
			return;
		}
		JComponent jc = (JComponent) c;
		style(jc);
		if (!holdsOthers(jc))
		{
			return;
		}
		if (jc.getClientProperty(INSTALLED) == null)
		{
			jc.putClientProperty(INSTALLED, true);
			jc.addContainerListener(ADDED);
		}
		for (Component child : jc.getComponents())
		{
			install(child);
		}
	}

	/** Shows a theme change on components that are already {@link #install installed}. */
	public static void refresh(JComponent root)
	{
		install(root);
		rereadHtml(root);
		root.revalidate();
		root.repaint();
	}

	/** A card's border: takes the given room, and draws the theme's card shape in it. */
	public static Border card(int top, int left, int bottom, int right)
	{
		return new CardBorder(top, left, bottom, right);
	}

	/** False for components whose children belong to the look and feel, such as a combo box's arrow. */
	private static boolean holdsOthers(JComponent c)
	{
		return c instanceof JPanel || c instanceof JScrollPane || c instanceof JViewport;
	}

	/** Only touches what the look and feel chose; a colour or border set by a panel stays. */
	private static void style(JComponent c)
	{
		if (c instanceof JButton)
		{
			styleButton((JButton) c);
		}
		else if (c instanceof JCheckBox)
		{
			flatLaf(c, "icon.background", Role.BUTTON, "icon.selectedBackground", Role.BUTTON, "icon.borderColor", Role.BUTTON_LINE,
				"icon.selectedBorderColor", Role.BUTTON_LINE, "icon.checkmarkColor", Role.ACCENT);
			themeBackground(c);
		}
		else if (c instanceof JComboBox)
		{
			flatLaf(c, "borderColor", Role.BUTTON_LINE, "buttonBackground", Role.BUTTON);
			themeInput(c);
		}
		else if (c instanceof JTextField)
		{
			flatLaf(c, "borderColor", Role.BUTTON_LINE);
			themeInput(c);
		}
		else if (c instanceof JScrollBar)
		{
			flatLaf(c, "track", Role.BACKGROUND, "thumb", Role.LINE);
		}
		else if (c instanceof MaterialTab)
		{
			// RuneLite's tab with an icon; it has a fixed background
			c.setBackground(CARD);
		}
		else if (c instanceof JLabel)
		{
			if (c.getForeground() instanceof UIResource)
			{
				c.setForeground(TEXT);
			}
		}
		else if (holdsOthers(c))
		{
			themeBackground(c);
		}
	}

	private static void themeBackground(JComponent c)
	{
		if (c.getBackground() instanceof UIResource)
		{
			c.setBackground(BACKGROUND);
		}
	}

	private static void themeInput(JComponent c)
	{
		if (c.getBackground() instanceof UIResource)
		{
			c.setBackground(BUTTON);
		}
		if (c.getForeground() instanceof UIResource)
		{
			c.setForeground(TEXT);
		}
	}

	private static void styleButton(JButton b)
	{
		if (b instanceof TabButton)
		{
			return;
		}
		// FlatLaf's border has to be back before its style changes: the style sets the border's colours too
		Border own = (Border) b.getClientProperty(OWN_BORDER);
		if (own != null)
		{
			b.setBorder(own);
			b.putClientProperty(OWN_BORDER, null);
		}
		if (!(b.getBorder() instanceof UIResource))
		{
			// the panel gave it a border, which has no colours for a style to set
			flatLaf(b, "background", Role.BUTTON, "hoverBackground", Role.HOVER, "pressedBackground", Role.SELECTED,
				"disabledBackground", Role.CARD);
			return;
		}
		flatLaf(b, "background", Role.BUTTON, "hoverBackground", Role.HOVER, "pressedBackground", Role.SELECTED,
			"disabledBackground", Role.CARD, "borderColor", Role.BUTTON_LINE, "disabledBorderColor", Role.BUTTON_LINE,
			"hoverBorderColor", Role.LINE);
		if (shape() == Shape.STONE)
		{
			b.putClientProperty(OWN_BORDER, b.getBorder());
			b.setBorder(new StoneButtonBorder(b.getBorder().getBorderInsets(b)));
		}
	}

	/** Pairs of a FlatLaf style key and the colour it gets. The RuneLite theme leaves RuneLite's look alone. */
	private static void flatLaf(JComponent c, Object... pairs)
	{
		Map<String, Object> style = null;
		if (current != Theme.RUNELITE)
		{
			style = new HashMap<>();
			for (int i = 0; i < pairs.length; i += 2)
			{
				style.put((String) pairs[i], new Color(current.argb((Role) pairs[i + 1])));
			}
		}
		// a new style makes the look and feel set itself up again, with its own font
		Font font = c.getFont();
		c.putClientProperty(FLATLAF_STYLE, style);
		c.setFont(font);
	}

	/** Labels with HTML copy their colour when the text is set, so set it again. */
	private static void rereadHtml(Container root)
	{
		for (Component c : root.getComponents())
		{
			if (c instanceof JLabel)
			{
				JLabel l = (JLabel) c;
				String text = l.getText();
				if (text != null && text.startsWith("<html>"))
				{
					l.setText("");
					l.setText(text);
				}
			}
			else if (c instanceof Container)
			{
				rereadHtml((Container) c);
			}
		}
	}
}
