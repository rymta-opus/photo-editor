package com.example.photoeditor.model

import android.app.Application
import android.content.ContentValues
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.photoeditor.data.AppDatabase
import com.example.photoeditor.data.CloudRepository
import com.example.photoeditor.data.PhotoMetaEntity
import com.example.photoeditor.data.PhotoRepository
import com.example.photoeditor.model.Photo
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class PhotoViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = PhotoRepository(app)
    private val dao = AppDatabase.get(app).photoMetaDao()
    private val cloud = CloudRepository(app)

    // mediaId -> id копії на сервері
    private val _cloudIds = MutableStateFlow<Map<Long, Long>>(emptyMap())
    val cloudIds: StateFlow<Map<Long, Long>> = _cloudIds.asStateFlow()

    private val _isUploading = MutableStateFlow(false)
    val isUploading: StateFlow<Boolean> = _isUploading.asStateFlow()

    // Одноразові повідомлення для Snackbar
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    // Список файлів із MediaStore
    private val mediaPhotos = MutableStateFlow<List<Photo>>(emptyList())

    // Підсумковий список: файли + інформація з Room
    val photos: StateFlow<List<Photo>> =
        combine(mediaPhotos, dao.observeAll()) { list, metas ->
            val byId = metas.associateBy { it.mediaId }
            list.map { p ->
                val m = byId[p.id]
                p.copy(isFavorite = m?.isFavorite ?: false, description = m?.description ?: "")
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _selected = MutableStateFlow<Photo?>(null)
    val selected: StateFlow<Photo?> = _selected.asStateFlow()

    init {
        loadPhotos()
        refreshCloud()
    }

    fun refreshCloud() {
        viewModelScope.launch {
            cloud.cloudIds().onSuccess { _cloudIds.value = it }
        }
    }

    fun uploadToCloud(photo: Photo) {
        if (_isUploading.value) return
        viewModelScope.launch {
            _isUploading.value = true
            cloud.upload(photo)
                .onSuccess { dto ->
                    _cloudIds.value = _cloudIds.value + (photo.id to dto.id)
                    // переносимо на сервер уже наявні позначки
                    if (photo.isFavorite || photo.description.isNotEmpty()) {
                        cloud.syncMeta(dto.id, photo.isFavorite, photo.description)
                    }
                    _messages.tryEmit("Фото збережено на сервері")
                }
                .onFailure { _messages.tryEmit(it.message ?: "Помилка завантаження") }
            _isUploading.value = false
        }
    }

    fun loadPhotos() {
        viewModelScope.launch {
            _isLoading.value = true
            mediaPhotos.value = repository.getPhotos()
            _isLoading.value = false
        }
    }

    fun select(photo: Photo?) { _selected.value = photo }

    fun toggleFavorite(photo: Photo) {
        viewModelScope.launch {
            val fav = !photo.isFavorite
            dao.upsert(PhotoMetaEntity(photo.id, fav, photo.description))
            _cloudIds.value[photo.id]?.let { remoteId ->
                cloud.syncMeta(remoteId, fav, photo.description)
                    .onFailure { _messages.tryEmit("Позначку не синхронізовано: ${it.message}") }
            }
            if (_selected.value?.id == photo.id) {
                _selected.value = photo.copy(isFavorite = fav)
            }
        }
    }

    fun deletePhoto(photo: Photo) {
        viewModelScope.launch {
            if (repository.deletePhoto(photo)) {
                dao.delete(photo.id)
                mediaPhotos.value = mediaPhotos.value.filter { it.id != photo.id }
                if (_selected.value?.id == photo.id) _selected.value = null
            }
        }
    }

    fun deleteFromCloud(photo: Photo) {
        val remoteId = _cloudIds.value[photo.id] ?: return
        viewModelScope.launch {
            cloud.delete(remoteId)
                .onSuccess {
                    _cloudIds.value = _cloudIds.value - photo.id
                    _messages.tryEmit("Копію на сервері видалено")
                }
                .onFailure { _messages.tryEmit(it.message ?: "Помилка видалення") }
        }
    }

    fun newPhotoValues(): ContentValues = repository.newPhotoValues()
}