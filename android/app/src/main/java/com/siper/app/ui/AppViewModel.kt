package com.siper.app.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.siper.app.SiperApp
import com.siper.app.data.ApiException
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

data class UiState(
    val screen: Screen,
    val loading: Boolean = false,
    val error: String? = null,
    val info: String? = null,
    val phone: String = "",
    val name: String = "",
    val devCode: String? = null,
    val contacts: List<TrustedContact> = emptyList(),
    val subscriberName: String = "",
    val setupComplete: Boolean = false,
    val serverUrl: String = "",
    val openMessageId: Long? = null,
    val pendingNotificationId: String? = null,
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
            setupComplete = store.setupComplete,
            serverUrl = store.serverUrl,
        )
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        if (repository.isLoggedIn) loadContacts()
    }

    private fun launchTask(block: suspend () -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null, info = null) }
            try {
                block()
            } catch (e: ApiException) {
                if (e.code == 401) {
                    repository.logout()
                    _state.update { it.copy(screen = Screen.PHONE) }
                }
                _state.update { it.copy(error = e.message) }
            } catch (e: org.json.JSONException) {
                _state.update { it.copy(error = "Sunucudan beklenmeyen yanıt geldi. Sunucu adresini kontrol edin.") }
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
            val e164: String = phone!!
            val devCode = repository.requestCode(e164)
            _state.update { it.copy(screen = Screen.CODE, phone = e164, name = name.trim(), devCode = devCode) }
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
                devCode = null,
            )
        }
        val contacts = repository.contacts()
        _state.update { it.copy(contacts = contacts) }
    }

    fun backToPhone() = _state.update { it.copy(screen = Screen.PHONE, devCode = null) }

    // ---------- US-02 ----------
    fun loadContacts() = launchTask {
        val contacts = repository.contacts()
        _state.update { it.copy(contacts = contacts) }
    }

    fun addContact(name: String, phoneInput: String, relationship: String) {
        val phone = PhoneNumbers.normalize(phoneInput)
        when {
            name.isBlank() -> _state.update { it.copy(error = "Kişinin adını girin.") }
            phone == null -> _state.update { it.copy(error = "Telefon numarası geçersiz.") }
            _state.value.contacts.size >= 3 -> _state.update { it.copy(error = "En fazla 3 güvenilir kişi ekleyebilirsiniz.") }
            else -> launchTask {
                repository.addContact(name.trim(), phone!!, relationship)
                val contacts = repository.contacts()
                _state.update { it.copy(contacts = contacts, info = "${name.trim()} eklendi.") }
            }
        }
    }

    fun deleteContact(contact: TrustedContact) = launchTask {
        repository.deleteContact(contact.contactId)
        val contacts = repository.contacts()
        _state.update { it.copy(contacts = contacts) }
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

    fun openNotificationId(id: String?) {
        if (!repository.isLoggedIn) return
        _state.update { it.copy(pendingNotificationId = id?.takeIf { it.isNotBlank() }) }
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
            val numbers = repository.trustedNumbers()
            _state.update { it.copy(trustedNumbers = numbers) }
        }
    }

    fun addTrustedNumber(phoneInput: String, label: String) {
        val phone = PhoneNumbers.normalize(phoneInput)
        when {
            phone == null -> _state.update { it.copy(error = "Telefon numarası geçersiz.") }
            label.isBlank() -> _state.update { it.copy(error = "Bu numara kimin? Kısa bir ad yazın.") }
            else -> launchTask {
                repository.addTrustedNumber(phone, label.trim().take(40))
                val numbers = repository.trustedNumbers()
                _state.update { it.copy(trustedNumbers = numbers, info = "${label.trim()} güvenilir numaralara eklendi.") }
            }
        }
    }

    fun deleteTrustedNumber(number: TrustedNumber) = launchTask {
        repository.deleteTrustedNumber(number.numberId)
        val numbers = repository.trustedNumbers()
        _state.update { it.copy(trustedNumbers = numbers) }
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

    fun openCall(id: Long?) = _state.update { it.copy(openCallId = id) }

    /** From a message or call dialog: "trust this number" (US-04). */
    fun trustNumber(phone: String, label: String) {
        addTrustedNumber(phone, label)
        _state.update { it.copy(openCallId = null, openMessageId = null) }
    }

    fun permissionDenied(what: String) = _state.update { it.copy(error = "$what izni verilmediği için yapılamadı.") }

    // ---------- settings ----------
    fun saveServerUrl(url: String) {
        store.serverUrl = url.ifBlank { com.siper.app.data.LocalStore.DEFAULT_SERVER }
        _state.update { it.copy(serverUrl = store.serverUrl, info = "Sunucu adresi kaydedildi.") }
    }

    fun logout() {
        repository.logout()
        _state.update { UiState(screen = Screen.PHONE, serverUrl = store.serverUrl) }
    }
}
