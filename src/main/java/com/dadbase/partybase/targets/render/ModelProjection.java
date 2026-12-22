/*
 * Copyright (c) 2026, sfahey <https://github.com/faheysc>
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

/** Cached projection and UVs. Texture-only updates do not recapture, convert or reproject geometry. */
final class ModelProjection
{
	final CameraView camera;
	final ModelFrame frame;
	final double[] x, y, z, uv;
	final int[] faces;
	private TextureRasterPlan rasterPlan;
	private boolean rasterAttempted;
	ModelProjection(ModelSnapshot mesh, CameraView camera, ModelFrame frame)
	{
		this.camera = camera;
		this.frame = frame;
		int n = mesh.x.length;
		x = new double[n];
		y = new double[n];
		z = new double[n];
		double scale = frame.scale(camera), cy = Math.cos(camera.yaw), sy = Math.sin(camera.yaw);
		double cp = Math.cos(camera.pitch), sp = Math.sin(camera.pitch);
		for (int i = 0; i < n; i++)
		{
			double mx = mesh.x[i] - frame.centerX, my = mesh.y[i] - frame.centerY, mz = mesh.z[i] - frame.centerZ;
			double rx = mx * cy + mz * sy, rz = mz * cy - mx * sy;
			x[i] = ModelRenderer.SIZE / 2.0 + rx * scale;
			y[i] = ModelRenderer.SIZE / 2.0 + (my * cp - rz * sp) * scale;
			z[i] = my * sp + rz * cp;
		}
		uv = mesh.uvs();
		faces = FaceOrdering.order(mesh, z);
	}
	TextureRasterPlan rasterPlan(ModelSnapshot mesh)
	{
		if (!rasterAttempted)
		{
			rasterPlan = TextureRasterPlan.build(mesh, this);
			rasterAttempted = true;
		}
		return rasterPlan;
	}

	boolean matches(CameraView view, ModelFrame reference)
	{
		return frame == reference && camera.yaw == view.yaw && camera.pitch == view.pitch && camera.zoom == view.zoom;
	}
}
