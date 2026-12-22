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
package com.dadbase.partybase.tiles;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import com.dadbase.partybase.PartybaseConfig;
import com.dadbase.partybase.dps.DpsModule;
import com.dadbase.partybase.party.PartyLink;
import com.dadbase.partybase.party.PartybaseMember;
import com.dadbase.partybase.party.events.PartybaseUserSync;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Collections;
import net.runelite.api.Client;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.party.messages.PartyMemberMessage;
import net.runelite.http.api.RuneLiteAPI;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

public class TileSessionTest
{
	private static final long LEADER = 1;
	private static final long OTHER = 2;
	private static final long ME = 3;
	private static final String TILES = "[{\"regionId\":12850,\"regionX\":1,\"regionY\":2,\"z\":0}]";

	private final TileModule module = new TileModule();
	private final PartyLink party = mock(PartyLink.class);
	private final DpsModule dps = mock(DpsModule.class);
	private final ConfigManager config = mock(ConfigManager.class);
	private final TilePacksSource source = mock(TilePacksSource.class);

	@Before
	public void setUp() throws Exception
	{
		ClientThread clientThread = mock(ClientThread.class);
		doAnswer(i ->
		{
			((Runnable) i.getArgument(0)).run();
			return null;
		}).when(clientThread).invokeLater(any(Runnable.class));
		PartybaseMember me = mock(PartybaseMember.class);
		when(me.getMemberId()).thenReturn(ME);
		when(party.getLocalMember()).thenReturn(me);
		when(party.isInParty()).thenReturn(true);
		when(dps.leaderId()).thenReturn(LEADER);
		set("client", mock(Client.class));
		set("clientThread", clientThread);
		set("partyLink", party);
		set("dps", dps);
		set("gson", RuneLiteAPI.GSON);
		set("configManager", config);
		set("source", source);
	}

	@Test
	public void onlyTheSharerOrTheLeaderCanTakeAPackOff()
	{
		receive(OTHER, "7", "Other's pack");
		TileModule.SharedPack others = module.sharedPacks().get(0);
		assertFalse("not yours and you don't lead", module.canRemoveFromParty(others));

		// someone who is neither the sharer nor the leader can't remove it
		module.onPartybaseTilePackRemove(remove(ME + 10, OTHER, "7", false));
		assertEquals(1, module.sharedPacks().size());
		// the sharer can
		module.onPartybaseTilePackRemove(remove(OTHER, OTHER, "7", false));
		assertEquals(0, module.sharedPacks().size());

		receive(OTHER, "8", "Another");
		when(dps.youLead()).thenReturn(true);
		assertTrue("the leader can take anyone's off", module.canRemoveFromParty(module.sharedPacks().get(0)));
	}

	@Test
	public void onlyTheLeaderClearsEveryPack()
	{
		receive(OTHER, "7", "A");
		receive(LEADER, "8", "B");
		module.onPartybaseTilePackRemove(remove(OTHER, 0, null, true));
		assertEquals(2, module.sharedPacks().size());
		module.onPartybaseTilePackRemove(remove(LEADER, 0, null, true));
		assertEquals(0, module.sharedPacks().size());
	}

	@Test
	public void yourSharesGoToMembersWhoJoinLater()
	{
		TilePackInfo pack = new TilePackInfo(10001, "Mine", TILES, null, true, false);
		module.share(pack);
		module.onGameTick(null);
		ArgumentCaptor<PartyMemberMessage> sent = ArgumentCaptor.forClass(PartyMemberMessage.class);
		verify(party, atLeastOnce()).send(sent.capture());
		int before = sent.getAllValues().size();

		module.onPartybaseUserSync(new PartybaseUserSync(OTHER));
		module.onGameTick(null);
		verify(party, atLeastOnce()).send(sent.capture());
		assertTrue("sent again for the newcomer", sent.getAllValues().size() > before);
	}

	@Test
	public void yourListStartsWithThePacksTurnedOnAndIsSaved()
	{
		when(source.packs()).thenReturn(Arrays.asList(
			new TilePackInfo(1, "Abyssal Sire", TILES, null, true, true),
			new TilePackInfo(3, "Hydra", TILES, null, false, true)));
		assertEquals(Collections.singletonList(1), module.chosenIds());
		verify(config).setConfiguration(PartybaseConfig.STATE_GROUP, "tilePacksChosen", "1");

		module.choose(new TilePackInfo(3, "Hydra", TILES, null, false, true));
		verify(config).setConfiguration(PartybaseConfig.STATE_GROUP, "tilePacksChosen", "1,3");
		module.unchoose(new TilePackInfo(1, "Abyssal Sire", TILES, null, true, true));
		verify(config).setConfiguration(PartybaseConfig.STATE_GROUP, "tilePacksChosen", "3");
		assertEquals(Collections.singletonList(3), module.chosenIds());
	}

	@Test
	public void aSavedListIsReadBack() throws Exception
	{
		when(config.getConfiguration(PartybaseConfig.STATE_GROUP, "tilePacksChosen")).thenReturn("47,x,53");
		assertEquals("damaged entries are skipped", Arrays.asList(47, 53), module.chosenIds());
		verify(source, never()).packs();
	}

	private void receive(long from, String shareId, String name)
	{
		PartybaseTilePack m = new PartybaseTilePack();
		m.setMemberId(from);
		m.shareId = shareId;
		m.name = name;
		m.parts = 1;
		m.tiles = TILES;
		module.onPartybaseTilePack(m);
	}

	private static PartybaseTilePackRemove remove(long from, long owner, String shareId, boolean all)
	{
		PartybaseTilePackRemove m = new PartybaseTilePackRemove();
		m.setMemberId(from);
		m.owner = owner;
		m.shareId = shareId;
		m.all = all;
		return m;
	}

	private void set(String name, Object value) throws Exception
	{
		Field f = TileModule.class.getDeclaredField(name);
		f.setAccessible(true);
		f.set(module, value);
	}
}
