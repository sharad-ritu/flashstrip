package io.github.sharadritu.flashstrip

import java.util.UUID
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

enum class StickerPack(val label: String, val asset: String) {
    Cuties("Cuties", "stickers/cuties.png"),
    Sweets("Sweets", "stickers/sweets.png"),
    Sips("Sips", "stickers/sips.png"),
    Fruit("Fruit", "stickers/fruit.png"),
    Love("Love", "stickers/love.png"),
    Blooms("Blooms", "stickers/blooms.png"),
    Travel("Getaways", "stickers/travel.png"),
    Cozy("Cozy", "stickers/cozy.png"),
}

enum class StickerDesign(val label: String, val pack: StickerPack, val cell: Int) {
    StrawberryBunny("Strawberry bunny", StickerPack.Cuties, 0),
    DonutDuck("Donut duck", StickerPack.Cuties, 1),
    SushiCat("Sushi cat", StickerPack.Cuties, 2),
    RamenCat("Ramen cat", StickerPack.Cuties, 3),
    SleepySloth("Sleepy sloth", StickerPack.Cuties, 4),
    CoffeeKoala("Coffee koala", StickerPack.Cuties, 5),
    AvocadoHamster("Avocado hamster", StickerPack.Cuties, 6),
    CozyPenguin("Cozy penguin", StickerPack.Cuties, 7),
    LittleFox("Little fox", StickerPack.Cuties, 8),
    HugPanda("Heart-hug panda", StickerPack.Cuties, 9),
    MushroomFrog("Mushroom frog", StickerPack.Cuties, 10),
    GiftPuppy("Gift puppy", StickerPack.Cuties, 11),
    StrawberryDonut("Strawberry donut", StickerPack.Sweets, 0),
    Pancakes("Berry pancakes", StickerPack.Sweets, 1),
    CherryCupcake("Cherry cupcake", StickerPack.Sweets, 2),
    Macarons("Pastel macarons", StickerPack.Sweets, 3),
    StrawberryCake("Strawberry cake", StickerPack.Sweets, 4),
    Sundae("Ice cream sundae", StickerPack.Sweets, 5),
    Cookie("Chocolate cookie", StickerPack.Sweets, 6),
    Croissant("Butter croissant", StickerPack.Sweets, 7),
    HeartWaffle("Heart waffle", StickerPack.Sweets, 8),
    Mochi("Mochi trio", StickerPack.Sweets, 9),
    Candy("Wrapped candy", StickerPack.Sweets, 10),
    LemonTart("Lemon tart", StickerPack.Sweets, 11),
    StrawberryMilk("Strawberry milk", StickerPack.Sips, 0),
    BobaTea("Pink boba", StickerPack.Sips, 1),
    Matcha("Matcha latte", StickerPack.Sips, 2),
    IcedCoffee("Iced coffee", StickerPack.Sips, 3),
    PeachSoda("Peach soda", StickerPack.Sips, 4),
    OrangeJuice("Orange juice", StickerPack.Sips, 5),
    CherryShake("Cherry milkshake", StickerPack.Sips, 6),
    Lemonade("Lemonade", StickerPack.Sips, 7),
    Cocoa("Cozy cocoa", StickerPack.Sips, 8),
    SodaFloat("Soda float", StickerPack.Sips, 9),
    Smoothie("Berry smoothie", StickerPack.Sips, 10),
    Teapot("Floral teapot", StickerPack.Sips, 11),
    Strawberry("Strawberry", StickerPack.Fruit, 0),
    Cherry("Cherries", StickerPack.Fruit, 1),
    Peach("Blushing peach", StickerPack.Fruit, 2),
    Avocado("Happy avocado", StickerPack.Fruit, 3),
    Orange("Orange blossom", StickerPack.Fruit, 4),
    Lemon("Floral lemon", StickerPack.Fruit, 5),
    Watermelon("Watermelon", StickerPack.Fruit, 6),
    Grapes("Lavender grapes", StickerPack.Fruit, 7),
    Pineapple("Pineapple bow", StickerPack.Fruit, 8),
    Blueberries("Blueberries", StickerPack.Fruit, 9),
    Apple("Pink apple", StickerPack.Fruit, 10),
    Pear("Little pear", StickerPack.Fruit, 11),
    Heart("Cherry heart", StickerPack.Love, 0),
    SparkleHeart("Sparkle heart", StickerPack.Love, 1),
    RibbonHeart("Ribbon heart", StickerPack.Love, 2),
    HeartBubble("Heart bubble", StickerPack.Love, 3),
    Bow("Satin bow", StickerPack.Love, 4),
    LoveLetter("Love letter", StickerPack.Love, 5),
    HeartLock("Heart lock", StickerPack.Love, 6),
    Bracelets("Friendship bracelets", StickerPack.Love, 7),
    HeartTickets("Heart tickets", StickerPack.Love, 8),
    LovePotion("Love potion", StickerPack.Love, 9),
    HeartGlasses("Heart sunglasses", StickerPack.Love, 10),
    DoubleHearts("String of hearts", StickerPack.Love, 11),
    Flower("Pink daisy", StickerPack.Blooms, 0),
    DaisyBouquet("Daisy bouquet", StickerPack.Blooms, 1),
    CherryBlossom("Cherry blossom", StickerPack.Blooms, 2),
    Sunflower("Sunflower", StickerPack.Blooms, 3),
    Wildflowers("Wildflower jar", StickerPack.Blooms, 4),
    Tulips("Tulip trio", StickerPack.Blooms, 5),
    Butterfly("Pastel butterfly", StickerPack.Blooms, 6),
    Clover("Lucky clover", StickerPack.Blooms, 7),
    Lavender("Lavender sprigs", StickerPack.Blooms, 8),
    Cactus("Flowering cactus", StickerPack.Blooms, 9),
    Mushrooms("Woodland mushrooms", StickerPack.Blooms, 10),
    Dandelion("Dandelion", StickerPack.Blooms, 11),
    Camera("Pink instant camera", StickerPack.Travel, 0),
    FlowerCar("Flower car", StickerPack.Travel, 1),
    CamperVan("Pastel camper", StickerPack.Travel, 2),
    PaperPlane("Paper airplane", StickerPack.Travel, 3),
    AirplaneWindow("Window seat", StickerPack.Travel, 4),
    BoardingPass("Boarding passes", StickerPack.Travel, 5),
    Passport("Pink passport", StickerPack.Travel, 6),
    Globe("Little globe", StickerPack.Travel, 7),
    Seashell("Seashell pearls", StickerPack.Travel, 8),
    PhotoPrint("Floral photo print", StickerPack.Travel, 9),
    Balloons("Pastel balloons", StickerPack.Travel, 10),
    Rainbow("Daisy rainbow", StickerPack.Travel, 11),
    Sun("Smiling sun", StickerPack.Cozy, 0),
    Moon("Crescent moon", StickerPack.Cozy, 1),
    Cloud("Cloud charms", StickerPack.Cozy, 2),
    Star("Ribbon star", StickerPack.Cozy, 3),
    Sparkles("Little sparkles", StickerPack.Cozy, 4),
    Smile("Happy face", StickerPack.Cozy, 5),
    Planet("Ringed planet", StickerPack.Cozy, 6),
    Lightning("Pink lightning", StickerPack.Cozy, 7),
    Cassette("Floral cassette", StickerPack.Cozy, 8),
    Headphones("Pink headphones", StickerPack.Cozy, 9),
    Book("Book and tea", StickerPack.Cozy, 10),
    FloralHat("Daisy hat", StickerPack.Cozy, 11),
}

