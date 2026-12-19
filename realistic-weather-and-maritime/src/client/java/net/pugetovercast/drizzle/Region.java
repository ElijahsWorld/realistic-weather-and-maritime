package net.pugetovercast.drizzle;

/**
 * Weather regions: each sets the forecast sliders to how that stretch of coast really behaves, and
 * decides whether the sky ever clears. Picking one fills in the sliders, which you can still tweak.
 */
enum Region {
	//                  id                 label              wet       dry       light heavy  ups   every  squalls sunny partly
	// Ketchikan averages about 150 inches of precipitation a year, with measurable rain on about 233 days
	// (NOAA 1991-2020), and is one of the cloudiest places in the country: sun is rare but does come
	SOUTHEAST_ALASKA("southeast_alaska", "Southeast Alaska", 1.5, 3.0, 1.0, 2.0, 0.15, 0.9, 0.80, 2.0, 0.35, 0.10, 0.25,
			"The Inside Passage: a temperate rainforest under low cloud, with some 150 inches of rain a year. Fall is the wettest, with rain nearly every day; late spring and early summer bring longer dry breaks and the odd sunny spell. Mild all year: summer highs in the 60s, winter near freezing, with snow on cold nights and on the heights."),
	// Seattle averages about 58 clear, 81 partly cloudy and 226 cloudy days a year (NOAA), with rain on
	// around 150: so on dry days, roughly 28% sunny, 38% partly sunny and the rest overcast
	// (These numbers are November, its grayest month; the seasons below blend toward July)
	SALISH_SEA("salish_sea", "Puget Sound", 3.0, 6.0, 1.0, 1.0, 0.05, 1.0, 0.20, 5.0, 0.35, 0.06, 0.20,
			Pattern.MARINE_LAYER, 0.0,
			"Puget Sound and the San Juans. Fall and winter: gray and drizzly, highs in the 40s, rain nearly every day in November and only the odd snow. Spring: showers and sunbreaks. Summer: dry and sunny in the 70s, with June and August mornings under a marine layer that burns off by early afternoon."),
	MIDWEST("midwest", "Midwest", 0.5, 2.0, 4.0, 7.0, 0.50, 1.0, 0.50, 3.0, 0.50, 0.65, 0.25,
			"The open plains, with four real seasons. Winter: hard cold, highs around 30°F, gray skies and snow. Spring and fall: fronts bring short, heavy rains. Summer: hot and humid in the 80s, long sunny spells, and squalls marching through often, even on blue-sky days."),
	MOJAVE("mojave", "Mojave Desert", 0.1, 0.2, 16.0, 24.0, 0.25, 0.55, 0.30, 3.0, 0.11, 0.99, 0.01,
			"The driest desert in North America: sunny nearly every day of the year, weeks between rains, and a few light sprinkles or a passing squall, mostly in winter. Summer highs over 100°F; winter days in the 60s with chilly nights. Clear air, never any fog."),
	SCOTTISH_HIGHLANDS("scottish_highlands", "Scottish Highlands", 0.5, 1.25, 1.0, 1.0, 0.15, 0.9, 0.80, 1.5, 0.60, 0.05, 0.35,
			"Four seasons in a day, all year: short bursts of rain, then sun, then a shower marching over the hills, with squalls often. Winter is the wettest and grayest, with snow on cold days and on the heights; late spring is the driest and sunniest. Cool all year: summer in the 60s, winter in the 40s."),
	ICELAND_FAROES("iceland_faroes", "Iceland and the Faroes", 1.0, 3.0, 1.0, 2.0, 0.20, 1.0, 0.80, 2.0, 0.55, 0.15, 0.15,
			Pattern.MARINE_LAYER, 0.0,
			"The North Atlantic: raw, windy and mostly gray all year, with frequent squalls and the odd sharp, clear day. Winter: highs just above freezing and a mix of rain and snow, more on the heights. Summer: cool, in the 50s, a little drier, with sea fog on some late-summer days."),
	MEDITERRANEAN("mediterranean", "Mediterranean", 0.25, 1.0, 8.0, 10.0, 0.20, 0.70, 0.30, 4.0, 0.05, 0.90, 0.08,
			"Greece and the Riviera. Summer: week after week of hot sunshine in the upper 80s, hardly ever a squall, now and then a light fog on a still morning. Winter: mild, in the 50s, with rainy fronts every few days between bright spells."),
	CALIFORNIA_COAST("california_coast", "California Coast", 0.1, 0.2, 12.0, 25.0, 0.05, 0.20, 0.30, 4.0, 0.02, 0.80, 0.15,
			Pattern.MARINE_LAYER, 0.80,
			"Big Sur and the Golden Gate: mild all year, in the 60s, with September the warmest month. Summer: the marine layer, gray foggy mornings burning off to sun by early afternoon and rolling back in at dusk, and hardly any rain. Winter: Pacific storms every few days, with bright days between."),
	FLORIDA("florida", "Florida", 0.25, 0.75, 2.0, 5.0, 0.30, 1.0, 0.50, 2.0, 0.15, 0.75, 0.20,
			Pattern.AFTERNOON_STORMS, 0.80,
			"Summer: hot and steamy in the 90s, sunny mornings and towering storms almost every afternoon from about 2 to 6 PM, then clear evenings. Winter: the dry season, mostly sunny and mild in the 70s, with a front every week or so."),
	ARIZONA_MONSOON("arizona_monsoon", "Arizona", 0.15, 0.3, 5.0, 8.0, 0.25, 0.70, 0.30, 3.0, 0.09, 0.95, 0.04,
			Pattern.AFTERNOON_STORMS, 0.45,
			"The Sonoran Desert: sunny almost every day of the year. Winter: mild, in the 60s, with gentle rains every week or two. May and June: the driest and hottest stretch, well over 100°F. July and August: the monsoon, big storms building in the afternoon and sweeping across before clearing by evening. Clear air, never any fog."),
	// The driest place on Earth outside the poles: about 0.3 inches of rain a year on average, from one
	// rare rain every year or so (some years none at all). The coast's camanchaca fog rolls in on
	// some mornings, but it never rains out of it.
	ATACAMA("atacama", "Atacama Desert", 0.25, 0.75, 150.0, 550.0, 0.20, 0.50, 0.30, 4.0, 0.0, 0.97, 0.03,
			"The driest desert on Earth: almost every day sunny under crystal-clear air, about a third of an inch of rain a year from one rare rainy day, and some years not a drop. Warm afternoons in the 70s all year; winter nights near freezing. Never any fog."),
	// A desert city under a lid of gray: the cold Humboldt Current keeps a low stratus deck (the "panza
	// de burro", donkey's belly) over Lima for much of the year, with garua, a drizzle so fine it barely
	// wets the ground. Real rain almost never falls, and there are no storms.
	LIMA("lima", "Lima", 0.15, 0.5, 1.0, 4.0, 0.04, 0.05, 0.20, 5.0, 0.0, 0.08, 0.20,
			Pattern.MARINE_LAYER, 0.40,
			"Lima, Peru: a desert under a low gray lid. Winter (June to October): overcast nearly every day in the 60s, often with garua, a mist-fine drizzle that hardly wets the ground. Summer (January to March): the lid lifts most days to warm, hazy sun around 80°F. Real rain almost never falls."),
	// The Drake Passage and the outer channels of southern Chile around it: rain on 330 to 360 days a
	// year in places, among the wettest spots on Earth, under the westerlies of the Furious Fifties
	DRAKE_PASSAGE("drake_passage", "Drake Passage", 3.0, 8.0, 1.0, 1.0, 0.15, 0.25, 0.30, 3.0, 0.30, 0.0, 0.03,
			"The open sea between Cape Horn and Antarctica, under the westerlies: gray nearly every hour of the year and cold, in the 40s in summer and the 30s in winter. A light rain or wet snow most of the time, broken every ten minutes or so by a hard two-minute burst as a shower band sweeps over, and a few squalls. A day's letup between storms, almost never with any blue."),
	// Perth: one of the sunniest big cities on Earth, with a Mediterranean pattern of winter fronts
	PERTH("perth", "Perth", 0.5, 2.0, 1.0, 3.0, 0.20, 0.80, 0.50, 3.0, 0.25, 0.40, 0.30,
			"Western Australia. Summer (December to March): hot, dry and sunny in the upper 80s, weeks without rain. Winter (June to August): mild, in the 60s, with fronts off the Indian Ocean every few days bringing showers and squalls, and sunny breaks between."),
	// Fiordland and Milford Sound: one of the wettest places in the world, yet storms clear to crisp,
	// sunny days between them
	FIORDLAND("fiordland", "Fiordland", 2.0, 5.0, 1.0, 2.0, 0.30, 1.0, 0.90, 2.0, 0.50, 0.25, 0.30,
			"Milford Sound, New Zealand, one of the wettest places on Earth: all year, days of torrential rain pour off the cliffs in a thousand waterfalls, then clear to brilliant sunny days. Squalls come in off the Tasman Sea, most of all in summer. Cool: summer in the 60s, winter in the upper 40s with frosty nights."),
	// Jakarta: hot, steamy and hazy, with towering storms most afternoons
	JAKARTA("jakarta", "Jakarta", 0.25, 0.75, 1.0, 3.0, 0.40, 1.0, 0.60, 2.0, 0.20, 0.35, 0.45,
			Pattern.AFTERNOON_STORMS, 0.60,
			"Tropical Java: hot and humid every day of the year, about 90°F by day and the upper 70s at night. Wet season (November to April): heavy storms build most afternoons, pour, and pass. Dry season (June to September): mostly sunny and hazy, with fewer storms."),
	// The Outback (Alice Springs): weeks of blazing sun, and the odd summer storm
	OUTBACK("outback", "Outback", 0.25, 1.0, 16.0, 40.0, 0.20, 0.80, 0.50, 3.0, 0.10, 0.97, 0.03,
			Pattern.AFTERNOON_STORMS, 0.15,
			"The red centre of Australia: weeks of blazing sun under huge skies, all year. Summer: scorching, in the upper 90s, with a rare day of rain and now and then a storm building in the afternoon heat. Winter: dry, sunny days in the 60s and cold, clear nights that can touch freezing. Clear air, never any fog."),
	// The Olympic Coast (Forks and the Quillayute area): about 100 inches of rain a year, the wettest
	// lowlands in the lower 48, under sea fog and low cloud much of the time
	OLYMPIC_COAST("olympic_coast", "Olympic Coast", 1.5, 3.5, 1.0, 3.0, 0.10, 0.85, 0.60, 3.0, 0.40, 0.15, 0.25,
			Pattern.MARINE_LAYER, 0.50,
			"La Push, Ruby Beach and the Hoh Rain Forest. Fall and winter: long soaking rains off the Pacific, highs in the 40s, and squalls rolling in over the sea stacks. Summer: drier and mild, in the upper 60s, with sea fog hanging in through the morning on many days. Sun is rare and precious all year."),
	// Stockholm: the Baltic's long dark, gray winters (December gets about 30 hours of sun) and
	// bright, long summer days with the odd thundershower
	STOCKHOLM("stockholm", "Stockholm", 1.0, 3.0, 1.0, 2.0, 0.10, 0.45, 0.25, 3.0, 0.05, 0.10, 0.20,
			"The Baltic coast. Winter: short dark days, gray and below freezing much of the time, with light snow on and off. Spring: bright and dry. Summer: long, sunny days in the low 70s, with a thundershower now and then. Fall turns gray and damp by November."),
	// Sapporo: the snowiest big city on Earth, under snow bands off the Sea of Japan all winter
	HOKKAIDO("hokkaido", "Hokkaido", 1.0, 3.0, 0.5, 2.0, 0.20, 0.70, 0.40, 3.0, 0.35, 0.20, 0.35,
			"Northern Japan. Winter: snow bands sweep in off the Sea of Japan nearly every day, with snow squalls and highs around freezing, and over 15 feet of snow a season. Summer: warm and pleasant in the 70s, with sunny spells between rainy fronts, and none of the rest of Japan's stifling rainy season."),
	// Lukla, at 9,380 feet the gateway to Everest: the monsoon pours from June to September, and the
	// dry season is cold and mostly sunny, with clouds boiling up the valley by afternoon (the reason
	// so many flights are cancelled) and the odd snow shower
	NEPAL("nepal", "Nepal", 1.5, 4.0, 0.5, 1.0, 0.30, 1.0, 0.40, 3.0, 0.35, 0.05, 0.35,
			Pattern.AFTERNOON_STORMS, 0.70,
			"Lukla in the Khumbu, the gateway to Everest, 9,400 feet up. Monsoon (June to September): cool, in the low 60s, with clouds and rain nearly every day and the heaviest falls in the afternoon and night. Winter: cold and mostly dry, bright mornings with highs in the 40s, nights well below freezing, clouds boiling up the valley by afternoon, and the odd snow shower."),
	// Lhasa: "the city of sunlight", about 3,000 hours of sun a year in thin, dry mountain air
	TIBET("tibet", "Tibet", 0.10, 0.25, 10.0, 20.0, 0.10, 0.30, 0.30, 4.0, 0.03, 0.80, 0.15,
			Pattern.AFTERNOON_STORMS, 0.05,
			"The high plateau around Lhasa, nearly 12,000 feet up: brilliant sun in thin, dry air almost every day of the year. Winter: dry and cold, with highs in the 40s and nights well below freezing. Summer: the monsoon reaches over the mountains, with storms building most afternoons and showers at night. Clear air, hardly any fog."),
	// Manaus: the heart of the rainforest, hot and humid, with storms most afternoons
	AMAZONAS("amazonas", "Amazonas", 0.5, 1.5, 0.5, 2.0, 0.30, 1.0, 0.50, 2.0, 0.50, 0.25, 0.50,
			Pattern.AFTERNOON_STORMS, 0.70,
			"The Amazon rainforest around Manaus: hot and humid every day, about 90°F by day and the mid 70s at night. Wet season (December to May): steamy mornings and huge storms building most afternoons. Dry season (August to October): sunnier and hotter, with fewer, but still heavy, storms. Mist hangs over the forest at dawn."),
	// Kinshasa and the Congo Basin: storms in the wet season, and a famously gray, cool dry season
	CONGO_BASIN("congo_basin", "Congo Basin", 0.4, 1.2, 1.0, 2.5, 0.30, 1.0, 0.50, 2.0, 0.50, 0.30, 0.50,
			Pattern.AFTERNOON_STORMS, 0.70,
			"The rainforests of the Congo River: hot and humid in the upper 80s. Wet season (October to May): towering storms most afternoons, some of the most lightning-struck land on Earth. Dry season (June to September): hardly any rain, but a low gray lid of cloud nearly every day, and cooler nights in the 60s."),
	// London: more gray than rain, about 1,600 hours of sun a year, and light rain on many days
	LONDON("london", "London", 0.5, 1.5, 1.0, 3.0, 0.10, 0.50, 0.25, 3.0, 0.10, 0.12, 0.30,
			"Southern England: mild, damp and changeable all year, with more gray than rain. Winter: gray days in the upper 40s, light rain or drizzle every few days, and morning fog. Summer: warm and pleasant in the 70s, with sunny spells and the odd shower. Snow is rare."),
	// The open Gulf of Alaska around Kodiak: the storm track's graveyard, gales and rain much of the year
	GULF_OF_ALASKA("gulf_of_alaska", "Gulf of Alaska", 2.0, 5.0, 0.5, 1.5, 0.30, 1.0, 0.50, 2.0, 0.50, 0.05, 0.15,
			Pattern.MARINE_LAYER, 0.0,
			"Kodiak and the open Gulf, where the North Pacific's storms come to die: gales, rain and wet snow through fall and winter, with squalls rolling in one after another and highs in the 30s. Summer: a little calmer and cool, in the low 60s, often under sea fog. Sun is rare."),
	// Churchill: the polar bear capital, frozen half the year, with fog off the bay when the ice melts
	HUDSON_BAY("hudson_bay", "Hudson Bay", 0.5, 1.5, 1.5, 4.0, 0.10, 0.50, 0.40, 3.0, 0.20, 0.40, 0.30,
			Pattern.MARINE_LAYER, 0.0,
			"Churchill on the shore of the bay: frozen half the year. Winter: bitter cold, highs below 0°F, light snow and blowing snow squalls, with clear, bright days and big auroras between. Summer: short and cool, in the 60s, with fog rolling in off the bay as the ice breaks up. Fall turns gray and snowy by October."),
	// Moscow: gray, snowy winters (November and December see barely an hour of sun a day) and warm
	// summers with thunderstorms
	MOSCOW("moscow", "Moscow", 1.0, 3.0, 1.0, 2.0, 0.10, 0.40, 0.25, 3.0, 0.05, 0.08, 0.20,
			Pattern.AFTERNOON_STORMS, 0.0,
			"The Russian heartland, deep inland. Winter: long, gray and snowy, with highs in the 20s and hard cold snaps well below 0°F. Spring comes fast. Summer: warm and sunny in the 70s, with thunderstorms building on hot afternoons. Fall turns gray in October, and the snow comes in November.");

