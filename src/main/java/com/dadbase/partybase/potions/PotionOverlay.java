/*
 * Copyright (c) 2025, DTKBRS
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
package com.dadbase.partybase.potions;

import com.dadbase.partybase.PartybaseConfig;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.Perspective;
import net.runelite.api.Point;
import net.runelite.api.Tile;
import net.runelite.api.TileItem;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.outline.ModelOutlineRenderer;

/** Highlights raid potions on the ground in their owner's colour (ported from Party Potion Tracker). */
class PotionOverlay extends Overlay
{
	private static final Color UNKNOWN = Color.LIGHT_GRAY;
	private static final int ALPHA = 220;

	private final Client client;
	private final PotionModule module;
	private final PartybaseConfig config;
	private final ModelOutlineRenderer outlines;

	PotionOverlay(Client client, PotionModule module, PartybaseConfig config, ModelOutlineRenderer outlines)
	{
		this.client = client;
		this.module = module;
		this.config = config;
		this.outlines = outlines;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);
	}

	@Override
	public Dimension render(Graphics2D g)
	{
		Map<TileItem, Tile> potions = module.groundPotions();
		WorldView wv = client.getTopLevelWorldView();
		if (potions.isEmpty() || !module.isInRaid() || client.getLocalPlayer() == null || wv == null)
		{
			return null;
		}
		String me = client.getLocalPlayer().getName();
		for (Map.Entry<TileItem, Tile> e : potions.entrySet())
		{
			Tile tile = e.getValue();
			if (tile.getPlane() != wv.getPlane() || tile.getLocalLocation() == null)
			{
				continue;
			}
			TileItem item = e.getKey();
			PotionPickups.Drop drop = module.pickups().find(item.getId(), tile.getWorldLocation());
			boolean own = item.getOwnership() == TileItem.OWNERSHIP_SELF
				|| (drop != null && PotionPickups.equalsIgnoreCase(drop.owner, me));
			boolean shown = own ? config.potionsOwn() : drop != null ? config.potionsParty() : config.potionsUnknown();
			if (shown)
			{
				Color color = own ? PotionModule.colorOf(me) : drop != null ? PotionModule.colorOf(drop.owner) : UNKNOWN;
				draw(g, tile, item, tile.getLocalLocation(), color);
			}
		}
		return null;
	}

	private void draw(Graphics2D g, Tile tile, TileItem item, LocalPoint lp, Color color)
	{
		switch (config.potionsStyle())
		{
			case DOT:
				Point p = Perspective.localToCanvas(client, lp, 0);
				if (p != null)
				{
					g.setColor(alpha(color));
					g.fillOval(p.getX() - 4, p.getY() - 4, 8, 8);
				}
				break;
			case CORNERS:
				corners(g, lp, color);
				break;
			case OUTLINE:
			default:
				// no item layer during a scene rebuild: draw nothing that frame
				if (tile.getItemLayer() != null)
				{
					outlines.drawOutline(tile.getItemLayer(), item, config.potionsOutlineWidth(), color, 4);
				}
				break;
		}
	}

	private void corners(Graphics2D g, LocalPoint lp, Color color)
	{
		Polygon poly = Perspective.getCanvasTilePoly(client, lp);
		if (poly == null || poly.npoints < 2)
		{
			return;
		}
		g.setColor(alpha(color));
		g.setStroke(new BasicStroke(config.potionsOutlineWidth()));
		for (int i = 0; i < poly.npoints; i++)
		{
			int next = (i + 1) % poly.npoints;
			int prev = (i + poly.npoints - 1) % poly.npoints;
			int x = poly.xpoints[i];
			int y = poly.ypoints[i];
			g.drawLine(x, y, x + (poly.xpoints[next] - x) / 4, y + (poly.ypoints[next] - y) / 4);
			g.drawLine(x, y, x + (poly.xpoints[prev] - x) / 4, y + (poly.ypoints[prev] - y) / 4);
		}
	}

	private static Color alpha(Color c)
	{
		return new Color(c.getRed(), c.getGreen(), c.getBlue(), ALPHA);
	}
}
