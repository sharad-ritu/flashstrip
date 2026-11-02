package io.github.sharadritu.flashstrip

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

class FlashstripViewModel : ViewModel() {
    var captureMode by mutableStateOf(CaptureMode.Photo)
    var timers by mutableStateOf(CaptureTimers())
    var screen: Screen by mutableStateOf(Screen.Camera)
        private set

    var lastDraft: Draft? by mutableStateOf(null)
        private set

    fun open(photos: PhotoSession, options: EditOptions) {
        val draft = Draft(photos, options)
        lastDraft = draft
        screen = Screen.Review(draft)
    }

    fun update(options: EditOptions) {
        val current = screen
        if (current is Screen.Review) {
            val draft = current.draft.copy(options = options)
            lastDraft = draft
            screen = Screen.Review(draft)
        }
    }

    fun retake(pose: Pose) {
        val current = screen
        if (current is Screen.Review) {
            val photos = current.draft.photos
            if (photos is PhotoSequence) screen = Screen.Retake(photos, current.draft.options, pose)
        }
    }

    fun transformSticker(id: StickerId, transform: StickerTransform) {
        val current = screen
        if (current is Screen.Review && current.draft.options.stickers.any { it.id == id }) {
            update(
                current.draft.options.copy(
                    stickers =
                        current.draft.options.stickers.map {
                            if (it.id == id) it.copy(transform = transform) else it
                        },
                ),
            )
        }
    }

    fun accept(photos: PhotoSession, options: EditOptions) {
        when (val current = screen) {
            Screen.Camera -> open(photos, options)
            is Screen.Retake -> {
                if (photos is SinglePhoto)
                    open(current.photos.replace(current.pose, photos.source), current.options)
            }
            is Screen.Review -> Unit
        }
    }

    fun back() {
        screen =
            when (val current = screen) {
                Screen.Camera -> Screen.Camera
                is Screen.Review -> Screen.Camera
                is Screen.Retake -> Screen.Review(Draft(current.photos, current.options))
            }
    }

    fun reopen() {
        lastDraft?.let { screen = Screen.Review(it) }
    }
}