	/** A daily cycle on dry days. */
	enum Pattern {
		NONE,
		/** Gray fog through the night and morning, burning off by early afternoon, back in at dusk */
		MARINE_LAYER,
		/** Squalls (storms) build in the afternoon, roughly 2 to 6 PM */
		AFTERNOON_STORMS
	}

	final String id, label, description;
	final double wetMin, wetMax, dryMin, dryMax, heavyMin, heavyMax, variability, changeMinutes, squalls;
	/** On a dry day: the chance it's sunny, and the chance it's partly sunny (the rest stay overcast). */
	final double sunnyChance, partlyChance;
	/** The daily cycle, and the chance a given day follows it. */
	final Pattern pattern;
	final double patternChance;
	/** Wet spells broken by short downpours: about how many minutes apart (0: none). */
	double burstEvery = 0.0;

	/** How much fog the shader may draw: the everyday mist and rain haze, and the morning (valley) fog. 1: all of it. */
	double fogDay = 1.0, fogMorning = 1.0;

	static {
		DRAKE_PASSAGE.burstEvery = 10.0;
		// Desert air: no mist, no haze, no morning fog, ever
		for (Region r : new Region[] {ARIZONA_MONSOON, ATACAMA, MOJAVE, OUTBACK}) {
			r.fogDay = 0.0;
			r.fogMorning = 0.0;
		}
		// Clear summer air, with a light fog on some still mornings
		MEDITERRANEAN.fogDay = 0.4;
		MEDITERRANEAN.fogMorning = 0.6;
		// Thin, dry mountain air
		TIBET.fogDay = 0.3;
		TIBET.fogMorning = 0.3;
	}

