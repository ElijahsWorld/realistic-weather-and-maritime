Puget Overcast v25.8
An original overcast shader pack for Iris, made for Elijah.
Western Washington winter skies: a low, heavy stratocumulus deck, constant maritime mist,
radiation fog that settles in valleys overnight and burns off in the afternoon,
wind-driven choppy water with whitecaps, a steady breeze in the plants, and faint drizzle.

Install: drop the zip (do not unzip) into your shaderpacks folder and pick it in
Video Settings > Shader Packs. On Minecraft 26.4, set Graphics API to "Prefer OpenGL" if it won't load.

All settings live in Shader Pack Settings (Clouds, Fog and Mist, Water/Wind/Rain, Light, Color).
This pack is original code, released into the public domain under CC0 1.0: share it, change it,
build on it, no credit needed. It was written by Claude (Anthropic's AI model) for Elijah, who
designed, directed and tested it.

Weather: pair this pack with the Realistic Weather and Maritime mod for multi-day drizzle spells with real rain,
splashes and sound. The pack itself makes no rain; it shows whatever rain the game or the mod brings.

v2.2: Realistic Weather and Maritime 1.3.3 drops are drawn by the weather program, at their own opacity.
v2.3: Rain soaks surfaces properly: darker wet ground, a sky sheen on roofs and paths, and puddles with rain rings on flat ground. Wet Look Strength and Puddles are in the Weather menu.
v2.4: Puddles follow the rain instead of full soaking: about a third of flat open ground by default, set with Puddle Amount. Puddles are darker and glassier so they read from above.
v2.5: Shore foam where water meets land: lapping bands, a thin rim at the edge, livelier in wind and rain. Shore Foam and Shore Foam Width are in the Water menu.
v2.6: Shore foam is off by default (turn it up under Water > Shore Foam).
v2.7: Whitecaps default to 0.5.
v2.8: Shore foam rebuilt from bubbles (bright rims, clear middles, two sizes, popping and re-forming). Still off by default.
v2.9: Bubble foam stays visible from every angle: lit as white foam, darker bubble outlines, haze only far away.
v3.0: Shore foam is fixed to the world (straight-down depth), so it looks the same from every angle and distance.
v3.1: Shore foam on by default (amount 0.5, width 2) and only against solid ground, not kelp, seagrass, coral or mobs.
v3.2: Shore foam forms by distance from the edge of the land at water level (a shoreline map of nearby blocks), not by water depth. By default it only collects on downwind shores: the south and west faces of land. Options: Shore Foam Map, Foam On All Shores.
v3.3: Removed the pack's own rain (Puget Sound Weather, spell lengths, Drizzle Heaviness, Drawn Drizzle). Rain now comes only from the game or the Realistic Weather and Maritime mod. Drizzle Visibility is renamed Rain Sheet Visibility.
v3.4: Shoreline map is now built during the normal terrain draw (no extra pass, no extra cost). If it's unavailable, foam falls back to water depth. New troubleshooting option: Show Shoreline Map. Fixed the Puddles switch not appearing.
v3.5: Shore Foam Width goes up to 8. Puddles are off by default; wet ground gets a gentle, even sheen instead.
v3.6: Seamless shore foam (smooth downwind preference instead of a hard cutoff), foam width 8 by default, and a light Ground Sheen on open ground even between showers.
v3.7: Removed Ground Sheen and the shoreline map debug option. Blocks open to the sky are 20% darker and 5% more saturated (Sky-Exposed Darkening / Saturation).
v3.8: Sky-exposed darkening and saturation now applied to the finished image of blocks (so it actually shows). Rain adds more darkening and saturation, with no shine. Puddles removed.
v3.9: Sky-exposed tone and rain soaking stop right at the edge of a roof (only full sky light counts as outdoors).
v4.0: Ray-traced reflective patches on flat, sky-exposed ground (screen-space): they mirror trees, buildings and sky, more and shinier in rain. New Weather defaults: Wet Look 2.0, Sky-Exposed Darkening 0.20, Saturation 1.20.
v4.1: Afternoon Fog Left can go down to 5%, and that's the default.
v4.2: After rain stops the ground dries completely in about 5 minutes: reflective patches shrink away and the extra rain darkening and saturation fade back to the everyday sky-exposed tone.
v4.3: Morning valley fog only forms when rain is under 20% (dry or light drizzle).
v4.4: Raindrop rings in the reflective patches while it rains: they spread, fade, ripple the reflection and catch faint light.
v4.5: Raindrop rings on open water too (ponds, rivers, the sea) while it rains.
v4.6: Skylights and other glass roofs count as indoors: no reflective patches, rain soaking or sky-exposed tone under them. Uses a roof memory that remembers blocks for 5 minutes after they were last on screen.
v4.7: Ocean swells on open, deep water (crests up to about a block). New cloud defaults: coverage 0.95, darkness 1.2, speed 2.0.
v4.8: Bubbly whitecaps on the swell crests, torn into streaks by the wind (Water > Swell Whitecaps).
v4.9: Fog Color slider (Fog menu): darker slate gray to brighter white mist and valley fog.
v5.0: Water defaults: swell height 1.5, swell whitecaps 0.25, wind 0.5. Wet Surfaces now also turns the reflective patches on/off. Ocean Swells switch shows in the Water menu again.
v5.1: Ground under trees gets the same sky-exposed tone as the open ground around it (no more lighter rings under trees); roofs and skylights still count as indoors.
v5.2: All leaves (Minecraft's leaves tag, including poplars) sway and don't count as a roof.
v5.3: Reflective patches only under open sky (not under trees or roofs). Under trees the everyday tone fades in gradually with the light that gets through; roofs still cut it off sharply.
v5.4: Grass blocks soak up the rain: no reflective patches on them (they still darken when wet).
v5.5: Fog fades in and out slowly (over a minute or two) when the rain changes.
v5.6: Fog Color defaults to 0.7 (darker gray).
v5.7: Ocean swells reach about 250 blocks (a coast map takes over beyond the detailed 60-block map).
v5.8: Choppier, less uniform swells heading north and slightly east (15 degrees east of north): five crossing wave trains, peaked crests, drifting wave groups.
v6.0: Shore foam only forms on ocean shores (sea level, opening onto open water), not in rivers, ponds or puddles.
v6.1: Swell Height and Swell Whitecaps default to 0.75.
v6.2: Shore foam reaches past 64 blocks, read from the coast map beyond the detailed shoreline map.
v6.3: Blue hour: the light turns blue around sunrise and sunset (Blue Hour slider under Light).
v6.4: Blue hour shifted from violet toward steel blue; warm city glow fades out during blue hour.
v6.5: Cool Tint defaults to 2.0 and Saturation to 0.90.
v6.6: Dramatic sky: scud clouds under the deck, a high cloud layer, the deck lowering and darkening in rain, light along the horizon (gold toward a low sun, also in fog), distant rain curtains. New defaults: cloud base 260, thickness 220, darkness 1.4, speed 3.0, 48 steps, fog color 0.8, valley fog 3.0, reflection patches 0.50.
v6.7: Shore foam also forms against blocks resting on the water surface (docks, piers, overhangs), not just blocks at water level.
v6.8: Fixed clear patches with hard edges in pockets between docks, piers and shore: water tucked in among them still counts as sea if it opens onto open water beyond.
v6.9: Dock decks and overhangs above the water no longer make shore foam; only blocks standing in the water at its surface (shore, rocks, pilings) do.
v7.0: A thin rim of foam laps against every shore, including the sheltered north and east sides; the wide foam band still favors south and west faces.
v7.1: The coast map only counts blocks at the waterline, so dock decks and bridges no longer hide the open sea from the shore foam check.
v7.2: Foam on sheltered sides (north and east faces) is about half as dense and fades out within a block.
v7.3: The ocean-only foam check is worked out once per 4x4 cell before the water is drawn and blended smoothly between cells, so borderline channels fade gradually instead of breaking into blocky patches. Also cheaper.
v7.4: Slightly less red in the sky (no purple cast); scud clouds also drift by on dry days.
v7.5: Cloud Darkness goes up to 2.5; above 1.4 the deck's darkest gray gets deeper too.
v7.6: Squalls (with Realistic Weather and Maritime 1.9.0): storm cells drifting in from the southwest, drawn as pale gray rain shafts that swallow land and sea, with the deck going dark, low and lumpy over them. Stormier contrast and a colder grade in heavy rain.
v7.7: Squall shafts are a mid-gray veil instead of near-white, and smoother.
v7.8: Valley fog really clears by midday: 'Afternoon fog left' now sets how much the fog still hides (5% by default), not just its thickness, so a high Valley Fog no longer leaves a midday haze.
v7.9: Squalls are a darker gray: a darker rain shaft and a heavier, darker cloud deck above it.
v8.0: Much darker squalls: each squall has a broad storm cloud (about 1,000 by 1,400 blocks) that goes dark quickly from its edge, with no silver thin spots, dark scud, and no fading into the bright horizon at a distance; darker rain shafts.
v8.1: Cloud Glow: thin spots in the deck glow silver, building with the storm (faint on calm gray days, strongest in squall weather and heavy rain, never inside a storm cloud). Slider under Clouds.
v8.2: Rain curtains and squall shafts no longer show screen-locked grain that swims when you look around: they're sampled at the same fixed steps for every pixel (with more steps), so only the world-anchored rain streaks remain.
v8.3: New defaults: Light on the Horizon 0, Rain Curtains 0, Swell Height 1.0, Valley Fog 1.5, Valley Fog Level 70.
v8.4: Squall shafts only show within about 2 km, fading into the haze from 1.3 km, so the horizon isn't crowded with blocky distant shafts.
v8.5: Squall rain shafts are drawn over the fog instead of under it (the mist and the render-distance edge fog were erasing them over land, worst as a squall got near), and are twice as dense.
v8.6: No more glowing white structures in the distance: the half-resolution clouds remember whether each sample came from sky or terrain, and terrain never picks up the sky's clouds. Land and buildings in fog and mist go dark and shadowy before fading out.
v8.7: Distant land no longer comes out brighter than a stormy sky: the edge-of-render-distance fade uses the real cloud-darkened sky right above it instead of the clear sky, and mist and valley fog on land darken by the same amount.
v8.8: Fixed horizontal banding up tall buildings in fog (from v8.7's sky lookup): each screen column now finds the exact horizon line and averages the same sky samples for every pixel.
v8.9: Smoother clouds and rain over land: no more vertical lines under squalls or dotted lines on thin buildings. Each half-resolution sample prefers land when its pixels include any, and the upscaling blends smoothly between samples of the same kind (fixed pattern, no screen-locked grain).
v9.0: Faster: the cloud deck and scud look up the squall map every ~300 blocks along each ray instead of at every step, squall shafts skip rays with no squall nearby, and the cloud upscaling uses fewer samples.
v9.1: Fixed pale, ghostly patches under the edges of trees in fog: the fog now darkens to match the cloudy sky by one screen-wide amount, measured from a fixed spread of sky samples, instead of looking up from each pixel.
v9.2: Fixed ghostly copies of trees in distant puddles: puddle reflections fade out between 24 and 48 blocks, and the sky they reflect is the overcast gray instead of the bright clear sky.
v9.3: Wind Strength defaults to 2.0; Reflection Patches can go to 0; temporary Debug View option (main menu) for tracking down a ghosting problem.
v9.4: Trees near the edge of the render distance no longer look like see-through ghosts: the fade into the sky is squeezed into the last tenth of the render distance.
v9.5: Fixed hard straight lines (a 'gray box') in the sky under squall storm clouds, from v9.0's optimization: the squall checks along each cloud ray are now a fixed 300 blocks apart, so neighbouring rays never jump.
v9.6: The wet look fades over about a block at the edge of a roof or overhang instead of stopping at a hard line (only checked near roofs, so it costs nothing out in the open).
v9.7: Wet look and puddle reflections fade out over about two blocks under a roof edge, following the sky light. Roof memory (skylight detection) removed, which also saves a little work every frame.
v9.8: Glass (clear, tinted, stained, and panes) counts as cover: the ground under it stays dry, fading over about a block at the edge.
v9.9: Wet look reaches only half a block in under a roof or glass edge, then fades out.
v10.0: Raindrop rings on puddles and water stop at the drip line: none under roofs, overhangs or glass.
v10.1: No wet ring on the floor around a skylight (sky light through glass no longer counts as rain right beside it).
v10.2: Damp tone fades gently again (ground under trees looks damp); puddles and rings still reach only half a block under an eave.
v10.3: Windows in walls no longer count as glass cover (only glass with open sky right above it). Floors within two blocks of a skylight stay evenly dry. Damp tone reaches a little less far indoors.
v10.4: Fixed flickering damp blocks near glass: the glass cover map no longer depends on the order blocks are drawn.
v10.5: Walls catch wind-blown rain: no dry patch on a wall below a block sticking out; walls stay damp until about a block and a half under cover.
v10.6: Only glass with full open sky on top counts as cover, so windows under eaves no longer dry out the wall and ground near them.
v10.7: Inside a squall the rain haze thickens smoothly from right around you instead of starting as a wall 24 blocks out.
v10.8: The fog and horizon no longer flash in forests: the sky-darkness reading eases over about a second and holds steady while leaves hide the sky.
v10.9: Seen from up high, the ocean carries on past the edge of the loaded world to the horizon (same fog as the real water), hiding the pale band and the chunk edges.
v11.0: The water itself now fades into the far sea at the edge of the world (no white band or chunk steps), and distant water fog darkens with the clouds like the land.
v11.1: The far sea curves away: from up high its horizon sits below eye level and ends sooner, so the view from the lighthouse matches the shore.
v11.2: Shore foam and swells no longer drop out near you when you're high up (lighthouse, cliffs), and distant shore foam follows rounded coastlines instead of 4-block steps.
v11.3: Distant shore foam follows a smooth coastline (no blotches); lone posts and pilings only get a thin ring of foam, close up and far away.
v11.4: Docks above the water and lone 1x1 posts no longer calm the swells; only wider things in the top layer of the sea act like shore.
v11.5: No stuck water point at the corner of a post; shore foam no longer flickers or spreads as the swells rise and fall (land is looked up at calm sea level).
v11.6: Lone posts get a small ring of foam, fuller on the side the swells come from, instead of a diagonal streak.
v11.7: A lone 1x1 block right at sea level with nothing on top is covered by the sea (drawn as the swelling water surface), with no foam around it.
v11.8: A lone block at sea level shows as itself when the swell drops, and is covered by the sea (with matching foam) when a crest rises over it.
v11.9: Around a lone block at sea level (nothing on top), swells can dip below it but crests flatten at its top within about a block, so the sea never opens a hole over it.
v12.0: Swells round off smoothly near a lone sea-level block (soft cap, wider taper, matching flatter reflections) instead of looking faceted.
v12.1: Near a lone sea-level block, rising swells ease to a stop under its top instead of stopping abruptly (no jerky motion).
v12.2: Swells roll right up to every shoreline; crests ease off just under the top of the land within a couple of blocks, troughs untouched. Only shallow water calms them, and only the sea swells (not rivers).
v12.3: Swells keep their full strength over shallow water too.
v12.4: Squall rain hazes the sea surface too (the water no longer stays crisp in front of the downpour, and no hard horizon line).
v12.5: No dark band across a squall at the horizon (the haze strip below eye level is darkened behind the rain, not over it).
v12.6: In heavy rain the distant sea runs together with the sky into one gray (no dark band or jagged horizon), and water at the very edge of the world gets the rain haze too.
v12.7-12.8: The cut-off sides of the seabed at the edge of the loaded world no longer stand up as dark silhouettes; the sea carries on over them, with the rain still drawn in front.
v12.9: The side walls of the sea's water at the edge of the loaded world are left out, so they no longer stand as dark shapes over the far sea and rain.
v13.0: Debug View 3 colors what each pixel is (for tracking down the world-edge shapes).
v13.1-13.2: Rain and drizzle drops are laid over the finished picture last, so they no longer vanish in a band along the edge of the world over the sea.
v13.3: Squall rain over the water is measured per pixel out to the water's surface, so no blocky dark patches under distant squalls.
v13.4: On the sea, the sides of the top layer of water (against air, stairs or slabs, as in ocean ruins) are left out, so they no longer stand up as walls when the swells rise and fall.
v13.5: Water perched a block above the sea (spilled over an ocean ruin or rock) has side walls whose bottom follows the swelling sea, so they always join the two. Debug View is down to one mode (what each pixel is).
v13.6: The top of those side walls now rises and falls with the raised water's surface too, so both edges stay joined.
v13.7: The side walls of raised water are shaded like the water's surface (same color, reflections and foam).
v13.8: Raised-water side walls get the surface's color and reflection without its bubbles and rings (no vertical streaks) and stay evenly opaque.
v13.9: Fixed the raised-water side walls coming apart again in v13.7-13.8 (their corners weren't being moved); they join the sea and the raised water at both edges, with the v13.8 look.
v14.0: Defaults updated to your settings: cloud coverage 0.85, cloud darkness 1.2, cloud glow 3.0, scud clouds 1.5, wind strength 1.0 (plus earlier: cloud speed 1.5, day brightness 0.6, block light 0.50, exposure 0.8).
v14.1: (particle ordering tried; removed in v14.2)
v14.2: Rain shows through stained glass: the glass keeps the depth of what's behind it, so drops behind it aren't hidden.
v14.3: Fixed horizontal lines through stained glass from v14.2 (the glass now copies the exact depth behind it).
v14.4: Rain only shows through the see-through middle of stained glass, not its solid border.
v14.5: The ocean seen through stained glass gets its fog and rain haze like everything else (water marks itself for the fog pass).
v14.6: Stained glass draws into its own layer laid over the finished scene, so it tints the ocean and everything else behind it; rain just outside a window still shows through.
v14.7: Glass keeps its own depth (no static); rain checks for itself: hidden behind solid blocks and the glass's solid border, but seen through the clear part of stained glass at any distance.
v14.8: Squalls are 5x larger in both directions, 5x farther apart and last 3x longer (40 minutes). Needs Realistic Weather and Maritime 1.11.0 so the storms you see match the rain you get.

v14.9: wet ground no longer reflects the item in your hand.

v15.0: Late Sunrise (Lighting screen, default 30 min): dawn comes just after you wake at 6 AM by the ship's clock. Sunset unchanged.

v15.1: Valley Fog is now called Morning Fog. Defaults: Morning Fog 3.0, height 90.

v15.2: Squalls you can see coming. The wall of rain shows from up to 6 km away (was 2.2), darker slate blue with sweeping sheets, and the storm casts a shadow across land and sea ahead of it. New Squall Drama setting (Clouds screen).

v15.3: Up close, under the storm cloud, the squall wall turns into a pale gray curtain instead of fading into the dark.

v15.4: Squalls last 80 minutes (was 40) and stay at full strength for about an hour, so one you see coming reaches you instead of dying out on the way. Needs Realistic Weather and Maritime 1.13.2.

v15.5: The rain sheets inside a squall are fixed in the world, so flying through one no longer shows gray lines across the screen.

v15.6: The dark storm cloud only leads a squall by a short shelf, so the rain arrives soon after the sky goes dark.

v15.7: The light outskirts of a squall no longer build a gray wall all around you; the wall is where it really pours.

v15.8: Squall rain past the edge of the loaded world stands on the ground at its real distance instead of as a wall on the rim of the world.

v15.9: No more gray ring below the horizon from up high: the world past the loaded chunks (sea or land) carries on flat to eye level and fades into the haze.

v16.0: Distant squalls are a solid wall instead of tall gray stripes along the horizon.

v16.1: Squall walls are even past about 100 blocks: no gray stripes at any distance.

v16.2: No vertical gray streaks in the fog at the edge of the render distance.

v16.3: The sea and land past the render distance blend smoothly around the horizon instead of in streaky wedges.

v16.4: A squall's fog closes in the moment you pass the edge of its wall (with Realistic Weather and Maritime 1.13.4 the rain starts there too).

v16.5: Squall rain is about 3x thicker, so the wall swallows the land right at its edge.

v16.6: Squalls reach full downpour within a few dozen blocks of their edge on every side. Needs Realistic Weather and Maritime 1.13.5.

v16.7: Squalls move half as fast (about 2.5 blocks a second) and the rain wall is 20% darker. Needs Realistic Weather and Maritime 1.13.6.

v16.8: No more rings in the squall haze around you.

v16.9: Squall edges measured finely where they fall between steps: no rings and no screen noise.

v17.0: Squall rain is many times cheaper to draw (each ray checks only the squalls near it), so the frame rate holds at a squall's edge.

v17.1: The dark squall cloud ends where its rain begins, so the wall hangs right from it.

v17.2: The squall rain reaches right up into the cloud base: no gap between the wall and the cloud.

v17.3: Squall walls show broad vertical curtains of heavier and lighter rain instead of faint rings.

v17.4: Inside a squall the downpour hides the sky too.

v17.5: Fixed squall rain going missing overhead (and the sky showing through) when many squalls are about.

v17.6: Squalls have their own fog (it used to ride on the Mist setting, which defaults to 0): inside one, the sky and distant land are hidden.

v17.7: Squalls have lobed, changing outlines instead of clean ellipses, and their rain pours raggedly out of the cloud instead of stopping at a flat top. Needs Realistic Weather and Maritime 1.14.1.

v17.8: With squalls about, the heavy black rolls of cloud belong to the squalls (over their rain); the rest of the deck stays a softer rainy gray.

v17.9: Squalls back to their original size (a fifth of before), seen from up to 2.5 km. Needs Realistic Weather and Maritime 1.14.2.

v18.0: Far squall rain melts into the horizon haze instead of ending in a ring around you.

v18.1: The squall cloud has exactly the rain's outline and edge at its front and sides; the rain reaches up into the cloud, darkening to its color, with no gap.

v18.2: No horizontal bars where the squall rain rises into the cloud.

v18.3: The squall cloud (and scud under it) is looked up exactly at every step: no bands across the sky.

v18.4: The squall rain thins away gradually as it rises toward the cloud, so there are no bands where the deck has gaps.

v18.5: The squall cloud's edge blends over about 150 blocks in the deck: no stepped layers in the sky.

v18.6: The rain texture inside a squall no longer changes with height, so no horizontal layers looking up through the wall.

v18.7: Looking up through a squall, the rain is an even gray: its curtains no longer show as bands across the sky.

v18.8: Squalls are rounder (about 1.5 times as wide as deep, not 4) and a little bigger. Needs Realistic Weather and Maritime 1.14.3.

v18.9: Every step through a squall is sampled the same way: no horizontal bands.

v19.0: The cloud deck's step length changes smoothly with the viewing angle: no straight horizontal lines across the sky.

v19.1: The 3D cloud texture is tilted so its grid no longer shows as horizontal slices stacked up through the cloud.

v19.2: Troubleshooting screen with switches for the squall rain wall, squall cloud, cloud deck and squall fog.

v19.3: Smooth gradients no longer band: an always-on invisible dither in the final image, and the cloud and rain layer stores sky transparency more precisely.

v19.4: No thin bright arcs across squall walls (steps through the rain also look at their middle). Cloud Coverage goes down to 0.

v19.5: Cloud Coverage 0 is really clear (squalls still bring their own cloud). Troubleshooting: Rain Wall Full Res switch.

v19.6: The squall rain, cloud deck and scud no longer stop early at 98% opaque, which left faint rings across smooth gradients.

v19.7: Squall walls stand at full strength up to just under the cloud and only partly fade into the distance, so they hide the sky behind them.

v19.8: Scud behind a squall no longer shows through its rain wall.

v19.9: The cloud over squalls is half as bright, with a wider ring of dark storm cloud around each, and its thin spots still glow.

v20.0: Squall clouds stay dark: only their thinnest spots glow, and softer.

v20.1: Much darker, thicker storm cloud over and around squalls.

v20.2: Every squall comes at full strength; the Squalls slider only picks how many. Needs Realistic Weather and Maritime 1.14.5.

v20.3: Squalls 2.5x bigger and 2.5x farther apart, seen from up to 5 km. Needs Realistic Weather and Maritime 1.15.0.

v20.4: Ragged squall outlines (finer bumps and notches on top of the broad lobes). Needs Realistic Weather and Maritime 1.15.1.

v20.5: Squall outlines without the finest bumps (they turned blocky at a distance); squall cloud 20% lighter. Needs Realistic Weather and Maritime 1.15.2.

v20.6: Waterfalls and the sides of flowing water are dark, reflective water all the way down, like the wall just above the sea.

v20.7: Only sea-level water swells, so waterfalls by the shore keep their tops and sides joined.

v20.8: The foot of a waterfall stays joined to the water above it.

v20.9: Water walls overlap a hair, so inside corners of waterfalls show no black crack.

v21.0: Squalls much cheaper to draw: everything about the squalls near you is worked out once a frame into a small table (new prepare pass) instead of for every pixel, and their ragged outlines use a few multiplies instead of an arctangent and five sines. Same look.

v21.1: Crisp block edges near squalls: the half-res rain and cloud layer is upscaled using only samples at the same distance, from a fixed pixel (no shimmer).

v21.2: Ice counts as shoreline: drawn with the solid blocks, so swells calm and foam against it.

v21.3: Water a block above the sea keeps its waves but joins water above it at full-height corners; no foam on it.

v21.4: No foam on water a block above the sea even when a trough lowers it.

v21.5: Waterfalls reflect by the way they face: face on you see the cliff through them.

v21.6: Waterfalls reflect at most about 40% and stay partly see-through from every angle.

v22.0: Far land: with Realistic Weather and Maritime 1.16, the land you have explored carries on past your render distance as hazy hills and coastlines, out to about 4 km (Fog settings: Far Land, Far Land Haze).

v22.1: Far land is gray by default (Far Land Color slider brings its colors back).

v22.2: Far land sits deeper in the haze: hazy from the start, and thicker with distance.

v22.3: Squall View Distance (Clouds screen, default 2500 blocks): farther squalls fade out of sight, rain and dark cloud alike.

v22.4: Snow: where it snows (cold biomes, high peaks) the ground stays dry, no rain rings, and Realistic Weather and Maritime snowflakes show bright white.

v23.0: Sunny days: with Realistic Weather and Maritime 1.18 in the Salish Sea region, dry days can clear to blue sky with a real sun, sunlight and shadows (Light screen: Sunlight, Sun Shadows, Shadow Quality, Shadow Distance). Southeast Alaska stays gray.

v23.1: No high wispy clouds on fully sunny days.

v23.2: Partly sunny days: blue sky with only high wispy clouds, no low ones.

v23.3: Softer, lighter shadows on partly sunny days.

v23.4: No white static over the far sea when flying at scud height in rain.

v23.5: Fixed white static over unexplored sea past the loaded world (far land).

v23.6: On sunny days a squall brings its own full storm cloud.

v24.0: Marine layer fog (Realistic Weather and Maritime 1.20 California Coast): thick gray fog from dusk through the morning, burning off to sun.

v24.1: No puddles in snowy places, and never on snow or ice.

v24.2: Dry regions (Realistic Weather and Maritime 1.24: Perth, Arizona Monsoon, Atacama, Mediterranean Summer, Mojave) turn the grass summer-dry and brown.

v24.3: Troubleshooting: Debug View "Squall footprint" paints where the squalls are onto the ground.

v24.4: Squalls and the far land stay in the right place far from 0,0 (past 30,000 blocks Iris shifts its camera position; needs Realistic Weather and Maritime 1.25.1).

v24.5: Stained glass fades into fog and squall rain with distance instead of showing through it.

v24.6: Squall position fix reworked (needs Realistic Weather and Maritime 1.26.1). Squall footprint debug view adds check boxes at the top: the mod vs the shader where you stand.

v24.7: Indoors, the rain haze, squall downpour, marine layer and morning fog stay outside (by sky light).

v24.8: Under a roof (glass counts; needs Realistic Weather and Maritime 1.27.0), your room stays clear of the weather fog even with sky light coming in.

v24.9: Troubleshooting: Debug View "Indoors check".

v25.0: A lantern in your hand lights the area around you, flickering (needs Realistic Weather and Maritime 1.28.0).

v25.1: Fog follows the Realistic Weather and Maritime region (needs 1.30.0): no fog in the deserts, a little morning fog in Mediterranean Summer.

v25.2: Stars, the Milky Way and the aurora on clear nights (City Glow washes the stars out; the aurora needs Realistic Weather and Maritime 1.34.0).

v25.3: The night sky 30% brighter.

v25.4: Star brightness follows the region's humidity (needs Realistic Weather and Maritime 1.34.1).

v25.5: Settings text names the mod by its new name, Realistic Weather and Maritime (it was Puget Drizzle).

v25.6: With Realistic Weather and Maritime 1.1, rain or snow (and so puddles and rain rings) follows its temperature: snow below 32°F.
v25.7: Released into the public domain under CC0 1.0.
v25.8: New defaults: Cloud Coverage 0.50, Cloud Darkness 1.6, Scud Clouds 1.0, Squall Drama 2.0, Film Grain off, Vignette 1.5.
