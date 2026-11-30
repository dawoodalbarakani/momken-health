package com.momken.health.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider

class AuthViewModelFactory(private val repository:AuthRepository,private val sessions:SessionStore):ViewModelProvider.Factory {
 @Suppress("UNCHECKED_CAST")
 override fun <T:ViewModel> create(modelClass:Class<T>):T {
  if(modelClass.isAssignableFrom(AuthViewModel::class.java))return AuthViewModel(repository,sessions) as T
  throw IllegalArgumentException("Unknown ViewModel")
 }
}
