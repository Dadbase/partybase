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

/** Immutable model-space framing, established once and independent of animation pose. */
public final class ModelFrame
{
	// Reserve motion space even when the first sample is a crouched/compact pose.
	private static final double MIN_ANIMATION_RADIUS = 256;
	private static final double ANIMATION_HEADROOM = 2;
	final double centerX, centerY, centerZ, radius;

	private ModelFrame(double centerX, double centerY, double centerZ, double radius)
	{
		this.centerX = centerX;
		this.centerY = centerY;
		this.centerZ = centerZ;
		this.radius = radius;
	}

	public static ModelFrame initial(ModelSnapshot mesh)
	{
		ModelFrame fitted = fit(mesh);
		return new ModelFrame(fitted.centerX, fitted.centerY, fitted.centerZ,
				Math.max(MIN_ANIMATION_RADIUS, fitted.radius * ANIMATION_HEADROOM));
	}

	/** Tight framing for isolated static renderer tests; live frames use initial() once. */
	static ModelFrame fit(ModelSnapshot mesh)
	{
		double minX = Double.POSITIVE_INFINITY, minY = minX, minZ = minX;
		double maxX = Double.NEGATIVE_INFINITY, maxY = maxX, maxZ = maxX;
		for (int i = 0; i < mesh.x.length; i++)
		{
			minX = Math.min(minX, mesh.x[i]);
			maxX = Math.max(maxX, mesh.x[i]);
			minY = Math.min(minY, mesh.y[i]);
			maxY = Math.max(maxY, mesh.y[i]);
			minZ = Math.min(minZ, mesh.z[i]);
			maxZ = Math.max(maxZ, mesh.z[i]);
		}
		double cx = (minX + maxX) / 2, cy = (minY + maxY) / 2, cz = (minZ + maxZ) / 2;
		double radius = 0;
		for (int i = 0; i < mesh.x.length; i++)
		{
			double x = mesh.x[i] - cx, y = mesh.y[i] - cy, z = mesh.z[i] - cz;
			radius = Math.max(radius, Math.sqrt(x * x + y * y + z * z));
		}
		return new ModelFrame(cx, cy, cz, Math.max(.5, radius));
	}

	double scale(CameraView camera)
	{
		return (ModelRenderer.SIZE - 48) / (2 * radius) * camera.zoom;
	}
}
