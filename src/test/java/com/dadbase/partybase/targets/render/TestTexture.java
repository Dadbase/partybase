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

import net.runelite.api.Node;
import net.runelite.api.Texture;

final class TestTexture implements Texture
{
	final int[] pixels;
	final int direction, speed;
	TestTexture(int[] pixels, int direction, int speed)
	{
		this.pixels = pixels;
		this.direction = direction;
		this.speed = speed;
	}
	@Override public int[] getPixels()
	{
		return pixels;
	}
	@Override public int getAnimationDirection()
	{
		return direction;
	}
	@Override public int getAnimationSpeed()
	{
		return speed;
	}
	@Override public boolean isLoaded()
	{
		return true;
	}
	@Override public float getU()
	{
		return 0;
	}
	@Override public float getV()
	{
		return 0;
	}
	@Override public void setU(float value)
	{
		throw new AssertionError("Must not animate native textures");
	}
	@Override public void setV(float value)
	{
		throw new AssertionError("Must not animate native textures");
	}
	@Override public Node getNext()
	{
		throw new UnsupportedOperationException();
	}
	@Override public Node getPrevious()
	{
		throw new UnsupportedOperationException();
	}
	@Override public long getHash()
	{
		return 0;
	}
}