	// ---- Seasons -------------------------------------------------------------------------------
	// Each region's numbers above are its signature season (the grayest months for the rainy coasts,
	// the dry season for the sunny places). "other" is the opposite season's weather, and curve says
	// month by month (January first) how far toward it the weather has moved: 0 the signature
	// season, 1 the other one. A region's daily cycle can also have its own chance each month.

	/** The other season's weather. */
	record Other(double wetMin, double wetMax, double dryMin, double dryMax, double heavyMin, double heavyMax,
			double squalls, double sunny, double partly, double patternChance) {}

	/** Southern hemisphere: the seasons' names run six months off the northern ones. */
	boolean south = false;
	/** Near the equator: a wet season and a dry season instead of four. */
	boolean tropical = false;
	Other other = null;
	double[] curve = null;
	double[] patternByMonth = null;

	/** Latitude, degrees (south negative): for the night sky's aurora. */
	double latitude = 45.0;
	/** Normal daily high and low for each month, January to December, °F (a lowland station's 1991-2020 normals). */
	double[] highF = null, lowF = null;
	/** How far a day can run above or below normal, °F: small by the sea and in the tropics, big inland. */
	double tempSwing = 4.0;

	private void temps(double swing, double[] high, double[] low) {
		this.tempSwing = swing;
		this.highF = high;
		this.lowF = low;
	}

