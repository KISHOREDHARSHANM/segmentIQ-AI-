package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.AssessmentEntity
import com.example.data.db.LoanWiseDatabase
import com.example.data.prefs.LoanWisePreferences
import com.example.data.repository.LoanWiseRepository
import com.example.export.LoanCsvExporter
import com.example.ml.LoanMlEngine
import com.example.ml.SyntheticDataset
import com.example.model.AppRoute
import com.example.model.ApplicantInput
import com.example.model.CreditHistoryStatus
import com.example.model.FormValidationErrors
import com.example.model.LoanWiseSettings
import com.example.model.MlModelType
import com.example.model.RiskAssessmentResult
import com.example.model.RiskBand
import com.example.model.TrainingSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class LoanWiseUiState(
    val currentRoute: AppRoute = AppRoute.DASHBOARD,
    val trainingSummary: TrainingSummary? = null,
    val isTraining: Boolean = false,
    val isAnalyzing: Boolean = false,
    val applicantInput: ApplicantInput = ApplicantInput(),
    val selectedModel: MlModelType = MlModelType.LOGISTIC_REGRESSION,
    val formErrors: FormValidationErrors = FormValidationErrors(),
    val latestResult: RiskAssessmentResult? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val historySearch: String = "",
    val historyRiskFilter: RiskBand? = null,
    val isPingingBackend: Boolean = false,
    val backendPingMessage: String? = null
)

class LoanWiseViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {

    private val engine = LoanMlEngine()
    private val db = LoanWiseDatabase.getInstance(application)
    private val repo = LoanWiseRepository(db.assessmentDao())
    private val prefs = LoanWisePreferences(application)

    private val _uiState = MutableStateFlow(LoanWiseUiState())
    val uiState: StateFlow<LoanWiseUiState> = _uiState.asStateFlow()

