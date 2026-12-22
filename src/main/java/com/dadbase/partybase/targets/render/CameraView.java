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

/** Immutable viewer-only camera settings, passed from the EDT to the renderer. */
public final class CameraView
{
	static final double MIN_PITCH = Math.toRadians(-75);
	static final double MAX_PITCH = Math.toRadians(75);
	static final double MIN_ZOOM = .4;
	static final double MAX_ZOOM = 3;
	// Native player models face negative Z; yaw zero looks at that front surface.
	public static final CameraView DEFAULT = new CameraView(0, Math.toRadians(10), 1);
	final double yaw, pitch, zoom;

	CameraView(double yaw, double pitch, double zoom)
	{
		if (!Double.isFinite(yaw) || !Double.isFinite(pitch) || !Double.isFinite(zoom))
		{
			throw new IllegalArgumentException("Camera settings must be finite");
		}
		double turn = Math.PI * 2;
		this.yaw = (yaw % turn + turn) % turn;
		this.pitch = Math.max(MIN_PITCH, Math.min(MAX_PITCH, pitch));
		this.zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, zoom));
	}

	public CameraView drag(int dx, int dy)
	{
		return new CameraView(yaw + dx * .01, pitch + dy * .01, zoom);
	}

	public CameraView wheel(double turns)
	{
		// Clamp wheel input before exponentiation, including high-resolution wheels.
		double exponent = Math.max(-20, Math.min(20, -turns * .12));
		return new CameraView(yaw, pitch, zoom * Math.exp(exponent));
	}
}
