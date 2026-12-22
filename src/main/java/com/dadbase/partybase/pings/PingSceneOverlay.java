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

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.util.Iterator;
import java.util.List;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Perspective;
import net.runelite.api.Point;
import net.runelite.api.coords.LocalPoint;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * Draws active pings in the 3D scene the way League of Legends does: a ring closes in on the tile, then sends one
 * ripple outward, while the icon drops onto the tile with a small bounce. The tile itself is only lightly tinted.
 * Also prunes expired pings for all overlays.
 */
class PingSceneOverlay extends Overlay
{
	private static final int ICON_SIZE = 26;
	private static final int ICON_HEIGHT_OFFSET = 150; // local units above the ground
	/** The ring closes in on the tile over this long... */
	private static final long CLOSE_MS = 220;
	/** ...then one ripple goes out over this long. */
	private static final long RIPPLE_MS = 520;
	/** The icon drops in over this long. */
	private static final long DROP_MS = 340;
	private static final int DROP_PX = 34;
	private static final long FADE_MS = 400;
	private static final BasicStroke RING = new BasicStroke(2.5f);
	private static final BasicStroke THIN = new BasicStroke(1.5f);

	private final Client client;
	private final PingModule plugin;
	private final PingIcons pingIcons;

	@Inject
	PingSceneOverlay(Client client, PingModule plugin, PingIcons pingIcons)
	{
		this.client = client;
		this.plugin = plugin;
		this.pingIcons = pingIcons;
		setPosition(OverlayPosition.DYNAMIC);
	}

	@Override
	public Dimension render(Graphics2D g)
	{
		List<ActivePing> pings = plugin.getActivePings();
		long now = System.currentTimeMillis();

		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

		synchronized (pings)
		{
			Iterator<ActivePing> it = pings.iterator();
			while (it.hasNext())
			{
				ActivePing ping = it.next();
				if (ping.isExpired(now))
				{
					it.remove();
					continue;
				}
				renderPing(g, ping, now);
			}
		}

		return null;
	}

	private void renderPing(Graphics2D g, ActivePing ping, long now)
	{
		if (ping.getPoint().getPlane() != client.getPlane())
		{
			return;
		}

		LocalPoint lp = LocalPoint.fromWorld(client, ping.getPoint());
		if (lp == null)
		{
			return;
		}

		long age = now - ping.getCreatedAt();
		float fade = Math.min(1f, (ping.getExpiresAt() - now) / (float) FADE_MS);
		Color color = ping.getType().getColor();

		Composite oldComposite = g.getComposite();
		g.setComposite(AlphaComposite.SrcOver.derive(fade));

		Polygon poly = Perspective.getCanvasTilePoly(client, lp);
		if (poly != null)
		{
			g.setColor(translucent(color, 35));
			g.fill(poly);

			Rectangle b = poly.getBounds();
			double cx = b.getCenterX();
			double cy = b.getCenterY();
			if (age < CLOSE_MS)
			{
				// closing in: from wide and faint to the tile edge
				double f = easeOut(age / (double) CLOSE_MS);
				ring(g, cx, cy, b, 2.6 - 1.6 * f, translucent(color, (int) (70 + 160 * f)), RING);
			}
			else
			{
				ring(g, cx, cy, b, 1.0, translucent(color, 170), THIN);
				long r = age - CLOSE_MS;
				if (r < RIPPLE_MS)
				{
					double f = easeOut(r / (double) RIPPLE_MS);
					ring(g, cx, cy, b, 1.0 + 1.1 * f, translucent(color, (int) (210 * (1 - f))), RING);
				}
			}
		}

		BufferedImage icon = pingIcons.get(ping.getType(), ICON_SIZE);
		Point iconLoc = Perspective.getCanvasImageLocation(client, lp, icon, ICON_HEIGHT_OFFSET);
		if (iconLoc != null)
		{
			int ix = iconLoc.getX();
			int iy = iconLoc.getY() - (int) Math.round(DROP_PX * (1 - dropIn(age / (double) DROP_MS)));
			g.drawImage(icon, ix, iy, null);

			g.setFont(FontManager.getRunescapeSmallFont());
			FontMetrics fm = g.getFontMetrics();
			String name = ping.getMemberName();
			int tx = ix + ICON_SIZE / 2 - fm.stringWidth(name) / 2;
			int ty = iy + ICON_SIZE + 12;
			g.setColor(Color.BLACK);
			g.drawString(name, tx + 1, ty + 1);
			g.setColor(Color.WHITE);
			g.drawString(name, tx, ty);
		}

		g.setComposite(oldComposite);
	}

	/** An ellipse around the tile, {@code scale} times the tile's on-screen size. */
	private static void ring(Graphics2D g, double cx, double cy, Rectangle tile, double scale, Color color,
		BasicStroke stroke)
	{
		double w = tile.width * scale;
		double h = tile.height * scale;
		g.setColor(color);
		g.setStroke(stroke);
		g.draw(new Ellipse2D.Double(cx - w / 2, cy - h / 2, w, h));
	}

	private static double easeOut(double t)
	{
		double u = 1 - Math.min(1, Math.max(0, t));
		return 1 - u * u * u;
	}

	/** 0 to 1 with a small overshoot near the end, so the icon lands with a bounce; 1 from t = 1 on. */
	static double dropIn(double t)
	{
		if (t >= 1)
		{
			return 1;
		}
		double x = Math.max(0, t) - 1;
		double k = 1.9;
		return 1 + (k + 1) * x * x * x + k * x * x;
	}

	private static Color translucent(Color c, int alpha)
	{
		return new Color(c.getRed(), c.getGreen(), c.getBlue(), alpha);
	}
}
