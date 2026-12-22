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

import com.dadbase.partybase.targets.render.CameraView;
import com.dadbase.partybase.targets.render.ModelFrame;
import com.dadbase.partybase.targets.render.ModelRenderer;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/**
 * The focused target's 3D model. Frames come from the client thread; drawing happens on one background thread with
 * Model Popout's software renderer, and the finished image is painted here. Drag to turn, scroll to zoom.
 */
@Slf4j
class ModelView extends JComponent
{
	private static final Color BACKGROUND = new Color(0x20, 0x24, 0x2a);

	private final ModelRenderer renderer = new ModelRenderer();
	private final ExecutorService drawer = Executors.newSingleThreadExecutor(r ->
	{
		Thread t = new Thread(r, "Partybase model view");
		t.setDaemon(true);
		return t;
	});
	private final AtomicBoolean drawing = new AtomicBoolean();

	private volatile TargetModelCapture.Frame frame;
	private volatile ModelFrame framing;
	private volatile CameraView camera = CameraView.DEFAULT;
	private volatile BufferedImage image;
	private String shownKey;
	private String message = "No target";
	private int dragX;
	private int dragY;

	ModelView()
	{
		setPreferredSize(new Dimension(0, 200));
		setToolTipText("Drag to turn, scroll to zoom");
		MouseAdapter mouse = new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				dragX = e.getX();
				dragY = e.getY();
			}

			@Override
			public void mouseDragged(MouseEvent e)
			{
				camera = camera.drag(e.getX() - dragX, e.getY() - dragY);
				dragX = e.getX();
				dragY = e.getY();
				draw();
			}

			@Override
			public void mouseWheelMoved(MouseWheelEvent e)
			{
				camera = camera.wheel(e.getPreciseWheelRotation());
				draw();
			}
		};
		addMouseListener(mouse);
		addMouseMotionListener(mouse);
		addMouseWheelListener(mouse);
	}

	/** A new frame for this target; a different target resets the framing and camera. Swing thread. */
	void show(String key, TargetModelCapture.Frame next)
	{
		if (next == null)
		{
			frame = null;
			image = null;
			message = key == null ? "No target" : "No model for this monster";
			shownKey = key;
			repaint();
			return;
		}
		if (framing == null || !key.equals(shownKey))
		{
			framing = ModelFrame.initial(next.model);
			camera = CameraView.DEFAULT;
		}
		shownKey = key;
		frame = next;
		draw();
	}

	void clear()
	{
		frame = null;
		image = null;
		framing = null;
		shownKey = null;
		repaint();
	}

	void shutDown()
	{
		drawer.shutdownNow();
	}

	/** Draws the latest frame unless a draw is already running (frames that arrive meanwhile are skipped). */
	private void draw()
	{
		TargetModelCapture.Frame f = frame;
		ModelFrame fr = framing;
		if (f == null || fr == null || !drawing.compareAndSet(false, true))
		{
			return;
		}
		CameraView cam = camera;
		try
		{
			drawer.execute(() ->
			{
				try
				{
					BufferedImage drawn = renderer.render(f.model, cam, fr, f.textures, f.texturePhase);
					image = drawn;
				}
				catch (RuntimeException e)
				{
					log.debug("Partybase: could not draw the target model", e);
				}
				finally
				{
					drawing.set(false);
					SwingUtilities.invokeLater(this::repaint);
				}
			});
		}
		catch (RuntimeException e)
		{
			// stopped
			drawing.set(false);
		}
	}

	@Override
	protected void paintComponent(Graphics g)
	{
		Graphics2D g2 = (Graphics2D) g.create();
		try
		{
			g2.setColor(BACKGROUND);
			g2.fillRect(0, 0, getWidth(), getHeight());
			BufferedImage img = image;
			if (img == null)
			{
				g2.setColor(ColorScheme.LIGHT_GRAY_COLOR);
				g2.setFont(FontManager.getRunescapeSmallFont());
				int w = g2.getFontMetrics().stringWidth(message);
				g2.drawString(message, (getWidth() - w) / 2, getHeight() / 2);
				return;
			}
			int size = Math.min(getWidth(), getHeight());
			int x = (getWidth() - size) / 2;
			int y = (getHeight() - size) / 2;
			g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			g2.drawImage(img, x, y, x + size, y + size, 0, 0, ModelRenderer.SIZE, ModelRenderer.SIZE, null);
		}
		finally
		{
			g2.dispose();
		}
	}
}
