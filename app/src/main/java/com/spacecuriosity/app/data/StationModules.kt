package com.spacecuriosity.app.data

/** One module of a station. */
data class StationModule(
    val name: String,
    val role: String,
    val builtBy: String,
    /** Launch date in UTC, yyyy-MM-dd. */
    val launched: String,
    val about: String,
    val size: String? = null
)

/** Module facts, the same text as the website's 3D station viewer (checked there on Dec 21, 2026). */
object StationModules {
    fun of(station: String): List<StationModule> = if (station == "tiangong") tiangong else iss

    private val iss = listOf(
        StationModule(
            "Zarya", "First module", "Roscosmos, funded by NASA", "1998-11-20",
            "The first piece of the station in orbit. It supplied power, communications and steering in the early days. Today it is mostly used for storage."
        ),
        StationModule(
            "Unity", "Connecting node", "NASA", "1998-12-04",
            "The first American module. Its six docking points join the Russian and American halves of the station, and Cygnus cargo ships often attach underneath."
        ),
        StationModule(
            "Zvezda", "Living quarters and control", "Roscosmos", "2000-07-12",
            "The heart of the Russian side: living quarters, life support, power and flight control. Its engines can also raise the station’s orbit."
        ),
        StationModule(
            "Destiny", "Research laboratory", "NASA", "2001-02-07",
            "The main American laboratory. Crews run experiments here in biology, physics, materials and human health."
        ),
        StationModule(
            "Quest", "Spacewalk airlock", "NASA", "2001-07-12",
            "The door to outer space. Astronauts put on their spacesuits here and leave from it for spacewalks."
        ),
        StationModule(
            "Harmony", "Connecting node", "NASA, built in Europe", "2007-10-23",
            "The crossroads at the front of the station. It links Destiny, Columbus and Kibo, and crew ships such as Dragon dock to it."
        ),
        StationModule(
            "Columbus", "Research laboratory", "ESA", "2008-02-07",
            "Europe’s laboratory. It has room for experiments inside, and platforms outside for studies that need open space."
        ),
        StationModule(
            "Kibo", "Research laboratory", "JAXA", "2008-05-31",
            "Japan’s laboratory, and the largest on the station. It has its own airlock and robotic arm, plus an outdoor platform for experiments in open space. Its storage room flew first, in March 2008, and the platform followed in 2009."
        ),
        StationModule(
            "Poisk", "Docking port and airlock", "Roscosmos", "2009-11-10",
            "A small module on top of Zvezda. It gives Soyuz and Progress ships a place to dock, and has served as an airlock for Russian spacewalks."
        ),
        StationModule(
            "Tranquility", "Life support and exercise", "NASA, built in Europe", "2010-02-08",
            "Holds much of the life-support equipment, a toilet and exercise machines. The Cupola, Leonardo and BEAM are all attached to it."
        ),
        StationModule(
            "Cupola", "Observation dome", "NASA, built in Europe", "2010-02-08",
            "The station’s best view: seven windows facing Earth. Crews watch the planet from here and guide the robotic arm."
        ),
        StationModule(
            "Rassvet", "Docking port and storage", "Roscosmos", "2010-05-14",
            "A docking port and storage room under Zarya, used by visiting Soyuz and Progress ships."
        ),
        StationModule(
            "Leonardo", "Storage room", "NASA, built in Italy", "2011-02-24",
            "The station’s storage room. It used to travel to orbit and back inside the Space Shuttle before it was left here for good."
        ),
        StationModule(
            "BEAM", "Expandable module", "Bigelow Aerospace for NASA", "2016-04-08",
            "An experiment that worked: a soft module launched folded up, then expanded in orbit. It is now used for storage."
        ),
        StationModule(
            "Nauka", "Research laboratory", "Roscosmos", "2021-07-21",
            "Russia’s main laboratory, below Zvezda. It carries the European Robotic Arm on its side."
        ),
        StationModule(
            "Prichal", "Docking hub", "Roscosmos", "2021-11-24",
            "A ball-shaped docking hub at the bottom of the station. Soyuz crews arrive here."
        )
    )

    private val tiangong = listOf(
        StationModule(
            "Tianhe", "Core module", "CMSA", "2021-04-29",
            "The centre of the station. The crew lives here, and it handles control, power and life support. Its round hub at the front holds the docking ports and both laboratories.",
            size = "16.6 m long"
        ),
        StationModule(
            "Wentian", "Laboratory and airlock", "CMSA", "2022-07-24",
            "A science laboratory with the airlock used for spacewalks. It can back up some of Tianhe’s control functions, and has its own 5-metre robotic arm.",
            size = "17.9 m long"
        ),
        StationModule(
            "Mengtian", "Laboratory and cargo airlock", "CMSA", "2022-10-31",
            "A science laboratory with an airlock for moving experiments in and out. It can also release very small satellites into orbit.",
            size = "17.9 m long"
        )
    )
}
