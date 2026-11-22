package com.example.photoeditor.model

import android.app.Application
import android.content.ContentValues
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.photoeditor.data.AppDatabase
import com.example.photoeditor.data.PhotoMetaEntity
import com.example.photoeditor.data.PhotoRepository
import com.example.photoeditor.model.Photo
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class PhotoViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = PhotoRepository(app)
    private val dao = AppDatabase.get(app).photoMetaDao()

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

    init { loadPhotos() }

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

    fun newPhotoValues(): ContentValues = repository.newPhotoValues()
}