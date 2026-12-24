package com.siper.app.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.siper.app.SiperApp
import com.siper.app.data.ApiException
import com.siper.app.data.NotificationDetails
import com.siper.app.notify.FirebaseBootstrap
import com.siper.app.data.StorageFailure
import com.siper.app.data.httpError
import kotlinx.coroutines.cancelChildren
import com.siper.app.data.PhoneNumbers
import com.siper.app.data.StoredCall
import com.siper.app.data.StoredMessage
import com.siper.app.data.TrustedContact
import com.siper.app.data.TrustedNumber
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Screen { PHONE, CODE, CONTACTS, HOME, TRUSTED }

enum class ListStatus { LOADING, READY, FAILED }

data class UiState(
    val screen: Screen,
    val contactsStatus: ListStatus = ListStatus.READY,
    val numbersStatus: ListStatus = ListStatus.READY,

    val loading: Boolean = false,
    val error: String? = null,
    val info: String? = null,
    val phone: String = "",
    val name: String = "",
    val verificationHint: String? = null,
    val contacts: List<TrustedContact> = emptyList(),
    val subscriberName: String = "",
    val setupComplete: Boolean = false,
    val serverUrl: String = "",
    val openMessageId: Long? = null,
    val pendingNotificationId: String? = null,
    val notificationDetails: NotificationDetails? = null,
    val notificationError: String? = null,
    val openCallId: Long? = null,
    val trustedNumbers: List<TrustedNumber> = emptyList(),
    /** A recording the user picked or shared, waiting for the caller number (US-08). */
    val pendingRecording: Uri? = null,
    /** Shown while a long task runs, e.g. while a recording is turned into text. */
    val busyText: String? = null,
)

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = (application as SiperApp).repository
    private val store = repository.store

    val messages: StateFlow<List<StoredMessage>> = repository.messages
    val calls: StateFlow<List<StoredCall>> = repository.calls

    private val _state = MutableStateFlow(
        UiState(
            screen = when {
                !repository.isLoggedIn -> Screen.PHONE
                !store.setupComplete -> Screen.CONTACTS
                else -> Screen.HOME
            },
            subscriberName = store.subscriberName,
            phone = store.phoneNumber,
            setupComplete = store.setupComplete,
            serverUrl = store.serverUrl,
        )
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val requests = kotlinx.coroutines.SupervisorJob(viewModelScope.coroutineContext[Job])

    init {
        val initial = repository.expiration.value
        viewModelScope.launch {
            repository.expiration.collect { if (it != initial) resetSession(httpError(401)) }
        }
        if (repository.isLoggedIn) loadContacts()
    }

    private fun launchTask(block: suspend () -> Unit) {
        viewModelScope.launch(requests) {
            _state.update { it.copy(loading = true, error = null, info = null) }
            try {
                block()
            } catch (e: ApiException) {
                _state.update { it.copy(error = e.message) }
            } catch (e: StorageFailure) {
                _state.update { it.copy(error = e.message) }
            } catch (_: org.json.JSONException) {
                _state.update { it.copy(error = "Sunucudan beklenmeyen yanıt geldi.") }
            } finally {
                _state.update { it.copy(loading = false, busyText = null) }
            }
        }
    }

    fun dismissMessages() = _state.update { it.copy(error = null, info = null) }

    // ---------- US-01 ----------
    fun requestCode(phoneInput: String, name: String) {
        val phone = PhoneNumbers.normalize(phoneInput)
        if (!PhoneNumbers.isTurkishMobile(phone)) {
            _state.update { it.copy(error = "Geçerli bir cep telefonu numarası girin (05xx xxx xx xx).") }
            return
        }
        launchTask {
            if (store.unavailable) throw StorageFailure()
            val e164: String = phone!!
            val verificationHint = repository.requestCode(e164)
            _state.update { it.copy(screen = Screen.CODE, phone = e164, name = name.trim(), verificationHint = verificationHint) }
        }
    }

    fun verify(code: String) = launchTask {
        val s = _state.value
        val subscriber = repository.verify(s.phone, code.trim(), s.name.ifBlank { null })
        _state.update {
            it.copy(
                screen = if (subscriber.setupComplete) Screen.HOME else Screen.CONTACTS,
                subscriberName = subscriber.name,
                setupComplete = subscriber.setupComplete,
                verificationHint = null,
            )
        }
        syncDevice()
        refreshContacts()
    }

    fun syncDevice() = FirebaseBootstrap.refreshToken(repository)

    fun backToPhone() = _state.update { it.copy(screen = Screen.PHONE, verificationHint = null) }

    // ---------- US-02 ----------
    private suspend fun refreshContacts(info: String? = null) {
        _state.update { it.copy(contactsStatus = ListStatus.LOADING) }
        try {
            val contacts = repository.contacts()
            _state.update { it.copy(contacts = contacts, contactsStatus = ListStatus.READY, info = info) }
        } catch (e: Exception) {
            if (e !is CancellationException) _state.update { it.copy(contactsStatus = ListStatus.FAILED) }
            throw e
        }
    }

    private suspend fun refreshTrustedNumbers(info: String? = null) {
        _state.update { it.copy(numbersStatus = ListStatus.LOADING) }
        try {
            val numbers = repository.trustedNumbers()
            _state.update { it.copy(trustedNumbers = numbers, numbersStatus = ListStatus.READY, info = info) }
        } catch (e: Exception) {
            if (e !is CancellationException) _state.update { it.copy(numbersStatus = ListStatus.FAILED) }
            throw e
        }
    }

    fun loadContacts() = launchTask {
        refreshContacts()
    }

    fun addContact(name: String, phoneInput: String, relationship: String) {
        val phone = PhoneNumbers.normalize(phoneInput)
        when {
            name.isBlank() -> _state.update { it.copy(error = "Kişinin adını girin.") }
            phone == null -> _state.update { it.copy(error = "Telefon numarası geçersiz.") }
            _state.value.contacts.size >= 3 -> _state.update { it.copy(error = "En fazla 3 güvenilir kişi ekleyebilirsiniz.") }
            else -> launchTask {
                repository.addContact(name.trim(), phone!!, relationship)
                refreshContacts(info = "${name.trim()} eklendi.")
            }
        }
    }

    fun deleteContact(contact: TrustedContact) = launchTask {
        repository.deleteContact(contact.contactId)
        refreshContacts()
    }

    fun completeSetup() = launchTask {
        val subscriber = repository.completeSetup()
        _state.update { it.copy(screen = Screen.HOME, setupComplete = subscriber.setupComplete) }
    }

    fun openContacts() {
        loadContacts()
        _state.update { it.copy(screen = Screen.CONTACTS) }
    }

    fun backToHome() = _state.update { it.copy(screen = Screen.HOME) }

    // ---------- US-05 / US-06 ----------
    /** Lets the user paste an SMS to check it by hand (also handy for the demo). */
    fun testSms(content: String) {
        if (content.isBlank()) return
        launchTask {
            val message = repository.analyzeSms("Elle kontrol", content.trim())
            _state.update { it.copy(openMessageId = message.id) }
        }
    }

    fun openMessage(id: Long?) = _state.update { it.copy(openMessageId = id) }

    private var notificationJob: Job? = null

    fun openNotificationId(id: String?) {
        notificationJob?.cancel()
        val number = id?.toLongOrNull()?.takeIf { it > 0 }
        if (number == null || !repository.isLoggedIn) {
            _state.update { it.copy(pendingNotificationId = null, notificationDetails = null, notificationError = null) }
            return
        }
        val key = number.toString()
        val owner = store.token ?: return
        _state.update { it.copy(pendingNotificationId = key, notificationDetails = null, notificationError = null) }
        notificationJob = viewModelScope.launch(requests) {
            try {
                val detail = repository.notificationDetails(number, owner)
                _state.update {
                    if (it.pendingNotificationId == key && store.token == owner) it.copy(notificationDetails = detail) else it
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update {
                    if (it.pendingNotificationId == key && store.token == owner)
                        it.copy(notificationError = "Bildirim doğrulanamadı. Bağlantınızı kontrol edip yeniden deneyin.")
                    else it
                }
            }
        }
    }

    /** Scans the SMS already in the phone's inbox (the screen asks for READ_SMS first). */
    fun scanInbox() = launchTask {
        val (scanned, risky) = repository.scanInbox(getApplication<Application>())
        val info = when {
            scanned == 0 -> "Yeni mesaj yok; son mesajlar zaten taranmış."
            risky == 0 -> "$scanned mesaj tarandı, şüpheli mesaj bulunmadı."
            else -> "$scanned mesaj tarandı, $risky şüpheli mesaj bulundu."
        }
        _state.update { it.copy(info = info) }
    }

    /**
     * Quietly scans the newest inbox SMS while the app is open: when the app
     * comes to the front and whenever the phone's SMS database changes. This
     * catches messages the SMS receiver missed. Repeated calls are merged.
     */
    private var autoScanJob: Job? = null

    fun autoScan() {
        val app = getApplication<Application>()
        if (!repository.isLoggedIn || _state.value.screen != Screen.HOME) return
        if (ContextCompat.checkSelfPermission(app, Manifest.permission.READ_SMS) != PackageManager.PERMISSION_GRANTED) return
        autoScanJob?.cancel()
        autoScanJob = viewModelScope.launch {
            delay(800) // the SMS database changes several times for one message
            try {
                repository.scanInbox(app, limit = 15)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Server unreachable: the manual scan button shows the error.
            }
        }
    }

    // ---------- US-04: trusted numbers ----------
    fun openTrustedNumbers() {
        _state.update { it.copy(screen = Screen.TRUSTED) }
        launchTask {
            refreshTrustedNumbers()
        }
    }

    fun addTrustedNumber(phoneInput: String, label: String) {
        val phone = PhoneNumbers.normalize(phoneInput)
        when {
            phone == null -> _state.update { it.copy(error = "Telefon numarası geçersiz.") }
            label.isBlank() -> _state.update { it.copy(error = "Bu numara kimin? Kısa bir ad yazın.") }
            else -> launchTask {
                repository.addTrustedNumber(phone, label.trim().take(40))
                refreshTrustedNumbers(info = "${label.trim()} güvenilir numaralara eklendi.")
            }
        }
    }

    fun deleteTrustedNumber(number: TrustedNumber) = launchTask {
        repository.deleteTrustedNumber(number.numberId)
        refreshTrustedNumbers()
    }

    // ---------- US-08: recorded calls ----------
    fun onRecordingPicked(uri: Uri?) {
        if (uri == null) return
        if (!repository.isLoggedIn) {
            _state.update { it.copy(error = "Kaydı kontrol etmek için önce giriş yapın.") }
            return
        }
        _state.update { it.copy(pendingRecording = uri, screen = if (store.setupComplete) Screen.HOME else it.screen) }
    }

    fun cancelRecording() = _state.update { it.copy(pendingRecording = null) }

    fun sendRecording(callerNumberInput: String) {
        val uri = _state.value.pendingRecording ?: return
        val callerNumber = if (callerNumberInput.isBlank()) "" else PhoneNumbers.normalize(callerNumberInput)
        if (callerNumber == null) {
            _state.update { it.copy(error = "Arayan numara geçersiz; boş bırakabilirsiniz.") }
            return
        }
        _state.update { it.copy(pendingRecording = null) }
        launchTask {
            _state.update { it.copy(busyText = "Kayıt metne çevriliyor. Kaydın uzunluğuna göre 1-2 dakika sürebilir.") }
            val call = repository.analyzeRecording(getApplication<Application>(), uri, callerNumber)
            _state.update { it.copy(openCallId = call.id) }
        }
    }

    fun lookupNumber(raw: String) {
        val number = PhoneNumbers.normalize(raw)
        if (number == null) {
            _state.update { it.copy(error = "Telefon numarası geçersiz.") }
            return
        }
        launchTask {
            val call = repository.screenCall(number)
            openCall(call.id)
        }
    }

    fun openCall(id: Long?) = _state.update { it.copy(openCallId = id) }

    /** From a message or call dialog: "trust this number" (US-04). */
    fun trustNumber(phone: String, label: String) {
        addTrustedNumber(phone, label)
        _state.update { it.copy(openCallId = null, openMessageId = null) }
    }

    fun permissionDenied(what: String) = _state.update { it.copy(error = "$what izni verilmediği için yapılamadı.") }

    // ---------- settings ----------
    fun saveServerUrl(url: String) {
        if (!com.siper.app.BuildConfig.DEBUG) return
        val target = url.ifBlank { com.siper.app.data.LocalStore.DEFAULT_SERVER }.trim().trimEnd('/')
        if (repository.isLoggedIn && target != store.serverUrl.trimEnd('/')) {
            _state.update { it.copy(error = "Sunucu adresini değiştirmeden önce mevcut oturumdan çıkın.") }
            return
        }
        store.serverUrl = target
        _state.update { it.copy(serverUrl = store.serverUrl, info = "Sunucu adresi kaydedildi.") }
    }

    fun logout() = launchTask {
        // If cleanup fails, retain the session so the user can retry safely.
        repository.logoutWithDeviceCleanup()
        resetSession(null)
    }

    private fun resetSession(error: String?) {
        requests.cancelChildren()
        autoScanJob?.cancel()
        notificationJob?.cancel()
        _state.value = UiState(screen = Screen.PHONE, serverUrl = store.serverUrl, error = error)
    }
}
