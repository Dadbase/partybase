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

import com.dadbase.partybase.PartybaseConfig;
import com.dadbase.partybase.PartybaseModule;
import com.dadbase.partybase.PartybasePlugin;
import com.dadbase.partybase.dps.DpsModule;
import com.dadbase.partybase.party.PartyLink;
import com.dadbase.partybase.party.PartybaseMember;
import com.dadbase.partybase.party.events.PartybasePartyChanged;
import com.dadbase.partybase.party.events.PartybaseUserSync;
import com.google.gson.Gson;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.Consumer;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.Player;
import net.runelite.api.events.GameTick;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ClientShutdown;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.ServerNpcLoot;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStack;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.plugins.loottracker.LootReceived;
import net.runelite.client.plugins.loottracker.LootTrackerPlugin;
import net.runelite.client.util.Text;

/**
 * The Loot tab: the party's drops of this session, what they are worth, and who owes whom. Each client only sees its
 * own player's loot, so it shares those drops; the leader's settings decide what is split. Everything here runs on the
 * client thread; the panel gets copies.
 */
@Slf4j
@Singleton
public class LootModule implements PartybaseModule
{
	/** Drops worth less than this (and not split) only count in the totals. */
	static final long LIST_MIN = 100_000;
	/** Drops per message: well under a party message's size limit. */
	private static final int DROPS_PER_MESSAGE = 30;
	private static final int PAYMENTS_PER_MESSAGE = 100;
	private static final int MESSAGES_PER_TICK = 2;
	/** By then it is known who leads the party you joined. */
	private static final int ANNOUNCE_TICKS = 5;
	private static final long SAVE_EVERY_MS = 10_000;

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private PartybaseConfig config;

	@Inject
	private PartyLink partyLink;

	@Inject
	private DpsModule dps;

	@Inject
	private ItemManager itemManager;

	@Inject
	private PluginManager pluginManager;

	@Inject
	private ScheduledExecutorService executor;

	@Inject
	private Gson gson;

	private LootStore store;
	private LootBook book = new LootBook();
	/** The saved sessions are in; until then nothing is counted or saved. */
	private boolean loaded;
	private boolean dirty;
	private long lastSaveMs;
	private final Deque<PartybaseLootMessage> outbox = new ArrayDeque<>();
	/** The leader's rules; null before they are heard. */
	private Long leaderSplitMin;
	private boolean leaderAfterTax;
	private boolean wasLeader;
	/** Ticks until you send your drops to a party you joined; 0 when done. */
	private int announceIn;
	/** Your character's name, also after you log out. */
	private String you = "You";
	private LootPanel panel;
	private volatile boolean panelShown;

	@Override
	public void startUp(PartybasePlugin plugin) throws IOException
	{
		store = new LootStore(gson, plugin.getDataDirectory());
		book = new LootBook();
		loaded = false;
		dirty = false;
		partyLink.registerMessage(PartybaseLootMessage.class);
		panel = new LootPanel(this, itemManager);
		LootStore from = store;
		executor.execute(() ->
		{
			List<LootSession> saved;
			try
			{
				saved = from.load();
			}
			catch (IOException e)
			{
				// not loaded: saving now would write over it
				log.warn("Could not load the party loot", e);
				return;
			}
			clientThread.invokeLater(() ->
			{
				if (store == from)
				{
					book.sessions.addAll(saved);
					loaded = true;
					joinedParty();
				}
			});
		});
	}

	@Override
	public void shutDown()
	{
		partyLink.unregisterMessage(PartybaseLootMessage.class);
		panel = null;
		clientThread.invoke(() ->
		{
			save();
			store = null;
			loaded = false;
			outbox.clear();
			leaderSplitMin = null;
			wasLeader = false;
		});
	}

	/** The Loot tab; null while stopped. Swing thread. */
	public JComponent getPanel()
	{
		return panel;
	}

	/** Tells the Loot tab whether it is on screen, so it is only rebuilt while visible. Swing thread. */
	public void setPanelVisible(boolean visible)
	{
		panelShown = visible;
		if (visible)
		{
			refresh();
		}
	}

	// ---- your loot ----

	/** Drops, chests and raid rewards, from RuneLite's Loot Tracker. */
	@Subscribe
	public void onLootReceived(LootReceived e)
	{
		loot(e.getName(), e.getItems());
	}