	/** Typical relative humidity, percent: damp air hazes out the stars, dry air makes them sharp. */
	double humidity = 70.0;

	/** How bright the stars and Milky Way are here: 1.5 in the driest air (25%), 0.5 in the dampest (90%). */
	double starBrightness() {
		double t = Math.max(0.0, Math.min(1.0, (humidity - 25.0) / 65.0));
		return 1.5 - t;
	}

	private void seasons(Other o, double... curve) {
		this.other = o;
		this.curve = curve;
	}

	static {
		SOUTHEAST_ALASKA.latitude = 55.3; SALISH_SEA.latitude = 48.0; MIDWEST.latitude = 42.0; MOJAVE.latitude = 36.0;
		SCOTTISH_HIGHLANDS.latitude = 57.0; ICELAND_FAROES.latitude = 63.5; MEDITERRANEAN.latitude = 38.0;
		CALIFORNIA_COAST.latitude = 37.0; FLORIDA.latitude = 26.0; ARIZONA_MONSOON.latitude = 33.0; ATACAMA.latitude = -23.0;
		LIMA.latitude = -12.0; DRAKE_PASSAGE.latitude = -58.0; PERTH.latitude = -32.0; FIORDLAND.latitude = -45.5;
		JAKARTA.latitude = -6.0; OUTBACK.latitude = -24.0; OLYMPIC_COAST.latitude = 48.0;
		STOCKHOLM.latitude = 59.3; HOKKAIDO.latitude = 43.1; NEPAL.latitude = 27.7; TIBET.latitude = 29.6;
		AMAZONAS.latitude = -3.1; CONGO_BASIN.latitude = -4.3; LONDON.latitude = 51.5; GULF_OF_ALASKA.latitude = 57.8;
		HUDSON_BAY.latitude = 58.8; MOSCOW.latitude = 55.8;
		// Typical relative humidity
		SOUTHEAST_ALASKA.humidity = 88; SALISH_SEA.humidity = 76; MIDWEST.humidity = 70; MOJAVE.humidity = 30;
		SCOTTISH_HIGHLANDS.humidity = 84; ICELAND_FAROES.humidity = 86; MEDITERRANEAN.humidity = 58;
		CALIFORNIA_COAST.humidity = 76; FLORIDA.humidity = 76; ARIZONA_MONSOON.humidity = 36; ATACAMA.humidity = 25;
		LIMA.humidity = 82; DRAKE_PASSAGE.humidity = 88; PERTH.humidity = 58; FIORDLAND.humidity = 86;
		JAKARTA.humidity = 80; OUTBACK.humidity = 32; OLYMPIC_COAST.humidity = 88;
		STOCKHOLM.humidity = 78; HOKKAIDO.humidity = 72; NEPAL.humidity = 70; TIBET.humidity = 35;
		AMAZONAS.humidity = 85; CONGO_BASIN.humidity = 80; LONDON.humidity = 76; GULF_OF_ALASKA.humidity = 85;
		HUDSON_BAY.humidity = 78; MOSCOW.humidity = 78;
		SOUTHEAST_ALASKA.seasons(new Other(1.0, 2.0, 1.0, 3.0, 0.10, 0.60, 0.20, 0.22, 0.30, 0.0),
				0.30, 0.40, 0.45, 0.60, 0.85, 1.00, 0.95, 0.70, 0.35, 0.00, 0.05, 0.20);
		// November: rain nearly every day. July: sunshine day after day. June and August: dry, with a
		// marine layer most mornings
		SALISH_SEA.seasons(new Other(0.15, 0.4, 8.0, 14.0, 0.05, 0.30, 0.03, 0.90, 0.07, 0.10),
				0.15, 0.35, 0.40, 0.55, 0.70, 0.93, 1.00, 0.97, 0.75, 0.40, 0.00, 0.05);
		SALISH_SEA.patternByMonth = new double[] {0, 0, 0, 0.05, 0.15, 0.65, 0.12, 0.65, 0.30, 0.10, 0, 0};
		MIDWEST.seasons(new Other(0.5, 1.5, 2.0, 4.0, 0.20, 0.60, 0.05, 0.30, 0.25, 0.0),
				1.00, 0.90, 0.60, 0.40, 0.20, 0.00, 0.00, 0.00, 0.20, 0.40, 0.80, 1.00);
		MOJAVE.seasons(new Other(0.1, 0.2, 12.0, 16.0, 0.25, 0.55, 0.05, 0.98, 0.01, 0.0),
				0.90, 1.00, 0.70, 0.30, 0.10, 0.00, 0.15, 0.20, 0.10, 0.10, 0.30, 0.70);
		SCOTTISH_HIGHLANDS.seasons(new Other(0.25, 0.6, 1.0, 3.0, 0.10, 0.60, 0.50, 0.20, 0.50, 0.0),
				0.10, 0.30, 0.50, 0.80, 1.00, 0.90, 0.70, 0.60, 0.50, 0.30, 0.10, 0.00);
		// Summer: fewer, lighter rains, and sea fog on some late-summer days in the Faroes
		ICELAND_FAROES.seasons(new Other(0.5, 1.5, 1.0, 2.0, 0.10, 0.60, 0.30, 0.15, 0.20, 0.0),
				0.10, 0.20, 0.30, 0.60, 0.90, 1.00, 0.90, 0.80, 0.50, 0.20, 0.00, 0.00);
		ICELAND_FAROES.patternByMonth = new double[] {0, 0, 0, 0, 0.05, 0.15, 0.30, 0.35, 0.15, 0, 0, 0};
		MEDITERRANEAN.seasons(new Other(0.5, 1.5, 1.0, 4.0, 0.20, 0.80, 0.20, 0.40, 0.30, 0.0),
				1.00, 0.85, 0.60, 0.40, 0.15, 0.00, 0.00, 0.00, 0.10, 0.40, 0.80, 1.00);
		CALIFORNIA_COAST.seasons(new Other(0.5, 2.0, 2.0, 5.0, 0.20, 0.80, 0.15, 0.50, 0.25, 0.05),
				1.00, 0.90, 0.70, 0.40, 0.15, 0.00, 0.00, 0.00, 0.05, 0.25, 0.60, 0.90);
		CALIFORNIA_COAST.patternByMonth = new double[] {0, 0, 0.05, 0.20, 0.50, 0.80, 0.85, 0.80, 0.50, 0.20, 0, 0};
		FLORIDA.seasons(new Other(0.25, 0.75, 3.0, 7.0, 0.20, 0.60, 0.05, 0.65, 0.25, 0.05),
				1.00, 1.00, 0.90, 0.80, 0.50, 0.00, 0.00, 0.00, 0.00, 0.40, 0.80, 1.00);
		// The monsoon is July and August; May and June are the driest of all
		ARIZONA_MONSOON.seasons(new Other(0.15, 0.3, 10.0, 14.0, 0.20, 0.50, 0.05, 0.96, 0.03, 0.0),
				0.60, 0.60, 0.70, 0.90, 1.00, 0.90, 0.00, 0.00, 0.30, 0.80, 0.80, 0.60);
		ATACAMA.south = true;
		LIMA.south = true;
		// Summer (January to March): the gray lid lifts most days to hazy sun
		LIMA.seasons(new Other(0.1, 0.2, 6.0, 14.0, 0.04, 0.05, 0.0, 0.45, 0.30, 0.25),
				0.90, 1.00, 1.00, 0.70, 0.30, 0.00, 0.00, 0.00, 0.00, 0.20, 0.50, 0.75);
		DRAKE_PASSAGE.south = true;
		DRAKE_PASSAGE.seasons(new Other(2.0, 6.0, 1.0, 1.0, 0.15, 0.25, 0.30, 0.01, 0.06, 0.0),
				1.00, 1.00, 0.70, 0.40, 0.10, 0.00, 0.00, 0.00, 0.20, 0.40, 0.70, 0.90);
		PERTH.south = true;
		PERTH.seasons(new Other(0.1, 0.25, 15.0, 30.0, 0.20, 0.60, 0.02, 0.93, 0.05, 0.0),
				1.00, 1.00, 0.85, 0.60, 0.30, 0.05, 0.00, 0.05, 0.30, 0.55, 0.80, 0.95);
		FIORDLAND.south = true;
		FIORDLAND.seasons(new Other(2.0, 5.0, 1.0, 3.0, 0.30, 1.0, 0.50, 0.30, 0.30, 0.0),
				0.80, 1.00, 0.80, 0.50, 0.20, 0.00, 0.00, 0.10, 0.20, 0.30, 0.50, 0.60);
		JAKARTA.south = true;
		JAKARTA.tropical = true;
		JAKARTA.seasons(new Other(0.25, 0.5, 2.0, 5.0, 0.30, 0.80, 0.10, 0.55, 0.35, 0.35),
				0.00, 0.00, 0.20, 0.50, 0.70, 0.85, 1.00, 1.00, 0.90, 0.60, 0.30, 0.10);
		OUTBACK.south = true;
		OUTBACK.seasons(new Other(0.15, 0.5, 8.0, 16.0, 0.30, 0.80, 0.15, 0.94, 0.04, 0.40),
				1.00, 1.00, 0.70, 0.30, 0.10, 0.00, 0.00, 0.00, 0.00, 0.20, 0.50, 0.80);
		OLYMPIC_COAST.seasons(new Other(0.3, 1.0, 2.0, 5.0, 0.05, 0.40, 0.05, 0.45, 0.20, 0.60),
				0.05, 0.20, 0.30, 0.45, 0.65, 0.85, 1.00, 0.95, 0.70, 0.30, 0.00, 0.00);
		OLYMPIC_COAST.patternByMonth = new double[] {0.10, 0.10, 0.15, 0.25, 0.40, 0.55, 0.60, 0.65, 0.45, 0.25, 0.10, 0.10};

		// ---- Temperature: normal daily highs and lows by calendar month, °F (southern regions are
		// already summer in January). Rounded from each place's long-term station normals.
		// Ketchikan
		SOUTHEAST_ALASKA.temps(4, d(40, 42, 45, 50, 56, 61, 64, 65, 59, 51, 44, 41), d(31, 31, 33, 37, 42, 48, 52, 52, 48, 41, 35, 32));
		// Seattle
		SALISH_SEA.temps(4, d(48, 50, 54, 59, 65, 70, 76, 77, 71, 60, 52, 47), d(37, 37, 39, 42, 47, 52, 56, 56, 52, 46, 40, 36));
		// Des Moines: hot summers, hard winters, and big swings when fronts come through
		MIDWEST.temps(9, d(31, 36, 49, 62, 72, 82, 86, 84, 77, 64, 48, 35), d(15, 19, 30, 41, 52, 62, 67, 65, 56, 43, 31, 20));
		// Barstow and Daggett
		MOJAVE.temps(5, d(61, 65, 72, 79, 89, 99, 105, 103, 95, 82, 69, 60), d(36, 40, 45, 51, 60, 69, 75, 74, 66, 54, 42, 35));
		// Fort William
		SCOTTISH_HIGHLANDS.temps(4, d(45, 46, 49, 53, 59, 62, 65, 64, 60, 54, 49, 46), d(34, 34, 36, 38, 42, 47, 51, 50, 46, 41, 37, 34));
		// Reykjavik and Torshavn
		ICELAND_FAROES.temps(4, d(37, 37, 38, 42, 48, 53, 56, 55, 50, 44, 39, 37), d(30, 30, 30, 33, 38, 43, 47, 46, 42, 36, 32, 30));
		// Athens and Nice
		MEDITERRANEAN.temps(4, d(56, 57, 61, 66, 74, 82, 87, 87, 80, 72, 64, 58), d(43, 44, 47, 51, 58, 65, 70, 70, 64, 57, 50, 45));
		// San Francisco and Monterey: the warmest month is September, after the fog season
		CALIFORNIA_COAST.temps(3, d(58, 61, 63, 64, 66, 68, 68, 69, 71, 70, 64, 58), d(46, 48, 49, 50, 52, 54, 55, 56, 56, 54, 50, 46));
		// Tampa
		FLORIDA.temps(3, d(70, 73, 77, 82, 88, 90, 91, 91, 89, 85, 78, 73), d(53, 56, 60, 65, 71, 75, 76, 77, 75, 69, 61, 56));
		// Phoenix
		ARIZONA_MONSOON.temps(4, d(67, 71, 78, 86, 95, 105, 107, 105, 100, 89, 76, 66), d(46, 49, 54, 61, 70, 79, 85, 84, 78, 66, 53, 45));
		// Calama, inland: warm afternoons all year, near-freezing winter nights
		ATACAMA.temps(3, d(78, 78, 78, 77, 74, 72, 72, 73, 75, 77, 77, 78), d(46, 47, 45, 40, 35, 33, 32, 33, 36, 39, 41, 44));
		// Lima
		LIMA.temps(1.5, d(79, 81, 80, 77, 72, 67, 65, 64, 65, 67, 71, 76), d(67, 68, 67, 64, 61, 59, 58, 57, 57, 59, 62, 65));
		// Diego Ramirez and Cape Horn: cold sea air all year, sleet and snow in winter
		DRAKE_PASSAGE.temps(3, d(49, 49, 47, 45, 42, 40, 39, 40, 41, 43, 45, 47), d(42, 42, 41, 39, 36, 34, 33, 33, 34, 36, 38, 40));
		// Perth
		PERTH.temps(5, d(88, 89, 85, 78, 72, 66, 65, 66, 69, 73, 79, 84), d(64, 65, 62, 57, 52, 49, 47, 48, 50, 53, 57, 61));
		// Milford Sound
		FIORDLAND.temps(4, d(65, 66, 63, 59, 53, 49, 48, 51, 54, 57, 60, 63), d(50, 50, 48, 44, 40, 36, 34, 36, 39, 42, 45, 48));
		// Jakarta: the same every day of the year, give or take
		JAKARTA.temps(1.5, d(87, 87, 89, 90, 91, 90, 90, 91, 92, 92, 91, 89), d(76, 76, 77, 77, 77, 76, 75, 75, 76, 77, 77, 76));
		// Alice Springs
		OUTBACK.temps(6, d(97, 95, 90, 82, 73, 67, 67, 72, 81, 88, 93, 96), d(70, 69, 63, 54, 46, 41, 39, 42, 50, 59, 64, 68));
		// Forks and Quillayute
		OLYMPIC_COAST.temps(4, d(47, 49, 52, 56, 61, 64, 69, 70, 67, 58, 50, 46), d(35, 35, 36, 38, 42, 46, 50, 50, 46, 41, 37, 34));

		// ---- The second set of regions: seasons (toward the other season, January first) and temperatures
		// Stockholm: gray November and December, bright and sunny June and July
		STOCKHOLM.seasons(new Other(0.25, 0.75, 2.0, 5.0, 0.20, 0.70, 0.20, 0.60, 0.30, 0.0),
				0.20, 0.35, 0.55, 0.70, 0.90, 1.00, 1.00, 0.85, 0.60, 0.30, 0.00, 0.00);
		STOCKHOLM.temps(6, d(31, 32, 38, 49, 60, 68, 73, 70, 61, 49, 40, 34), d(24, 23, 27, 34, 43, 52, 57, 56, 48, 40, 33, 27));
		// Sapporo: snow every day or two from December to February; a pleasant summer
		HOKKAIDO.seasons(new Other(0.5, 1.5, 2.0, 5.0, 0.20, 0.80, 0.10, 0.50, 0.35, 0.0),
				0.00, 0.00, 0.20, 0.60, 0.90, 1.00, 0.90, 0.85, 0.80, 0.60, 0.20, 0.00);
		HOKKAIDO.temps(5, d(30, 32, 38, 52, 63, 71, 76, 79, 72, 61, 47, 35), d(18, 18, 25, 35, 45, 54, 62, 65, 57, 44, 33, 23));
		// Kathmandu: the dry, sunny winter, and storms building through spring into the monsoon
		// Lukla: the dry, mostly sunny winter (with a snow shower now and then), and afternoon clouds and
		// storms building through spring into the monsoon
		NEPAL.seasons(new Other(0.15, 0.4, 5.0, 10.0, 0.10, 0.40, 0.05, 0.55, 0.30, 0.10),
				1.00, 0.95, 0.85, 0.65, 0.30, 0.05, 0.00, 0.00, 0.15, 0.60, 0.90, 1.00);
		NEPAL.patternByMonth = new double[] {0.10, 0.15, 0.30, 0.45, 0.60, 0.75, 0.80, 0.80, 0.65, 0.30, 0.10, 0.08};
		// Lukla's 1991-2020 normals
		NEPAL.temps(4, d(43, 47, 52, 58, 61, 64, 64, 64, 63, 59, 53, 47), d(21, 23, 29, 38, 45, 52, 55, 54, 51, 41, 33, 27));
		// Lhasa: the summer monsoon, July and August, is the only real wet season
		TIBET.seasons(new Other(0.3, 0.7, 0.5, 2.0, 0.20, 0.60, 0.30, 0.40, 0.40, 0.60),
				0.00, 0.00, 0.05, 0.15, 0.30, 0.70, 1.00, 1.00, 0.60, 0.15, 0.00, 0.00);
		TIBET.temps(5, d(46, 50, 55, 61, 69, 75, 74, 72, 69, 62, 54, 48), d(14, 19, 26, 33, 41, 49, 50, 49, 45, 34, 23, 16));
		// Manaus: the drier, sunnier months are August to October
		AMAZONAS.south = true;
		AMAZONAS.tropical = true;
		AMAZONAS.seasons(new Other(0.2, 0.5, 2.0, 5.0, 0.20, 0.80, 0.25, 0.50, 0.40, 0.45),
				0.00, 0.00, 0.00, 0.05, 0.20, 0.50, 0.80, 1.00, 1.00, 0.80, 0.50, 0.20);
		AMAZONAS.temps(1.5, d(88, 88, 88, 88, 88, 89, 90, 92, 93, 93, 91, 89), d(74, 74, 74, 74, 74, 74, 73, 74, 75, 75, 75, 75));
		// Kinshasa: June to August, hardly a drop of rain under a gray lid
		CONGO_BASIN.south = true;
		CONGO_BASIN.tropical = true;
		CONGO_BASIN.seasons(new Other(0.05, 0.15, 10.0, 20.0, 0.05, 0.20, 0.02, 0.10, 0.35, 0.05),
				0.00, 0.00, 0.00, 0.00, 0.30, 0.85, 1.00, 0.95, 0.50, 0.10, 0.00, 0.00);
		CONGO_BASIN.temps(1.5, d(88, 89, 90, 90, 88, 84, 82, 84, 87, 88, 88, 87), d(72, 72, 72, 73, 72, 68, 65, 66, 69, 71, 72, 71));
		// London: brighter summers
		LONDON.seasons(new Other(0.25, 0.75, 2.0, 5.0, 0.15, 0.60, 0.15, 0.35, 0.40, 0.0),
				0.00, 0.10, 0.30, 0.55, 0.80, 0.95, 1.00, 0.90, 0.70, 0.40, 0.10, 0.00);
		LONDON.temps(4, d(47, 48, 53, 59, 65, 71, 75, 74, 68, 60, 52, 48), d(38, 37, 40, 43, 48, 54, 57, 57, 52, 47, 42, 39));
		// Kodiak: storms all fall and winter; a calmer, foggier summer
		GULF_OF_ALASKA.seasons(new Other(1.0, 2.5, 1.0, 3.0, 0.10, 0.50, 0.15, 0.20, 0.30, 0.0),
				0.10, 0.20, 0.35, 0.55, 0.80, 1.00, 1.00, 0.85, 0.50, 0.10, 0.00, 0.00);
		GULF_OF_ALASKA.patternByMonth = new double[] {0, 0, 0, 0.05, 0.20, 0.40, 0.45, 0.40, 0.15, 0, 0, 0};
		GULF_OF_ALASKA.temps(4, d(36, 36, 39, 44, 51, 57, 62, 63, 57, 47, 40, 37), d(26, 26, 28, 33, 39, 45, 50, 51, 45, 36, 30, 27));
		// Churchill: fog off the bay in early summer as the ice breaks up
		HUDSON_BAY.seasons(new Other(0.5, 1.5, 1.0, 3.0, 0.20, 0.60, 0.15, 0.35, 0.35, 0.0),
				0.00, 0.00, 0.10, 0.25, 0.50, 0.80, 1.00, 1.00, 0.70, 0.30, 0.00, 0.00);
		HUDSON_BAY.patternByMonth = new double[] {0, 0, 0, 0, 0.10, 0.35, 0.40, 0.30, 0.15, 0.05, 0, 0};
		HUDSON_BAY.temps(9, d(-9, -6, 5, 22, 38, 54, 65, 62, 48, 31, 12, -2), d(-24, -22, -13, 6, 26, 38, 49, 49, 38, 22, 0, -16));
		// Moscow: thunderstorms on hot summer afternoons
		MOSCOW.seasons(new Other(0.25, 0.75, 2.0, 5.0, 0.20, 0.80, 0.35, 0.55, 0.30, 0.0),
				0.10, 0.25, 0.45, 0.65, 0.90, 1.00, 1.00, 0.85, 0.55, 0.25, 0.00, 0.00);
		MOSCOW.patternByMonth = new double[] {0, 0, 0, 0, 0.10, 0.25, 0.30, 0.20, 0.05, 0, 0, 0};
		MOSCOW.temps(8, d(21, 23, 33, 50, 64, 71, 75, 71, 60, 47, 34, 25), d(12, 11, 19, 33, 44, 52, 56, 53, 44, 35, 26, 17));
	}

