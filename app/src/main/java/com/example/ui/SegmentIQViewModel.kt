package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.AnalysisEntity
import com.example.data.db.SegmentIQDatabase
import com.example.data.prefs.SettingsPreferences
import com.example.data.repository.AiInsightsRepository
import com.example.data.repository.AnalysisRepository
import com.example.data.repository.PlaceholderAiInsightsRepository
import com.example.engine.DataCleaningEngine
import com.example.engine.DatasetParser
import com.example.engine.KMeansEngine
import com.example.engine.SampleDatasetGenerator
import com.example.export.ReportExporter
import com.example.model.AiNarrativeResult
import com.example.model.AnalysisNotification
import com.example.model.AppRoute
import com.example.model.AppSettings
import com.example.model.AsyncOperationState
import com.example.model.CleanedDataset
import com.example.model.CleaningConfig
import com.example.model.CustomerClusterPoint
import com.example.model.ElbowPoint
import com.example.model.ParsedDataset
import com.example.model.SegmentationResult
import com.example.model.SemanticField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MainUiState(
    val currentRoute: AppRoute = AppRoute.OVERVIEW,
    val parsedDataset: ParsedDataset? = null,
    val cleaningConfig: CleaningConfig = CleaningConfig(),
    val cleanedDataset: CleanedDataset? = null,
    val selectedK: Int = 4,
    val analysisNameInput: String = "",
    val elbowCurve: List<ElbowPoint> = emptyList(),
    val recommendedK: Int? = null,
    val segmentationResult: SegmentationResult? = null,
    val aiNarrative: AiNarrativeResult? = null,
    val isAiLoading: Boolean = false,
    val operationState: AsyncOperationState = AsyncOperationState.Idle,
    val uploadError: String? = null,
    val notifications: List<AnalysisNotification> = emptyList(),
    val remotePingStatus: String? = null,
    val isPingingRemote: Boolean = false,
    val inspectedCustomer: CustomerClusterPoint? = null,
    val selectedSegmentFilter: Int? = null,
    val customerSearchQuery: String = "",
    val scatterXFeature: String = "",
    val scatterYFeature: String = ""
) {
    val currentWorkflowStep: Int
        get() = when {
            segmentationResult != null -> when (currentRoute) {
                AppRoute.REPORTS -> 9
                AppRoute.MARKETING_INTELLIGENCE -> 8
                AppRoute.SEGMENT_INSIGHTS -> 7
                else -> 6
            }
            cleanedDataset != null -> if (currentRoute == AppRoute.SEGMENTATION) 5 else 4
            parsedDataset != null -> if (currentRoute == AppRoute.DATA_CLEANING) 3 else 2
            else -> 1
        }
}

class SegmentIQViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {

