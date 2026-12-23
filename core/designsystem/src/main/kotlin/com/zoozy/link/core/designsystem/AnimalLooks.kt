package com.zoozy.link.core.designsystem

import androidx.compose.ui.graphics.Color

enum class FaceShape { ROUND, WIDE, TALL }
enum class Ears { NONE, ROUND, BIG_ROUND, POINTY, LONG, FLOPPY, COW, ANTLERS, TUFTS, SMALL, FINS }
enum class Muzzle { NONE, OVAL, SNOUT, BEAK, BILL, TRUNK, SMALL, BIG_NOSE }
enum class Eyes { DOT, SPARKLE, SLEEPY, OWL, PANDA, MASK, FROG }

enum class Extra {
    MANE, STRIPES, SPOTS, WHISKERS, WOOL, SPIKES, UNICORN_HORN, TUSKS, FLAME_CREST, FACE_MASK,
    FOREHEAD_STRIPE, CREST, DRAGON_HORNS, EYE_PATCH_WHITE, FRECKLES, TOOTHY, LEAF, FLUFF, BLUSH_HEART, GIRAFFE_HORNS, WINGS, TAIL,
}

/** Parametric description of an original Zoozy animal face. */
data class AnimalLook(
    val tile: Color,
    val face: Color,
    val shape: FaceShape = FaceShape.ROUND,
    val ears: Ears = Ears.ROUND,
    val earColor: Color = face,
    val innerEar: Color? = null,
    val muzzle: Muzzle = Muzzle.OVAL,
    val muzzleColor: Color = Color(0xFFFFF3E6),
    val nose: Color = Color(0xFF4A3346),
    val eyes: Eyes = Eyes.DOT,
    val cheeks: Color? = Color(0xFFFF9EB0),
    val accent: Color = Color(0xFF4A3346),
    val extras: Set<Extra> = emptySet(),
)

object AnimalLooks {
    private val pink = Color(0xFFFFB3C1)
    private val ink = Color(0xFF4A3346)
    private val cream = Color(0xFFFFF3E6)
    private val orangeBeak = Color(0xFFFFA43A)

