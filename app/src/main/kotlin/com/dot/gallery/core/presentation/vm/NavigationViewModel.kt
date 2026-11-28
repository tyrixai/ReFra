package com.dot.gallery.core.presentation.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dot.gallery.core.MediaDistributor
import com.dot.gallery.feature_node.domain.model.MediaMetadataState
import com.dot.gallery.feature_node.domain.model.MediaState
import com.dot.gallery.feature_node.domain.model.VaultState
import com.dot.gallery.core.metrics.StartupTracer
import dagger.hilt.android.lifecycle.HiltViewModel
import fr.tyrix.pellicule.perf.TypesMedias
import fr.tyrix.pellicule.perf.porteeCalcul
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NavigationViewModel @Inject constructor(
    private val distributor: MediaDistributor
): ViewModel() {

    /* PELLICULE 2026-11-28 : les stateIn tournent sur Dispatchers.Default (porteeCalcul) et non plus sur
       le thread principal : la comparaison profonde de chaque nouvel état (equals des data class
       MediaState / AlbumState / MediaMetadataState, des dizaines de milliers d'éléments) bloquait
       l'interface jusqu'à 300 ms (DetecteurGel). L'écran reçoit ces états avec collecterParReference(). */
    val albumsState = distributor.albumsFlow.stateIn(
        porteeCalcul(), SharingStarted.WhileSubscribed(5_000), distributor.albumsFlow.value
    )

    val trashedMediaState = distributor.trashMediaFlow.stateIn(
        porteeCalcul(), SharingStarted.WhileSubscribed(), MediaState()
    )

    val favoriteMediaState = distributor.favoritesMediaFlow.stateIn(
        porteeCalcul(), SharingStarted.WhileSubscribed(), MediaState()
    )

    /* PELLICULE 2026-11-28 : types des médias (GIF, animé, codec lourd) calculés ici, hors du thread
       principal, à chaque nouvelle liste ; les vignettes ne font plus qu'une lecture de cache */
    val timelineMediaState = distributor.timelineMediaFlow
        .onEach { etat -> TypesMedias.prechauffer(etat.media) }
        .stateIn(
            porteeCalcul(), SharingStarted.WhileSubscribed(5_000),
            distributor.timelineMediaFlow.replayCache.lastOrNull() ?: MediaState()
        )

    val metadataState = distributor.metadataFlow.stateIn(
        porteeCalcul(), SharingStarted.WhileSubscribed(5_000), MediaMetadataState()
    )

    val vaultState = distributor.vaultsMediaFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(), VaultState()
    )

    fun updateGroupByMonth(value: Boolean) {
        viewModelScope.launch {
            distributor.groupByMonth = value
        }
    }

    fun updateGroupByYear(value: Boolean) {
        viewModelScope.launch {
            distributor.groupByYear = value
        }
    }

    fun updatePermissionGranted(permissionState: Boolean) {
        viewModelScope.launch {
            StartupTracer.begin("NavigationVM.hasPermission→$permissionState").also { s -> StartupTracer.end(s) }
            distributor.hasPermission.tryEmit(permissionState)
        }
    }

}
