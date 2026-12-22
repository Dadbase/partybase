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
package com.dadbase.partybase.loot;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/** Amounts of coins. */
final class Gp
{
	/** Grand Exchange tax: 2%, rounded down, at most 5m for each item. */
	private static final int TAX_DIVISOR = 50;
	private static final long MAX_TAX = 5_000_000;
	/** More than any stack is worth; keeps sums far from overflowing. */
	static final long MAX = 1_000_000_000_000L;

	private Gp()
	{
	}

	/** What a stack brings in at this price each. */
	static long afterTax(long each, int quantity)
	{
		return (each - Math.min(MAX_TAX, each / TAX_DIVISOR)) * quantity;
	}

	/** 950, 12.3k, 1.25m, 1.1b; rounded down. */
	static String format(long gp)
	{
		if (gp >= 1_000_000_000)
		{
			return shortened(gp, 1_000_000_000, 2) + "b";
		}
		if (gp >= 1_000_000)
		{
			return shortened(gp, 1_000_000, 2) + "m";
		}
		if (gp >= 10_000)
		{
			return shortened(gp, 1_000, 1) + "k";
		}
		return String.format(Locale.US, "%,d", gp);
	}

	private static String shortened(long gp, long unit, int decimals)
	{
		return BigDecimal.valueOf(gp).divide(BigDecimal.valueOf(unit), decimals, RoundingMode.DOWN).stripTrailingZeros()
			.toPlainString();
	}

	/** Reads "1.2b", "950m", "12k" or "1,250,000"; -1 when it is not an amount. */
	static long parse(String text)
	{
		String s = text == null ? "" : text.toLowerCase(Locale.US).replace(",", "").replace("gp", "").replace(" ", "");
		if (!s.matches("\\d{1,13}(\\.\\d{1,9})?[kmb]?"))
		{
			return -1;
		}
		char unit = s.charAt(s.length() - 1);
		long times = unit == 'k' ? 1_000 : unit == 'm' ? 1_000_000 : unit == 'b' ? 1_000_000_000 : 1;
		BigDecimal gp = new BigDecimal(times == 1 ? s : s.substring(0, s.length() - 1)).multiply(BigDecimal.valueOf(times));
		return gp.compareTo(BigDecimal.valueOf(MAX)) > 0 ? -1 : gp.longValue();
	}
}
