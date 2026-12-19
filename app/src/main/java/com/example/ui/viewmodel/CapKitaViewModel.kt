package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CapKitaRepository
import com.example.data.LoyaltyCard
import com.example.data.Redemption
import com.example.data.RequestStatus
import com.example.data.StampProgram
import com.example.data.StampRequest
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CapKitaEvent {
    data class Toast(val message: String, val isError: Boolean = false) : CapKitaEvent
    data class NewPendingRequest(val request: StampRequest) : CapKitaEvent
    data class StampApproved(val card: LoyaltyCard) : CapKitaEvent
    data class StampSubmitted(val programTitle: String, val customerName: String) : CapKitaEvent
}

class CapKitaViewModel(
    private val repository: CapKitaRepository,
    val currentUserId: String
) : ViewModel() {

    private val seenPendingIds = mutableSetOf<String>()
    private var initialPendingLoaded = false

    private val _events = MutableSharedFlow<CapKitaEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<CapKitaEvent> = _events.asSharedFlow()

    val programsState: StateFlow<UiState<List<StampProgram>>> =
        repository.observePrograms(currentUserId).toUiState("programs")

    val incomingRequestsState: StateFlow<UiState<List<StampRequest>>> =
        repository.observeIncomingRequests(currentUserId)
            .map { list ->
                val pending = list.filter { it.parsedStatus == RequestStatus.PENDING }
                if (!initialPendingLoaded) {
                    seenPendingIds.addAll(pending.map { it.id })
                    initialPendingLoaded = true
                } else {
                    pending.filter { it.id.isNotBlank() && seenPendingIds.add(it.id) }
                        .forEach { fresh ->
                            _events.tryEmit(CapKitaEvent.NewPendingRequest(fresh))
                        }
                }
                list
            }
            .toUiState("incomingRequests")

    val cardsState: StateFlow<UiState<List<LoyaltyCard>>> =
        repository.observeSellerCards(currentUserId).toUiState("loyaltyCards")

    val redemptionsState: StateFlow<UiState<List<Redemption>>> =
        repository.observeRedemptions(currentUserId).toUiState("redemptions")

    val mySentRequestsState: StateFlow<UiState<List<StampRequest>>> =
        repository.observeMySentRequests(currentUserId).toUiState("mySentRequests")

    private val _scannedProgram = MutableStateFlow<StampProgram?>(null)
    val scannedProgram: StateFlow<StampProgram?> = _scannedProgram.asStateFlow()

    private val _scanBusy = MutableStateFlow(false)
    val scanBusy: StateFlow<Boolean> = _scanBusy.asStateFlow()

    private val _actionBusy = MutableStateFlow(false)
    val actionBusy: StateFlow<Boolean> = _actionBusy.asStateFlow()

    private val _approvedCardPreview = MutableStateFlow<LoyaltyCard?>(null)
    val approvedCardPreview: StateFlow<LoyaltyCard?> = _approvedCardPreview.asStateFlow()

    private val _scanError = MutableStateFlow<String?>(null)
    val scanError: StateFlow<String?> = _scanError.asStateFlow()

    fun lookupProgram(rawCode: String) {
        if (_scanBusy.value) return
        viewModelScope.launch {
            _scanBusy.value = true
            _scanError.value = null
            repository.lookupProgramByCode(rawCode)
                .onSuccess { program ->
                    if (program == null) {
                        _scanError.value = "Kode QR tidak ditemukan. Pastikan kode toko benar."
                    } else if (!program.active) {
                        _scanError.value = "Program stiker '${program.programTitle}' sedang dijeda oleh penjual."
                    } else {
                        _scannedProgram.value = program
                    }
                }
                .onFailure { err ->
                    _scanError.value = err.message ?: "Gagal memeriksa kode QR."
                }
            _scanBusy.value = false
        }
    }

    fun selectProgramForRequest(program: StampProgram) {
        _scanError.value = null
        _scannedProgram.value = program
    }

    fun clearScannedProgram() {
        _scannedProgram.value = null
        _scanError.value = null
    }

    fun clearScanError() {
        _scanError.value = null
    }

    fun submitStampRequest(
        program: StampProgram,
        customerName: String,
        customerPhone: String,
        note: String
    ) {
        if (_actionBusy.value) return
        viewModelScope.launch {
            _actionBusy.value = true
            repository.submitStampRequest(program, customerName, customerPhone, note)
                .onSuccess {
                    _scannedProgram.value = null
                    _events.tryEmit(CapKitaEvent.StampSubmitted(program.programTitle, customerName.trim()))
                    _events.tryEmit(
                        CapKitaEvent.Toast("Konfirmasi 1 cap terkirim! Menunggu persetujuan penjual.")
                    )
                }
                .onFailure { err ->
                    _events.tryEmit(
                        CapKitaEvent.Toast(err.message ?: "Gagal mengirim permintaan cap.", isError = true)
                    )
                }
            _actionBusy.value = false
        }
    }

    fun saveProgram(
        existingId: String?,
        shopName: String,
        programTitle: String,
        rewardText: String,
        targetStamps: Int,
        themeKey: String,
        cardStyle: String = "classic",
        stampIconKey: String,
        shopPhone: String,
        active: Boolean = true,
        onDone: (String?) -> Unit = {}
    ) {
        if (_actionBusy.value) return
        viewModelScope.launch {
            _actionBusy.value = true
            repository.saveProgram(
                existingId = existingId,
                shopName = shopName,
                programTitle = programTitle,
                rewardText = rewardText,
                targetStamps = targetStamps,
                themeKey = themeKey,
                cardStyle = cardStyle,
                stampIconKey = stampIconKey,
                shopPhone = shopPhone,
                active = active
            ).onSuccess { code ->
                _events.tryEmit(
                    CapKitaEvent.Toast(
                        if (existingId.isNullOrBlank()) "Program stiker '$programTitle' berhasil dibuat!"
                        else "Program stiker diperbarui."
                    )
                )
                onDone(code)
            }.onFailure { err ->
                _events.tryEmit(
                    CapKitaEvent.Toast(err.message ?: "Gagal menyimpan program.", isError = true)
                )
                onDone(null)
            }
            _actionBusy.value = false
        }
    }

    fun toggleProgramActive(program: StampProgram) {
        viewModelScope.launch {
            repository.toggleProgramActive(program.id, !program.active)
                .onSuccess {
                    val label = if (!program.active) "diaktifkan" else "dijeda"
                    _events.tryEmit(CapKitaEvent.Toast("Program '${program.programTitle}' $label."))
                }
                .onFailure { err ->
                    _events.tryEmit(CapKitaEvent.Toast(err.message ?: "Gagal mengubah status.", isError = true))
                }
        }
    }

    fun deleteProgram(program: StampProgram) {
        viewModelScope.launch {
            repository.deleteProgram(program.id)
                .onSuccess {
                    _events.tryEmit(CapKitaEvent.Toast("Program '${program.programTitle}' dihapus."))
                }
                .onFailure { err ->
                    _events.tryEmit(CapKitaEvent.Toast(err.message ?: "Gagal menghapus program.", isError = true))
                }
        }
    }

    fun approveRequest(request: StampRequest) {
        if (_actionBusy.value) return
        viewModelScope.launch {
            _actionBusy.value = true
            repository.approveStampRequest(request)
                .onSuccess { updatedCard ->
                    _approvedCardPreview.value = updatedCard
                    _events.tryEmit(CapKitaEvent.StampApproved(updatedCard))
                }
                .onFailure { err ->
                    _events.tryEmit(
                        CapKitaEvent.Toast(err.message ?: "Gagal menyetujui stempel.", isError = true)
                    )
                }
            _actionBusy.value = false
        }
    }

    fun rejectRequest(request: StampRequest) {
        if (_actionBusy.value) return
        viewModelScope.launch {
            _actionBusy.value = true
            repository.rejectStampRequest(request)
                .onSuccess {
                    _events.tryEmit(CapKitaEvent.Toast("Permintaan dari ${request.customerName} ditolak."))
                }
                .onFailure { err ->
                    _events.tryEmit(
                        CapKitaEvent.Toast(err.message ?: "Gagal menolak permintaan.", isError = true)
                    )
                }
            _actionBusy.value = false
        }
    }

    fun issueStampFromWhatsApp(
        program: StampProgram,
        customerName: String,
        customerPhone: String,
        onDone: () -> Unit = {}
    ) {
        if (_actionBusy.value) return
        viewModelScope.launch {
            _actionBusy.value = true
            repository.issueStampDirectly(program, customerName, customerPhone)
                .onSuccess { updatedCard ->
                    _approvedCardPreview.value = updatedCard
                    _events.tryEmit(CapKitaEvent.StampApproved(updatedCard))
                    onDone()
                }
                .onFailure { err ->
                    _events.tryEmit(
                        CapKitaEvent.Toast(err.message ?: "Gagal menambahkan cap stempel.", isError = true)
                    )
                }
            _actionBusy.value = false
        }
    }

    fun addManualStamp(card: LoyaltyCard, onUpdated: (LoyaltyCard) -> Unit = {}) {
        if (_actionBusy.value) return
        viewModelScope.launch {
            _actionBusy.value = true
            repository.addManualStamp(card)
                .onSuccess { updated ->
                    _events.tryEmit(
                        CapKitaEvent.Toast("+1 cap ditambahkan untuk ${card.customerName} (${updated.stampCount}/${updated.targetStamps}).")
                    )
                    onUpdated(updated)
                }
                .onFailure { err ->
                    _events.tryEmit(CapKitaEvent.Toast(err.message ?: "Gagal menambah cap.", isError = true))
                }
            _actionBusy.value = false
        }
    }

    fun removeStamp(card: LoyaltyCard, onUpdated: (LoyaltyCard) -> Unit = {}) {
        if (_actionBusy.value) return
        viewModelScope.launch {
            _actionBusy.value = true
            repository.removeStamp(card)
                .onSuccess { updated ->
                    _events.tryEmit(
                        CapKitaEvent.Toast("1 cap dihapus dari kartu ${card.customerName} (${updated.stampCount}/${updated.targetStamps}).")
                    )
                    onUpdated(updated)
                }
                .onFailure { err ->
                    _events.tryEmit(CapKitaEvent.Toast(err.message ?: "Gagal menghapus cap.", isError = true))
                }
            _actionBusy.value = false
        }
    }

    fun resetCardStamps(card: LoyaltyCard, onUpdated: (LoyaltyCard) -> Unit = {}) {
        if (_actionBusy.value) return
        viewModelScope.launch {
            _actionBusy.value = true
            repository.resetCardStamps(card)
                .onSuccess { updated ->
                    _events.tryEmit(
                        CapKitaEvent.Toast("Semua cap ${card.customerName} direset ke 0.")
                    )
                    onUpdated(updated)
                }
                .onFailure { err ->
                    _events.tryEmit(CapKitaEvent.Toast(err.message ?: "Gagal mereset cap.", isError = true))
                }
            _actionBusy.value = false
        }
    }

    fun deleteCustomerCard(card: LoyaltyCard, onDeleted: () -> Unit = {}) {
        if (_actionBusy.value) return
        viewModelScope.launch {
            _actionBusy.value = true
            repository.deleteCustomerCard(card)
                .onSuccess {
                    _events.tryEmit(CapKitaEvent.Toast("Kartu ${card.customerName} telah dihapus."))
                    onDeleted()
                }
                .onFailure { err ->
                    _events.tryEmit(CapKitaEvent.Toast(err.message ?: "Gagal menghapus kartu.", isError = true))
                }
            _actionBusy.value = false
        }
    }

    fun redeemReward(card: LoyaltyCard, onUpdated: (LoyaltyCard) -> Unit = {}) {
        if (_actionBusy.value) return
        viewModelScope.launch {
            _actionBusy.value = true
            repository.redeemReward(card)
                .onSuccess { resetCard ->
                    _events.tryEmit(
                        CapKitaEvent.Toast("Hadiah '${card.rewardText}' ditukar oleh ${card.customerName}! Kartu dimulai ulang.")
                    )
                    onUpdated(resetCard)
                }
                .onFailure { err ->
                    _events.tryEmit(CapKitaEvent.Toast(err.message ?: "Gagal menukar hadiah.", isError = true))
                }
            _actionBusy.value = false
        }
    }

    fun dismissApprovedCardPreview() {
        _approvedCardPreview.value = null
    }

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat data $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private companion object {
        const val TAG = "CapKitaVM"
    }
}
