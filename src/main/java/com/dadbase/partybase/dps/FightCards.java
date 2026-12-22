/*
 * Copyright (c) 2026, tjeerocka <https://github.com/tjeerocka>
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
package com.dadbase.partybase.dps;

import static com.dadbase.partybase.dps.PanelWidgets.GOLD;
import static com.dadbase.partybase.dps.PanelWidgets.actionRow;
import static com.dadbase.partybase.dps.PanelWidgets.bold;
import static com.dadbase.partybase.dps.PanelWidgets.line;
import static com.dadbase.partybase.dps.PanelWidgets.section;
import static com.dadbase.partybase.dps.PanelWidgets.small;
import com.dadbase.partybase.dps.model.BossRecords;
import com.dadbase.partybase.dps.model.Death;
import com.dadbase.partybase.dps.model.FightReport;
import com.dadbase.partybase.dps.model.Format;
import com.dadbase.partybase.dps.model.MonsterStats;
import com.dadbase.partybase.dps.model.PlayerKind;
import com.dadbase.partybase.dps.model.TargetDamage;
import com.dadbase.partybase.ui.theme.Themes;
import java.awt.Color;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import javax.swing.JComponent;
import javax.swing.JPanel;

/** The cards of the panel's fight details: the summary, one per player and one per target. Swing thread only. */
final class FightCards
{
	/** Readable on every theme's cards. */
	private static final Color WIPE = new Color(255, 120, 110);

	private FightCards()
	{
	}

	/** Only one player did damage: no group numbers, no shares. */
	/** A raid's bosses with their times and how each compares with its PB. */
	static JPanel bossTimes(List<String[]> bossTimes)
	{
		JPanel card = section();
		for (String[] boss : bossTimes)
		{
			String tag = boss[2];
			card.add(line(boss[0], boss[1] + (tag.isEmpty() ? "" : "  " + tag), tag.startsWith("NEW") ? GOLD : null));
		}
		return card;
	}

	/** A card with {label, value} lines. */
	static JPanel lines(List<String[]> lines)
	{
		JPanel card = section();
		for (String[] l : lines)
		{
			card.add(line(l[0], l[1]));
		}
		return card;
	}

	static JPanel summary(DpsPanel.Data d)
	{
		FightReport r = d.report;
		JPanel card = section();
		card.add(bold(r.getTitle(), GOLD));
		card.add(line("Time", Format.preciseDuration(r.getDurationMs()) + (d.paused ? " (paused)" : d.running ? " (live)" : "")));
		if (d.fights > 0)
		{
			card.add(line("Fights", String.valueOf(d.fights)));
		}
		else
		{
			card.add(line("Started", new SimpleDateFormat("dd MMM HH:mm").format(new Date(d.startMs))));
		}
		boolean solo = r.isSolo();
		card.add(line(solo ? "Damage" : "Group damage", Format.amount(r.getTotalDamage())));
		card.add(line(solo ? "DPS" : "Group DPS", Format.dps(r.getGroupDps())));
		FightReport.PlayerRow topHit = r.topHit();
		if (topHit != null)
		{
			card.add(line("Max hit", topHit.biggestHit + (solo ? "" : " (" + topHit.name + ")")));
		}
		if (bossDiffers(d))
		{
			card.add(line("Boss time", Format.preciseDuration(d.bossReport.getDurationMs())));
			card.add(line("Boss damage", Format.amount(d.bossReport.getTotalDamage())));
			card.add(line("Boss DPS", Format.dps(d.bossReport.getGroupDps())));
		}
		for (String[] killLine : d.killLines)
		{
			String label = killLine[0];
			String value = killLine[1];
			card.add(line(label, value, value.contains("NEW") ? GOLD : null));
		}
		if (!r.getDeaths().isEmpty())
		{
			int wipes = r.getWipes();
			card.add(line("Deaths", r.getDeaths().size()
				+ (wipes == 0 ? "" : wipes == 1 ? " (1 wipe)" : " (" + wipes + " wipes)")));
		}
		if (d.endReason != null && d.fights == 0)
		{
			card.add(line("Ended", d.endReason));
		}
		return card;
	}