@JvmInline
value class StickerId(val value: String) {
    companion object {
        fun create() = StickerId(UUID.randomUUID().toString())
    }
}

/** Centers are fractions of the finished image; size is a fraction of its shorter edge. */
data class StickerTransform(
    val x: Float = .5f,
    val y: Float = .5f,
    val size: Float = .30f,
    val rotation: Float = 0f,
) {
    init {
        require(x.isFinite() && x in 0f..1f && y.isFinite() && y in 0f..1f)
        require(size.isFinite() && size in .06f..4f && rotation.isFinite())
    }

    fun gesture(
        width: Float,
        height: Float,
        pivot: StickerPoint,
        pan: StickerPoint,
        zoom: Float,
        degrees: Float,
    ): StickerTransform {
        val center = StickerPoint(x * width, y * height)
        val resized = (size * zoom).coerceIn(.06f, 4f)
        val appliedZoom = resized / size
        val offset =
            rotatePoint(
                StickerPoint(
                    (center.x - pivot.x) * appliedZoom,
                    (center.y - pivot.y) * appliedZoom,
                ),
                degrees,
            )
        return copy(
            x = ((pivot.x + offset.x + pan.x) / width).coerceIn(0f, 1f),
            y = ((pivot.y + offset.y + pan.y) / height).coerceIn(0f, 1f),
            size = resized,
            rotation = ((rotation + degrees + 180f) % 360f + 360f) % 360f - 180f,
        )
    }
}

data class PlacedSticker(
    val design: StickerDesign,
    val transform: StickerTransform = StickerTransform(),
    val id: StickerId = StickerId.create(),
)

data class StickerPoint(val x: Float, val y: Float)

fun rotatePoint(point: StickerPoint, degrees: Float): StickerPoint {
    val radians = Math.toRadians(degrees.toDouble())
    val c = cos(radians).toFloat()
    val s = sin(radians).toFloat()
    return StickerPoint(point.x * c - point.y * s, point.x * s + point.y * c)
}

fun stickerBounds(sticker: PlacedSticker, width: Float, height: Float, aspect: Float): PhotoRect {
    val edge = min(width, height) * sticker.transform.size
    val w = edge * min(1f, aspect)
    val h = edge * min(1f, 1f / aspect)
    return PhotoRect(
        sticker.transform.x * width - w / 2,
        sticker.transform.y * height - h / 2,
        w,
        h,
    )
}

fun stickerContains(
    sticker: PlacedSticker,
    point: StickerPoint,
    width: Float,
    height: Float,
    aspect: Float,
    padding: Float = 0f,
): Boolean {
    val bounds = stickerBounds(sticker, width, height, aspect)
    val local =
        rotatePoint(
            StickerPoint(
                point.x - sticker.transform.x * width,
                point.y - sticker.transform.y * height,
            ),
            -sticker.transform.rotation,
        )
    return abs(local.x) <= bounds.width / 2 + padding && abs(local.y) <= bounds.height / 2 + padding
}

fun fittedPhoto(
    width: Float,
    height: Float,
    availableWidth: Float,
    availableHeight: Float,
): PhotoRect {
    val scale = min(availableWidth / width, availableHeight / height)
    val w = width * scale
    val h = height * scale
    return PhotoRect((availableWidth - w) / 2, (availableHeight - h) / 2, w, h)
}
