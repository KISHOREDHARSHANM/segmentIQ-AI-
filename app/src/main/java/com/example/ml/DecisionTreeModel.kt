package com.example.ml

/**
 * Real CART Decision Tree Classifier using Gini impurity splitting and depth regularization.
 * Tracks exact weighted Gini importance for every feature.
 */
class DecisionTreeModel(
    private val maxDepth: Int = 5,
    private val minSamplesSplit: Int = 10,
    private val minSamplesLeaf: Int = 5
) {
    private sealed class Node {
        data class Leaf(val probPositive: Double) : Node()
        data class Split(
            val featureIndex: Int,
            val threshold: Double,
            val left: Node,
            val right: Node
        ) : Node()
    }

    private var root: Node = Node.Leaf(0.5)
    private lateinit var rawImportance: DoubleArray
    var normalizedImportances: DoubleArray = DoubleArray(0)
        private set

    fun fit(xTrain: Array<DoubleArray>, yTrain: IntArray) {
        val dim = xTrain[0].size
        rawImportance = DoubleArray(dim)
        val total = xTrain.size.toDouble().coerceAtLeast(1.0)
        root = buildNode(xTrain, yTrain, xTrain.indices.toList(), depth = 0, totalSamples = total)
        val sum = rawImportance.sum()
        normalizedImportances = if (sum > 1e-12) {
            DoubleArray(dim) { rawImportance[it] / sum }
        } else {
            DoubleArray(dim) { 1.0 / dim }
        }
    }

    fun predictProbability(xRaw: DoubleArray): Double {
        var node = root
        while (node is Node.Split) {
            node = if (xRaw[node.featureIndex] <= node.threshold) node.left else node.right
        }
        return (node as Node.Leaf).probPositive
    }

    fun predictBatch(xSet: Array<DoubleArray>): DoubleArray =
        DoubleArray(xSet.size) { predictProbability(xSet[it]) }

    private fun buildNode(
        x: Array<DoubleArray>,
        y: IntArray,
        indices: List<Int>,
        depth: Int,
        totalSamples: Double
    ): Node {
        val count = indices.size
        val posCount = indices.count { y[it] == 1 }
        val prob = posCount.toDouble() / count.coerceAtLeast(1)

        if (depth >= maxDepth || count < minSamplesSplit || posCount == 0 || posCount == count) {
            return Node.Leaf(prob)
        }

        val parentGini = gini(posCount, count)
        var bestGain = 0.0
        var bestFeature = -1
        var bestThreshold = 0.0
        var bestLeft: List<Int> = emptyList()
        var bestRight: List<Int> = emptyList()

        val dim = x[0].size
        for (f in 0 until dim) {
            val sortedValues = indices.map { x[it][f] }.distinct().sorted()
            if (sortedValues.size < 2) continue

            // Evaluate up to 16 quantile candidate thresholds per feature for fast, accurate splits
            val thresholds = if (sortedValues.size <= 16) {
                (0 until sortedValues.size - 1).map { (sortedValues[it] + sortedValues[it + 1]) / 2.0 }
            } else {
                (1..16).map { q ->
                    val idx = ((q.toDouble() / 17.0) * (sortedValues.size - 1)).toInt()
                    sortedValues[idx]
                }.distinct()
            }

            for (th in thresholds) {
                var leftPos = 0
                var leftCount = 0
                var rightPos = 0
                var rightCount = 0
                for (i in indices) {
                    if (x[i][f] <= th) {
                        leftCount++
                        if (y[i] == 1) leftPos++
                    } else {
                        rightCount++
                        if (y[i] == 1) rightPos++
                    }
                }
                if (leftCount < minSamplesLeaf || rightCount < minSamplesLeaf) continue

                val weightedGini = (leftCount.toDouble() / count) * gini(leftPos, leftCount) +
                    (rightCount.toDouble() / count) * gini(rightPos, rightCount)
                val gain = parentGini - weightedGini
                if (gain > bestGain) {
                    bestGain = gain
                    bestFeature = f
                    bestThreshold = th
                }
            }
        }

        if (bestFeature < 0 || bestGain < 1e-5) {
            return Node.Leaf(prob)
        }

        bestLeft = indices.filter { x[it][bestFeature] <= bestThreshold }
        bestRight = indices.filter { x[it][bestFeature] > bestThreshold }
        if (bestLeft.isEmpty() || bestRight.isEmpty()) return Node.Leaf(prob)

        rawImportance[bestFeature] += (count / totalSamples) * bestGain

        return Node.Split(
            featureIndex = bestFeature,
            threshold = bestThreshold,
            left = buildNode(x, y, bestLeft, depth + 1, totalSamples),
            right = buildNode(x, y, bestRight, depth + 1, totalSamples)
        )
    }

    private fun gini(pos: Int, total: Int): Double {
        if (total <= 0) return 0.0
        val p = pos.toDouble() / total
        val q = 1.0 - p
        return 1.0 - p * p - q * q
    }
}
