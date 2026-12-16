package io.github.autostoryposter.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.autostoryposter.data.ImportResult
import io.github.autostoryposter.data.VideoRepository
import io.github.autostoryposter.data.db.VideoEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ImportProgress(val done: Int, val total: Int, val fraction: Float) {
    /** Overall progress 0..1 across all items. */
    val overall: Float get() = if (total == 0) 1f else ((done + fraction) / total).coerceIn(0f, 1f)
}

class LibraryViewModel(private val repo: VideoRepository) : ViewModel() {
    val videos: StateFlow<List<VideoEntity>> =
        repo.observeVideos().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _progress = MutableStateFlow<ImportProgress?>(null)
    val progress: StateFlow<ImportProgress?> = _progress.asStateFlow()

    private val _lastResult = MutableStateFlow<ImportResult?>(null)
    val lastResult: StateFlow<ImportResult?> = _lastResult.asStateFlow()

    fun thumbFile(video: VideoEntity) = repo.files.thumbFile(video.id)

    fun import(uris: List<Uri>) {
        if (uris.isEmpty() || _progress.value != null) return
        viewModelScope.launch {
            _progress.value = ImportProgress(0, uris.size, 0f)
            val result = repo.import(uris) { done, total, f -> _progress.value = ImportProgress(done, total, f) }
            _progress.value = null
            _lastResult.value = result
        }
    }

    fun consumeResult() {
        _lastResult.value = null
    }

    fun delete(video: VideoEntity) = viewModelScope.launch { repo.delete(video) }

    fun rename(video: VideoEntity, name: String) = viewModelScope.launch { repo.rename(video.id, name) }
}
