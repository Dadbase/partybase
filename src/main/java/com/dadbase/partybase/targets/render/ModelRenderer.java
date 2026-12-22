/*
 * Copyright (c) 2026, sfahey <https://github.com/faheysc>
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
package com.dadbase.partybase.targets.render;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Arrays;

/** Small orthographic CPU renderer. No RuneLite access or global rasterizer state. */
public final class ModelRenderer
{
	static final int BACKGROUND = 0x20242a;
	public static final int SIZE = 512;

	/** Single-snapshot helpers for static renderer checks; live rendering requires retained framing. */
	BufferedImage renderStatic(ModelSnapshot mesh)
	{
		return renderStatic(mesh, CameraView.DEFAULT);
	}

	BufferedImage renderStatic(ModelSnapshot mesh, CameraView camera)
	{
		return BackgroundOpacity.compose(render(mesh, camera, ModelFrame.fit(mesh)), 100);
	}

	BufferedImage render(ModelSnapshot mesh, CameraView camera, ModelFrame frame)
	{
		return render(mesh, camera, frame, TextureSet.EMPTY, 0);
	}

	public BufferedImage render(ModelSnapshot mesh, CameraView camera, ModelFrame frame, TextureSet textures, double phase)
	{
		ModelSnapshot rgb = mesh.toRgb();
		boolean textured = rgb.textureIds != null && java.util.stream.IntStream.range(0, rgb.textureIds.length).anyMatch(i -> rgb.textureIds[i] >= 0);
		TextureSet relevant = textured ? textures : TextureSet.EMPTY;
		double time = textured ? phase : 0;
		BufferedImage cached = rgb.cachedImage(camera, frame, relevant, time);
		if (cached != null)
		{
			return cached;
		}
		BufferedImage image = renderRgb(rgb, camera, frame, relevant, time);
		rgb.rememberImage(camera, frame, image, relevant, time);
		return image;
	}

	private BufferedImage renderRgb(ModelSnapshot mesh, CameraView camera, ModelFrame frame, TextureSet textures, double phase)
	{
		ModelProjection projection = mesh.projection(camera, frame);
		TextureRasterPlan plan = projection.rasterPlan(mesh);
		if (plan != null)
		{
			return plan.render(textures, phase);
		}
		return rasterize(mesh, projection, textures, phase);
	}

	// The uncached path also serves as the regression oracle for the bounded texture raster cache.
	BufferedImage rasterize(ModelSnapshot mesh, ModelProjection projection, TextureSet textures, double phase)
	{
		BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
		int[] pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
		double[] depth = new double[pixels.length];
		Arrays.fill(depth, Double.POSITIVE_INFINITY);
		long remainingWork = 16000000;
		// Opaque depth first. Transparent faces test against it but never overwrite it.
		for (int pass = 0; pass < 2; pass++)
			for (int face : projection.faces)
			{
				int alpha = mesh.alpha[face] & 255;
				if (mesh.colorC[face] < 0 || alpha == 255 || ((alpha == 0) != (pass == 0)))
				{
					continue;
				}
				remainingWork -= triangle(mesh, face, projection.x, projection.y, projection.z, pixels, depth, remainingWork, projection.uv, textures, phase);
			}
		return image;
	}

	private int triangle(ModelSnapshot m, int face, double[] x, double[] y, double[] z,
		int[] pixels, double[] depth, long remainingWork, double[] uv, TextureSet textures, double phase)
	{
		int a = m.a[face], b = m.b[face], c = m.c[face];
		double area = edge(x[a], y[a], x[b], y[b], x[c], y[c]);
		// Native software rendering rejects reverse-wound faces. Cape backs occupy
		// the same surface as their textured fronts and must not enter the depth test.
		if (area <= 1e-8)
		{
			return 0;
		}
		int minX = Math.max(0, (int) Math.floor(Math.min(x[a], Math.min(x[b], x[c]))));
		int maxX = Math.min(SIZE - 1, (int) Math.ceil(Math.max(x[a], Math.max(x[b], x[c]))));
		int minY = Math.max(0, (int) Math.floor(Math.min(y[a], Math.min(y[b], y[c]))));
		int maxY = Math.min(SIZE - 1, (int) Math.ceil(Math.max(y[a], Math.max(y[b], y[c]))));
		int work = Math.max(0, maxX - minX + 1) * Math.max(0, maxY - minY + 1);
		if (work > remainingWork)
		{
			throw new IllegalArgumentException("Model exceeds the rendering work limit");
		}
		int transparency = m.alpha[face] & 255;
		double sourceAlpha = 1 - transparency / 255.0;
		int textureId = m.textureIds == null ? -1 : m.textureIds[face];
		TextureSet.Pixels texture = textures.texture(textureId);
		int uvOffset = face * 6;
		boolean textured = texture != null && Double.isFinite(uv[uvOffset]);
		for (int py = minY; py <= maxY; py++)
		{
			for (int px = minX; px <= maxX; px++)
			{
				double wa = edge(x[b], y[b], x[c], y[c], px + .5, py + .5) / area;
				double wb = edge(x[c], y[c], x[a], y[a], px + .5, py + .5) / area;
				double wc = 1 - wa - wb;
				if (wa < -1e-9 || wb < -1e-9 || wc < -1e-9)
				{
					continue;
				}
				double dz = wa * z[a] + wb * z[b] + wc * z[c];
				int index = py * SIZE + px;
				if (dz >= depth[index])
				{
					continue;
				}
				int texel = 0;
				double light = 1;
				if (textured)
				{
					double u = wa * uv[uvOffset] + wb * uv[uvOffset + 2] + wc * uv[uvOffset + 4];
					double v = wa * uv[uvOffset + 1] + wb * uv[uvOffset + 3] + wc * uv[uvOffset + 5];
					texel = texture.sampleArgb(u, v, phase, textures);
					if (texel == 0)
					{
						continue;    // Native zero texels are cutouts, not black paint.
					}
					light = Math.max(0, (wa * m.lightA[face] + wb * m.lightB[face] + wc * m.lightC[face]) / 127.0);
				}
				double pixelAlpha = sourceAlpha * (textured ? (texel >>> 24) / 255.0 : 1);
				double destAlpha = (pixels[index] >>> 24) / 255.0;
				double outAlpha = pixelAlpha + destAlpha * (1 - pixelAlpha);
				int rgb = (int) Math.round(outAlpha * 255) << 24;
				for (int shift = 0; shift <= 16; shift += 8)
				{
					int value = (int) Math.round(wa * ((m.colorA[face] >> shift) & 255)
						+ wb * ((m.colorB[face] >> shift) & 255)
						+ wc * ((m.colorC[face] >> shift) & 255));
					if (textured)
					{
						value = (int)Math.round(((texel >> shift) & 255) * light);
					}
					if (pixelAlpha < 1)
					{
						value = (int)Math.round((value * pixelAlpha
							+ ((pixels[index] >> shift) & 255) * destAlpha * (1 - pixelAlpha)) / outAlpha);
					}
					rgb |= Math.max(0, Math.min(255, value)) << shift;
				}
				pixels[index] = rgb;
				if (transparency == 0)
				{
					depth[index] = dz;
				}
			}
		}
		return work;
	}

	private static double edge(double ax, double ay, double bx, double by, double px, double py)
	{
		return (px - ax) * (by - ay) - (py - ay) * (bx - ax);
	}
}
