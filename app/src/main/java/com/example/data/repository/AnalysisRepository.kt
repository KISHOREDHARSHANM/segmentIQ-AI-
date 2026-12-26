package com.example.data.repository

import com.example.data.db.AnalysisDao
import com.example.data.db.AnalysisEntity
import com.example.data.remote.FastApiClient
import com.example.data.remote.RemoteClusterRequest
import com.example.data.remote.RemoteClusterResponse
import com.example.model.CleanedDataset
import com.example.model.CustomerClusterPoint
import com.example.model.ElbowPoint
import com.example.model.MarketingAction
import com.example.model.SegmentProfile
import com.example.model.SegmentationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class AnalysisRepository(
    private val dao: AnalysisDao
) {
    val historyFlow: Flow<List<AnalysisEntity>> = dao.observeAll()

    suspend fun saveResult(result: SegmentationResult) = withContext(Dispatchers.IO) {
        val entity = AnalysisEntity(
            id = result.analysisId,
            analysisName = result.analysisName,
            datasetName = result.datasetName,
            timestampMillis = result.timestampMillis,
            totalCustomers = result.totalCustomers,
            clusterCount = result.k,
            recommendedK = result.recommendedK,
            inertia = result.inertia,
            silhouetteScore = result.silhouetteScore,
            highValuePercentage = result.highValuePercentage,
            engineSource = result.engineSource,
            usedFeaturesJson = JSONArray(result.usedFeatures).toString(),
            resultSnapshotJson = serializeResult(result)
        )
        dao.insert(entity)
    }

    suspend fun loadResult(id: String): SegmentationResult? = withContext(Dispatchers.IO) {
        val entity = dao.getById(id) ?: return@withContext null
        runCatching { deserializeResult(entity.resultSnapshotJson) }.getOrNull()
    }

    suspend fun deleteHistoryItem(id: String) = withContext(Dispatchers.IO) {
        dao.deleteById(id)
    }

    suspend fun clearAllHistory() = withContext(Dispatchers.IO) {
        dao.clearAll()
    }

    suspend fun pingRemoteBackend(url: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val health = FastApiClient.create(url).checkHealth()
            "Connected: ${health.engine.ifBlank { "FastAPI" }} (${health.status.ifBlank { "ok" }})"
        }
    }

    suspend fun tryRemoteClustering(
        url: String,
        cleaned: CleanedDataset,
        k: Int
    ): Result<RemoteClusterResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val api = FastApiClient.create(url)
            api.segment(
                RemoteClusterRequest(
                    dataset_name = cleaned.sourceFileName,
                    features = cleaned.featureNames,
                    rows = cleaned.numericMatrix.map { it.toList() },
                    k = k,
                    normalize = cleaned.isNormalized
                )
            )
        }
    }

    private fun serializeResult(r: SegmentationResult): String {
        val root = JSONObject()
        root.put("analysisId", r.analysisId)
        root.put("analysisName", r.analysisName)
        root.put("datasetName", r.datasetName)
        root.put("timestampMillis", r.timestampMillis)
        root.put("k", r.k)
        root.put("recommendedK", r.recommendedK)
        root.put("inertia", r.inertia)
        root.put("silhouetteScore", r.silhouetteScore)
        root.put("iterationsRun", r.iterationsRun)
        root.put("usedFeatures", JSONArray(r.usedFeatures))
        root.put("normalized", r.normalized)
        root.put("totalCustomers", r.totalCustomers)
        root.put("engineSource", r.engineSource)
        root.put("highValuePercentage", r.highValuePercentage)

        val elbowArr = JSONArray()
        r.elbowCurve.forEach { pt ->
            elbowArr.put(JSONObject().apply {
                put("k", pt.k)
                put("inertia", pt.inertia)
                put("silhouetteScore", pt.silhouetteScore)
            })
        }
        root.put("elbowCurve", elbowArr)

        val segArr = JSONArray()
        r.segments.forEach { seg ->
            segArr.put(JSONObject().apply {
                put("clusterId", seg.clusterId)
                put("name", seg.name)
                put("badgeTag", seg.badgeTag)
                put("colorHex", seg.colorHex)
                put("customerCount", seg.customerCount)
                put("percentage", seg.percentage)
                seg.avgIncome?.let { put("avgIncome", it) }
                seg.avgSpendingScore?.let { put("avgSpendingScore", it) }
                seg.avgPurchaseFrequency?.let { put("avgPurchaseFrequency", it) }
                seg.avgTotalPurchase?.let { put("avgTotalPurchase", it) }
                seg.avgAge?.let { put("avgAge", it) }
                put("featureAverages", mapToJson(seg.featureAverages))
                put("ruleExplanation", seg.ruleExplanation)
                put("characteristics", JSONArray(seg.characteristics))
                val actionsArr = JSONArray()
                seg.marketingActions.forEach { a ->
                    actionsArr.put(JSONObject().apply {
                        put("title", a.title)
                        put("channel", a.channel)
                        put("priority", a.priority)
                        put("rationale", a.rationale)
                        put("actionItems", JSONArray(a.actionItems))
                    })
                }
                put("marketingActions", actionsArr)
            })
        }
        root.put("segments", segArr)

        // Cap stored customer points to 600 for fast Room loading
        val ptArr = JSONArray()
        r.points.take(600).forEach { pt ->
            ptArr.put(JSONObject().apply {
                put("rowIndex", pt.rowIndex)
                put("customerId", pt.customerId)
                put("clusterId", pt.clusterId)
                put("segmentName", pt.segmentName)
                put("featureValues", mapToJson(pt.featureValues))
                put("rawAttributes", stringMapToJson(pt.rawAttributes))
                put("distanceToCentroid", pt.distanceToCentroid)
                put("silhouetteValue", pt.silhouetteValue)
            })
        }
        root.put("points", ptArr)

        val centArr = JSONArray()
        r.centroids.forEach { centArr.put(mapToJson(it)) }
        root.put("centroids", centArr)

        return root.toString()
    }

    private fun deserializeResult(jsonStr: String): SegmentationResult {
        val root = JSONObject(jsonStr)
        val features = jsonToStringList(root.optJSONArray("usedFeatures"))
        val elbowArr = root.optJSONArray("elbowCurve") ?: JSONArray()
        val elbow = (0 until elbowArr.length()).map { i ->
            val o = elbowArr.getJSONObject(i)
            ElbowPoint(o.getInt("k"), o.getDouble("inertia"), o.getDouble("silhouetteScore"))
        }

        val segArr = root.optJSONArray("segments") ?: JSONArray()
        val segments = (0 until segArr.length()).map { i ->
            val o = segArr.getJSONObject(i)
            val actionsArr = o.optJSONArray("marketingActions") ?: JSONArray()
            val actions = (0 until actionsArr.length()).map { j ->
                val a = actionsArr.getJSONObject(j)
                MarketingAction(
                    title = a.optString("title"),
                    channel = a.optString("channel"),
                    priority = a.optString("priority"),
                    rationale = a.optString("rationale"),
                    actionItems = jsonToStringList(a.optJSONArray("actionItems"))
                )
            }
            SegmentProfile(
                clusterId = o.getInt("clusterId"),
                name = o.getString("name"),
                badgeTag = o.optString("badgeTag", "CORE"),
                colorHex = o.optLong("colorHex", 0xFF168C87L),
                customerCount = o.getInt("customerCount"),
                percentage = o.getDouble("percentage"),
                avgIncome = if (o.has("avgIncome")) o.getDouble("avgIncome") else null,
                avgSpendingScore = if (o.has("avgSpendingScore")) o.getDouble("avgSpendingScore") else null,
                avgPurchaseFrequency = if (o.has("avgPurchaseFrequency")) o.getDouble("avgPurchaseFrequency") else null,
                avgTotalPurchase = if (o.has("avgTotalPurchase")) o.getDouble("avgTotalPurchase") else null,
                avgAge = if (o.has("avgAge")) o.getDouble("avgAge") else null,
                featureAverages = jsonToDoubleMap(o.optJSONObject("featureAverages")),
                ruleExplanation = o.optString("ruleExplanation"),
                characteristics = jsonToStringList(o.optJSONArray("characteristics")),
                marketingActions = actions
            )
        }

        val ptArr = root.optJSONArray("points") ?: JSONArray()
        val points = (0 until ptArr.length()).map { i ->
            val o = ptArr.getJSONObject(i)
            CustomerClusterPoint(
                rowIndex = o.optInt("rowIndex", i),
                customerId = o.optString("customerId", "CUST-$i"),
                clusterId = o.optInt("clusterId", 0),
                segmentName = o.optString("segmentName", "Cluster"),
                featureValues = jsonToDoubleMap(o.optJSONObject("featureValues")),
                rawAttributes = jsonToStringMap(o.optJSONObject("rawAttributes")),
                distanceToCentroid = o.optDouble("distanceToCentroid", 0.0),
                silhouetteValue = o.optDouble("silhouetteValue", 0.0)
            )
        }

        val centArr = root.optJSONArray("centroids") ?: JSONArray()
        val centroids = (0 until centArr.length()).map { i ->
            jsonToDoubleMap(centArr.getJSONObject(i))
        }

        return SegmentationResult(
            analysisId = root.getString("analysisId"),
            analysisName = root.getString("analysisName"),
            datasetName = root.getString("datasetName"),
            timestampMillis = root.getLong("timestampMillis"),
            k = root.getInt("k"),
            recommendedK = root.optInt("recommendedK", root.getInt("k")),
            inertia = root.getDouble("inertia"),
            silhouetteScore = root.getDouble("silhouetteScore"),
            iterationsRun = root.optInt("iterationsRun", 0),
            usedFeatures = features,
            normalized = root.optBoolean("normalized", true),
            totalCustomers = root.getInt("totalCustomers"),
            engineSource = root.optString("engineSource", "On-Device Kotlin K-Means++"),
            elbowCurve = elbow,
            segments = segments,
            points = points,
            centroids = centroids,
            highValuePercentage = root.optDouble("highValuePercentage", 0.0)
        )
    }

    private fun mapToJson(map: Map<String, Double>): JSONObject = JSONObject().apply {
        map.forEach { (k, v) -> if (v.isFinite()) put(k, v) }
    }

    private fun stringMapToJson(map: Map<String, String>): JSONObject = JSONObject().apply {
        map.forEach { (k, v) -> put(k, v) }
    }

    private fun jsonToDoubleMap(obj: JSONObject?): Map<String, Double> {
        if (obj == null) return emptyMap()
        val map = mutableMapOf<String, Double>()
        obj.keys().forEach { key -> map[key] = obj.optDouble(key, 0.0) }
        return map
    }

    private fun jsonToStringMap(obj: JSONObject?): Map<String, String> {
        if (obj == null) return emptyMap()
        val map = mutableMapOf<String, String>()
        obj.keys().forEach { key -> map[key] = obj.optString(key, "") }
        return map
    }

    private fun jsonToStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { arr.optString(it, "") }
    }
}
