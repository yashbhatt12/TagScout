package com.snainfotech.tagscout.ui.screens.lookup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.snainfotech.tagscout.data.lookup.LookupRepository
import com.snainfotech.tagscout.data.lookup.LookupRow
import com.snainfotech.tagscout.data.repository.SettingsRepository
import com.snainfotech.tagscout.sdk.RfidScanner
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What the lookup found for the tag last read. */
enum class LookupResult { NONE, LOADING, FOUND, NOT_LISTED, FAILED }

data class ProductLookupState(
    val isScanning: Boolean = false,
    val antennaStrength: Int = 20,
    /** The tag last read, whether or not it is in the list. */
    val lastEpc: String = "",
    val match: LookupRow? = null,
    val result: LookupResult = LookupResult.NONE,
    val productCount: Int = -1,
    val scanCount: Int = 0,
    val message: String = ""
)

/**
 * Scan a tag, show what SNA uploaded about that product.
 *
 * The details live in Firebase, so the customer never loads or keeps a file:
 * they open the screen and scan.
 */
class ProductLookupViewModel(
    private val repository: LookupRepository,
    private val scanner: RfidScanner,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _state = MutableStateFlow(ProductLookupState())
    val state: StateFlow<ProductLookupState> = _state.asStateFlow()

    private var scanJob: Job? = null
    private var lookupJob: Job? = null

    init {
        val saved = settingsRepository.getAntennaStrength()
        _state.value = _state.value.copy(antennaStrength = saved)
        scanner.setAntennaPower(saved)
        refreshCount()
    }

    /** How many products are loaded for this company, shown at the top. */
    fun refreshCount() {
        viewModelScope.launch {
            repository.count().onSuccess { count ->
                _state.value = _state.value.copy(productCount = count)
            }
        }
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = "")
    }

    fun setAntennaStrength(value: Int) {
        settingsRepository.setAntennaStrength(value)
        scanner.setAntennaPower(value)
        _state.value = _state.value.copy(antennaStrength = value)
    }

    fun startScanning() {
        if (_state.value.isScanning) return
        _state.value = _state.value.copy(isScanning = true, message = "")
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            scanner.startScanning().collect { tag ->
                if (!_state.value.isScanning) return@collect
                onTagDetected(tag.epc)
            }
        }
    }

    fun stopScanning() {
        scanJob?.cancel()
        scanJob = null
        scanner.stopScanning()
        _state.value = _state.value.copy(isScanning = false)
    }

    fun onTagDetected(epc: String) {
        val scanned = epc.trim().uppercase()
        if (scanned.isBlank()) return
        // Holding the trigger on one piece re-reads it many times a second;
        // only a different tag is worth looking up again.
        if (scanned == _state.value.lastEpc) return

        _state.value = _state.value.copy(
            lastEpc = scanned,
            match = null,
            result = LookupResult.LOADING,
            scanCount = _state.value.scanCount + 1
        )

        lookupJob?.cancel()
        lookupJob = viewModelScope.launch {
            repository.find(scanned).fold(
                onSuccess = { row ->
                    // A later scan may already have replaced this one.
                    if (_state.value.lastEpc != scanned) return@fold
                    _state.value = _state.value.copy(
                        match = row,
                        result = if (row == null) LookupResult.NOT_LISTED else LookupResult.FOUND
                    )
                },
                onFailure = {
                    if (_state.value.lastEpc != scanned) return@fold
                    _state.value = _state.value.copy(
                        match = null,
                        result = LookupResult.FAILED
                    )
                }
            )
        }
    }

    /** Looks up the last tag again, after a failure. */
    fun retry() {
        val epc = _state.value.lastEpc
        if (epc.isBlank()) return
        _state.value = _state.value.copy(lastEpc = "")
        onTagDetected(epc)
    }

    override fun onCleared() {
        super.onCleared()
        scanJob?.cancel()
        lookupJob?.cancel()
        if (_state.value.isScanning) scanner.stopScanning()
    }
}

class ProductLookupViewModelFactory(
    private val repository: LookupRepository,
    private val scanner: RfidScanner,
    private val settingsRepository: SettingsRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        ProductLookupViewModel(repository, scanner, settingsRepository) as T
}
