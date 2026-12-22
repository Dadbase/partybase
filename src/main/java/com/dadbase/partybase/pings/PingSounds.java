/*
 * Copyright (c) 2026, ocean <https://github.com/oshaunbeck>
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
package com.dadbase.partybase.pings;

import java.io.ByteArrayInputStream;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledExecutorService;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.audio.AudioPlayer;
import net.runelite.client.util.Filepath;

/**
 * Short synthesized chimes, one per ping type, made to sound like League of Legends pings: bright, glassy and quick
 * (the plain ping a rising two-note ding, Danger a sharp falling pair, Question a rising "huh?"). They are rendered
 * to an in-memory WAV on first use, so no audio is bundled, and played through the client's AudioPlayer.
 * With custom sounds on, a file such as {@code .runelite/plugin-data/partybase/sounds/ping.wav} plays instead.
 */
@Slf4j
@Singleton
class PingSounds
{
	private static final int SAMPLE_RATE = 44100;
	/** Where custom sounds go, in Partybase's data folder: {@code <name>.wav}, the ping type in lower case. */
	static final String SOUND_FOLDER = "sounds";
	/** Bigger custom files are skipped: a ping sound is a second or two. */
	private static final long MAX_CUSTOM_BYTES = 2_000_000;

	private final AudioPlayer audioPlayer;
	private final ScheduledExecutorService executor;
	private final Map<PingType, byte[]> wavCache = new ConcurrentHashMap<>();
	/** The custom sound folder, once Partybase's data folder is known; null without one. */
	private volatile Filepath soundDir;

	@Inject
	PingSounds(AudioPlayer audioPlayer, ScheduledExecutorService executor)
	{
		this.audioPlayer = audioPlayer;
		this.executor = executor;
	}

	void play(PingType type, int volumePercent, boolean custom)
	{
		if (volumePercent <= 0)
		{
			return;
		}
		executor.execute(() -> doPlay(type, volumePercent, custom));
	}

	/** The custom file name for this ping type. */
	static String customFileName(PingType type)
	{
		return type.name().toLowerCase(Locale.ROOT) + ".wav";
	}

	/** Makes the custom sound folder in Partybase's data folder, so players can find it; runs off the client thread. */
	void makeSoundFolder(Filepath dataDir)
	{
		if (dataDir == null)
		{
			return;
		}
		executor.execute(() ->
		{
			try
			{
				Filepath dir = dataDir.joinSegment(SOUND_FOLDER);
				dir.createDirectories();
				soundDir = dir;
			}
			catch (Exception ex)
			{
				log.debug("Unable to create the ping sound folder", ex);
			}
		});
	}

	private void doPlay(PingType type, int volumePercent, boolean custom)
	{
		try
		{
			// 100% -> 0 dB; lower volumes attenuate on a log scale
			float gainDb = (float) (20.0 * Math.log10(Math.max(0.02, volumePercent / 100.0)));
			Filepath dir = soundDir;
			Filepath file = custom && dir != null ? dir.joinSegment(customFileName(type)) : null;
			if (file != null && file.isFile() && file.size() <= MAX_CUSTOM_BYTES)
			{
				try
				{
					audioPlayer.play(file, gainDb);
					return;
				}
				catch (Exception ex)
				{
					// not a WAV Java can play; fall back to the built-in sound
					log.debug("Unable to play {}", file, ex);
				}
			}
			byte[] wav = wavCache.computeIfAbsent(type, PingSounds::renderWav);
			audioPlayer.play(new ByteArrayInputStream(wav), gainDb);
		}
		catch (Exception ex)
		{
			log.debug("Unable to play ping sound", ex);
		}
	}

	/**
	 * A note slides from startHz to endHz over durationMs.
	 */
	private static double[] note(double startHz, double endHz, int durationMs, double volume)
	{
		return new double[] {startHz, endHz, durationMs, volume};
	}

	private static double[][] notesFor(PingType type)
	{
		// pitch register is the mnemonic for the prayers: melee low, ranged mid, magic high
		switch (type)
		{
			case PING: // League's plain ping: a quick, bright rising ding-ding
				return new double[][] {note(1175, 1175, 70, 0.8), note(1760, 1760, 260, 0.9)};
			case PRAY_MELEE: // low, sturdy double knock
				return new double[][] {note(392, 392, 90, 1.0), note(294, 294, 220, 1.0)};
			case PRAY_RANGED: // mid rising pair
				return new double[][] {note(659, 659, 80, 0.9), note(988, 988, 220, 0.9)};
			case PRAY_MAGIC: // high sparkle
				return new double[][] {note(1568, 1568, 60, 0.75), note(2349, 2349, 240, 0.8)};
			case QUESTION: // League's "enemy missing": rising "huh?"
				return new double[][] {note(784, 784, 90, 0.85), note(880, 1175, 260, 0.85)};
			case DANGER: // League's danger: a sharp falling pair
			default:
				return new double[][] {note(1319, 1319, 90, 1.0), note(880, 830, 300, 1.0)};
		}
	}