	private static double[] d(double... v) {
		return v;
	}

	/** For the shader: how much of each kind of fog to take away (0 keeps it all). */
	public static float fogCutDay() {
		return (float) (1.0 - DrizzleConfig.region.fogDay);
	}

	public static float fogCutMorning() {
		return (float) (1.0 - DrizzleConfig.region.fogMorning);
	}

	Region(String id, String label, double wetMin, double wetMax, double dryMin, double dryMax, double heavyMin, double heavyMax,
			double variability, double changeMinutes, double squalls, double sunnyChance, double partlyChance, String description) {
		this(id, label, wetMin, wetMax, dryMin, dryMax, heavyMin, heavyMax, variability, changeMinutes, squalls, sunnyChance, partlyChance,
				Pattern.NONE, 0.0, description);
	}

	Region(String id, String label, double wetMin, double wetMax, double dryMin, double dryMax, double heavyMin, double heavyMax,
			double variability, double changeMinutes, double squalls, double sunnyChance, double partlyChance,
			Pattern pattern, double patternChance, String description) {
		this.pattern = pattern;
		this.patternChance = patternChance;
		this.id = id;
		this.label = label;
		this.wetMin = wetMin;
		this.wetMax = wetMax;
		this.dryMin = dryMin;
		this.dryMax = dryMax;
		this.heavyMin = heavyMin;
		this.heavyMax = heavyMax;
		this.variability = variability;
		this.changeMinutes = changeMinutes;
		this.squalls = squalls;
		this.sunnyChance = sunnyChance;
		this.partlyChance = partlyChance;
		this.description = description;
	}

