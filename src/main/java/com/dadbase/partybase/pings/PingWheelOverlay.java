/*
 * Copyright (c) 2026, ocean <https://github.com/oshaunbeck>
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
package com.dadbase.partybase.pings;

import com.dadbase.partybase.PartybaseConfig;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Perspective;
import net.runelite.api.coords.LocalPoint;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * The radial ping menu, drawn around the point where the player pressed
 * hotkey+click. Segment hit-testing lives in {@link PingModule} so the
 * visuals and the selection logic can never disagree.
 */
class PingWheelOverlay extends Overlay
{
	private static final Color BACKGROUND = new Color(16, 18, 24, 190);
	private static final Color BORDER = new Color(255, 255, 255, 70);
	private static final int ICON_SIZE = 26;

	private final Client client;
	private final PingModule plugin;
	private final PartybaseConfig config;
	private final PingIcons pingIcons;

	@Inject
	PingWheelOverlay(Client client, PingModule plugin, PartybaseConfig config, PingIcons pingIcons)
	{
		this.client = client;
		this.plugin = plugin;
		this.config = config;
		this.pingIcons = pingIcons;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ALWAYS_ON_TOP);
	}

	@Override
	public Dimension render(Graphics2D g)
	{
		PingModule.WheelSession session = plugin.getWheelSession();
		if (session == null)
		{
			return null;
		}

		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

		// outline the tile that will be pinged
		LocalPoint lp = LocalPoint.fromWorld(client, session.target);
		if (lp != null)
		{
			Polygon poly = Perspective.getCanvasTilePoly(client, lp);
			if (poly != null)
			{
				g.setColor(new Color(255, 255, 255, 150));
				g.setStroke(new BasicStroke(2));
				g.draw(poly);
			}
		}

		int cx = session.center.x;
		int cy = session.center.y;
		PingType hovered = PingModule.hoveredType(session.center, session.getDrag());

		double outer = PingModule.WHEEL_RADIUS;
		double inner = PingModule.WHEEL_DEAD_ZONE + 4;
		Area innerCut = new Area(new Ellipse2D.Double(cx - inner, cy - inner, inner * 2, inner * 2));

		PingType[] types = PingType.WHEEL;
		double segmentDeg = 360.0 / types.length;
		for (int i = 0; i < types.length; i++)
		{
			PingType type = types[i];
			double centerDeg = -90 + segmentDeg * i; // screen angle of the segment center, clockwise from top
			double arcStart = -centerDeg - segmentDeg / 2; // Java2D arcs are counter-clockwise

			Area segment = new Area(new Arc2D.Double(
				cx - outer, cy - outer, outer * 2, outer * 2, arcStart + 1.5, segmentDeg - 3, Arc2D.PIE));
			segment.subtract(innerCut);

			boolean isHovered = type == hovered;
			g.setColor(isHovered ? translucent(type.getColor(), 215) : BACKGROUND);
			g.fill(segment);
			g.setColor(isHovered ? Color.WHITE : BORDER);
			g.setStroke(new BasicStroke(isHovered ? 2f : 1f));
			g.draw(segment);

			double rad = Math.toRadians(centerDeg);
			double iconRadius = (inner + outer) / 2 + 2;
			int ix = (int) Math.round(cx + Math.cos(rad) * iconRadius);
			int iy = (int) Math.round(cy + Math.sin(rad) * iconRadius);
			g.drawImage(pingIcons.get(type, ICON_SIZE), ix - ICON_SIZE / 2, iy - ICON_SIZE / 2, null);
		}

		// center hub previews the quick-click ping
		double hub = PingModule.WHEEL_DEAD_ZONE - 4;
		g.setColor(BACKGROUND);
		g.fill(new Ellipse2D.Double(cx - hub, cy - hub, hub * 2, hub * 2));
		g.setColor(hovered == null ? Color.WHITE : BORDER);
		g.setStroke(new BasicStroke(hovered == null ? 2f : 1f));
		g.draw(new Ellipse2D.Double(cx - hub, cy - hub, hub * 2, hub * 2));

		PingType quick = config.quickPing().getPingType();
		if (quick != null)
		{
			Composite old = g.getComposite();
			g.setComposite(AlphaComposite.SrcOver.derive(hovered == null ? 1f : 0.45f));
			BufferedImage quickIcon = pingIcons.get(quick, 22);
			g.drawImage(quickIcon, cx - 11, cy - 11, null);
			g.setComposite(old);
		}

		String label = hovered != null ? hovered.getLabel() : (quick != null ? quick.getLabel() : "");
		if (!label.isEmpty())
		{
			g.setFont(FontManager.getRunescapeBoldFont());
			FontMetrics fm = g.getFontMetrics();
			int tx = cx - fm.stringWidth(label) / 2;
			int ty = (int) (cy + outer + 22);
			g.setColor(Color.BLACK);
			g.drawString(label, tx + 1, ty + 1);
			g.setColor(hovered != null ? hovered.getColor() : Color.LIGHT_GRAY);
			g.drawString(label, tx, ty);
		}

		return null;
	}

	private static Color translucent(Color c, int alpha)
	{
		return new Color(c.getRed(), c.getGreen(), c.getBlue(), alpha);
	}
}