	private static byte[] renderWav(PingType type)
	{
		return wrapWav(renderPcm(type));
	}

	private static byte[] renderPcm(PingType type)
	{
		double[][] notes = notesFor(type);
		int gapMs = 15;
		int tailMs = 40;

		int totalSamples = 0;
		for (double[] n : notes)
		{
			totalSamples += (int) (SAMPLE_RATE * (n[2] + gapMs) / 1000.0);
		}
		totalSamples += (int) (SAMPLE_RATE * tailMs / 1000.0);

		byte[] out = new byte[totalSamples * 2];
		int cursor = 0;

		for (double[] n : notes)
		{
			double startHz = n[0];
			double endHz = n[1];
			int samples = (int) (SAMPLE_RATE * n[2] / 1000.0);
			double vol = n[3];
			double phase = 0;

			for (int i = 0; i < samples; i++)
			{
				double progress = (double) i / samples;
				double hz = startHz + (endHz - startHz) * progress;
				phase += 2 * Math.PI * hz / SAMPLE_RATE;

				// a glassy bell: the fundamental plus faster-fading upper partials, like League's chimes
				double t = (double) i / SAMPLE_RATE;
				double wave = Math.sin(phase) + 0.45 * Math.sin(2 * phase) * Math.exp(-18 * t)
					+ 0.25 * Math.sin(3.01 * phase) * Math.exp(-28 * t) + 0.08 * Math.sin(5.4 * phase) * Math.exp(-40 * t);

				double attack = Math.min(1.0, i / (SAMPLE_RATE * 0.002));
				double decay = Math.exp(-4.5 * progress);
				double sample = wave * attack * decay * vol * 0.5;

				short s = (short) (Math.max(-1.0, Math.min(1.0, sample)) * Short.MAX_VALUE);
				int idx = (cursor + i) * 2;
				out[idx] = (byte) (s & 0xFF);
				out[idx + 1] = (byte) ((s >> 8) & 0xFF);
			}

			cursor += samples + (int) (SAMPLE_RATE * gapMs / 1000.0);
		}

		return out;
	}

	/**
	 * Wraps raw 16-bit mono PCM in a canonical 44-byte RIFF/WAVE header so
	 * AudioPlayer can identify the format.
	 */
	private static byte[] wrapWav(byte[] pcm)
	{
		byte[] wav = new byte[44 + pcm.length];
		writeAscii(wav, 0, "RIFF");
		writeIntLE(wav, 4, 36 + pcm.length);
		writeAscii(wav, 8, "WAVE");
		writeAscii(wav, 12, "fmt ");
		writeIntLE(wav, 16, 16); // fmt chunk size
		writeShortLE(wav, 20, 1); // PCM
		writeShortLE(wav, 22, 1); // mono
		writeIntLE(wav, 24, SAMPLE_RATE);
		writeIntLE(wav, 28, SAMPLE_RATE * 2); // byte rate
		writeShortLE(wav, 32, 2); // block align
		writeShortLE(wav, 34, 16); // bits per sample
		writeAscii(wav, 36, "data");
		writeIntLE(wav, 40, pcm.length);
		System.arraycopy(pcm, 0, wav, 44, pcm.length);
		return wav;
	}

	private static void writeAscii(byte[] buf, int offset, String text)
	{
		for (int i = 0; i < text.length(); i++)
		{
			buf[offset + i] = (byte) text.charAt(i);
		}
	}

	private static void writeIntLE(byte[] buf, int offset, int value)
	{
		buf[offset] = (byte) (value & 0xFF);
		buf[offset + 1] = (byte) ((value >> 8) & 0xFF);
		buf[offset + 2] = (byte) ((value >> 16) & 0xFF);
		buf[offset + 3] = (byte) ((value >> 24) & 0xFF);
	}

	private static void writeShortLE(byte[] buf, int offset, int value)
	{
		buf[offset] = (byte) (value & 0xFF);
		buf[offset + 1] = (byte) ((value >> 8) & 0xFF);
	}
}
