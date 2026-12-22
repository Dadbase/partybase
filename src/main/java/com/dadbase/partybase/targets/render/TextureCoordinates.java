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

/** Recover the game's planar UV basis from copied texture-mapping triangles, using a Gram solve. */
final class TextureCoordinates
{
	static double[] compute(ModelSnapshot mesh)
	{
		double[] uv = new double[mesh.a.length * 6];
		for (int face = 0; face < mesh.a.length; face++)
		{
			int offset = face * 6;
			if (mesh.textureFaces == null || mesh.textureFaces[face] == -1)
			{
				uv[offset + 2] = 1;
				uv[offset + 5] = 1;
				continue;
			}
			int mapping = mesh.textureFaces[face] & 255;
			if (mesh.texA == null || mapping >= mesh.texA.length)
			{
				invalid(uv, offset);
				continue;
			}
			int origin = mesh.texA[mapping], b = mesh.texB[mapping], c = mesh.texC[mapping];
			if (origin < 0 || b < 0 || c < 0 || origin >= mesh.x.length || b >= mesh.x.length || c >= mesh.x.length)
			{
				invalid(uv, offset);
				continue;
			}
			double[] e = {mesh.x[b] - mesh.x[origin], mesh.y[b] - mesh.y[origin], mesh.z[b] - mesh.z[origin]};
			double[] f = {mesh.x[c] - mesh.x[origin], mesh.y[c] - mesh.y[origin], mesh.z[c] - mesh.z[origin]};
			double ee = dot(e, e), ff = dot(f, f), ef = dot(e, f), determinant = ee * ff - ef * ef;
			if (Math.abs(determinant) < 1e-12)
			{
				invalid(uv, offset);
				continue;
			}
			int[] vertices = {mesh.a[face], mesh.b[face], mesh.c[face]};
			for (int vertex = 0; vertex < 3; vertex++)
			{
				int index = vertices[vertex];
				double[] p = {mesh.x[index] - mesh.x[origin], mesh.y[index] - mesh.y[origin], mesh.z[index] - mesh.z[origin]};
				double pe = dot(p, e), pf = dot(p, f);
				uv[offset + vertex * 2] = (pe * ff - pf * ef) / determinant;
				uv[offset + vertex * 2 + 1] = (pf * ee - pe * ef) / determinant;
			}
		}
		return uv;
	}
	private static double dot(double[] a, double[] b)
	{
		return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
	}
	private static void invalid(double[] uv, int offset)
	{
		for (int i = 0; i < 6; i++)
		{
			uv[offset + i] = Double.NaN;
		}
	}
}
