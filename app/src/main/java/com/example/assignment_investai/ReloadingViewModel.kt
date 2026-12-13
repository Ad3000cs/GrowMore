package com.example.assignment_investai

import androidx.lifecycle.ViewModel

// Screens stay in the history, so their figures may be out of date when the user comes back.
abstract class ReloadingViewModel : ViewModel() {
    // True until loaded, and again once the user has left the screen.
    protected var stale = true
        private set

    // Loads on the first visit and on each return, but not after a rotation.
    fun refreshIfStale() {
        if (!stale) return
        stale = false
        onReload()
    }

    open fun markStale() {
        stale = true
    }

    protected abstract fun onReload()
}
