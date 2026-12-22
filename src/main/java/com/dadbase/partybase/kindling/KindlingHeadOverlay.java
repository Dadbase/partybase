/*
 * Copyright (c) 2026, Zootum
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
package com.dadbase.partybase.kindling;

import com.dadbase.partybase.PartybaseConfig;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayUtil;
import net.runelite.client.util.Text;

/** Each party member's kindling count over their head (ported from Team Kindling Tracker). */
class KindlingHeadOverlay extends Overlay
{
	private final Client client;
	private final KindlingModule module;
	private final PartybaseConfig config;
	private Font font;

	KindlingHeadOverlay(Client client, KindlingModule module, PartybaseConfig config)
	{
		this.client = client;
		this.module = module;
		this.config = config;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);
	}

	@Override
	public Dimension render(Graphics2D g)
	{
		WorldView wv = client.getTopLevelWorldView();
		if (!config.kindlingEnabled() || !config.kindlingHeads() || !module.isKindlingPhase() || wv == null)
		{
			return null;
		}
		Map<String, Integer> byName = module.kindlingByName();
		int size = config.kindlingHeadFontSize();
		if (font == null || font.getSize() != size)
		{
			font = FontManager.getRunescapeBoldFont().deriveFont(Font.PLAIN, (float) size);
		}
		g.setFont(font);
		FontMetrics metrics = g.getFontMetrics();
		for (Player p : wv.players())
		{
			Integer count = p == null || p.getName() == null ? null : byName.get(Text.sanitize(p.getName()));
			LocalPoint lp = count == null ? null : p.getLocalLocation();
			if (lp == null)
			{
				continue;
			}
			String text = Integer.toString(count);
			Point anchor = Perspective.localToCanvas(client, lp, wv.getPlane(), p.getLogicalHeight() + 80);
			if (anchor != null)
			{
				Point at = new Point(anchor.getX() - metrics.stringWidth(text) / 2, anchor.getY());
				OverlayUtil.renderTextLocation(g, at, text, config.kindlingHeadColor());
			}
		}
		return null;
	}
}
