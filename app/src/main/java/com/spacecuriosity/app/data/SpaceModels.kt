package com.spacecuriosity.app.data

/** A part of a telescope or probe that the 3D viewer can fly to. Its place is in viewer.js under the same name. */
data class ModelPart(val name: String, val fact: String)

/** Where a model belongs in the 3D list, in the order of the filters above it. */
enum class ModelGroup(val label: String) {
    TELESCOPES("Telescopes"), STATIONS("Space stations"), MARS("Mars"), MOON("Moon"), GIANTS("Jupiter and Saturn"),
    MERCURY("Mercury"), SUN("Sun and space weather"), ASTEROIDS("Asteroids"), DEEP("Deep space"), SHIPS("Crew and cargo ships")
}

/** A telescope, rover or probe in the 3D viewer. The two stations are not here: what they show comes from the live feed. */
data class SpaceModel(
    /** The file name in assets/station3d/models. */
    val key: String,
    val name: String,
    val title: String,
    /** Telescope, Probe, Rover, Helicopter, Lander, Crew or Cargo: the picture on its card. */
    val kind: String,
    val summary: String,
    val lines: List<String>,
    val credit: String,
    val parts: List<ModelPart>,
    val group: ModelGroup,
    /** Its page on the website, when it has one. */
    val page: String? = null,
    /** The name in the list, where there is more room than in the switch. */
    val listName: String = name
)

object SpaceModels {
    private const val NASA = "Model: NASA, modified by Space Curiosity"
    private const val TIANGONG = "Based on “tianGong” by w29572227, CC BY 4.0, modified by Tiangong Explorer and Space Curiosity"
    private const val OWN = "Model: Space Curiosity, CC BY 4.0"

