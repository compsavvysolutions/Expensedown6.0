package com.compsavvy.expensedown.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.compsavvy.expensedown.core.*
import com.compsavvy.expensedown.data.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class ImportSummary(
    val images: Int, val read: Int, val added: Int, val pending: Int,
    val failedSkipped: Int, val needCheck: Int, val duplicates: Int
)

sealed interface ImportUi {
    data object Idle : ImportUi
    data class Scanning(val current: Int, val total: Int, val uri: Uri?) : ImportUi
    data class Done(val summary: ImportSummary) : ImportUi
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx = app.applicationContext
    val prefs = UserPrefs.get(ctx)
    private val dao = AppDb.get(ctx).dao()

    val settings: StateFlow<Settings> = prefs.flow
    val txns: StateFlow<List<Txn>> = dao.confirmed().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val pending: StateFlow<List<Txn>> = dao.pending().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val recurring: StateFlow<List<Recurring>> = dao.recurring().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val dashboard: StateFlow<Dashboard> = combine(txns, settings) { t, s -> Stats.dashboard(t, s, System.currentTimeMillis()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Dashboard())

    val importUi = MutableStateFlow<ImportUi>(ImportUi.Idle)

    /** Buffered so a share that arrives before the UI is ready is not lost. Values are nav routes. */
    private val eventChannel = Channel<String>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()
    private val toastChannel = Channel<String>(Channel.BUFFERED)
    val toasts = toastChannel.receiveAsFlow()

    init {
        viewModelScope.launch { applyRecurring() }
    }

    fun toast(msg: String) { toastChannel.trySend(msg) }
    fun navigate(route: String) { eventChannel.trySend(route) }

    // ---------- profile & settings
    fun updateSettings(block: (Settings) -> Settings) = prefs.update(block)

    fun savePhoto(uri: Uri) = viewModelScope.launch {
        val path = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val f = File(ctx.filesDir, "profile_${System.currentTimeMillis()}.jpg")
                ctx.contentResolver.openInputStream(uri)?.use { input -> f.outputStream().use { input.copyTo(it) } }
                prefs.value.photoPath.takeIf { it.isNotBlank() }?.let { File(it).delete() }
                f.absolutePath
            } catch (e: Exception) { null }
        }
        if (path != null) prefs.update { it.copy(photoPath = path) } else toast("Could not load that photo")
    }

    // ---------- entries
    suspend fun getTxn(id: Long): Txn? = dao.byId(id)

    fun save(t: Txn) = viewModelScope.launch {
        if (t.id == 0L) dao.insert(t) else dao.update(t)
        dao.saveRule(MerchantRule(Categorizer.key(t.merchant), t.category))
    }

    fun delete(t: Txn) = viewModelScope.launch { dao.delete(t) }
    fun restore(t: Txn) = viewModelScope.launch { dao.insert(t.copy(id = 0)) }

    fun approve(t: Txn) = viewModelScope.launch {
        if (t.amount <= 0.0) return@launch
        dao.update(t.copy(pending = false, needsCheck = false, duplicateHint = false))
        dao.saveRule(MerchantRule(Categorizer.key(t.merchant), t.category))
    }

    fun approveAll() = viewModelScope.launch {
        val ok = pending.value.filter { it.amount > 0.0 }
        ok.forEach { dao.update(it.copy(pending = false, needsCheck = false, duplicateHint = false)) }
        toast("${ok.size} entries added")
    }

    fun reject(t: Txn) = viewModelScope.launch { dao.delete(t) }
    fun rejectAll() = viewModelScope.launch { dao.clearPending() }
    fun updatePending(t: Txn) = viewModelScope.launch { dao.update(t) }

    fun wipeAll() = viewModelScope.launch { dao.wipeTxns() }

    // ---------- screenshot import
    fun importImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val drafts = ArrayList<Draft>()
            var failed = 0
            uris.forEachIndexed { i, uri ->
                importUi.value = ImportUi.Scanning(i + 1, uris.size, uri)
                val res = OcrEngine.scan(ctx, uri)
                failed += res.failedSkipped
                res.entries.forEach { e ->
                    drafts.add(
                        Draft(
                            amount = e.amount ?: 0.0, type = if (e.income) "INCOME" else "EXPENSE",
                            merchant = e.merchant, dateMillis = e.dateMillis, uncertain = e.uncertain, note = "From screenshot"
                        )
                    )
                }
            }
            val r = Ingest.save(ctx, drafts, "SCREENSHOT")
            importUi.value = ImportUi.Done(
                ImportSummary(uris.size, drafts.size, r.added, r.pending, failed, r.needCheck, r.duplicates)
            )
        }
    }

    fun resetImport() { importUi.value = ImportUi.Idle }

    // ---------- text from Gemini / voice / share
    fun ingestText(text: String, source: String = "SHARE") {
        viewModelScope.launch {
            val s = prefs.value
            val now = System.currentTimeMillis()
            val fromGemini: List<Draft>? =
                if (s.geminiKey.isNotBlank()) GeminiClient.extract(text, s.geminiKey, s.geminiModel, now) else null
            val drafts: List<Draft> = if (!fromGemini.isNullOrEmpty()) fromGemini else FreeTextParser.parse(text, now)
            if (drafts.isEmpty()) {
                toast("No amount found in that message")
                return@launch
            }
            val r = Ingest.save(ctx, drafts, source)
            if (r.pending > 0) {
                toast("${r.pending} entr${if (r.pending == 1) "y" else "ies"} waiting for approval")
                navigate("review")
            } else toast("${r.added} entr${if (r.added == 1) "y" else "ies"} added")
        }
    }

    // ---------- recurring
    fun addRecurring(r: Recurring) = viewModelScope.launch { dao.insertRecurring(r); applyRecurring() }
    fun deleteRecurring(r: Recurring) = viewModelScope.launch { dao.deleteRecurring(r) }

    private suspend fun applyRecurring() {
        val now = System.currentTimeMillis()
        val ym = SimpleDateFormat("yyyy-MM", Locale.US).format(Date(now))
        val cal = Calendar.getInstance()
        val today = cal.get(Calendar.DAY_OF_MONTH)
        for (r in dao.recurringList()) {
            val day = r.dayOfMonth.coerceIn(1, 28)
            if (r.lastApplied != ym && today >= day) {
                dao.insert(
                    Txn(
                        amount = r.amount, type = "EXPENSE", merchant = r.title, category = r.category,
                        dateMillis = Times.noonOf(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), day),
                        source = "RECURRING"
                    )
                )
                dao.updateRecurring(r.copy(lastApplied = ym))
            }
        }
    }

    suspend fun exportUri(): Uri = Export.toUri(ctx, dao.allConfirmed())
}
