package com.spacecuriosity.app.data

/** A part of a telescope or probe that the 3D viewer can fly to. Its place is in viewer.js under the same name. */
data class ModelPart(val name: String, val fact: String)

/** A telescope or probe in the 3D viewer. The two stations are not here: what they show comes from the live feed. */
data class SpaceModel(
    /** The file name in assets/station3d/models. */
    val key: String,
    val name: String,
    val title: String,
    /** Telescope or Probe. */
    val kind: String,
    val summary: String,
    val lines: List<String>,
    val credit: String,
    val parts: List<ModelPart>
)

object SpaceModels {
    val all = listOf(
        SpaceModel(
            "webb", "Webb", "James Webb Space Telescope", "Telescope", "Space telescope, 1.5 million km away",
            listOf("Launched Dec 25, 2021", "1.5 million km from Earth"), "Model: NASA",
            listOf(
                ModelPart("Primary mirror", "18 gold-coated segments, 6.5 m across"),
                ModelPart("Secondary mirror", "Sends the main mirror's light to the instruments"),
                ModelPart("Instruments", "Cameras and spectrographs that see infrared light"),
                ModelPart("Sunshield", "Five thin layers, about the size of a tennis court"),
                ModelPart("Solar panels", "On the warm side, always facing the Sun"),
                ModelPart("Momentum flap", "Balances the push of sunlight on the sunshield")
            )
        ),
        SpaceModel(
            "hubble", "Hubble", "Hubble Space Telescope", "Telescope", "Space telescope",
            listOf("Launched Apr 24, 1990", "In low Earth orbit"), "Model: NASA, modified by Space Curiosity",
            listOf(
                ModelPart("Aperture door", "Can close to keep sunlight off the mirror"),
                ModelPart("Antenna", "Sends data home through relay satellites"),
                ModelPart("Solar panels", "Astronauts fitted this set in 2002"),
                ModelPart("Instruments", "Cameras and spectrographs, behind a 2.4 m mirror")
            )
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
            )
        )
    )

    fun of(key: String): SpaceModel? = all.firstOrNull { it.key == key }
}
