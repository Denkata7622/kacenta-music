package code.name.monkey.retromusic.lyrics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import code.name.monkey.retromusic.db.LyricsEntity
import code.name.monkey.retromusic.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class LyricsViewModel(private val repository: LyricsRepository) : ViewModel() {
    private val mutableLyrics = MutableStateFlow<LyricsEntity?>(null)
    val lyrics: StateFlow<LyricsEntity?> = mutableLyrics.asStateFlow()
    private var observationJob: Job? = null

    fun load(song: Song, forceRefresh: Boolean = false) {
        mutableLyrics.value = null
        observationJob?.cancel()
        observationJob = viewModelScope.launch {
            mutableLyrics.value = repository.resolve(song, forceRefresh)
            repository.observe(song.id).collectLatest { cached ->
                val current = mutableLyrics.value
                if (
                    cached != null &&
                    cached.songModifiedAt == song.dateModified &&
                    (current == null || cached.updatedAt >= current.updatedAt)
                ) {
                    mutableLyrics.value = cached
                }
            }
        }
    }

    fun saveEdited(song: Song, content: String, synchronized: Boolean) {
        viewModelScope.launch {
            repository.saveEdited(song, content, synchronized)
        }
    }
}
