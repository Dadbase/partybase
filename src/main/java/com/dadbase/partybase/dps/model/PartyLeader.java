/*
 * Copyright (c) 2026, tjeerocka <https://github.com/tjeerocka>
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
package com.dadbase.partybase.dps.model;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Who leads the party. RuneLite parties have no leader, so Partybase keeps its own:
 * <ul>
 * <li>Alone in a new party (nobody else after {@link #WAIT_MS}): you are the leader.</li>
 * <li>Joining a party: the leader tells you ({@link #announce}).</li>
 * <li>Nobody says who leads (old party): the Partybase member who joined first leads (lowest id on a
 *     tie); every Partybase client works out the same one.</li>
 * <li>The leader leaves: the same rule picks the next one. A member who drops without saying goodbye (a
 *     reconnect while changing instances, a world hop) keeps their place for {@link #GRACE_MS}.</li>
 * <li>Two members both think they lead (one came back after the grace): the one who joined first keeps it.</li>
 * <li>The leader can hand over to another Partybase member ({@link #handOver}).</li>
 * </ul>
 */
public class PartyLeader
{
	/** How long to wait for the leader to answer after you joined. */
	public static final long WAIT_MS = 3000;
	/** How long a member who dropped without a goodbye keeps their place (and the lead). */
	public static final long GRACE_MS = 60_000;

	private long local;
	private long leader;
	private long joinedMs;
	private final Set<Long> withPlugin = new HashSet<>();
	/** When each Partybase member joined the party (their own clock), as they told us. */
	private final Map<Long, Long> joinedAt = new HashMap<>();
	/** Members who dropped without a goodbye, and when. */
	private final Map<Long, Long> away = new HashMap<>();
	/** The members at the last tick, to see who came back. */
	private final Set<Long> lastMembers = new HashSet<>();

	/** You joined a party (your member id is known). */
	public void joined(long localId, long now)
	{
		local = localId;
		leader = 0;
		joinedMs = now;
		withPlugin.clear();
		withPlugin.add(localId);
		joinedAt.clear();
		joinedAt.put(localId, now);
		away.clear();
		lastMembers.clear();
	}

	/** When you joined this party; 0 when in none. */
	public long getJoinedMs()
	{
		return local == 0 ? 0 : joinedMs;
	}

	/** A Partybase member told when they joined (0 = unknown). */
	public void sawJoin(long memberId, long since)
	{
		sawPlugin(memberId);
		if (memberId != 0 && since > 0)
		{
			joinedAt.put(memberId, since);
		}
	}

	/**
	 * When the party became active as far as its members know: the earliest join time of the members still
	 * there. 0 when in no party.
	 */
	public long partyStartMs(Collection<Long> members)
	{
		if (local == 0)
		{
			return 0;
		}
		long start = joinedMs;
		for (long id : members)
		{
			Long t = joinedAt.get(id);
			if (t != null && t < start)
			{
				start = t;
			}
		}
		return start;
	}

	/**
	 * You lead and give it to another Partybase member. Send the leader message right after.
	 *
	 * @return false when you don't lead or they don't run Partybase
	 */
	public boolean handOver(long memberId)
	{
		if (!isLeader() || memberId == local || !withPlugin.contains(memberId))
		{
			return false;
		}
		leader = memberId;
		return true;
	}

	/** You left the party. */
	public void left()
	{
		local = 0;
		leader = 0;
		withPlugin.clear();
		joinedAt.clear();
		away.clear();
		lastMembers.clear();
	}

	public boolean isJoined()
	{
		return local != 0;
	}

	/** Someone sent a Partybase message: they run the plugin. */
	public void sawPlugin(long memberId)
	{
		if (memberId != 0)
		{
			withPlugin.add(memberId);
		}
	}

	public boolean hasPlugin(long memberId)
	{
		return withPlugin.contains(memberId);
	}

	/**
	 * A Partybase member says who leads (0 = "I don't know yet").
	 * Taken when we don't know yet, when the current leader hands it over, or when the current leader is away.
	 * When someone else claims to lead themselves, the one who joined first keeps it, so every client agrees.
	 */
	public void announce(long sender, long claimedLeader)
	{
		sawPlugin(sender);
		away.remove(sender);
		if (claimedLeader == 0)
		{
			return;
		}
		if (leader == 0 || sender == leader || away.containsKey(leader))
		{
			leader = claimedLeader;
		}
		else if (claimedLeader == sender && claimedLeader != leader && joinedEarlier(sender, leader))
		{
			leader = claimedLeader;
		}
	}

	/** {@code a} joined before {@code b}; unknown join times count as last, ties go to the lowest id. */
	private boolean joinedEarlier(long a, long b)
	{
		long ta = joinedAt.getOrDefault(a, Long.MAX_VALUE);
		long tb = joinedAt.getOrDefault(b, Long.MAX_VALUE);
		return ta < tb || (ta == tb && a < b);
	}

	/** A member said goodbye. If it was the leader, the next one is picked. */
	public void memberLeft(long memberId, Collection<Long> stillThere)
	{
		away.remove(memberId);
		withPlugin.remove(memberId);
		joinedAt.remove(memberId);
		if (memberId == leader)
		{
			leader = firstJoinedWithPlugin(stillThere);
		}
	}

	/**
	 * A member vanished without a goodbye: usually a reconnect. They keep their join time and the lead for
	 * {@link #GRACE_MS}; {@link #tick} lets them go after that.
	 */
	public void memberDropped(long memberId, long now)
	{
		if (memberId != 0 && memberId != local)
		{
			away.putIfAbsent(memberId, now);
		}
	}

	/**
	 * Call every game tick. When nobody said who leads after {@link #WAIT_MS}: alone = you lead,
	 * else the Partybase member who joined first.
	 *
	 * @return true when the leader changed (then the new leader should announce it)
	 */
	public boolean tick(long now, Collection<Long> members)
	{
		if (local == 0)
		{
			return false;
		}
		long before = leader;
		boolean someoneCameBack = false;
		for (long id : members)
		{
			if (!lastMembers.contains(id) && id != local)
			{
				someoneCameBack = true;
			}
		}
		lastMembers.clear();
		lastMembers.addAll(members);

		// dropped members who are listed again are back; past the grace they are gone
		away.keySet().removeIf(members::contains);
		Long[] gone = away.entrySet().stream().filter(e -> now - e.getValue() > GRACE_MS).map(Map.Entry::getKey)
			.toArray(Long[]::new);
		for (long id : gone)
		{
			memberLeft(id, members);
		}

		if (leader == 0 && now - joinedMs >= WAIT_MS)
		{
			leader = members.size() <= 1 ? local : firstJoinedWithPlugin(members);
		}
		// the leader says so again when it changed, and when someone (re)joined, so a member back after the grace
		// learns who leads
		return leader != 0 && (leader != before || (someoneCameBack && leader == local));
	}

	/** The Partybase member who joined first; unknown join times count as last, ties go to the lowest id. */
	private long firstJoinedWithPlugin(Collection<Long> members)
	{
		long best = 0;
		long bestTime = Long.MAX_VALUE;
		for (long id : members)
		{
			if (!withPlugin.contains(id))
			{
				continue;
			}
			long t = joinedAt.getOrDefault(id, Long.MAX_VALUE);
			if (best == 0 || t < bestTime || (t == bestTime && id < best))
			{
				best = id;
				bestTime = t;
			}
		}
		return best;
	}

	public long getLeader()
	{
		return leader;
	}

	public boolean isLeader()
	{
		return local != 0 && leader == local;
	}
}
