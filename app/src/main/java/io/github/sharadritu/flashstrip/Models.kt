package io.github.sharadritu.flashstrip

import java.io.File

enum class Look(val label: String, val description: String, val swatch: Long) {
    Digicam("Digicam", "Cool colors, crisp contrast", 0xFFABCEF0),
    WarmFilm("Warm film", "Golden tones, soft grain", 0xFFE9B786),
    Monochrome("Black & white", "Silver tones, fine grain", 0xFFBABAC7);

    val matrix: FloatArray
        get() =
            when (this) {
                Digicam ->
                    floatArrayOf(
                        1.12f,
                        0f,
                        0f,
                        0f,
                        -12f,
                        0f,
                        1.07f,
                        0f,
                        0f,
                        -6f,
                        0f,
                        0f,
                        1.14f,
                        0f,
                        0f,
                        0f,
                        0f,
                        0f,
                        1f,
                        0f,
                    )
                WarmFilm ->
                    floatArrayOf(
                        .98f,
                        .08f,
                        .02f,
                        0f,
                        9f,
                        .03f,
                        .93f,
                        .02f,
                        0f,
                        5f,
                        .02f,
                        .07f,
                        .82f,
                        0f,
                        8f,
                        0f,
                        0f,
                        0f,
                        1f,
                        0f,
                    )
                Monochrome ->
                    floatArrayOf(
                        .253f,
                        .851f,
                        .086f,
                        0f,
                        -14f,
                        .253f,
                        .851f,
                        .086f,
                        0f,
                        -14f,
                        .253f,
                        .851f,
                        .086f,
                        0f,
                        -14f,
                        0f,
                        0f,
                        0f,
                        1f,
                        0f,
                    )
            }
}

enum class CaptureMode {
    Photo,
    Booth,
}

enum class BoothLayout(val label: String) {
    Strip("Photo strip"),
    Grid("2 × 2"),
}

enum class FrameTone(val label: String, val argb: Int) {
    Pearl("Pearl", 0xFFFFFBF6.toInt()),
    Pink("Pink", 0xFFF3CFDE.toInt()),
    Lilac("Lilac", 0xFFDDD5F4.toInt()),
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

data class BoothPhotos(
    val first: File,
    val second: File,
    val third: File,
    val fourth: File,
    override val createdAt: Long = System.currentTimeMillis(),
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
    val look: Look = Look.Digicam,
    val layout: BoothLayout = BoothLayout.Strip,
    val border: FrameTone = FrameTone.Pearl,
    val size: ExportSize = ExportSize.Standard,
    val timestamp: Boolean = false,
    val caption: String = "",
)

data class Draft(val photos: PhotoSession, val options: EditOptions)

sealed interface Screen {
    data object Camera : Screen

    data class Review(val draft: Draft) : Screen

    data class Retake(val photos: BoothPhotos, val options: EditOptions, val pose: Pose) : Screen
}