	/** Monster drops straight from the game, for when the Loot Tracker plugin is off. */
	@Subscribe
	public void onServerNpcLoot(ServerNpcLoot e)
	{
		if (!lootTrackerOn())
		{
			loot(e.getComposition().getName(), e.getItems());
		}
	}

	private boolean lootTrackerOn()
	{
		for (Plugin p : pluginManager.getPlugins())
		{
			if (p instanceof LootTrackerPlugin)
			{
				return pluginManager.isPluginActive(p);
			}
		}
		return false;
	}

	private void loot(String from, Collection<ItemStack> items)
	{
		LootSession session = book.current();
		if (!loaded || session == null || !config.lootTracker() || !partyLink.isInParty() || items == null)
		{
			return;
		}
		updateName();
		// the same item can come in several stacks
		Map<Integer, Integer> stacks = new LinkedHashMap<>();
		for (ItemStack item : items)
		{
			stacks.merge(itemManager.canonicalize(item.getId()), item.getQuantity(), Integer::sum);
		}
		boolean afterTax = leaderSplitMin == null || dps.youLead() ? config.lootAfterTax() : leaderAfterTax;
		long splitMin = leaderSplitMin == null || dps.youLead() ? config.lootSplitMin() : leaderSplitMin;
		String source = clean(from);
		List<LootDrop> added = new ArrayList<>();
		long small = 0;
		for (Map.Entry<Integer, Integer> stack : stacks.entrySet())
		{
			int id = stack.getKey();
			int quantity = stack.getValue();
			long each = itemManager.getItemPrice(id);
			boolean money = id == ItemID.COINS || id == ItemID.PLATINUM;
			long value = afterTax && !money ? Gp.afterTax(each, quantity) : each * quantity;
			if (value <= 0)
			{
				continue;
			}
			List<String> sharers = membersNow();
			boolean split = value >= splitMin && sharers.size() > 1;
			LootDrop d = new LootDrop();
			d.id = UUID.randomUUID().toString();
			d.owner = you;
			d.itemId = id;
			d.itemName = itemManager.getItemComposition(id).getMembersName();
			d.quantity = quantity;
			d.source = source;
			d.atMs = System.currentTimeMillis();
			d.value = Math.min(Gp.MAX, value);
			d.split = split;
			d.sharers = sharers;
			if ((split || value >= LIST_MIN) && session.put(d))
			{
				added.add(d);
			}
			else
			{
				small += value;
			}
		}
		if (small > 0)
		{
			session.putSmall(you, session.small.getOrDefault(you, 0L) + small);
		}
		if (!added.isEmpty() || small > 0)
		{
			session.lastMs = System.currentTimeMillis();
			sendDrops(added, Collections.singletonMap(you, session.small.getOrDefault(you, 0L)));
			changed();
		}
	}

	/** Everyone in the party who is logged in, you included, in name order. */
	private List<String> membersNow()
	{
		TreeSet<String> names = new TreeSet<>();
		names.add(you);
		for (PartybaseMember m : partyLink.getMembers())
		{
			String name = clean(m.getDisplayName());
			if (m.isLoggedIn() && name != null)
			{
				names.add(name);
			}
		}
		return new ArrayList<>(names);
	}

	private void updateName()
	{
		Player me = client.getLocalPlayer();
		String name = me == null ? null : clean(me.getName());
		if (name != null)
		{
			you = name;
		}
	}

	private static String clean(String name)
	{
		String n = name == null ? "" : Text.toJagexName(Text.removeTags(name));
		return n.isEmpty() ? null : n;
	}

	// ---- the party ----

	@Subscribe
	public void onPartybasePartyChanged(PartybasePartyChanged e)
	{
		clientThread.invokeLater(() ->
		{
			outbox.clear();
			leaderSplitMin = null;
			wasLeader = false;
			// after leaving, the session stays on screen to settle up
			joinedParty();
		});
	}

	private void joinedParty()
	{
		if (loaded && partyLink.isInParty())
		{
			book.joined(partyLink.getPartyId(), System.currentTimeMillis());
			announceIn = ANNOUNCE_TICKS;
		}
		refresh();
	}

	/** Someone joined and asks for everyone's state. */
	@Subscribe
	public void onPartybaseUserSync(PartybaseUserSync e)
	{
		clientThread.invokeLater(this::sendYours);
	}

