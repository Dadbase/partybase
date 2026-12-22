# Partybase

An all-in-one RuneLite party plugin. It combines these Plugin Hub plugins into one sidebar and one set of settings:

- [Party Panel](https://github.com/TheStonedTurtle/party-panel) by TheStonedTurtle: party member info.
- [GoldenDPS](https://github.com/tjeerocka/goldendps) by tjeerocka: damage, DPS and healing meter.
- [Better Party Defence](https://github.com/Falsary/better-party-defence) by Heisty: boss defence tracking.
- [Visual Metronome](https://github.com/vincent0955/Visual-metronome) by vincent0955: a tick metronome, here synced to the party leader.
- [Better Pings](https://github.com/oshaunbeck/better-pings-extension) by ocean: League of Legends style ping wheel.
- [Instance Party Pings](https://github.com/willzero123/instance-party-pings) by willzero123: pings that line up across separate copies of an instance.
- [Party Potion Tracker](https://github.com/DTKBRS/PartyPotionTracker) by DTKBRS: raid potions on the ground, coloured by who dropped them.
- [VengeGuard](https://github.com/SirTowliee/VengeGuard) by SirTowliee: hides Cast Vengeance Other where it would be wasted.
- [Team Kindling Tracker](https://github.com/brodloy/team-kindling-tracker) by Zootum: Chambers of Xeric Ice Demon kindling counts.
- [Who's Gonna Poop](https://github.com/ElOsoGroso/WhosGonnaPoop) by ElOsoGroso: whose turn it is at Kephri in Tombs of Amascut.

It also shares tile packs from [Tile Packs](https://github.com/TrevorMDev/tile-packs) by TrevorMDev.

On top of those, Partybase adds a party timer, a party leader, and leader-marked targets.

Everyone in the party needs Partybase. It uses its own party message types, so it does not exchange data with people running the original plugins.

## Plugins it replaces

Turn these off when you run Partybase. Partybase has their features built in, so running both gives you two of everything (two DPS meters, two defence labels, two metronomes, two ping wheels):

| Plugin | Replaced by |
| --- | --- |
| Party Panel (Plugin Hub) | Party info tab |
| GoldenDPS (Plugin Hub) | DPS meter and DPS tab |
| Better Party Defence (Plugin Hub) | Defence tracker |
| Visual Metronome (Plugin Hub) | Metronome tab |
| Better Pings (Plugin Hub) | Pings |
| Instance Party Pings (Plugin Hub) | Pings: Ping across instances |
| Party Potion Tracker (Plugin Hub) | Party potions |
| VengeGuard (Plugin Hub) | Vengeance |
| Team Kindling Tracker (Plugin Hub) | CoX: Ice Demon kindling |
| Who's Gonna Poop (Plugin Hub) | ToA: Kephri poopers |
| DPS Counter (built into RuneLite) | DPS meter, which uses DPS Counter's boss list |

These overlap in part. Keep them if you use the parts Partybase doesn't cover:

| Plugin | What Partybase covers | Why you might keep it |
| --- | --- | --- |
| Special Attack Counter (built into RuneLite) | The defence tracker shares specs itself | Partybase reads specs from members who still run it, so mixed parties work either way |
| Model Popout (Plugin Hub) | The Targets tab draws the focused target's 3D model | Popping out models of anything else |
| Monster Stats (Plugin Hub) | Each Targets card lists the monster's stats | Stats for monsters you aren't fighting |

Keep these; Partybase works with them rather than replacing them:

- **Tile Packs:** Partybase reads your packs from it to share them, and **Save** writes packs into it. Party members who only receive packs don't need it.
- **RuneLite's Party plugin:** Partybase uses RuneLite's party connection unless you set a custom server, and the optional vanilla fallback ping is RuneLite's own.
- **Ground Markers and NPC Indicators:** your own markers. Partybase's party tiles and marked targets are shared ones set by the leader.

## Sidebar

The top of the sidebar shows **Party active 1:02:03** and the current leader. The timer counts from when the longest-standing current member joined the party. Below that are the tabs: Overview and Party info, DPS and Targets, Tiles and Metronome, and Loot across the bottom. The sidebar opens on Overview.

### Themes

**Sidebar theme**, at the top of the settings, changes the sidebar's colours and the shape of its tabs, cards and buttons. It applies straight away and only changes Partybase's own sidebar, not the game screen, the overlays or other plugins' panels. It is only for you; nothing is sent to the party.

| Theme | Look |
| --- | --- |
| RuneLite (default) | RuneLite's grays with gold headings, and tabs with a line under them |
| Old School | The game's brown stone interface: raised stone tabs and buttons, orange headings, the open tab in red |
| Midnight | Dark blue with rounded cards, and the open tab as a blue pill |
| Theatre of Blood | Dark crimson with a red stripe along cards and the open tab |
| Chambers of Xeric | Dark green with a green stripe along cards and the open tab |
| Tombs of Amascut | Sandstone tabs and buttons with turquoise headings |

![The Overview tab in each theme](images/themes.png)

Player bar colours, target icons and warnings such as a paused clock keep their colours in every theme.

### Overview

Only what matters mid-fight: the DPS meter (the same one as the overlay) and the defence of the boss the defence tracker follows now, with the lowest it can go and, when it is lowered, its magic level. The other tabs hold the details.

### Party info

Each party member's banner shows HP, prayer, run energy, special attack, world and spellbook. Click a banner to expand it into inventory, equipment, skills and prayers. Your own banner is listed first and stays collapsed.

The party controls are at the top of this tab: start or leave a party, join one by passphrase, rejoin your previous party, and copy the passphrase.

### DPS

- **Meter:** the same bar meter as the game-screen overlay, at sidebar width. It shows the overall meter and the boss meter.
- **Marked targets:** the list of marked monsters with their icons (see below).
- **Target DPS:** the last 20 damage meters, one per monster the party hit, split by phase. A monster that changes form gets a meter per form, numbered in the order you fought them: "Verzik Vitur P1", "P2", "P3". Each line shows the phase's time (or "dead") and the party's DPS on it; click it to open each player's damage, DPS and share. Meters of the running fight start open. Marked monsters show their icon. The list carries on across fights, newest first, and is kept with the saved fights, so it survives a restart.
- **Fight controls:** a fight picker (live fight, session total or a saved fight), Boss only, End fight, New session and Clear.
- **Fight details:** kills per hour, boss times in raids, per-player details (accuracy, biggest hit, healing by source, overhealing, damage taken, breakdown per weapon, spec and spell) and damage per target.
- **Deaths:** who died in the fight, when, and what hit them last (see [Deaths and wipes](#deaths-and-wipes)).
- **Monster stats:** every monster, raid and Barrows run you killed, with personal bests and stats over all kills.

## DPS meter

- **Each client counts its own hits.** The game only marks your own hitsplats. Each client counts its own damage and healing and sends them to the party once per game tick. Players without Partybase are estimated from their attack animations and marked with `~`.
- **Overlay:** on the game screen, right-click the meter to switch between damage, DPS, healing and damage taken. The same menu toggles boss only, switches between fight and session, and resets the session.
- **Overall meter and boss meter:** the boss meter shows only damage on the boss, over the boss time. While the boss lives it shows your personal best pace. Turn off **Overall meter** to show only the boss meter, on screen and in the sidebar.
- **Phases:** a phase is one NPC id. Bosses that change form keep their NPC but get a new id per phase (Verzik, Alchemical Hydra, The Nightmare), so each gets its own meter. Bosses that switch style by id (Nylocas Vasilias, Zulrah) get a meter per style instead, with repeat visits added together. Phase DPS runs from its first hit to its death, or to its last hit when it changed form.
- **Fight timing:** fights use active time, so the clock pauses after 10 seconds without hits. A fight ends when the boss dies or after 5 minutes without hits. Raids and Barrows runs are timed as a whole, and every boss inside them also gets its own fight.
- **Personal bests:** fastest time and best DPS per boss, raid and Barrows run, kept separately for solo and party kills.
- **No chat reports:** Partybase never writes DPS results to party chat; everyone already sees the meter.
- **Party sync:** members only count while you are in the same instance or fighting the same boss (setting: Others only when together).

### Deaths and wipes

The DPS tab lists the deaths of the fight you're looking at, under its numbers. They are saved with the fight.

- **Each death:** the player, the time on the fight's clock, and the last hit they took with what dealt it. Click a death to see the hits before it, up to five in all.
- **What hit them:** the game shows damage but not who dealt it, so each client works it out for its own player from the attacks aimed at them. A `~` means it is a guess, for example when two monsters attacked at once or when the damage came from the floor. Poison, venom, burn and bleed are always known.
- **Wipes:** a death after which everyone in the fight is dead is marked as a wipe. A player counts as back once they hit something again. A solo death is not a wipe.
- **Raids:** a death shows in the raid's fight and in the fight of the boss it happened at. The session total shows deaths per player and the number of wipes.
- **Players without Partybase** are listed when you see them die, without their last hit. This needs **Show other players**.
- **Not counted:** a death more than five seconds after the fight ended, or outside a fight.

### Tiles

Three parts, top to bottom:

- **This party:** everything tied to the current party session, cleared when you leave or switch parties.
  - **Party tiles:** the tiles the leader marked. Untick to hide them, **Save** adds them to Tile Packs as one custom pack, and the leader can **Clear** them for everyone.
  - **Shared packs:** tile packs members shared. Tick one to draw it and **Save** to add it to Tile Packs. **Unshare** takes a pack off the party for everyone; you can unshare your own packs, and the leader can unshare anyone's. Packs you can't unshare get **x** instead, which only hides them for you. The leader also gets **Clear shared packs** to take every shared pack off the party.
- **My tile packs:** your own short list of packs, not all of Tile Packs. **Share** sends one to the party and **Share all** sends the whole list. **-** takes a pack off your list (it stays in Tile Packs). The first time, the list starts with the packs you have turned on in Tile Packs, and it's saved after that.
- **Look up tile packs:** type part of a name (for example "hydra") to search every pack in Tile Packs, and press **+** to add it to your list.

### Metronome

- **Show metronome** and **Sync with party leader**, the same switches as in the settings.
- **Ticks per cycle:** buttons 1 to 10; the current one is outlined in gold. Picking one changes the metronome straight away.
- **Status:** "Following the leader's metronome" while the leader's sync is arriving (the buttons are greyed out, because the leader's tick count wins), or "You lead: the party follows your metronome". When you lead, the number you pick goes to the whole party.

### Targets

The party's targets, each as a card, with the focused one's 3D model at the top.

- **Which targets:** marked monsters (newest first), the monster the leader is attacking, then the other monsters of the current fight (bosses first, then the most recently hit), up to 12. Fights with several bosses at once, like the Dagannoth Kings, get a card per boss.
- **Which one is focused:** the tab opens on whichever is newer, the latest mark or the leader's current target, and moves when either changes. Click a card to focus it and open it; click the focused card to fold it.
- **Removing a card:** **x** on a card takes it off the tab. If it is marked and you lead (or play solo), it is also unmarked for the party. A removed card comes back when the monster is marked or hit again, so a monster you are still attacking stays.
- **3D model:** the focused monster, drawn in the sidebar with Model Popout's renderer. While it is on screen the model is live and animated; otherwise it is built still from the monster's game definition. Drag to turn it, scroll to zoom. It only draws while the tab is open, at up to 20 frames a second, and only when the pose has changed; a still model is drawn once.
- **Folding sections:** click a section heading (DPS, Defence, Stats) to hide or show it on every card. Stats starts hidden.
- **Each card shows:**
  - **DPS:** the monster's meters in the current (or last) fight, one per phase, with each player's damage, DPS and share.
  - **Defence:** its defence now and at full, and the lowest it can go, from the defence tracker. For bosses the tracker follows, "now" counts the specs that landed; for other monsters it is their Defence level from the monster data, with no floor. Then two spec plans to take it to that floor, using only the spec weapons party members carry and their spec energy: **Best plan** (one spec at a time, the biggest drain next, so the fewest specs) and **Everyone specs at once** (every member specs together each round, with the number of rounds). Plans assume every spec hits, and end with the BGS damage still needed. **Who has what** lists which members carry each spec weapon.
  - **Stats:** every stat in the monster data: hitpoints, levels, attack speed and styles, max hits, weakness and all defence bonuses.

### Loot

The party's drops this session, what they are worth, and who owes whom. See [Loot and splits](#loot-and-splits).

- **Session picker:** the current session, or one of the ones before it.
- **Who owes whom:** the fewest payments that settle every split drop. **mark paid** takes a payment off the list, **undo** puts it back.
- **Loot:** what each member got, small drops included, the total, and how much of it is split.
- **Drops:** newest first, with each one's owner, value and share. Click a drop to see where it came from, split it or not, set what it sold for, and tick who shares it.
- **Copy split** copies the split drops and payments as text. **New session** starts an empty one.

## Loot and splits

- **What counts:** your drops, chests and raid rewards while you are in a party. The game only shows each player their own loot, so members without Partybase don't show. Monster drops always count; raid, Barrows and other chests need RuneLite's **Loot Tracker** plugin, which is on by default.
- **Which drops are split:** those worth at least **Split drops from** (1m by default). Smaller ones belong to whoever got them. Drops under 100,000 are not listed, only added to that member's total.
- **Who shares a drop:** everyone who was in the party and logged in when it dropped, including members without Partybase. Someone who joins later gets no part of earlier drops, and someone who leaves keeps their part. Change it per drop with the tick boxes.
- **Value:** the Grand Exchange price when it dropped, less the 2% tax (at most 5m each; turn it off with **Take off tax**). **Set value** changes it to what it really sold for. Untradeable items have no price and are left out.
- **Who can change a drop:** its owner and the party leader. A payment can be marked by either side of it, or the leader. Everyone sees the change.
- **The leader's settings count** for the whole party: **Split drops from** and **Take off tax**. A change applies to new drops.
- **Sessions:** joining a different party starts a new session, and the leader can start one for everyone. Going back to the same party within 12 hours goes on with its session. The last 20 sessions are kept after you leave or restart; changes to an older one only change your own copy.
- **Members who join or reconnect** get the whole session from the leader.

Partybase only keeps the books. It never trades or moves coins.

## Defence plans

- **Weapons counted:** Elder maul (35% of current defence), Dragon warhammer (30%), Accursed sceptre (down to 15% below base, once, and the magic level too), Tonalztics of Ralos (an eighth of the magic level per glaive, both glaives landing), Emberlight and Arclight/Darklight (5% of base, more on demons) and the Bandos godsword (its damage). They are the defence tracker's own drain rules. Every one costs half the spec bar.
- **Gear and energy:** read from the party's inventories, worn items and spec energy, the same data as Party info; solo, from your own.
- **Floors:** bosses that can't be drained below a level (Nex 250, for example) stop there. Floors, demon bonuses and raid scaling come from the defence tracker, so they apply to the bosses it supports.

## Tile pack sharing

- **Where packs come from:** Partybase reads the Tile Packs plugin's own data. Built-in packs come from the installed plugin, so they match your Tile Packs version. Edited and custom packs, and which packs are turned on, come from its settings. Without Tile Packs installed, only packs saved in its settings can be found.
- **Who can share:** anyone in the party. Who can unshare: the member who shared a pack, or the leader. The leader can clear every shared pack at once.
- **What shows:** Partybase draws shared packs itself, so receivers don't need Tile Packs. Packs from the leader show straight away; packs from other members wait until you tick them. Your own shared packs are listed but start hidden, because Tile Packs already draws them.
- **Tied to the party session:** shared packs stay while the party lasts. Members who join later get every pack that's still shared, because each sharer sends theirs again when someone joins. Everything is cleared when you leave or switch parties.
- **Keeping one:** **Save** adds a pack to Tile Packs as a custom pack. Tile Packs reads its settings when it starts, so it appears there after Tile Packs or the client restarts.
- **Sending:** big packs are split into 12,000-character parts and sent two parts per game tick, so sharing many packs doesn't flood the party server. Sharing a pack again replaces the earlier copy.

## Party tiles

The leader can mark and label tiles for the whole party, like RuneLite's Ground Markers.

- **Marking:** shift right-click a tile and choose **Mark party tile**. Clicking it marks the tile yellow; its submenu picks one of eight colours.
- **Changing:** shift right-click a marked tile for **Unmark party tile**, **Label party tile** (type the label in the chatbox, up to 40 characters) and **Party tile colour**.
- **Who sees them:** every party member running Partybase, drawn with the shared packs. Members who join later get every party tile from the leader. Only the leader's changes are used; solo players can mark tiles for themselves.
- **Instances:** tiles are stored in instance template coordinates, as Ground Markers does, so they line up for everyone in the same raid or boss instance.
- **How long they last:** until you leave or switch parties. When the leader changes, the tiles stay and the new leader can change them. **Save** in the Tiles tab keeps them as a Tile Packs pack.
- **Limits:** up to 500 party tiles. They're sent 150 per message.

## Metronome

The Visual Metronome plugin is built in: a box, tile, number or mouse-following cue every game tick, with up to three cycles, colours and hotkeys. Turn it on in the Metronome tab or with **Metronome > Show metronome** in the settings, and pick the ticks per cycle in the tab. If you use it here, turn off the standalone Visual Metronome plugin.

- **Only in a party:** shows the metronome only while you are in a party (setting: Only in a party).
- **Taking over Visual Metronome:** keep the standalone Visual Metronome plugin for solo play and turn on **Take over Visual Metronome**. While you are in a party, Partybase stops Visual Metronome and shows its own metronome, synced to the leader. When you leave the party, Visual Metronome starts again. Its setting in the plugin list is never changed, so it also comes back if the client closes mid-party. Partybase doesn't warn about the two running together while this is on. Partybase's metronome has its own settings (look, colours, hotkeys), separate from Visual Metronome's.
- **Same look as your Visual Metronome:** press **Copy Visual Metronome settings** in the Metronome tab to copy its look, colours, cycles and hotkeys into this metronome. With **Keep in sync with Visual Metronome** on, it copies them now and every time you change them in Visual Metronome, which can stay turned off. While you follow a leader, tick counts and colour cycles are not copied: the leader's win.
- **Resetting:** the leader resets with Partybase's **Tick Cycle Reset Hotkey**, and followers jump to it at once. A reset done in the standalone Visual Metronome plugin can't be seen, so with Take over off, use Partybase's metronome to lead.
- **Following the leader:** with **Sync with party leader** on (the default), your metronome follows the leader's tick position, tick counts and number of colours. This replaces Visual Metronome's typed-in sync target.
- **The leader's side:** while the leader's metronome runs (turned on, or taking over Visual Metronome in a party; hidden with the show/hide hotkey still counts) and the party has someone else in it, the leader's client sends its metronome when a cycle starts, when its settings change or it is reset, and at least every 10 ticks. Followers count the ticks in between themselves. The leader's own metronome is never changed.
- **Servers:** sync goes through Partybase's party connection, so it works on RuneLite's party server and on a custom server.

## Pings

League of Legends style pings for the party (from Better Pings).

- **Pinging:** hold **Alt** (setting: Ping hotkey) and click a tile to open the ping wheel. The wheel has five slices, clockwise from the top: **Danger** (red warning triangle), **Pray melee** (red), **Pray magic** (blue), **Pray ranged** (green) and **Question** (yellow "?"). Drag onto one and let go. A quick Alt+click without dragging sends the Quick ping: by default the plain **Ping**, League's blue "!", which is not on the wheel. With **Hotkey-only wheel** on, holding Alt alone opens the wheel under the mouse.
- **Mouse button:** set **Ping mouse button** to Middle, Back or Forward to open the wheel by holding that button over a tile, with no hotkey. Release on an option to send it, or click quickly for the quick ping. Middle stops rotating the camera while this is on; the side buttons do nothing else in game.
- **What everyone sees:** as in League, a ring closes in on the tile and sends one ripple out, and the icon drops onto the tile with a small bounce. The tile is only lightly tinted, and pings last 3 seconds (setting: Ping duration). There is also a minimap blip, a chat line (not for the plain Ping) and a sound. Each can be turned off under Pings: Alerts.
- **Sounds:** short chimes made to sound like League's: a bright rising ding for Ping, a sharp falling pair for Danger, a rising "huh?" for Question, and low, mid and high chimes for the three prayers. They are generated by Partybase, not copied from League. With **Custom ping sounds** on, Partybase makes the folder `.runelite/plugin-data/partybase/sounds` and plays `ping.wav`, `danger.wav`, `question.wav`, `pray_melee.wav`, `pray_magic.wav` or `pray_ranged.wav` from it when the file is there (WAV, up to 2 MB). Partybase ships no sound files; you bring your own.
- **RuneLite's own pings:** with **Replace RuneLite's pings** (on by default), Partybase turns off the pings of RuneLite's Party plugin (the coloured tile flash and its sound) while it runs, and shows any that still arrive as the plain Ping. Turning the setting off, or stopping Partybase, puts RuneLite's setting back.
- **Servers:** pings go through Partybase's party connection, so they work on RuneLite's party server and on a custom server. Question is a Partybase addition; party members on the original Better Pings skip it. The optional "vanilla fallback" also sends RuneLite's own tile ping, on RuneLite's party only.
- **Instances:** a ping marks the exact tile, so it lines up for party members in the same instance. With **Ping across instances** (on by default, from Instance Party Pings) it also lines up in another copy of the same instance, such as two players in their own Colosseum or Inferno: each ping carries its tile in the instance template, and the receiver draws it on that tile in their copy. Members on an older Partybase get the sender's own tile, as before.

## Party potions

From Party Potion Tracker, inside raids only (Chambers of Xeric, Theatre of Blood, Tombs of Amascut, The Fractured Archive).

- **Highlights:** raid potions and supplies on the ground, in their owner's colour: yours, party members' and (off by default) ones nobody claimed. Pick an outline, corner markers or a dot.
- **Owner colours** come from the member's name, so everyone sees the same colour for a member.
- **Pickups:** when someone picks up a potion another member dropped, a chat line says so ("Bob picked up a Prayer potion(3) dropped by Al!"). Turn it off with **Pickup message**.

## Vengeance

From VengeGuard: the **Cast Vengeance Other** right-click option is hidden on ironmen, who can't receive it, and on party members whose Vengeance is already active. Party members' Vengeance comes from Partybase's party data, so this also works on a relay server.

## Chambers of Xeric: Ice Demon kindling

From Team Kindling Tracker. In the Ice Demon room:

- **Count above braziers:** how much kindling the whole party has put in each brazier. Kindling that leaves your inventory counts for the brazier nearest you, unless you just dropped it.
- **Party kindling panel** and **Count above heads** (both off by default): how much kindling each member carries, until the demon thaws.
- Counts start from zero each time you enter the room. Each member sends running totals, so a missed message or someone joining late is corrected by the next one.

## Tombs of Amascut: Kephri poopers

From Who's Gonna Poop: whose turn it is to take Kephri's dung attack.

- **Who:** members take turns in the order of the raid's party orbs, which is the same for everyone, so every client shows the same poopers without party messages. One or two poop at a time (setting: Poopers at a time).
- **Showing it:** the poopers' party orbs turn brown and a **Next poop** panel names them.
- **Next phase:** press **Next phase hotkey** (set it in the settings) to move on to the next members. It only works in Kephri's room. A pooper who dies passes their turn to the next living member.

## Party leader and marked targets

- **Leader:** the member who joined the party first leads. If the leader leaves, the earliest remaining member takes over.
- **Handing over:** the leader can right-click another member's banner in Party info and choose **Make party leader**. This only works for members who run Partybase.
- **Marking:** the leader shift right-clicks a monster and chooses **Mark target**. Clicking it uses the next free icon. Its submenu picks one of eight: Star, Circle, Diamond, Triangle, Moon, Square, Cross or Skull. You can mark several monsters at once. Solo players can mark targets too.
- **What a mark does:** each marked monster gets an outline in its icon colour and the icon above its head. Every member's Partybase treats it as a boss, so the boss meter follows it. When all marked monsters are dead, the fight ends.
- **Per-target meters:** every monster the party hits gets a meter in Target DPS, marked or not; marked ones show their icon there.
- **Changing marks:** shift right-click a marked monster to change its icon or choose **Unmark target**. The DPS tab has a remove button per mark and a Clear all button, and the **x** on a Targets card unmarks it too.
- **When marks go away:** a mark is removed when its monster dies. Its card and DPS meter stay for **Dead marks last** (DPS: party, 5 minutes by default, 0 to remove them at once), then go too. The leader can also remove a mark. Walking out of a monster's range keeps its mark: the outline and icon come back when it is in view again, and it can still be unmarked. If the game reuses that monster's slot for a different monster, the mark is dropped. All marks are cleared when you leave or switch parties. Members who join later receive the current marks from the leader.

## Defence tracker

Partybase estimates the current Defence of supported bosses and NPCs.

- **Specs tracked:** Dragon warhammer, Elder maul, Bandos godsword, Arclight, Darklight, Emberlight, Barrelchest anchor, Bone dagger, Dorgeshuun crossbow, Accursed sceptre, Tonalztics of Ralos, Seercull and Eye of Ayak.
- **Other effects:** Vulnerability (including the Tome of Water bonus), and Shadow Barrage with the Shadow ancient sceptre.
- **Where it shows:**
  - a readout on the NPC (you choose format, font and colours). Move it under **Defence: position**: **Position on NPC** puts it above the HP bar (default), right of the HP bar, at the centre of the NPC or at its feet, and **Horizontal offset** and **Vertical offset** shift it from there in pixels
  - a Defence info box, with spec history on hover
  - a Magic defence readout and info box
  - info boxes for weapon specs, Vulnerability, Shadow Barrage and the Red Keris timer in Tombs of Amascut
- **Sharing:** specs are shared with party members who run Partybase. Specs from members who use RuneLite's built-in Special Attack Counter are read too.
- **Encounter state:** the current state of each encounter is shared, which helps when someone joins late or dies. Separate raid instances are kept apart, and multi-target encounters keep a value per target (for example Olm's claws).
- **Supported bosses:** Chambers of Xeric, Theatre of Blood, Tombs of Amascut, The Fractured Archive, and many other bosses.

## Custom party server

By default Partybase uses RuneLite's party server. You can run your own instead: The separate `partybase-server` repo is a small AWS relay you deploy with CDK. See its README for deploying it and creating keys.

- **Turning it on:** in Partybase settings, open **Party server**. Put the server's `wss://` address in **Server URL**, and your personal key in **Server key**. Leave the key empty if the server needs none.
- **What changes:** all Partybase party traffic goes to that server, including member stats, inventory, gear and prayers. Partybase sends those itself, because RuneLite's party data only travels over RuneLite's server.
- **Joining:** you still join parties by passphrase, with the same Party info controls. Everyone in the party must use the same server.
- **Switching:** changing the URL or key moves you, with your current party passphrase, to the new server straight away.
- **Reconnects:** if the connection drops, Partybase reconnects with growing waits (2 seconds up to a minute). It keeps your member id, so the leader and party timer survive. A refused key is not retried. Partybase says so in the chatbox instead.
- **Security:** only `wss://` addresses are accepted, except `ws://localhost` for testing. The key is stored as a secret setting and sent only to that server.
- **Limits:** the avatar picture in Party info only exists on RuneLite's party. RuneLite's own plugins (such as the Party sidebar and Special Attack Counter) keep using RuneLite's party and don't see relay traffic. Partybase still shares your specs with the relay party itself.

## Settings

All settings are in the Partybase config panel, in these sections:

| Section | What it covers |
| --- | --- |
| Sidebar theme | The look of the sidebar, see [Themes](#themes) |
| Party server | Server URL and key for a custom relay server; empty uses RuneLite's party server |
| Party info | Sidebar icon, party controls, passphrase, expanding members, virtual levels, worlds, the not-in-a-party reminder |
| DPS: party | Sharing, counting others, raid party and own party, how long dead marks last, leave on logout, chat colour |
| DPS: overlay | Show overlay, compact mode, max bars, width, hide when empty, your bar colour, overall meter, boss meter, Max hit column |
| Metronome, Metronome: ... | Show metronome, sync with party leader, only in a party, take over Visual Metronome, keep in sync with Visual Metronome, and Visual Metronome's display, colour, cycle and hotkey settings |
| Pings, Pings: Alerts, Pings: Compatibility | Ping hotkey, hotkey-only wheel, quick ping, duration, sounds and volume, chat lines, minimap blips, alert cooldown, vanilla fallback |
| Loot | Track party loot, the smallest drop that is split, take off tax |
| Party potions | Highlight my, party and unknown potions, highlight style, outline width, pickup message |
| Vengeance | Hide Cast Vengeance Other on ironmen and on members who already have Vengeance |
| CoX: Ice Demon kindling | Track kindling, counts above braziers and heads, party panel, colours and font size |
| ToA: Kephri poopers | Track poopers, 1 or 2 at a time, next phase hotkey, brown orbs, Next poop panel |
| Defence: general to Defence: effect info boxes | Defence tracker display, info boxes, text and icons, colours, magic defence, effect info boxes |

## How party data travels

All party data goes through a party server: RuneLite's, or your own relay server when one is set (see Custom party server). Clients never connect to each other directly. Each message reaches everyone in the party with the same passphrase.

| Message | What it carries |
| --- | --- |
| RuneLite's party data (`PartyData`) | Name, HP, prayer, energy, spec, Vengeance, skills, inventory, equipment, prayers, rune pouch, quiver. Sent by RuneLite on its party, and by Partybase on a relay server |
| `PartybaseBatchedChange` | Stamina, poison, disease, world, spellbook, available and unlocked prayers |
| `PartybaseDpsUpdate` | Your hits, healing and damage taken, once per game tick while fighting, and your last five hits taken when you die |
| `PartybaseDpsPartyMessage` | Join times, leader changes and marks |
| `PartybaseDefence*` | Defence specs, encounter state, Red Keris timer |
| `PartybaseTilePack` | A shared tile pack, in parts |
| `PartybaseTilePackRemove` | Unshare a pack, or (leader) clear every shared pack |
| `PartybasePartyTiles` | The leader's party tiles: set, put, remove or clear |
| `PartybaseLootMessage` | Your drops, small loot total and payments; from the leader, everyone's, the session and the split rules |
| `PartybaseMetronomeSync` | The leader's metronome: on each cycle start, setting change or reset, and every 10 ticks |
| `PartybasePing` | A ping: its type, its tile and, in instances, its instance template tile |
| `PartybasePotionDrop` | A raid potion you dropped: item, tile and owner |
| `PartybasePotionPickup` | A tracked raid potion was picked up, and by whom |
| `PartybaseKindlingBraziers` | Your running kindling total in each Ice Demon brazier |
| `PartybaseKindlingInventory` | How much kindling you carry |
| `SpecialCounterUpdate` | Defence-draining specs, in RuneLite's Special Attack Counter format |
| `PartyChatMessage` | Party chat, passed through on a relay server |
| `UserSync` | Sent after joining, asking everyone to resend their full state |

On a relay server, each message is wrapped as `{"t":"<type>","d":{...}}`. The server forwards it unchanged.

RuneLite parties have no leader role. Each client works out the leader from Partybase's messages, and only accepts marks from that leader. Anyone with the passphrase can join, so share it only with your party.

## Overlapping plugins

When you log in, or turn a plugin on while Partybase runs, Partybase checks for plugins whose feature it already has: Hub Party Panel, GoldenDPS, RuneLite's DPS Counter, Better Party Defence, Party Defence Tracker, Visual Metronome, Better Pings, Instance Party Pings, Party Potion Tracker, VengeGuard, Team Kindling Tracker and Who's Gonna Poop. If one is on, a chat line says so ("Partybase: GoldenDPS is also on. Both add a DPS meter overlay and side panel, so you may see them twice. Turn one off in the plugin list."), once per plugin per session. Turn it off with **Party info > Warn about overlapping plugins**.

## Network use

Partybase makes no web requests. It never calls the OSRS Wiki or any other website: monster stats, NPC data and icons are bundled with the plugin or come from the game itself (3D models from the game cache). Its only connection is the party connection: RuneLite's party server, or your own relay server when one is set.

## Data

Fight history, personal bests and monster stats are stored per account in `.runelite/plugin-data/partybase/`. Loot sessions are in `loot.json` in the same folder.

## Development

Requires JDK 11. On this machine that is `C:\Program Files\Eclipse Adoptium\jdk-11.0.19.7-hotspot`.

```
gradlew run     # RuneLite in developer mode with Partybase loaded
gradlew build   # compile, checkstyle and tests
```

To let friends test without a dev setup, run `tools/make-test-build.ps1 -Version <x.y.z>` (tests, the runnable jar and a zip with `tools/Start Partybase.bat`, which friends double-click, on your Desktop); see [docs/sharing-test-builds.md](docs/sharing-test-builds.md).

`PartyLinkRelayLiveTest` runs two real party clients against a relay server. It is skipped unless `PARTYBASE_SERVER_URL` (and `PARTYBASE_SERVER_KEY` for a server with keys) are set.

- **Logging in:** use the Jagex account button in the client sidebar.
- **VS Code:** `.vscode/settings.json` points the Java extension at JDK 11, because Gradle 8.10 can't run on the bundled Java 25. Start the client from the Gradle sidebar: partybase > Tasks > other > run.
- **Git:** use Windows git (or IntelliJ/VS Code) in this folder. WSL git can't set file permissions on the C: drive.

### Code layout

- `com.dadbase.partybase`: the plugin, its config and the sidebar panel. The `data` and `ui` packages hold the Party info code from Party Panel.
- `ui.theme`: the sidebar themes. Panels take their colours and card borders from `Themes`, whose colours follow the chosen theme; to add a theme, add a line to `Theme`.
- `party`: `PartyLink`, the one party API every feature uses. It is backed by RuneLite's party or a relay server, and posts Partybase party events (`party.events`) in both cases. No other package uses RuneLite's `PartyService`, `WSClient` or party events.
- `dps`: the DPS meter, party leader and marked targets (`DpsModule`), from GoldenDPS.
- `defence`: the defence tracker (`DefenceModule`), from Better Party Defence. It is the only defence tracking: the Targets tab and the spec planner (`DefencePlanner`) read its numbers and drain rules.
- `metronome`: the tick metronome (`MetronomeModule`), from Visual Metronome.
- `pings`: party pings (`PingModule`), from Better Pings.
- `potions`: raid potion owners and pickups (`PotionModule`), from Party Potion Tracker.
- `vengeance`: hiding Cast Vengeance Other (`VengeGuardModule`), from VengeGuard.
- `kindling`: Ice Demon kindling (`KindlingModule`), from Team Kindling Tracker.
- `kephri`: the Kephri pooper rotation (`KephriModule`, `PoopRotation`), from Who's Gonna Poop.
- `targets`: the Targets tab (`TargetsModule`): `MonsterData` (monster stats), `PartyGear` (spec weapons), and the 3D model renderer in `targets.render`, from Model Popout.
- `loot`: the Loot tab (`LootModule`). `LootSession` works out the split, and `LootBook` decides which messages may change it.
- `tiles`: tile pack sharing and party tiles (`TileModule`, `PartyTiles`); `TilePacksSource` reads the Tile Packs plugin's data, and `SharedTilesOverlay` is ported from it.

Each feature is a `PartybaseModule`: a Guice singleton that `PartybasePlugin` starts and registers on the event bus, then stops in reverse order. `PartyLink` starts before the modules and stops after them. All settings live in `PartybaseConfig`. Party messages are named `Partybase*`.

### Code conventions

- Allman braces, tab indents, one extra tab for continuation lines. Checkstyle (`config/checkstyle/checkstyle.xml`) runs on every build.
- No unused imports. Static imports come first, then the rest in alphabetical order.
- LF line endings (see `.gitattributes`).
- Every source file starts with the BSD 2-Clause header naming its original author.
- Run `tools/format.sh` (needs `astyle`) before committing to apply the formatting and import rules. Running it twice changes nothing.
- Update this README with every feature change.

## Plugin Hub

Because Partybase can connect to a server RuneLite doesn't run, its Plugin Hub entry needs a `warning=` line, for example: "This plugin can send your party data (character name, stats, inventory, equipment and combat information) to a 3rd-party party server not controlled or verified by RuneLite developers, if you set one in its settings." The custom server is off unless a Server URL is set.

## Credits and licences

Partybase is BSD 2-Clause. It includes code from Party Panel (TheStonedTurtle), GoldenDPS (tjeerocka), Better Party Defence (Heisty), Visual Metronome (vincent0955), Better Pings (ocean), Instance Party Pings (willzero123), Party Potion Tracker (DTKBRS), VengeGuard (SirTowliee), Team Kindling Tracker (Zootum), Who's Gonna Poop (ElOsoGroso), Model Popout (sfahey) and Tile Packs (TrevorMDev), all under BSD 2-Clause. See `LICENSE`.

Better Party Defence includes code derived from OSParty; see `LICENSE-OSPARTY.txt` and `ATTRIBUTION-better-party-defence.md`. GoldenDPS's boss list comes from RuneLite's DPS Counter plugin. Monster stats (`monsterdata.csv`) come from the Monster Stats plugin (Koitere, BSD 2-Clause), also built from Old School RuneScape Wiki data.
