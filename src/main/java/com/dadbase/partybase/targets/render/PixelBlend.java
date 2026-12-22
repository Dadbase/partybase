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

final class PixelBlend
{
	static int over(int source, int destination)
	{
		int sa = source >>> 24;
		if (sa == 255)
		{
			return source;
		}
		if (sa == 0)
		{
			return destination;
		}
		double s = sa / 255.0, d = (destination >>> 24) / 255.0, out = s + d * (1 - s);
		int result = (int)Math.round(out * 255) << 24;
		for (int shift = 0; shift <= 16; shift += 8)
		{
			int value = (int)Math.round((((source >>> shift) & 255) * s + ((destination >>> shift) & 255) * d * (1 - s)) / out);
			result |= value << shift;
		}
		return result;
	}
	static int shade(int texel, double light)
	{
		int value = texel & 0xff000000;
		for (int shift = 0; shift <= 16; shift += 8)
		{
			value |= Math.max(0, Math.min(255, (int)Math.round(((texel >>> shift) & 255) * light))) << shift;
		}
		return value;
	}
}