	@Subscribe
	public void onPartybaseLootMessage(PartybaseLootMessage m)
	{
		clientThread.invokeLater(() -> receive(m));
	}

	private void receive(PartybaseLootMessage m)
	{
		PartybaseMember local = partyLink.getLocalMember();
		if (!loaded || !partyLink.isInParty() || (local != null && local.getMemberId() == m.getMemberId()))
		{
			return;
		}
		PartybaseMember member = partyLink.getMemberById(m.getMemberId());
		String known = member == null ? null : clean(member.getDisplayName());
		String sender = known != null ? known : clean(m.name);
		if (sender == null)
		{
			return;
		}
		boolean fromLeader = m.getMemberId() == dps.leaderId();
		if (fromLeader && m.splitMin != null)
		{
			leaderSplitMin = m.splitMin;
			leaderAfterTax = m.afterTax;
		}
		LootBook.Result result = book.receive(m, sender, fromLeader, System.currentTimeMillis());
		if (result == LootBook.Result.JOINED_SESSION)
		{
			sendYours();
		}
		if (result != LootBook.Result.NOTHING)
		{
			changed();
		}
	}

	/** Sends the drops and payments you speak for; the leader speaks for everyone's. */
	private void sendYours()
	{
		LootSession s = book.current();
		if (!loaded || s == null || !partyLink.isInParty())
		{
			return;
		}
		updateName();
		boolean lead = dps.youLead();
		if (lead)
		{
			book.nameSession();
			sendRules();
		}
		List<LootDrop> drops = new ArrayList<>(s.drops.values());
		drops.removeIf(d -> !lead && !d.owner.equals(you));
		Map<String, Long> small = new HashMap<>(s.small);
		if (!lead)
		{
			small.keySet().retainAll(Collections.singleton(you));
		}
		if (!drops.isEmpty() || !small.isEmpty())
		{
			sendDrops(drops, small);
		}
		List<LootPayment> payments = new ArrayList<>(s.payments.values());
		payments.removeIf(p -> !lead && !p.from.equals(you) && !p.to.equals(you));
		for (int i = 0; i < payments.size(); i += PAYMENTS_PER_MESSAGE)
		{
			PartybaseLootMessage m = message();
			m.payments = copyPayments(payments.subList(i, Math.min(payments.size(), i + PAYMENTS_PER_MESSAGE)));
			outbox.add(m);
		}
	}

	private void sendDrops(List<LootDrop> drops, Map<String, Long> small)
	{
		for (int i = 0; i == 0 || i < drops.size(); i += DROPS_PER_MESSAGE)
		{
			PartybaseLootMessage m = message();
			m.drops = new ArrayList<>();
			drops.subList(i, Math.min(drops.size(), i + DROPS_PER_MESSAGE)).forEach(d -> m.drops.add(d.copy()));
			m.small = i == 0 ? small : null;
			outbox.add(m);
		}
	}

	private static List<LootPayment> copyPayments(List<LootPayment> payments)
	{
		List<LootPayment> out = new ArrayList<>();
		payments.forEach(p -> out.add(p.copy()));
		return out;
	}

	private void sendRules()
	{
		PartybaseLootMessage m = message();
		m.splitMin = (long) config.lootSplitMin();
		m.afterTax = config.lootAfterTax();
		outbox.add(m);
	}

	private PartybaseLootMessage message()
	{
		PartybaseLootMessage m = new PartybaseLootMessage();
		m.session = book.current().id;
		m.name = you;
		return m;
	}

