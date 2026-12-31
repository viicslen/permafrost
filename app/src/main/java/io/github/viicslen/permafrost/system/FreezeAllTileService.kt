package io.github.viicslen.permafrost.system

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import io.github.viicslen.permafrost.data.EngineUnavailableException
import io.github.viicslen.permafrost.permafrost
import kotlinx.coroutines.launch

class FreezeAllTileService : TileService() {
    override fun onStartListening() = show(Tile.STATE_INACTIVE)

    override fun onClick() {
        val repository = permafrost.repository
        permafrost.scope.launch {
            repository.awaitEngine()
            val packages = repository.settings.value?.apps.orEmpty().map { it.packageName }
            val frozen = try {
                repository.freeze(packages).isEmpty()
            } catch (_: EngineUnavailableException) {
                false
            }
            show(if (frozen) Tile.STATE_ACTIVE else Tile.STATE_UNAVAILABLE)
        }
    }

    private fun show(state: Int) {
        qsTile?.apply { this.state = state }?.updateTile()
    }
}
