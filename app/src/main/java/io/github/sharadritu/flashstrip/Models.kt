package io.github.sharadritu.flashstrip

import java.io.File

enum class CaptureMode(val label: String) {
    Photo("Photo"),
    Booth("Booth"),
}

fun captureSteps(mode: CaptureMode, timer: Int): List<Int> =
    when (mode) {
        CaptureMode.Photo -> listOf(timer)
        CaptureMode.Booth -> List(4) { 3 }
    }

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
    val leak: LightLeak = LightLeak.None,
    val grainEnabled: Boolean = true,
    val vignetteEnabled: Boolean = true,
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
