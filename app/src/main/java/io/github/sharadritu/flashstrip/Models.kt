package io.github.sharadritu.flashstrip

import java.io.File

enum class CaptureMode(val label: String) {
    Photo("Photo"),
    Booth("Booth"),
}

enum class ShotTimer(val label: String, val seconds: Int) {
    Off("Off", 0),
    Three("3 seconds", 3),
    Five("5 seconds", 5),
    Ten("10 seconds", 10),
}

data class CaptureTimers(
    val photo: ShotTimer = ShotTimer.Off,
    val booth: ShotTimer = ShotTimer.Three,
)

fun captureSteps(mode: CaptureMode, timer: ShotTimer): List<Int> =
    List(if (mode == CaptureMode.Booth) 4 else 1) { timer.seconds }

enum class PhotoRatio(val label: String, val ratio: Float) {
    Full("Full", 9f / 16),
    Portrait("3:4", .75f),
    Square("1:1", 1f),
    Landscape("4:3", 4f / 3),
    Wide("16:9", 16f / 9),
}

enum class PhotoFrame(val label: String) {
    None("No frame"),
    Print("Print"),
    Instant("Instant"),
}

enum class BoothOrientation(val label: String) {
    Vertical("Vertical"),
    Horizontal("Horizontal"),
}

enum class BoothFamily(val label: String) {
    Strip("Photo strip"),
    Grid("2 × 2"),
    Film("Film strip"),
    Postcard("Postcard");

    val layouts
        get() = BoothLayout.entries.filter { it.family == this }
}

// Only supported combinations exist: a square grid has no orientation state.
enum class BoothLayout(val family: BoothFamily, val orientation: BoothOrientation?) {
    Strip(BoothFamily.Strip, BoothOrientation.Vertical),
    HorizontalStrip(BoothFamily.Strip, BoothOrientation.Horizontal),
    Grid(BoothFamily.Grid, null),
    FilmStrip(BoothFamily.Film, BoothOrientation.Horizontal),
    VerticalFilmStrip(BoothFamily.Film, BoothOrientation.Vertical),
    Postcard(BoothFamily.Postcard, BoothOrientation.Vertical),
    LandscapePostcard(BoothFamily.Postcard, BoothOrientation.Horizontal);

    val label
        get() = family.label

    val isFilm
        get() = family == BoothFamily.Film

    fun withFamily(value: BoothFamily) =
        value.layouts.firstOrNull { it.orientation == orientation } ?: value.layouts.first()
}

enum class StickerSpot(val label: String) {
    TopLeft("Top left"),
    TopRight("Top right"),
    BottomLeft("Bottom left"),
    BottomRight("Bottom right"),
    GapOne("Gap 1"),
    GapTwo("Gap 2"),
    GapThree("Gap 3"),
}

enum class StickerDesign(val label: String) {
    Heart("Heart"),
    Star("Star"),
    Sparkles("Sparkles"),
    Flower("Flower"),
    Cherry("Cherries"),
    Bow("Bow"),
    Smile("Smile"),
    Rainbow("Rainbow"),
    Cloud("Cloud"),
    Sun("Sun"),
    Moon("Moon"),
    Butterfly("Butterfly"),
    Lightning("Lightning"),
    Planet("Planet"),
    Clover("Clover"),
    Camera("Camera"),
}

enum class FrameTone(val label: String, val argb: Int, val dark: Boolean = false) {
    Pearl("Pearl", 0xFFFFFBF6.toInt()),
    Pink("Pink", 0xFFF3CFDE.toInt()),
    Cherry("Cherry", 0xFFAA3454.toInt(), true),
    Butter("Butter", 0xFFF7E3A4.toInt()),
    Lilac("Lilac", 0xFFDDD5F4.toInt()),
    Sky("Sky", 0xFFBFD8EC.toInt()),
    Mint("Mint", 0xFFC5DBCC.toInt()),
    Ink("Ink", 0xFF30262D.toInt(), true),
}

enum class ExportSize(val label: String, val longEdge: Int) {
    Standard("Standard", 1600),
    Large("Large", 2400),
}

enum class Pose(val number: Int) {
    First(1),
    Second(2),
    Third(3),
    Fourth(4),
}

sealed interface PhotoSession {
    val sources: List<File>
}

data class SinglePhoto(
    val source: File,
) : PhotoSession {
    override val sources
        get() = listOf(source)
}

data class PhotoSequence(
    val first: File,
    val second: File,
    val third: File,
    val fourth: File,
) : PhotoSession {
    override val sources
        get() = listOf(first, second, third, fourth)

    fun replace(pose: Pose, file: File) =
        when (pose) {
            Pose.First -> copy(first = file)
            Pose.Second -> copy(second = file)
            Pose.Third -> copy(third = file)
            Pose.Fourth -> copy(fourth = file)
        }
}

data class EditOptions(
    val look: Look = Look.Original,
    val strength: Float = 1f,
    val layout: BoothLayout = BoothLayout.Strip,
    val border: FrameTone = FrameTone.Pearl,
    val ratio: PhotoRatio = PhotoRatio.Full,
    val frame: PhotoFrame = PhotoFrame.None,
    val stickers: Map<StickerSpot, StickerDesign> = emptyMap(),
    val size: ExportSize = ExportSize.Standard,
    val caption: String = "",
)

data class Draft(val photos: PhotoSession, val options: EditOptions)

sealed interface Screen {
    data object Camera : Screen

    data class Review(val draft: Draft) : Screen

    data class Retake(val photos: PhotoSequence, val options: EditOptions, val pose: Pose) : Screen
}

fun singleFrameRatio(options: EditOptions) =
    if (options.frame == PhotoFrame.Instant) 1f else options.ratio.ratio

fun shortCaption(value: String): String =
    value.substring(
        0,
        value.offsetByCodePoints(0, minOf(36, value.codePointCount(0, value.length))),
    )