    val settings: StateFlow<LoanWiseSettings> = prefs.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LoanWiseSettings()
    )

    val history: StateFlow<List<AssessmentEntity>> = repo.historyFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    init {
        trainModels()
    }

    fun navigateTo(route: AppRoute) {
        _uiState.update { it.copy(currentRoute = route) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun updateApplicantForm(transform: (ApplicantInput) -> ApplicantInput) {
        _uiState.update {
            it.copy(
                applicantInput = transform(it.applicantInput),
                formErrors = FormValidationErrors()
            )
        }
    }

    fun applyFictionalPreset(preset: SyntheticDataset.FictionalPreset) {
        _uiState.update {
            it.copy(
                applicantInput = ApplicantInput(
                    applicantLabel = preset.applicantLabel,
                    annualIncome = preset.annualIncome,
                    requestedLoanAmount = preset.requestedLoanAmount,
                    loanTermMonths = preset.loanTermMonths,
                    creditHistory = if (preset.creditGood) CreditHistoryStatus.ESTABLISHED_GOOD else CreditHistoryStatus.LIMITED_OR_PAST_DELINQUENCY,
                    existingMonthlyDebt = preset.existingMonthlyDebt,
                    employmentType = preset.employment,
                    propertyOwnership = preset.ownership
                ),
                formErrors = FormValidationErrors(),
                statusMessage = "Loaded fictional profile: ${preset.title}"
            )
        }
    }

    fun selectModel(model: MlModelType) {
        _uiState.update { it.copy(selectedModel = model) }
    }

    fun setHistorySearch(query: String) {
        _uiState.update { it.copy(historySearch = query) }
    }

    fun setHistoryRiskFilter(band: RiskBand?) {
        _uiState.update { it.copy(historyRiskFilter = band) }
    }

    fun trainModels(showToast: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isTraining = true, errorMessage = null) }
            val result = withContext(Dispatchers.Default) {
                runCatching { engine.trainAndEvaluate() }
            }
            result.onSuccess { summary ->
                _uiState.update {
                    it.copy(
                        trainingSummary = summary,
                        isTraining = false,
                        statusMessage = if (showToast) "Retrained Logistic Regression & Decision Tree on ${summary.totalRecords} synthetic records." else it.statusMessage
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isTraining = false,
                        errorMessage = err.message ?: "Model training failed."
                    )
                }
            }
        }
    }

    fun submitAssessment() {
        val input = _uiState.value.applicantInput
        val income = input.annualIncome.replace(",", "").trim().toDoubleOrNull()
        val loanAmt = input.requestedLoanAmount.replace(",", "").trim().toDoubleOrNull()
        val term = input.loanTermMonths.trim().toIntOrNull()
        val debt = input.existingMonthlyDebt.replace(",", "").trim().toDoubleOrNull()

        val errors = FormValidationErrors(
            applicantLabel = if (input.applicantLabel.trim().length < 2) "Enter a fictional name or reference ID (min 2 characters)." else null,
            annualIncome = when {
                input.annualIncome.isBlank() -> "Annual income is required."
                income == null || income <= 0.0 -> "Enter a valid positive income amount."
                income > 10_000_000 -> "Enter a realistic demonstration income below 10,000,000."
                else -> null
            },
            requestedLoanAmount = when {
                input.requestedLoanAmount.isBlank() -> "Requested loan amount is required."
                loanAmt == null || loanAmt < 500.0 -> "Enter a loan amount of at least 500."
                loanAmt > 5_000_000 -> "Enter a demonstration loan amount below 5,000,000."
                else -> null
            },
            loanTermMonths = when {
                input.loanTermMonths.isBlank() -> "Loan term is required."
                term == null || term !in 6..360 -> "Enter a term between 6 and 360 months."
                else -> null
            },
            existingMonthlyDebt = when {
                input.existingMonthlyDebt.isBlank() -> "Existing monthly debt is required (enter 0 if none)."
                debt == null || debt < 0.0 -> "Enter 0 or a positive monthly debt amount."
                debt > 250_000 -> "Enter a realistic monthly debt amount."
                else -> null
            }
        )

        if (errors.hasErrors) {
            _uiState.update {
                it.copy(
                    formErrors = errors,
                    errorMessage = "Please fix the highlighted fields before running the analysis."
                )
            }
            return
        }

        val model = _uiState.value.selectedModel
        val currentSettings = settings.value

        viewModelScope.launch {
            _uiState.update { it.copy(isAnalyzing = true, errorMessage = null) }
            val localResult = withContext(Dispatchers.Default) {
                engine.predict(
                    applicantLabel = input.applicantLabel.trim(),
                    annualIncome = income!!,
                    requestedLoanAmount = loanAmt!!,
                    loanTermMonths = term!!,
                    creditHistory = input.creditHistory,
                    existingMonthlyDebt = debt!!,
                    employmentType = input.employmentType,
                    propertyOwnership = input.propertyOwnership,
                    modelType = model,
                    currencySymbol = currentSettings.currencySymbol
                )
            }

            var finalResult = localResult
            if (currentSettings.useRemoteBackend && currentSettings.remoteBackendUrl.isNotBlank()) {
                repo.predictRemote(currentSettings.remoteBackendUrl, localResult).onSuccess { remote ->
                    val band = when {
                        remote.risk_score_100 < 38 -> RiskBand.LOW
                        remote.risk_score_100 < 66 -> RiskBand.MODERATE
                        else -> RiskBand.HIGH
                    }
                    finalResult = localResult.copy(
                        riskProbability = remote.risk_probability,
                        riskScore100 = remote.risk_score_100,
                        riskBand = band,
                        engineSource = "Remote FastAPI Scikit-learn"
                    )
                }.onFailure {
                    _uiState.update { s ->
                        s.copy(statusMessage = "Remote backend unreachable; used real on-device Kotlin ML engine.")
                    }
                }
            }

            repo.saveAssessment(finalResult)

            _uiState.update {
                it.copy(
                    isAnalyzing = false,
                    latestResult = finalResult,
                    currentRoute = AppRoute.RISK_ANALYSIS,
                    statusMessage = "Educational risk assessment saved to local SQLite history."
                )
            }
        }
    }

    fun loadHistoryRecord(id: String) {
        viewModelScope.launch {
            val loaded = repo.loadAssessment(id)
            if (loaded != null) {
                _uiState.update {
                    it.copy(
                        latestResult = loaded,
                        currentRoute = AppRoute.RISK_ANALYSIS,
                        statusMessage = "Loaded saved assessment for ${loaded.applicantLabel}."
                    )
                }
            } else {
                _uiState.update { it.copy(errorMessage = "Could not load assessment record.") }
            }
        }
    }

    fun deleteHistoryRecord(id: String) {
        viewModelScope.launch {
            repo.deleteAssessment(id)
            _uiState.update { it.copy(statusMessage = "Assessment record deleted from SQLite history.") }
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repo.clearAll()
            _uiState.update {
                it.copy(
                    latestResult = null,
                    statusMessage = "All local assessment history cleared."
                )
            }
        }
    }

    fun updateSettings(transform: (LoanWiseSettings) -> LoanWiseSettings) {
        viewModelScope.launch {
            val previous = settings.value
            val updated = transform(previous)
            prefs.update { updated }
            if (updated.defaultModel != previous.defaultModel) {
                _uiState.update { it.copy(selectedModel = updated.defaultModel) }
            }
        }
    }

    fun pingBackend(url: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isPingingBackend = true, backendPingMessage = null) }
            val res = repo.pingRemote(url)
            _uiState.update {
                it.copy(
                    isPingingBackend = false,
                    backendPingMessage = res.fold(
                        onSuccess = { it },
                        onFailure = { "Connection failed: ${it.message ?: "Unreachable"}" }
                    )
                )
            }
        }
    }

    fun historyCsvBytes(): ByteArray =
        LoanCsvExporter.generateHistoryCsv(history.value).toByteArray(Charsets.UTF_8)

    fun modelsCsvBytes(): ByteArray? =
        _uiState.value.trainingSummary?.let { LoanCsvExporter.generateModelReportCsv(it).toByteArray(Charsets.UTF_8) }

    fun pdfReportBytes(): ByteArray? =
        _uiState.value.trainingSummary?.let { LoanCsvExporter.generatePdfBytes(it, history.value, settings.value.currencySymbol) }

    fun shareHistoryCsv() {
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                LoanCsvExporter.writeTempFile(getApplication(), "loanwise_assessments.csv", historyCsvBytes())
            }
            LoanCsvExporter.shareFile(getApplication(), file, "text/csv", "Share LoanWise Assessments CSV")
        }
    }

    fun sharePdfReport() {
        val bytes = pdfReportBytes() ?: return
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                LoanCsvExporter.writeTempFile(getApplication(), "loanwise_educational_report.pdf", bytes)
            }
            LoanCsvExporter.shareFile(getApplication(), file, "application/pdf", "Share LoanWise PDF Report")
        }
    }
}