	/**
	 * How gray the region is over a year: the share of daylight hours under rain or gray sky (partly
	 * sunny skies count part way, storm afternoons count as mostly gray). Worked out by running each
	 * region's forecast for two years on three seeds; it orders the region screen.
	 */
	/** The share of daylight hours that are gray over a whole year (from the weather sim, seasons included). */
	double gray() {
		return switch (this) {
			case DRAKE_PASSAGE -> 0.992;
			case SOUTHEAST_ALASKA -> 0.832;
			case ICELAND_FAROES -> 0.869;
			case FIORDLAND -> 0.832;
			case LIMA -> 0.701;
			case SALISH_SEA -> 0.619;
			case SCOTTISH_HIGHLANDS -> 0.740;
			case CALIFORNIA_COAST -> 0.413;
			case JAKARTA -> 0.443;
			case MIDWEST -> 0.504;
			case FLORIDA -> 0.283;
			case PERTH -> 0.292;
			case ARIZONA_MONSOON -> 0.067;
			case ATACAMA -> 0.015;
			case MEDITERRANEAN -> 0.330;
			case MOJAVE -> 0.027;
			case OUTBACK -> 0.055;
			case OLYMPIC_COAST -> 0.778;
			case STOCKHOLM -> 0.624;
			case HOKKAIDO -> 0.652;
			case NEPAL -> 0.614;
			case TIBET -> 0.256;
			case AMAZONAS -> 0.541;
			case CONGO_BASIN -> 0.601;
			case LONDON -> 0.666;
			case GULF_OF_ALASKA -> 0.895;
			case HUDSON_BAY -> 0.623;
			case MOSCOW -> 0.667;
		};
	}