    private val db = SegmentIQDatabase.getInstance(application)
    private val repository = AnalysisRepository(db.analysisDao())
    private val prefs = SettingsPreferences(application)
    private val aiRepository: AiInsightsRepository = PlaceholderAiInsightsRepository()

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    val settings: StateFlow<AppSettings> = prefs.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings()
    )

    val history: StateFlow<List<AnalysisEntity>> = repository.historyFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val isLiveGeminiEnabled: Boolean get() = aiRepository.isLiveGeminiEnabled

    fun navigateTo(route: AppRoute) {
        _uiState.update { it.copy(currentRoute = route) }
    }

    fun navigateToWorkflowStep(step: Int) {
        val target = when (step) {
            1, 2 -> AppRoute.UPLOAD_DATASET
            3, 4 -> AppRoute.DATA_CLEANING
            5, 6 -> AppRoute.SEGMENTATION
            7 -> AppRoute.SEGMENT_INSIGHTS
            8 -> AppRoute.MARKETING_INTELLIGENCE
            9 -> AppRoute.REPORTS
            else -> AppRoute.OVERVIEW
        }
        navigateTo(target)
    }

    fun clearOperationBanner() {
        _uiState.update { it.copy(operationState = AsyncOperationState.Idle, uploadError = null) }
    }

    fun setInspectedCustomer(customer: CustomerClusterPoint?) {
        _uiState.update { it.copy(inspectedCustomer = customer) }
    }

    fun setSegmentFilter(clusterId: Int?) {
        _uiState.update { it.copy(selectedSegmentFilter = clusterId) }
    }

    fun setCustomerSearch(query: String) {
        _uiState.update { it.copy(customerSearchQuery = query) }
    }

    fun setScatterAxes(xFeature: String, yFeature: String) {
        _uiState.update { it.copy(scatterXFeature = xFeature, scatterYFeature = yFeature) }
    }

    fun setAnalysisName(name: String) {
        _uiState.update { it.copy(analysisNameInput = name) }
    }

    fun setSelectedK(k: Int) {
        _uiState.update { it.copy(selectedK = k.coerceIn(2, 8)) }
    }

    fun clearNotifications() {
        _uiState.update { it.copy(notifications = emptyList()) }
    }

    private fun pushNotification(title: String, message: String, isWarning: Boolean = false) {
        val note = AnalysisNotification(
            id = "${System.currentTimeMillis()}-${title.hashCode()}",
            title = title,
            message = message,
            timestampMillis = System.currentTimeMillis(),
            isWarning = isWarning
        )
        _uiState.update { it.copy(notifications = listOf(note) + it.notifications.take(19)) }
    }

    fun uploadDatasetFromUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    operationState = AsyncOperationState.Running("Validating and parsing dataset...", 0.25f),
                    uploadError = null
                )
            }
            val result = withContext(Dispatchers.IO) {
                DatasetParser.parseFromUri(
                    context = getApplication(),
                    uri = uri,
                    maxSizeMb = settings.value.maxUploadSizeMb
                )
            }
            result.onSuccess { parsed ->
                applyParsedDataset(parsed)
                pushNotification(
                    "Dataset Loaded",
                    "Parsed ${parsed.rowCount} rows and ${parsed.columnCount} columns from ${parsed.fileName}."
                )
            }.onFailure { err ->
                val msg = err.message ?: "Failed to parse the uploaded file."
                _uiState.update {
                    it.copy(
                        uploadError = msg,
                        operationState = AsyncOperationState.Error(msg)
                    )
                }
                pushNotification("Upload Failed", msg, isWarning = true)
            }
        }
    }

    fun loadSampleDataset() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    operationState = AsyncOperationState.Running("Loading optional retail sample dataset...", 0.5f),
                    uploadError = null
                )
            }
            val parsed = withContext(Dispatchers.Default) {
                DatasetParser.parseCsvString(
                    csvContent = SampleDatasetGenerator.sampleCsv,
                    fileName = "retail_customers_sample.csv",
                    isSample = true
                )
            }
            applyParsedDataset(parsed)
            pushNotification(
                "Sample Dataset Loaded",
                "Loaded ${parsed.rowCount} labeled sample customer records (includes intentional missing values & a duplicate to test cleaning)."
            )
        }
    }

    private fun applyParsedDataset(parsed: ParsedDataset) {
        val defaultFeatures = buildDefaultFeatureSelection(parsed)
        val xDefault = parsed.columnMapping[SemanticField.ANNUAL_INCOME]
            ?: defaultFeatures.firstOrNull().orEmpty()
        val yDefault = parsed.columnMapping[SemanticField.SPENDING_SCORE]
            ?: defaultFeatures.getOrNull(1)
            ?: xDefault

        _uiState.update {
            it.copy(
                parsedDataset = parsed,
                cleaningConfig = CleaningConfig(
                    removeDuplicates = true,
                    selectedFeatures = defaultFeatures
                ),
                cleanedDataset = null,
                elbowCurve = emptyList(),
                recommendedK = null,
                segmentationResult = null,
                aiNarrative = null,
                selectedK = settings.value.defaultClusterCount.coerceIn(2, 6),
                analysisNameInput = "${parsed.fileName.substringBeforeLast('.')} Segmentation",
                scatterXFeature = xDefault,
                scatterYFeature = yDefault,
                selectedSegmentFilter = null,
                operationState = AsyncOperationState.Success("Loaded ${parsed.rowCount} rows × ${parsed.columnCount} columns from ${parsed.fileName}.")
            )
        }
    }

    private fun buildDefaultFeatureSelection(parsed: ParsedDataset): List<String> {
        val preferred = listOfNotNull(
            parsed.columnMapping[SemanticField.ANNUAL_INCOME],
            parsed.columnMapping[SemanticField.SPENDING_SCORE],
            parsed.columnMapping[SemanticField.PURCHASE_FREQUENCY],
            parsed.columnMapping[SemanticField.AGE]
        ).filter { it in parsed.numericColumns }
        return preferred.ifEmpty { parsed.numericColumns.take(4) }.distinct()
    }

    fun updateColumnMapping(field: SemanticField, columnName: String?) {
        _uiState.update { state ->
            val dataset = state.parsedDataset ?: return@update state
            val updatedMap = dataset.columnMapping.toMutableMap()
            if (columnName.isNullOrBlank()) updatedMap.remove(field) else updatedMap[field] = columnName
            state.copy(parsedDataset = dataset.copy(columnMapping = updatedMap))
        }
    }

    fun updateCleaningConfig(transform: (CleaningConfig) -> CleaningConfig) {
        _uiState.update { it.copy(cleaningConfig = transform(it.cleaningConfig)) }
    }

    fun toggleFeatureSelection(featureName: String) {
        _uiState.update { state ->
            val current = state.cleaningConfig.selectedFeatures.toMutableList()
            if (featureName in current) {
                if (current.size > 1) current.remove(featureName)
            } else {
                current.add(featureName)
            }
            state.copy(cleaningConfig = state.cleaningConfig.copy(selectedFeatures = current))
        }
    }

    fun runDataCleaning(navigateNext: Boolean = false) {
        val dataset = _uiState.value.parsedDataset ?: run {
            _uiState.update { it.copy(operationState = AsyncOperationState.Error("Upload a dataset before running data cleaning.")) }
            return
        }
        val config = _uiState.value.cleaningConfig
        viewModelScope.launch {
            _uiState.update {
                it.copy(operationState = AsyncOperationState.Running("Cleaning missing values, duplicates, and scaling features...", 0.4f))
            }
            val res = withContext(Dispatchers.Default) {
                runCatching { DataCleaningEngine.clean(dataset, config) }
            }
            res.onSuccess { cleaned ->
                val xFeat = cleaned.featureNames.firstOrNull { it == _uiState.value.scatterXFeature }
                    ?: cleaned.featureNames.firstOrNull().orEmpty()
                val yFeat = cleaned.featureNames.firstOrNull { it == _uiState.value.scatterYFeature && it != xFeat }
                    ?: cleaned.featureNames.getOrNull(1)
                    ?: xFeat
                _uiState.update {
                    it.copy(
                        cleanedDataset = cleaned,
                        elbowCurve = emptyList(),
                        recommendedK = null,
                        scatterXFeature = xFeat,
                        scatterYFeature = yFeat,
                        currentRoute = if (navigateNext) AppRoute.SEGMENTATION else it.currentRoute,
                        operationState = AsyncOperationState.Success(
                            "Cleaned ${cleaned.rowCount} valid rows (${cleaned.duplicatesRemoved} duplicates removed, ${cleaned.missingCellsHandled} missing handled)."
                        )
                    )
                }
                pushNotification(
                    "Preprocessing Complete",
                    "${cleaned.rowCount} customer rows ready across ${cleaned.featureNames.size} feature(s)."
                )
            }.onFailure { err ->
                _uiState.update {
                    it.copy(operationState = AsyncOperationState.Error(err.message ?: "Data cleaning failed."))
                }
            }
        }
    }

    fun runElbowEvaluation() {
        val cleaned = _uiState.value.cleanedDataset ?: run {
            // Auto-clean first if dataset is uploaded
            if (_uiState.value.parsedDataset != null) {
                runDataCleaning(navigateNext = false)
            } else {
                _uiState.update { it.copy(operationState = AsyncOperationState.Error("Upload and clean a dataset first.")) }
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(operationState = AsyncOperationState.Running("Evaluating K=2..8 with Elbow Method & Silhouette Score...", 0.5f))
            }
            val eval = withContext(Dispatchers.Default) {
                runCatching { KMeansEngine.computeElbowAndRecommendation(cleaned.scaledMatrix) }
            }
            eval.onSuccess { (curve, recK) ->
                _uiState.update {
                    it.copy(
                        elbowCurve = curve,
                        recommendedK = recK,
                        selectedK = recK,
                        operationState = AsyncOperationState.Success("Recommended cluster count: K=$recK based on Silhouette & Elbow balance.")
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(operationState = AsyncOperationState.Error(err.message ?: "Evaluation failed.")) }
            }
        }
    }

    fun runSegmentation(navigateToInsights: Boolean = true) {
        val state = _uiState.value
        val dataset = state.parsedDataset ?: run {
            _uiState.update { it.copy(operationState = AsyncOperationState.Error("Please upload a dataset first.")) }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(operationState = AsyncOperationState.Running("Training K-Means++ clustering model...", 0.35f))
            }
            val res = withContext(Dispatchers.Default) {
                runCatching {
                    val cleaned = state.cleanedDataset ?: DataCleaningEngine.clean(dataset, state.cleaningConfig)
                    val segResult = KMeansEngine.runSegmentation(
                        cleaned = cleaned,
                        k = state.selectedK,
                        columnMapping = dataset.columnMapping,
                        analysisName = state.analysisNameInput,
                        precomputedElbow = state.elbowCurve.ifEmpty { null }
                    )
                    cleaned to segResult
                }
            }
            res.onSuccess { (cleaned, localSegResult) ->
                var finalResult = localSegResult
                val currentSettings = settings.value
                if (currentSettings.useRemoteBackend && currentSettings.remoteBackendUrl.isNotBlank()) {
                    _uiState.update {
                        it.copy(operationState = AsyncOperationState.Running("Attempting remote FastAPI Scikit-learn engine...", 0.7f))
                    }
                    val remoteRes = repository.tryRemoteClustering(
                        url = currentSettings.remoteBackendUrl,
                        cleaned = cleaned,
                        k = state.selectedK
                    )
                    remoteRes.onSuccess { remote ->
                        val updatedElbow = remote.elbow_curve.map {
                            ElbowPoint(it.k, it.inertia, it.silhouette_score)
                        }
                        finalResult = localSegResult.copy(
                            inertia = remote.inertia,
                            silhouetteScore = remote.silhouette_score,
                            recommendedK = remote.recommended_k,
                            iterationsRun = remote.iterations,
                            engineSource = "Remote FastAPI Scikit-learn",
                            elbowCurve = updatedElbow.ifEmpty { localSegResult.elbowCurve }
                        )
                    }.onFailure {
                        pushNotification(
                            "Remote Engine Unavailable",
                            "Fell back to real On-Device Kotlin K-Means++ engine.",
                            isWarning = true
                        )
                    }
                }

                repository.saveResult(finalResult)

                _uiState.update {
                    it.copy(
                        cleanedDataset = cleaned,
                        elbowCurve = finalResult.elbowCurve,
                        recommendedK = finalResult.recommendedK,
                        segmentationResult = finalResult,
                        aiNarrative = null,
                        selectedSegmentFilter = null,
                        currentRoute = if (navigateToInsights) AppRoute.SEGMENT_INSIGHTS else it.currentRoute,
                        operationState = AsyncOperationState.Success(
                            "Segmentation complete: ${finalResult.k} segments (Silhouette ${"%.3f".format(finalResult.silhouetteScore)})."
                        )
                    )
                }
                pushNotification(
                    "Segmentation Saved",
                    "${finalResult.analysisName}: ${finalResult.totalCustomers} customers grouped into ${finalResult.k} segments."
                )
            }.onFailure { err ->
                _uiState.update {
                    it.copy(operationState = AsyncOperationState.Error(err.message ?: "Clustering failed."))
                }
            }
        }
    }

    fun generateAiExecutiveSummary() {
        val result = _uiState.value.segmentationResult ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isAiLoading = true) }
            aiRepository.generateExecutiveNarrative(result)
                .onSuccess { narrative ->
                    _uiState.update { it.copy(aiNarrative = narrative, isAiLoading = false) }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isAiLoading = false,
                            operationState = AsyncOperationState.Error(err.message ?: "Failed to generate narrative.")
                        )
                    }
                }
        }
    }

    fun loadAnalysisFromHistory(id: String) {
        viewModelScope.launch {
            val loaded = repository.loadResult(id)
            if (loaded != null) {
                _uiState.update {
                    it.copy(
                        segmentationResult = loaded,
                        elbowCurve = loaded.elbowCurve,
                        recommendedK = loaded.recommendedK,
                        selectedK = loaded.k,
                        scatterXFeature = loaded.usedFeatures.firstOrNull().orEmpty(),
                        scatterYFeature = loaded.usedFeatures.getOrNull(1) ?: loaded.usedFeatures.firstOrNull().orEmpty(),
                        aiNarrative = null,
                        selectedSegmentFilter = null,
                        currentRoute = AppRoute.OVERVIEW,
                        operationState = AsyncOperationState.Success("Loaded saved analysis: ${loaded.analysisName}")
                    )
                }
            } else {
                _uiState.update {
                    it.copy(operationState = AsyncOperationState.Error("Unable to load the selected history record."))
                }
            }
        }
    }

    fun deleteHistoryRecord(id: String) {
        viewModelScope.launch {
            repository.deleteHistoryItem(id)
            pushNotification("Record Deleted", "Removed analysis record from local history.")
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllHistory()
            _uiState.update {
                MainUiState(
                    currentRoute = AppRoute.OVERVIEW,
                    operationState = AsyncOperationState.Success("All local datasets and analysis history have been cleared.")
                )
            }
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { prefs.update(transform) }
    }

    fun testRemoteBackendConnection(url: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isPingingRemote = true, remotePingStatus = null) }
            val result = repository.pingRemoteBackend(url)
            _uiState.update {
                it.copy(
                    isPingingRemote = false,
                    remotePingStatus = result.fold(
                        onSuccess = { msg -> msg },
                        onFailure = { err -> "Connection failed: ${err.message ?: "Unreachable"}" }
                    )
                )
            }
        }
    }

    fun exportCsvAndShare(summaryOnly: Boolean) {
        val result = _uiState.value.segmentationResult ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val content = if (summaryOnly) {
                        ReportExporter.generateSegmentSummaryCsv(result)
                    } else {
                        ReportExporter.generateAssignmentsCsv(result)
                    }
                    val fileName = if (summaryOnly) "segmentiq_summary.csv" else "segmentiq_assignments.csv"
                    ReportExporter.writeCsvToFile(getApplication(), fileName, content)
                }
            }
            res.onSuccess { file ->
                ReportExporter.shareFile(
                    context = getApplication(),
                    file = file,
                    mimeType = "text/csv",
                    title = "Share SegmentIQ CSV Report"
                )
                _uiState.update { it.copy(operationState = AsyncOperationState.Success("CSV exported: ${file.name}")) }
            }.onFailure { err ->
                _uiState.update { it.copy(operationState = AsyncOperationState.Error(err.message ?: "CSV export failed.")) }
            }
        }
    }

    fun exportPdfAndShare() {
        val result = _uiState.value.segmentationResult ?: return
        val cleaned = _uiState.value.cleanedDataset
        val currency = settings.value.currencySymbol
        viewModelScope.launch {
            _uiState.update { it.copy(operationState = AsyncOperationState.Running("Generating styled PDF report...", 0.6f)) }
            val res = withContext(Dispatchers.IO) {
                runCatching { ReportExporter.writePdfToFile(getApplication(), result, cleaned, currency) }
            }
            res.onSuccess { file ->
                ReportExporter.shareFile(
                    context = getApplication(),
                    file = file,
                    mimeType = "application/pdf",
                    title = "Share SegmentIQ PDF Report"
                )
                _uiState.update { it.copy(operationState = AsyncOperationState.Success("PDF report generated: ${file.name}")) }
            }.onFailure { err ->
                _uiState.update { it.copy(operationState = AsyncOperationState.Error(err.message ?: "PDF export failed.")) }
            }
        }
    }

    fun buildAssignmentsCsvBytes(): ByteArray? =
        _uiState.value.segmentationResult?.let { ReportExporter.generateAssignmentsCsv(it).toByteArray(Charsets.UTF_8) }

    fun buildSummaryCsvBytes(): ByteArray? =
        _uiState.value.segmentationResult?.let { ReportExporter.generateSegmentSummaryCsv(it).toByteArray(Charsets.UTF_8) }

    fun buildPdfBytes(): ByteArray? =
        _uiState.value.segmentationResult?.let {
            ReportExporter.generatePdfBytes(it, _uiState.value.cleanedDataset, settings.value.currencySymbol)
        }
}