    val all = listOf(
        SpaceModel(
            "webb", "Webb", "James Webb Space Telescope", "Telescope", "Infrared space telescope",
            listOf("Launched Dec 25, 2021", "1.5 million km from Earth"), "Model: NASA",
            listOf(
                ModelPart("Primary mirror", "18 gold-coated segments, 6.5 m across"),
                ModelPart("Secondary mirror", "Sends the main mirror's light to the instruments"),
                ModelPart("Instruments", "Cameras and spectrographs that see infrared light"),
                ModelPart("Sunshield", "Five thin layers, about the size of a tennis court"),
                ModelPart("Solar panels", "On the warm side, always facing the Sun"),
                ModelPart("Momentum flap", "Balances the push of sunlight on the sunshield")
            ),
            ModelGroup.TELESCOPES, "/jwst/", "James Webb"
        ),
        SpaceModel(
            "hubble", "Hubble", "Hubble Space Telescope", "Telescope", "In orbit since 1990",
            listOf("Launched Apr 24, 1990", "In low Earth orbit"), "Model: NASA, modified by Space Curiosity",
            listOf(
                ModelPart("Aperture door", "Can close to keep sunlight off the mirror"),
                ModelPart("Antenna", "Sends data home through relay satellites"),
                ModelPart("Solar panels", "Astronauts fitted this set in 2002"),
                ModelPart("Instruments", "Cameras and spectrographs, behind a 2.4 m mirror")
            ),
            ModelGroup.TELESCOPES, "/hubble/"
        ),
        SpaceModel(
            "roman", "Roman", "Nancy Grace Roman Space Telescope", "Telescope", "Wide-field infrared telescope",
            listOf("Launched in 2026", "A Hubble-size mirror with a much wider view"),
            NASA, emptyList(), ModelGroup.TELESCOPES, "/roman/"
        ),
        SpaceModel(
            "chandra", "Chandra", "Chandra X-ray Observatory", "Telescope", "X-ray telescope",
            listOf("Launched Jul 23, 1999", "Sees X-rays from hot gas and black holes"),
            NASA, emptyList(), ModelGroup.TELESCOPES
        ),
        SpaceModel(
            "xmm-newton", "XMM-Newton", "XMM-Newton", "Telescope", "ESA X-ray telescope",
            listOf("Launched Dec 10, 1999", "Three X-ray telescopes side by side"),
            OWN, emptyList(), ModelGroup.TELESCOPES
        ),
        SpaceModel(
            "gaia", "Gaia", "Gaia", "Telescope", "Mapped the Milky Way",
            listOf("Launched Dec 19, 2013", "Measured nearly two billion stars"),
            OWN, emptyList(), ModelGroup.TELESCOPES
        ),
        SpaceModel(
            "tess", "TESS", "Transiting Exoplanet Survey Satellite", "Telescope", "Planet hunter",
            listOf("Launched Apr 18, 2018", "Watches bright stars for passing planets"),
            NASA, emptyList(), ModelGroup.TELESCOPES
        ),
        SpaceModel(
            "perseverance", "Perseverance", "Perseverance", "Rover", "Mars rover, Jezero Crater",
            listOf("Landed Feb 18, 2021", "Collects rock samples in Jezero Crater"),
            NASA, emptyList(), ModelGroup.MARS, "/mars/"
        ),
        SpaceModel(
            "ingenuity", "Ingenuity", "Ingenuity", "Helicopter", "Mars helicopter, Jezero Crater",
            listOf("First flew on Mars on Apr 19, 2021", "Made 72 flights, the last in January 2024"),
            NASA, emptyList(), ModelGroup.MARS, "/mars/"
        ),
        SpaceModel(
            "curiosity", "Curiosity", "Curiosity", "Rover", "Mars rover, Gale Crater",
            listOf("Landed in August 2012", "Climbing Mount Sharp in Gale Crater"),
            NASA, emptyList(), ModelGroup.MARS, "/mars/"
        ),
        SpaceModel(
            "mro", "MRO", "Mars Reconnaissance Orbiter", "Probe", "Mars orbiter",
            listOf("Launched Aug 12, 2005", "Its camera can see objects the size of a desk"),
            NASA, emptyList(), ModelGroup.MARS
        ),
        SpaceModel(
            "maven", "MAVEN", "MAVEN", "Probe", "Mars atmosphere orbiter",
            listOf("Launched Nov 18, 2013", "Built to learn how Mars lost its air"),
            NASA, emptyList(), ModelGroup.MARS
        ),
        SpaceModel(
            "mars-odyssey", "Mars Odyssey", "2001 Mars Odyssey", "Probe", "Mars orbiter",
            listOf("Launched Apr 7, 2001", "Found signs of ice under the surface of Mars"),
            NASA, emptyList(), ModelGroup.MARS
        ),
        SpaceModel(
            "mars-express", "Mars Express", "Mars Express", "Probe", "ESA Mars orbiter",
            listOf("Launched Jun 2, 2003", "Its long antennas are a radar that looks underground"),
            OWN, emptyList(), ModelGroup.MARS
        ),
        SpaceModel(
            "trace-gas-orbiter", "Trace Gas Orbiter", "ExoMars Trace Gas Orbiter", "Probe", "ESA Mars orbiter",
            listOf("Launched Mar 14, 2016", "Looks for methane and other rare gases"),
            OWN, emptyList(), ModelGroup.MARS
        ),
        SpaceModel(
            "hope", "Hope", "Hope, the Emirates Mars Mission", "Probe", "Mars weather orbiter",
            listOf("Launched in July 2020", "The first Mars mission of the United Arab Emirates"),
            OWN, emptyList(), ModelGroup.MARS
        ),
        SpaceModel(
            "escapade", "ESCAPADE", "ESCAPADE", "Probe", "Twin Mars orbiters",
            listOf("Launched Nov 13, 2025", "Two small spacecraft to study the space around Mars"),
            OWN, emptyList(), ModelGroup.MARS
        ),
        SpaceModel(
            "mmx", "MMX", "Martian Moons eXploration", "Probe", "Japanese mission to the moons of Mars",
            listOf("By the Japanese space agency, JAXA", "Built to bring back a piece of the moon Phobos"),
            OWN, emptyList(), ModelGroup.MARS
        ),
        SpaceModel(
            "orion", "Orion", "Orion", "Crew", "Artemis crew ship",
            listOf("Carried the Artemis II crew around the Moon in 2026", "Built to take four people"),
            "Model: NASA, service module by Space Curiosity", emptyList(), ModelGroup.MOON
        ),
        SpaceModel(
            "lro", "LRO", "Lunar Reconnaissance Orbiter", "Probe", "Moon mapper",
            listOf("Launched Jun 18, 2009", "Its pictures show the Apollo landing sites"),
            NASA, emptyList(), ModelGroup.MOON
        ),
        SpaceModel(
            "chandrayaan-3", "Chandrayaan-3", "Chandrayaan-3 lander", "Lander", "Indian Moon lander",
            listOf("Landed Aug 23, 2023", "The first landing near the south pole of the Moon"),
            OWN, emptyList(), ModelGroup.MOON
        ),
        SpaceModel(
            "chandrayaan-2", "Chandrayaan-2", "Chandrayaan-2 orbiter", "Probe", "Indian Moon orbiter",
            listOf("Launched Jul 22, 2019", "Maps the surface of the Moon and looks for water ice"),
            OWN, emptyList(), ModelGroup.MOON
        ),
        SpaceModel(
            "danuri", "Danuri", "Danuri", "Probe", "Korean Moon orbiter",
            listOf("Launched in August 2022", "The first Moon mission of South Korea"),
            OWN, emptyList(), ModelGroup.MOON
        ),
        SpaceModel(
            "capstone", "CAPSTONE", "CAPSTONE", "Probe", "Small Moon orbiter",
            listOf("Launched Jun 28, 2022", "Tested the orbit planned for the Gateway station"),
            OWN, emptyList(), ModelGroup.MOON
        ),
        SpaceModel(
            "juno", "Juno", "Juno", "Probe", "Jupiter orbiter",
            listOf("Launched Aug 5, 2011", "In orbit around Jupiter since July 2016"),
            NASA, emptyList(), ModelGroup.GIANTS, "/juno/"
        ),
        SpaceModel(
            "europa-clipper", "Europa Clipper", "Europa Clipper", "Probe", "Heading to Jupiter",
            listOf("Launched Oct 14, 2024", "Will study the icy moon Europa"),
            NASA, emptyList(), ModelGroup.GIANTS, "/europa-clipper/"
        ),
        SpaceModel(
            "cassini", "Cassini", "Cassini", "Probe", "Saturn orbiter, ended in 2017",
            listOf("Launched Oct 15, 1997", "Spent 13 years at Saturn"),
            NASA, emptyList(), ModelGroup.GIANTS, "/cassini/"
        ),
        SpaceModel(
            "bepicolombo", "BepiColombo", "BepiColombo", "Probe", "ESA Mercury orbiter",
            listOf("Launched in October 2018", "Built to orbit Mercury and map its surface"),
            OWN, emptyList(), ModelGroup.MERCURY
        ),
        SpaceModel(
            "parker", "Parker", "Parker Solar Probe", "Probe", "Flies through the Sun’s corona",
            listOf("Launched Aug 12, 2018", "A carbon heat shield keeps it cool"),
            NASA, emptyList(), ModelGroup.SUN, "/parker-solar-probe/"
        ),
        SpaceModel(
            "soho", "SOHO", "SOHO", "Probe", "Watches the Sun",
            listOf("Launched Dec 2, 1995", "Has found more than 5,000 comets"),
            NASA, emptyList(), ModelGroup.SUN
        ),
        SpaceModel(
            "stereo", "STEREO", "STEREO", "Probe", "Views the Sun from the side",
            listOf("Two spacecraft, launched in October 2006", "Gave the first view of the whole Sun at once"),
            NASA, emptyList(), ModelGroup.SUN
        ),
        SpaceModel(
            "ace", "ACE", "Advanced Composition Explorer", "Probe", "Solar wind monitor",
            listOf("Launched Aug 25, 1997", "Samples particles from the Sun before they reach Earth"),
            NASA, emptyList(), ModelGroup.SUN
        ),
        SpaceModel(
            "wind", "Wind", "Wind", "Probe", "Solar wind monitor",
            listOf("Launched Nov 1, 1994", "Measures the solar wind and its magnetic field"),
            NASA, emptyList(), ModelGroup.SUN
        ),
        SpaceModel(
            "dscovr", "DSCOVR", "Deep Space Climate Observatory", "Probe", "Space weather and Earth views",
            listOf("Launched Feb 11, 2015", "Watches the solar wind and the sunlit side of Earth"),
            NASA, emptyList(), ModelGroup.SUN
        ),
        SpaceModel(
            "imap", "IMAP", "IMAP", "Probe", "Maps the edge of the Sun’s bubble",
            listOf("Launched Sep 24, 2025", "Studies the boundary around the Solar System"),
            OWN, emptyList(), ModelGroup.SUN
        ),
        SpaceModel(
            "swfo-l1", "SOLAR-1", "SOLAR-1, launched as SWFO-L1", "Probe", "Space weather watch",
            listOf("Launched Sep 24, 2025", "Gives early warning of solar storms"),
            OWN, emptyList(), ModelGroup.SUN
        ),
        SpaceModel(
            "carruthers", "Carruthers", "Carruthers Geocorona Observatory", "Telescope", "Sees Earth’s outermost air",
            listOf("Launched Sep 24, 2025", "Takes ultraviolet pictures of the glow around Earth"),
            OWN, emptyList(), ModelGroup.SUN
        ),
        SpaceModel(
            "mms", "MMS", "Magnetospheric Multiscale", "Probe", "Four spacecraft around Earth",
            listOf("Launched in March 2015", "They fly in formation through Earth’s magnetic field"),
            NASA, emptyList(), ModelGroup.SUN
        ),
        SpaceModel(
            "themis", "THEMIS", "THEMIS", "Probe", "Studies the northern lights",
            listOf("Five spacecraft, launched Feb 17, 2007", "Traced what sets off the northern lights"),
            NASA, emptyList(), ModelGroup.SUN
        ),
        SpaceModel(
            "biosentinel", "BioSentinel", "BioSentinel", "Probe", "Yeast in deep space",
            listOf("Launched Nov 16, 2022, with Artemis I", "Carried yeast to test the effects of deep-space radiation"),
            OWN, emptyList(), ModelGroup.SUN
        ),
        SpaceModel(
            "psyche", "Psyche", "Psyche", "Probe", "Heading to a metal-rich asteroid",
            listOf("Launched Oct 13, 2023", "Travels to an asteroid that is also called Psyche"),
            OWN, emptyList(), ModelGroup.ASTEROIDS
        ),
        SpaceModel(
            "lucy", "Lucy", "Lucy", "Probe", "Trojan asteroid explorer",
            listOf("Launched Oct 16, 2021", "Will fly past asteroids that share Jupiter’s orbit"),
            OWN, emptyList(), ModelGroup.ASTEROIDS
        ),
        SpaceModel(
            "osiris-apex", "OSIRIS-APEX", "OSIRIS-APEX", "Probe", "Asteroid explorer",
            listOf("Launched Sep 8, 2016, as OSIRIS-REx", "Brought pieces of asteroid Bennu to Earth in 2023"),
            NASA, emptyList(), ModelGroup.ASTEROIDS
        ),
        SpaceModel(
            "hayabusa2", "Hayabusa2", "Hayabusa2", "Probe", "Japanese asteroid explorer",
            listOf("Launched in December 2014", "Brought pieces of asteroid Ryugu to Earth in 2020"),
            OWN, emptyList(), ModelGroup.ASTEROIDS
        ),
        SpaceModel(
            "new-horizons", "New Horizons", "New Horizons", "Probe", "Flew past Pluto",
            listOf("Launched Jan 19, 2006", "Passed Pluto in 2015 and Arrokoth in 2019"),
            NASA, emptyList(), ModelGroup.DEEP, "/new-horizons/"
        ),
        SpaceModel(
            "voyager", "Voyager", "Voyager 1 and 2", "Probe", "Interstellar probes",
            listOf("Twin probes, launched in 1977", "Both are now in interstellar space"), "Model: NASA",
            listOf(
                ModelPart("Dish", "3.7 m across, pointed at Earth"),
                ModelPart("Golden Record", "Sounds, music and pictures from Earth"),
                ModelPart("Cameras", "Voyager 1's took the Pale Blue Dot picture in 1990"),
                ModelPart("Power source", "Turns heat from plutonium into electricity"),
                ModelPart("Magnetometer boom", "13 m long, to measure magnetic fields")
            ),
            ModelGroup.DEEP, "/voyager-1/"
        ),
        SpaceModel(
            "crew-dragon", "Crew Dragon", "Crew Dragon", "Crew", "SpaceX crew ship",
            listOf("By SpaceX", "Has carried crews since May 2020"),
            OWN, emptyList(), ModelGroup.SHIPS
        ),
        SpaceModel(
            "soyuz", "Soyuz", "Soyuz", "Crew", "Russian crew ship",
            listOf("By Roscosmos", "Soyuz ships have carried crews since 1967"),
            OWN, emptyList(), ModelGroup.SHIPS
        ),
        SpaceModel(
            "starliner", "Starliner", "Starliner", "Crew", "Boeing crew ship",
            listOf("By Boeing", "First flew with a crew in June 2024"),
            OWN, emptyList(), ModelGroup.SHIPS
        ),
        SpaceModel(
            "shenzhou", "Shenzhou", "Shenzhou", "Crew", "Chinese crew ship",
            listOf("By China", "Has carried crews since 2003"),
            TIANGONG, emptyList(), ModelGroup.SHIPS
        ),
        SpaceModel(
            "mengzhou", "Mengzhou", "Mengzhou", "Crew", "China’s next crew ship",
            listOf("By China", "Designed for Tiangong and for the Moon"),
            OWN, emptyList(), ModelGroup.SHIPS
        ),
        SpaceModel(
            "cargo-dragon", "Cargo Dragon", "Cargo Dragon", "Cargo", "SpaceX cargo ship",
            listOf("By SpaceX", "Can bring experiments back to Earth"),
            OWN, emptyList(), ModelGroup.SHIPS
        ),
        SpaceModel(
            "cygnus", "Cygnus", "Cygnus", "Cargo", "US cargo ship",
            listOf("By Northrop Grumman", "First reached the space station in 2013"),
            OWN, emptyList(), ModelGroup.SHIPS
        ),
        SpaceModel(
            "progress", "Progress", "Progress", "Cargo", "Russian cargo ship",
            listOf("By Roscosmos", "Progress ships have flown since 1978"),
            OWN, emptyList(), ModelGroup.SHIPS
        ),
        SpaceModel(
            "htv-x", "HTV-X", "HTV-X", "Cargo", "Japanese cargo ship",
            listOf("By the Japanese space agency, JAXA", "First flew in October 2025"),
            OWN, emptyList(), ModelGroup.SHIPS
        ),
        SpaceModel(
            "dream-chaser", "Dream Chaser", "Dream Chaser", "Cargo", "US spaceplane",
            listOf("By Sierra Space", "Designed to land on a runway"),
            OWN, emptyList(), ModelGroup.SHIPS
        ),
        SpaceModel(
            "tianzhou", "Tianzhou", "Tianzhou", "Cargo", "Chinese cargo ship",
            listOf("By China", "First flew in 2017"),
            TIANGONG, emptyList(), ModelGroup.SHIPS
        ),
        SpaceModel(
            "qingzhou", "Qingzhou", "Qingzhou", "Cargo", "Small Chinese cargo ship",
            listOf("By China", "Designed to supply Tiangong"),
            OWN, emptyList(), ModelGroup.SHIPS
        ),
        SpaceModel(
            "haolong", "Haolong", "Haolong", "Cargo", "Chinese cargo spaceplane",
            listOf("By China", "Designed to land on a runway"),
            OWN, emptyList(), ModelGroup.SHIPS
        )
    )

    fun of(key: String): SpaceModel? = all.firstOrNull { it.key == key }
}