	/** Dry regions: Puget Overcast draws the grass summer-dry and brown. */
	boolean dryGrass() {
		return switch (this) {
			case PERTH, ARIZONA_MONSOON, ATACAMA, MEDITERRANEAN, MOJAVE, OUTBACK, TIBET -> true;
			default -> false;
		};
	}

	boolean hasSun() {
		return sunnyChance + partlyChance > 0.0 || (other != null && other.sunny() + other.partly() > 0.0);
	}

	/** Fill in the forecast sliders with this region's weather. */
	void apply() {
		DrizzleConfig.region = this;
		DrizzleConfig.wetMin = wetMin;
		DrizzleConfig.wetMax = wetMax;
		DrizzleConfig.dryMin = dryMin;
		DrizzleConfig.dryMax = dryMax;
		DrizzleConfig.heavyMin = heavyMin;
		DrizzleConfig.heavyMax = heavyMax;
		DrizzleConfig.variability = variability;
		DrizzleConfig.changeMinutes = changeMinutes;
		DrizzleConfig.squallFrequency = squalls;
	}

	Region next() {
		Region[] all = values();
		return all[(ordinal() + 1) % all.length];
	}

	static Region parse(String s) {
		if (s != null) {
			for (Region r : values()) if (r.id.equalsIgnoreCase(s.trim())) return r;
			// its earlier names
			if (s.trim().equalsIgnoreCase("patagonian_channels") || s.trim().equalsIgnoreCase("drakes_passage")) return DRAKE_PASSAGE;
		}
		return SOUTHEAST_ALASKA;
	}
}