	/**
	 * Who died, when on the fight's clock, and what hit them last. A click shows the hits before that one.
	 * @param open deaths that show all their hits, by their place in the list
	 */
	static JPanel deaths(FightReport report, Set<Integer> open, Consumer<Integer> toggle)
	{
		JPanel card = section();
		List<FightReport.DeathRow> deaths = report.getDeaths();
		for (int i = 0; i < deaths.size(); i++)
		{
			int index = i;
			FightReport.DeathRow d = deaths.get(i);
			boolean more = d.hits.size() > 1;
			boolean isOpen = more && open.contains(i);
			String mark = !more ? "" : isOpen ? "- " : "+ ";
			JComponent head = line(mark + d.player + (d.kind == PlayerKind.LOCAL ? " (you)" : ""),
				Format.duration(d.clockMs), d.kind == PlayerKind.LOCAL ? GOLD : Themes.TITLE);
			JComponent last = line("  Last hit", d.hits.isEmpty() ? "not known" : hit(d.hits.get(0)));
			if (more)
			{
				PanelWidgets.clickable(head, () -> toggle.accept(index));
				PanelWidgets.clickable(last, () -> toggle.accept(index));
			}
			card.add(head);
			card.add(last);
			for (int h = 1; isOpen && h < d.hits.size(); h++)
			{
				Death.Hit hit = d.hits.get(h);
				card.add(line(String.format(Locale.US, "    %.1fs before", hit.beforeMs / 1000.0), hit(hit)));
			}
			if (d.wipe)
			{
				card.add(line("Wipe: everyone died", Format.duration(d.clockMs), WIPE));
			}
		}
		return card;
	}

	/** "52 Verzik Vitur"; a source that is a guess gets a ~, as guessed players do. */
	private static String hit(Death.Hit hit)
	{
		return hit.amount + "  " + (hit.source == null ? "unknown" : (hit.guess ? "~" : "") + hit.source);
	}

	/** Deaths per player over several fights, most first. */
	static JPanel deathCounts(FightReport report)
	{
		JPanel card = section();
		report.getRows().stream().filter(r -> r.deaths > 0)
		.sorted((a, b) -> Integer.compare(b.deaths, a.deaths))
		.forEach(r -> card.add(line(r.name, String.valueOf(r.deaths), r.kind == PlayerKind.LOCAL ? GOLD : null)));
		if (report.getWipes() > 0)
		{
			card.add(line("Wipes", String.valueOf(report.getWipes()), WIPE));
		}
		return card;
	}

	/** Boss lines only when they say something else than the fight lines (other targets were hit too). */
	private static boolean bossDiffers(DpsPanel.Data d)
	{
		return d.bossReport != null && (d.bossReport.getTotalDamage() != d.report.getTotalDamage()
			|| d.bossReport.getDurationMs() != d.report.getDurationMs());
	}

	/**
	 * In a solo fight the summary already has the damage and DPS.
	 * @param openSources weapons that show their accuracy, as {@link #sourceKey}
	 * @param toggleSource a click on a weapon opens or closes it
	 */
	static JPanel player(FightReport.PlayerRow row, FightReport.PlayerRow bossRow, boolean solo,
		Set<String> openSources, Consumer<String> toggleSource)
	{
		JPanel card = section();
		Color nameColor = row.kind == PlayerKind.LOCAL ? GOLD
			: row.kind == PlayerKind.PARTY ? Themes.TITLE : Themes.MUTED;
		String name = (row.isEstimate() ? "~" : "") + row.name
			+ (row.kind == PlayerKind.LOCAL ? " (you)" : row.isEstimate() ? " (guess)" : "");
		card.add(bold(name, nameColor));
		if (!solo)
		{
			card.add(line("Damage", Format.amount(row.damage) + "  (" + Format.percent(row.percent) + ")"));
			card.add(line("DPS", Format.dps(row.dps)));
		}
		if (!solo && bossRow != null && bossRow.damage > 0 && bossRow.damage != row.damage)
		{
			card.add(line("Boss damage", Format.amount(bossRow.damage) + "  (" + Format.percent(bossRow.percent) + ")"));
			card.add(line("Boss DPS", Format.dps(bossRow.dps)));
		}
		if (!row.isPlayer())
		{
			card.add(line("", row.kind == PlayerKind.UNKNOWN ? "Hits nobody could be matched to" : "Owner not known"));
			return card;
		}
		card.add(line("Biggest hit", String.valueOf(row.biggestHit)));
		card.add(line("Accuracy", Format.accuracy(row.hits, row.misses)));
		addSources(card, row.name, row.sources, "  ", openSources, toggleSource);
		if (row.isEstimate())
		{
			card.add(line("", "No Partybase: damage is a guess"));
			card.add(line("Damage taken", Format.amount(row.damageTaken)));
			return card;
		}
		addHealing(card, row);
		card.add(line("Damage taken", Format.amount(row.damageTaken)));
		return card;
	}

