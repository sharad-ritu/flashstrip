package io.github.sharadritu.flashstrip

import java.io.File

enum class CaptureMode(val label: String, val description: String) {
    Photo("Photo", "One frame, your way"),
    Booth("Booth", "Four poses, three seconds for each"),
    Burst("Burst", "Four quick shots in one collage"),
    Double("Double", "Layer two photos into one"),
}

data class CaptureStep(val countdownSeconds: Int, val pauseMillis: Long = 0)

fun captureSteps(mode: CaptureMode, timer: Int): List<CaptureStep> =
    when (mode) {
        CaptureMode.Photo,
        CaptureMode.Double -> listOf(CaptureStep(timer))
        CaptureMode.Booth -> List(4) { CaptureStep(3) }
        CaptureMode.Burst ->
            List(4) { CaptureStep(if (it == 0) timer else 0, if (it == 0) 0 else 180) }
    }

enum class PhotoRatio(val label: String, val ratio: Float) {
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

enum class BoothLayout(val label: String) {
    Strip("Photo strip"),
    Grid("2 × 2"),
    FilmStrip("Film strip"),
    Postcard("Postcard"),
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

enum class LightLeak(val label: String) {
    None("Off"),
    Amber("Amber"),
    Rose("Rose"),
    Prism("Prism"),
}

enum class ExposureBlend(val label: String) {
    Soft("Soft blend"),
    Screen("Lighten"),
    Multiply("Darken"),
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

enum class SequenceKind {
    Booth,
    Burst,
}

sealed interface PhotoSession {
    val createdAt: Long
    val sources: List<File>
}

data class SinglePhoto(
    val source: File,
    override val createdAt: Long = System.currentTimeMillis(),
) : PhotoSession {
    override val sources
        get() = listOf(source)
}

data class PhotoSequence(
    val first: File,
    val second: File,
    val third: File,
    val fourth: File,
    override val createdAt: Long = System.currentTimeMillis(),
    val kind: SequenceKind = SequenceKind.Booth,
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

data class DoubleExposure(
    val first: File,
    val second: File,
    override val createdAt: Long = System.currentTimeMillis(),
) : PhotoSession {
    override val sources
        get() = listOf(first, second)
}

data class EditOptions(
    val look: Look = Look.Digicam,
    val strength: Float = 1f,
    val layout: BoothLayout = BoothLayout.Strip,
    val border: FrameTone = FrameTone.Pearl,
    val ratio: PhotoRatio = PhotoRatio.Portrait,
    val frame: PhotoFrame = PhotoFrame.None,
    val leak: LightLeak = LightLeak.None,
    val grainEnabled: Boolean = true,
    val vignetteEnabled: Boolean = true,
    val blend: ExposureBlend = ExposureBlend.Soft,
    val exposureBalance: Float = .5f,
    val size: ExportSize = ExportSize.Standard,
    val timestamp: Boolean = false,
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
