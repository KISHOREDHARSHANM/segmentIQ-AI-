package com.example.ml

import kotlin.math.exp

/**
 * Real L2-regularized Logistic Regression classifier trained via batch gradient descent.
 * Produces calibrated binary probability P(elevated_risk | x) in (0, 1).
 */
class LogisticRegressionModel(
    private val learningRate: Double = 0.08,
    private val epochs: Int = 900,
    private val l2Lambda: Double = 0.04
) {
    lateinit var weights: DoubleArray
        private set
    var bias: Double = 0.0
        private set

    fun fit(xTrain: Array<DoubleArray>, yTrain: IntArray) {
        val n = xTrain.size
        val dim = xTrain[0].size
        weights = DoubleArray(dim)
        bias = 0.0

        val gradW = DoubleArray(dim)
        for (epoch in 0 until epochs) {
            gradW.fill(0.0)
            var gradB = 0.0
            for (i in 0 until n) {
                val z = dot(weights, xTrain[i]) + bias
                val p = sigmoid(z)
                val err = p - yTrain[i]
                for (j in 0 until dim) {
                    gradW[j] += err * xTrain[i][j]
                }
                gradB += err
            }
            for (j in 0 until dim) {
                val reg = l2Lambda * weights[j]
                weights[j] -= learningRate * (gradW[j] / n + reg / n)
            }
            bias -= learningRate * (gradB / n)
        }
    }

    fun predictProbability(xScaled: DoubleArray): Double = sigmoid(dot(weights, xScaled) + bias)

    fun predictBatch(xSet: Array<DoubleArray>): DoubleArray =
        DoubleArray(xSet.size) { predictProbability(xSet[it]) }

    private fun dot(a: DoubleArray, b: DoubleArray): Double {
        var s = 0.0
        for (i in a.indices) s += a[i] * b[i]
        return s
    }

    private fun sigmoid(z: Double): Double {
        val clamped = z.coerceIn(-30.0, 30.0)
        return 1.0 / (1.0 + exp(-clamped))
    }
}