    private val looks: Map<String, AnimalLook> = mapOf(
        // Farm Friends
        "cat" to AnimalLook(Color(0xFFFFD7A8), Color(0xFFFFA96B), ears = Ears.POINTY, innerEar = pink, extras = setOf(Extra.WHISKERS, Extra.FOREHEAD_STRIPE), accent = Color(0xFFE07F3F), eyes = Eyes.SPARKLE),
        "dog" to AnimalLook(Color(0xFFCFE8FF), Color(0xFFF3D6B1), ears = Ears.FLOPPY, earColor = Color(0xFFA7744B), extras = setOf(Extra.EYE_PATCH_WHITE), accent = Color(0xFFA7744B)),
        "bunny" to AnimalLook(Color(0xFFE6DBFF), Color(0xFFFFFFFF), ears = Ears.LONG, innerEar = pink, muzzleColor = Color(0xFFFFF0F3), extras = setOf(Extra.TOOTHY), eyes = Eyes.SPARKLE),
        "pig" to AnimalLook(Color(0xFFFFE0EC), Color(0xFFFFB6CB), ears = Ears.POINTY, innerEar = Color(0xFFFF8FB0), muzzle = Muzzle.SNOUT, muzzleColor = Color(0xFFFF8FB0), cheeks = Color(0xFFFF7FA3)),
        "cow" to AnimalLook(Color(0xFFDDF5E3), Color(0xFFFFFFFF), ears = Ears.COW, earColor = Color(0xFFFFFFFF), innerEar = pink, muzzle = Muzzle.SNOUT, muzzleColor = Color(0xFFFFC2CF), extras = setOf(Extra.SPOTS), accent = Color(0xFF3D2C3A)),
        "chick" to AnimalLook(Color(0xFFDDF3FF), Color(0xFFFFE066), ears = Ears.NONE, muzzle = Muzzle.BEAK, muzzleColor = orangeBeak, extras = setOf(Extra.CREST, Extra.WINGS), accent = Color(0xFFFFC21A)),
        "sheep" to AnimalLook(Color(0xFFD6F0FF), Color(0xFFFFE3D0), ears = Ears.FLOPPY, earColor = Color(0xFFF3C9AD), muzzle = Muzzle.SMALL, extras = setOf(Extra.WOOL), accent = Color(0xFFFFFFFF)),
        "mouse" to AnimalLook(Color(0xFFFFF0C2), Color(0xFFC9C3D6), ears = Ears.BIG_ROUND, innerEar = pink, muzzle = Muzzle.SMALL, muzzleColor = Color(0xFFE8E3F0), nose = Color(0xFFFF7FA3), extras = setOf(Extra.WHISKERS)),
        "duck" to AnimalLook(Color(0xFFCDEFFF), Color(0xFFFFF7D6), ears = Ears.NONE, muzzle = Muzzle.BILL, muzzleColor = orangeBeak, extras = setOf(Extra.CREST), accent = Color(0xFFFFE27A)),
        "hamster" to AnimalLook(Color(0xFFFFE3D3), Color(0xFFFFC98A), shape = FaceShape.WIDE, ears = Ears.SMALL, innerEar = pink, muzzleColor = Color(0xFFFFF5E8), extras = setOf(Extra.FLUFF), accent = Color(0xFFFFF5E8)),

        // Forest Pals
        "fox" to AnimalLook(Color(0xFFFFE5C8), Color(0xFFFF8A3D), ears = Ears.POINTY, earColor = Color(0xFFFF8A3D), innerEar = Color(0xFF5A3A30), muzzle = Muzzle.NONE, extras = setOf(Extra.FACE_MASK), accent = Color(0xFFFFF4EA), eyes = Eyes.SPARKLE),
        "bear" to AnimalLook(Color(0xFFFFEFD1), Color(0xFFB07A4F), ears = Ears.ROUND, innerEar = Color(0xFFE3B98F), muzzleColor = Color(0xFFE8C49D)),
        "raccoon" to AnimalLook(Color(0xFFE2E6F5), Color(0xFFA9A8B8), ears = Ears.POINTY, innerEar = Color(0xFF5E5A70), eyes = Eyes.MASK, muzzleColor = Color(0xFFF2F1F6), extras = setOf(Extra.FOREHEAD_STRIPE), accent = Color(0xFF5E5A70)),
        "owl" to AnimalLook(Color(0xFFE9E1FF), Color(0xFFA98563), ears = Ears.TUFTS, eyes = Eyes.OWL, muzzle = Muzzle.BEAK, muzzleColor = orangeBeak, extras = setOf(Extra.WINGS), accent = Color(0xFFE7D2B8)),
        "deer" to AnimalLook(Color(0xFFE6F6D9), Color(0xFFD19A66), ears = Ears.ANTLERS, earColor = Color(0xFF9C6B3F), innerEar = pink, muzzleColor = Color(0xFFF6E3CE), extras = setOf(Extra.FRECKLES), accent = Color(0xFFF6E3CE)),
        "hedgehog" to AnimalLook(Color(0xFFFFF0DB), Color(0xFFF5D7B5), ears = Ears.SMALL, earColor = Color(0xFFF5D7B5), muzzle = Muzzle.SMALL, extras = setOf(Extra.SPIKES), accent = Color(0xFF8E6248)),
        "frog" to AnimalLook(Color(0xFFFFF2CC), Color(0xFF7ED67E), shape = FaceShape.WIDE, ears = Ears.NONE, eyes = Eyes.FROG, muzzle = Muzzle.NONE, cheeks = Color(0xFFFF9EB0), accent = Color(0xFF5BB85B)),
        "squirrel" to AnimalLook(Color(0xFFFFE9D6), Color(0xFFD97B3A), ears = Ears.TUFTS, earColor = Color(0xFFD97B3A), muzzleColor = Color(0xFFFFE3C7), extras = setOf(Extra.TOOTHY, Extra.TAIL), accent = Color(0xFFFFE3C7)),
        "badger" to AnimalLook(Color(0xFFDCEFEA), Color(0xFF6E6A7C), ears = Ears.SMALL, earColor = Color(0xFF6E6A7C), innerEar = cream, muzzleColor = Color(0xFFF2F0F5), extras = setOf(Extra.FOREHEAD_STRIPE), accent = Color(0xFFFFFFFF)),
        "wolf" to AnimalLook(Color(0xFFDDE8FF), Color(0xFF9AA5BC), ears = Ears.POINTY, innerEar = Color(0xFFE7ECF5), muzzleColor = Color(0xFFF1F4FA), extras = setOf(Extra.FACE_MASK), accent = Color(0xFFF1F4FA), eyes = Eyes.SLEEPY),

        // Jungle Crew
        "lion" to AnimalLook(Color(0xFFFFF0B3), Color(0xFFFFCB6B), ears = Ears.ROUND, earColor = Color(0xFFFFCB6B), innerEar = Color(0xFFE9A13F), muzzleColor = Color(0xFFFFEBC4), extras = setOf(Extra.MANE), accent = Color(0xFFE48A2A)),
        "tiger" to AnimalLook(Color(0xFFFFE1C2), Color(0xFFFF9C40), ears = Ears.ROUND, innerEar = cream, muzzleColor = Color(0xFFFFF4E8), extras = setOf(Extra.STRIPES, Extra.WHISKERS), accent = Color(0xFF4A3346)),
        "monkey" to AnimalLook(Color(0xFFE5F7CF), Color(0xFF9C6A48), ears = Ears.BIG_ROUND, earColor = Color(0xFF9C6A48), innerEar = Color(0xFFF2C9A5), muzzle = Muzzle.OVAL, muzzleColor = Color(0xFFF2C9A5), extras = setOf(Extra.FACE_MASK), accent = Color(0xFFF2C9A5)),
        "panda" to AnimalLook(Color(0xFFDFF5E8), Color(0xFFFFFFFF), ears = Ears.ROUND, earColor = Color(0xFF3D3446), eyes = Eyes.PANDA, muzzleColor = Color(0xFFFFFFFF), extras = setOf(Extra.LEAF)),
        "elephant" to AnimalLook(Color(0xFFDFF0FF), Color(0xFFA9B8D6), shape = FaceShape.WIDE, ears = Ears.FLOPPY, earColor = Color(0xFF94A5C8), innerEar = pink, muzzle = Muzzle.TRUNK, muzzleColor = Color(0xFFA9B8D6)),
        "koala" to AnimalLook(Color(0xFFE8F4E0), Color(0xFFB4B9C8), shape = FaceShape.WIDE, ears = Ears.BIG_ROUND, innerEar = Color(0xFFF4F0F6), muzzle = Muzzle.BIG_NOSE, nose = Color(0xFF3D3446), extras = setOf(Extra.FLUFF), accent = Color(0xFFF4F0F6)),
        "giraffe" to AnimalLook(Color(0xFFFFF4D6), Color(0xFFFFD36B), shape = FaceShape.TALL, ears = Ears.SMALL, earColor = Color(0xFFFFD36B), innerEar = Color(0xFFE9A84A), muzzleColor = Color(0xFFFFE9B8), extras = setOf(Extra.SPOTS, Extra.GIRAFFE_HORNS), accent = Color(0xFFD98C3A)),
        "zebra" to AnimalLook(Color(0xFFFFE6F0), Color(0xFFFFFFFF), shape = FaceShape.TALL, ears = Ears.POINTY, innerEar = Color(0xFF4A3346), muzzleColor = Color(0xFF6B5B70), nose = Color(0xFF2E2433), extras = setOf(Extra.STRIPES, Extra.CREST), accent = Color(0xFF2E2433)),

        // Arctic Buddies
        "penguin" to AnimalLook(Color(0xFFD8F1FF), Color(0xFF3F4A6B), ears = Ears.NONE, muzzle = Muzzle.BEAK, muzzleColor = orangeBeak, extras = setOf(Extra.FACE_MASK, Extra.WINGS), accent = Color(0xFFFFFFFF)),
        "seal" to AnimalLook(Color(0xFFE1E9FF), Color(0xFFD5DDE8), shape = FaceShape.WIDE, ears = Ears.NONE, muzzleColor = Color(0xFFF2F5FA), extras = setOf(Extra.WHISKERS, Extra.FRECKLES), accent = Color(0xFF8D99AE), eyes = Eyes.SPARKLE),
        "polar" to AnimalLook(Color(0xFFDDF6FF), Color(0xFFFFFFFF), ears = Ears.ROUND, innerEar = Color(0xFFE3EDF5), muzzleColor = Color(0xFFF1F6FA), cheeks = Color(0xFFB9D9FF)),
        "walrus" to AnimalLook(Color(0xFFE7EDF5), Color(0xFFC9967A), shape = FaceShape.WIDE, ears = Ears.NONE, muzzleColor = Color(0xFFDDB49C), extras = setOf(Extra.TUSKS, Extra.WHISKERS), accent = Color(0xFF8A5E48), eyes = Eyes.SLEEPY),
        "arcticfox" to AnimalLook(Color(0xFFE6F0FF), Color(0xFFF7FAFF), ears = Ears.POINTY, innerEar = Color(0xFFCFDDF0), muzzle = Muzzle.NONE, nose = Color(0xFF3D3446), extras = setOf(Extra.FLUFF), accent = Color(0xFFDDE7F5), eyes = Eyes.SPARKLE, cheeks = Color(0xFFB9D9FF)),
        "orca" to AnimalLook(Color(0xFFCFF1F7), Color(0xFF2F3550), shape = FaceShape.WIDE, ears = Ears.FINS, earColor = Color(0xFF2F3550), muzzle = Muzzle.NONE, extras = setOf(Extra.EYE_PATCH_WHITE, Extra.FACE_MASK), accent = Color(0xFFFFFFFF)),

        // Mythic Wonders
        "unicorn" to AnimalLook(Color(0xFFFFE2F6), Color(0xFFFFFFFF), shape = FaceShape.TALL, ears = Ears.POINTY, innerEar = pink, muzzleColor = Color(0xFFFFEAF3), extras = setOf(Extra.UNICORN_HORN, Extra.MANE), accent = Color(0xFFB59CFF), eyes = Eyes.SPARKLE),
        "dragon" to AnimalLook(Color(0xFFDDF8E9), Color(0xFF6FD3A0), shape = FaceShape.WIDE, ears = Ears.FINS, earColor = Color(0xFF45B57F), muzzleColor = Color(0xFFB9F0D2), extras = setOf(Extra.DRAGON_HORNS, Extra.FRECKLES), accent = Color(0xFF45B57F), eyes = Eyes.SPARKLE),
        "phoenix" to AnimalLook(Color(0xFFFFE4D4), Color(0xFFFF7A59), ears = Ears.NONE, muzzle = Muzzle.BEAK, muzzleColor = Color(0xFFFFD23F), extras = setOf(Extra.FLAME_CREST, Extra.WINGS), accent = Color(0xFFFFC23F), eyes = Eyes.SPARKLE),
        "griffin" to AnimalLook(Color(0xFFFFF1D9), Color(0xFFF2E6D0), ears = Ears.TUFTS, earColor = Color(0xFFC49A5C), muzzle = Muzzle.BEAK, muzzleColor = Color(0xFFFFC23F), extras = setOf(Extra.WINGS, Extra.MANE), accent = Color(0xFFC49A5C)),
        "kitsune" to AnimalLook(Color(0xFFEDE3FF), Color(0xFFFFFFFF), ears = Ears.POINTY, earColor = Color(0xFFFFFFFF), innerEar = Color(0xFFB59CFF), muzzle = Muzzle.NONE, extras = setOf(Extra.FRECKLES, Extra.BLUSH_HEART), accent = Color(0xFFB59CFF), eyes = Eyes.SLEEPY, cheeks = Color(0xFFFF8FC8)),
        "yeti" to AnimalLook(Color(0xFFD9EEFF), Color(0xFF9FD3FF), ears = Ears.SMALL, earColor = Color(0xFFE9F5FF), muzzleColor = Color(0xFFE9F5FF), extras = setOf(Extra.FLUFF, Extra.TOOTHY), accent = Color(0xFFE9F5FF)),
    )

    private val fallbackPalette = listOf(Color(0xFFFFD7A8), Color(0xFFCFE8FF), Color(0xFFE6DBFF), Color(0xFFDDF5E3))

    fun look(animalId: String): AnimalLook =
        looks[animalId] ?: AnimalLook(fallbackPalette[(animalId.hashCode() and 0x7fffffff) % fallbackPalette.size], Color(0xFFFFC98A))

    val ids: Set<String> get() = looks.keys
}