	/**
	 * Damage per weapon, special attack or spell; a click shows its accuracy and biggest hit under it.
	 * @param owner the player or monster, so the same weapon opens on its own in every card
	 * @param indent spaces before the weapon names
	 */
	private static void addSources(JPanel card, String owner, List<FightReport.SourceRow> sources, String indent,
		Set<String> openSources, Consumer<String> toggleSource)
	{
		if (sources.isEmpty())
		{
			return;
		}
		card.add(line(indent.substring(2) + "Breakdown", ""));
		for (FightReport.SourceRow source : sources)
		{
			String key = sourceKey(owner, source.name);
			boolean open = openSources.contains(key);
			JComponent l = line(indent + (open ? "- " : "+ ") + source.name,
				Format.amount(source.damage) + "  (" + Format.percent(source.percent) + ")");
			l.setToolTipText(String.format("%s: %d hits, %d misses, biggest %d, average %.1f per attack. Click for accuracy.",
				source.name, source.hits, source.misses, source.biggestHit, source.average()));
			PanelWidgets.clickable(l, () -> toggleSource.accept(key));
			card.add(l);
			if (open)
			{
				card.add(line(indent + "    Accuracy", Format.accuracy(source.hits, source.misses)));
				card.add(line(indent + "    Biggest hit", String.valueOf(source.biggestHit)));
			}
		}
	}

	/** One weapon in one card, so the same weapon of two players opens on its own. */
	static String sourceKey(String owner, String source)
	{
		return owner + "|" + source;
	}

	/** The list line of a monster: "143 kills  90%". */
	static String monsterSummary(MonsterStats.Entry e)
	{
		MonsterStats.Monster m = e.stats;
		String accuracy = m == null || m.attacks.hits + m.attacks.misses == 0 ? ""
			: "  " + Format.percent(100.0 * m.attacks.hits / (m.attacks.hits + m.attacks.misses));
		return e.kills() + (e.kills() == 1 ? " kill" : " kills") + accuracy;
	}

	/** The open card of a monster, raid or Barrows run: personal bests, then your stats over all kills. */
	static void addMonster(JPanel card, MonsterStats.Entry e, Set<String> openSources, Consumer<String> toggleSource,
		Runnable reset)
	{
		MonsterStats.Monster m = e.stats;
		card.add(actionRow(small("  Personal bests and stats", Themes.MUTED), "reset",
			"Delete the personal bests and stats of " + e.name, reset));
		addBest(card, "Solo", e.solo);
		addBest(card, "Party", e.party);
		if (m == null)
		{
			return;
		}
		if (e.solo == null && e.party == null && m.fastestMs > 0)
		{
			card.add(line("  Best time", Format.preciseDuration(m.fastestMs)));
		}
		if (m.averageMs() > 0)
		{
			card.add(line("  Average time", Format.preciseDuration(m.averageMs())));
		}
		card.add(line("  Biggest hit", String.valueOf(m.attacks.biggestHit)));
		card.add(line("  Damage per kill", Format.amount(m.attacks.damage / m.kills)));
		card.add(line("  Accuracy", Format.accuracy(m.attacks.hits, m.attacks.misses)));
		addSources(card, e.name, FightReport.sourceRows(m.weapons, m.attacks.damage), "    ", openSources,
			toggleSource);
	}

	/** "Solo PB  1:21 (5.2 DPS)"; a boss on a fixed timer has most damage instead of a time. */
	private static void addBest(JPanel card, String label, BossRecords.Record rec)
	{
		if (rec == null)
		{
			return;
		}
		String best = BossRecords.isTimed(rec.boss) ? Format.amount(rec.mostDamage) + " damage"
			: Format.preciseDuration(rec.fastestMs);
		card.add(line("  " + label + " PB", best + (rec.bestDps > 0 ? "  (" + Format.dps(rec.bestDps) + " DPS)" : "")));
	}

	private static void addHealing(JPanel card, FightReport.PlayerRow row)
	{
		card.add(line("Healing", Format.amount(row.healing)));
		addIfAny(card, "  Food/potions", row.healFood);
		addIfAny(card, "  Lifesteal", row.healLifesteal);
		addIfAny(card, "  On others", row.healOther);
		if (row.overheal > 0)
		{
			card.add(line("Overhealing", Format.percent(row.overhealPercent()) + "  (" + Format.amount(row.overheal) + ")"));
		}
	}

	private static void addIfAny(JPanel card, String label, long amount)
	{
		if (amount > 0)
		{
			card.add(line(label, Format.amount(amount)));
		}
	}

	static JPanel target(FightReport.TargetRow target)
	{
		JPanel card = section();
		String tags = (target.boss ? " [boss]" : "") + (target.died ? " [dead]" : "");
		card.add(bold(target.name + tags, Themes.TITLE));
		card.add(line("Total", Format.amount(target.total)));
		for (Map.Entry<String, Long> byPlayer : target.byPlayer.entrySet())
		{
			double percent = target.total == 0 ? 0 : 100.0 * byPlayer.getValue() / target.total;
			card.add(line("  " + byPlayer.getKey(), Format.amount(byPlayer.getValue()) + " (" + Format.percent(percent) + ")"));
			TargetDamage attacks = target.attacksByPlayer.get(byPlayer.getKey());
			if (attacks != null)
			{
				card.add(line("    Accuracy", Format.accuracy(attacks.hits, attacks.misses)));
			}
		}
		return card;
	}
}
