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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** Native-style priority groups, including depth interleaving for priorities 10 and 11. */
final class FaceOrdering
{
	static int[] order(ModelSnapshot mesh, double[] z)
	{
		Integer[] sorted = new Integer[mesh.a.length];
		double[] distance = new double[sorted.length];
		for (int i = 0; i < sorted.length; i++)
		{
			sorted[i] = i;
			distance[i] = (z[mesh.a[i]] + z[mesh.b[i]] + z[mesh.c[i]]) / 3;
		}
		Arrays.sort(sorted, Comparator.comparingDouble((Integer i) -> -distance[i]));
		if (mesh.priorities == null)
		{
			return Arrays.stream(sorted).mapToInt(Integer::intValue).toArray();
		}
		List<List<Integer>> groups = new ArrayList<>();
		for (int i = 0; i < 12; i++)
		{
			groups.add(new ArrayList<>());
		}
		for (int face : sorted)
		{
			groups.get(Math.min(11, mesh.priorities[face] & 255)).add(face);
		}
		List<Integer> special = new ArrayList<>(groups.get(10));
		special.addAll(groups.get(11));
		double[] thresholds = {average(groups, distance, 1, 2), average(groups, distance, 3, 4), average(groups, distance, 6, 8)};
		int[] result = new int[sorted.length];
		int out = 0, dynamic = 0;
		for (int priority = 0; priority < 10; priority++)
		{
			int threshold = priority == 0 ? 0 : priority == 3 ? 1 : priority == 5 ? 2 : -1;
			if (threshold >= 0)
				while (dynamic < special.size() && distance[special.get(dynamic)] > thresholds[threshold])
				{
					result[out++] = special.get(dynamic++);
				}
			for (int face : groups.get(priority))
			{
				result[out++] = face;
			}
		}
		while (dynamic < special.size())
		{
			result[out++] = special.get(dynamic++);
		}
		return result;
	}
	private static double average(List<List<Integer>> groups, double[] depth, int a, int b)
	{
		double sum = 0;
		int count = 0;
		for (int group : new int[] {a, b}) for (int face : groups.get(group))
			{
				sum += depth[face];
				count++;
			}
		return count == 0 ? 0 : sum / count;
	}
}
