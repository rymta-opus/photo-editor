package com.example.photoeditor.viewmodel

import android.app.Application
import android.content.ContentValues
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.photoeditor.data.PhotoRepository
import com.example.photoeditor.model.Photo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PhotoViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = PhotoRepository(app)

    private val _photos = MutableStateFlow<List<Photo>>(emptyList())
    val photos: StateFlow<List<Photo>> = _photos.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _selected = MutableStateFlow<Photo?>(null)
    val selected: StateFlow<Photo?> = _selected.asStateFlow()

    init {
        loadPhotos()
    }

    fun loadPhotos() {
        viewModelScope.launch {
            _isLoading.value = true
            _photos.value = repository.getPhotos()
            _isLoading.value = false
        }
    }

    fun select(photo: Photo?) {
        _selected.value = photo
    }

    fun deletePhoto(photo: Photo) {
        viewModelScope.launch {
            if (repository.deletePhoto(photo)) {
                _photos.value = _photos.value.filter { it.id != photo.id }
                if (_selected.value?.id == photo.id) _selected.value = null
            }
        }
    }

    fun newPhotoValues(): ContentValues = repository.newPhotoValues()
}