	@Subscribe
	public void onGameTick(GameTick e)
	{
		updateName();
		if (!loaded || !partyLink.isInParty())
		{
			outbox.clear();
		}
		else
		{
			boolean lead = dps.youLead();
			boolean announce = announceIn > 0 && --announceIn == 0;
			if (announce || (lead && !wasLeader && announceIn == 0))
			{
				// you joined, or you are the new leader: everyone needs the session and your rules
				sendYours();
				refresh();
			}
			wasLeader = lead && announceIn == 0;
			for (int i = 0; i < MESSAGES_PER_TICK && !outbox.isEmpty(); i++)
			{
				partyLink.send(outbox.poll());
			}
		}
		if (dirty && System.currentTimeMillis() - lastSaveMs >= SAVE_EVERY_MS)
		{
			save();
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged e)
	{
		if (PartybaseConfig.GROUP.equals(e.getGroup()) && e.getKey().startsWith("loot"))
		{
			clientThread.invokeLater(() ->
			{
				if (loaded && book.current() != null && partyLink.isInParty() && dps.youLead())
				{
					sendRules();
				}
				refresh();
			});
		}
	}

	// ---- saving ----

	private void changed()
	{
		dirty = true;
		refresh();
	}

	private Future<?> save()
	{
		if (!loaded || !dirty)
		{
			return null;
		}
		dirty = false;
		lastSaveMs = System.currentTimeMillis();
		List<LootSession> copy = new ArrayList<>();
		book.sessions.forEach(s -> copy.add(s.copy()));
		LootStore to = store;
		return executor.submit(() ->
		{
			try
			{
				to.save(copy);
			}
			catch (IOException e)
			{
				log.warn("Could not save the party loot", e);
			}
		});
	}

	@Subscribe
	public void onClientShutdown(ClientShutdown e)
	{
		// not on the client thread, but the game loop has stopped by now
		Future<?> write = save();
		if (write != null)
		{
			e.waitFor(write);
		}
	}

	// ---- the panel (called on the Swing thread) ----

	/** Builds the panel data on the client thread and hands it to Swing. */
	void refresh()
	{
		clientThread.invokeLater(() ->
		{
			LootPanel p = panel;
			if (p == null || !panelShown)
			{
				return;
			}
			LootPanel.Data d = new LootPanel.Data();
			book.sessions.forEach(s -> d.sessions.add(s.copy()));
			d.you = you;
			d.inParty = partyLink.isInParty();
			d.youLead = d.inParty && dps.youLead();
			d.on = config.lootTracker();
			d.members = d.inParty ? membersNow() : new ArrayList<>();
			d.splitMin = leaderSplitMin == null || d.youLead ? config.lootSplitMin() : leaderSplitMin;
			SwingUtilities.invokeLater(() -> p.update(d));
		});
	}

	/** The leader starts an empty session for everyone; in no party, only for you. */
	void newSession()
	{
		clientThread.invokeLater(() ->
		{
			LootSession s = book.current();
			if (!loaded || s == null || (partyLink.isInParty() && !dps.youLead()))
			{
				return;
			}
			outbox.clear();
			book.start(s.partyId, UUID.randomUUID().toString(), System.currentTimeMillis());
			if (partyLink.isInParty())
			{
				sendRules();
			}
			changed();
		});
	}

	/** Changes a drop, for the party too when it is in the current session. */
	void change(long sessionStartMs, String dropId, Consumer<LootDrop> change)
	{
		clientThread.invokeLater(() ->
		{
			LootSession s = session(sessionStartMs);
			LootDrop old = s == null ? null : s.drops.get(dropId);
			if (old == null || !mayChange(s, old.owner))
			{
				return;
			}
			LootDrop d = old.copy();
			change.accept(d);
			d.revision++;
			s.put(d);
			if (isShared(s))
			{
				sendDrops(Collections.singletonList(d), null);
			}
			changed();
		});
	}

	void paid(long sessionStartMs, LootSession.Debt debt)
	{
		LootPayment p = new LootPayment();
		p.id = UUID.randomUUID().toString();
		p.from = debt.from;
		p.to = debt.to;
		p.amount = debt.amount;
		put(sessionStartMs, p);
	}

	void undoPaid(long sessionStartMs, LootPayment payment)
	{
		LootPayment p = payment.copy();
		p.undone = true;
		put(sessionStartMs, p);
	}

	private void put(long sessionStartMs, LootPayment p)
	{
		clientThread.invokeLater(() ->
		{
			LootSession s = session(sessionStartMs);
			if (s == null || !(mayChange(s, p.from) || mayChange(s, p.to)) || !s.put(p))
			{
				return;
			}
			if (isShared(s))
			{
				PartybaseLootMessage m = message();
				m.payments = Collections.singletonList(p.copy());
				outbox.add(m);
			}
			changed();
		});
	}

	private LootSession session(long startMs)
	{
		return book.sessions.stream().filter(s -> s.startMs == startMs).findFirst().orElse(null);
	}

	/** The party's running session; the ones before it are only yours to keep. */
	private boolean isShared(LootSession s)
	{
		return s == book.current() && partyLink.isInParty();
	}

	private boolean mayChange(LootSession s, String owner)
	{
		return !isShared(s) || dps.youLead() || owner.equals(you);
	}
}
