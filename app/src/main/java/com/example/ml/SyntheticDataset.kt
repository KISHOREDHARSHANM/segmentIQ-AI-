package com.example.ml

import com.example.model.EmploymentType
import com.example.model.PropertyOwnership
import com.example.model.SyntheticLoanRecord
import kotlin.math.exp
import kotlin.math.round
import kotlin.random.Random

/**
 * Deterministic, clearly labeled SYNTHETIC demonstration dataset (420 fictional records).
 * Includes intentional missing values (~3%) to demonstrate real median/mode preprocessing.
 * NOT derived from real borrowers and NOT valid for real lending decisions.
 */
object SyntheticDataset {

    const val TOTAL_RECORDS = 420
    private const val SEED = 20260420L

    fun generate(): List<SyntheticLoanRecord> {
        val rng = Random(SEED)
        return (1..TOTAL_RECORDS).map { idx ->
            val empRoll = rng.nextDouble()
            val employment = when {
                empRoll < 0.56 -> EmploymentType.SALARIED
                empRoll < 0.80 -> EmploymentType.SELF_EMPLOYED
                empRoll < 0.94 -> EmploymentType.CONTRACT
                else -> EmploymentType.UNEMPLOYED
            }

            val ownRoll = rng.nextDouble()
            val ownership = when {
                ownRoll < 0.24 -> PropertyOwnership.OWN
                ownRoll < 0.62 -> PropertyOwnership.MORTGAGE
                ownRoll < 0.92 -> PropertyOwnership.RENT
                else -> PropertyOwnership.OTHER
            }

            val baseIncome = when (employment) {
                EmploymentType.SALARIED -> 32000.0 + rng.nextDouble() * 118000.0
                EmploymentType.SELF_EMPLOYED -> 28000.0 + rng.nextDouble() * 145000.0
                EmploymentType.CONTRACT -> 24000.0 + rng.nextDouble() * 96000.0
                EmploymentType.UNEMPLOYED -> 8000.0 + rng.nextDouble() * 26000.0
            }
            val annualIncome = round(baseIncome / 500.0) * 500.0

            val loanTerm = listOf(12.0, 24.0, 36.0, 48.0, 60.0)[rng.nextInt(5)]
            val loanRatio = 0.12 + rng.nextDouble() * 0.78
            val requestedLoan = round((annualIncome * loanRatio).coerceIn(2500.0, 120000.0) / 250.0) * 250.0

            val monthlyIncome = annualIncome / 12.0
            val existingDebt = round((monthlyIncome * (0.04 + rng.nextDouble() * 0.44)) / 25.0) * 25.0

            val creditHistory = if (rng.nextDouble() < 0.72) 1.0 else 0.0

            // Compute synthetic risk logit from realistic financial ratios + noise
            val dti = existingDebt / monthlyIncome.coerceAtLeast(1.0)
            val lti = requestedLoan / annualIncome.coerceAtLeast(1.0)
            val empPenalty = when (employment) {
                EmploymentType.SALARIED -> -0.35
                EmploymentType.SELF_EMPLOYED -> 0.22
                EmploymentType.CONTRACT -> 0.38
                EmploymentType.UNEMPLOYED -> 1.55
            }
            val ownPenalty = when (ownership) {
                PropertyOwnership.OWN -> -0.45
                PropertyOwnership.MORTGAGE -> -0.10
                PropertyOwnership.RENT -> 0.32
                PropertyOwnership.OTHER -> 0.40
            }
            val noise = (rng.nextDouble() + rng.nextDouble() + rng.nextDouble() - 1.5) * 0.9
            val logit = -0.35 +
                (if (creditHistory < 0.5) 2.15 else -1.15) +
                (dti - 0.25) * 5.2 +
                (lti - 0.42) * 3.1 +
                ((loanTerm - 36.0) / 24.0) * 0.25 +
                empPenalty +
                ownPenalty +
                noise
            val prob = 1.0 / (1.0 + exp(-logit))
            val label = if (prob >= 0.50) 1 else 0

            // Inject ~3% deterministic missing values to exercise the real imputation pipeline
            val missingIncome = if (idx % 37 == 0) null else annualIncome
            val missingDebt = if (idx % 43 == 0) null else existingDebt
            val missingCredit = if (idx % 53 == 0) null else creditHistory
            val missingTerm = if (idx % 67 == 0) null else loanTerm

            SyntheticLoanRecord(
                recordId = "DEMO-${idx.toString().padStart(4, '0')}",
                annualIncome = missingIncome,
                requestedLoanAmount = requestedLoan,
                loanTermMonths = missingTerm,
                creditHistory = missingCredit,
                existingMonthlyDebt = missingDebt,
                employmentType = employment,
                propertyOwnership = ownership,
                elevatedRiskLabel = label
            )
        }
    }

    /**
     * Fictional applicant presets for rapid educational exploration.
     */
    data class FictionalPreset(
        val title: String,
        val subtitle: String,
        val applicantLabel: String,
        val annualIncome: String,
        val requestedLoanAmount: String,
        val loanTermMonths: String,
        val creditGood: Boolean,
        val existingMonthlyDebt: String,
        val employment: EmploymentType,
        val ownership: PropertyOwnership
    )

    val presets = listOf(
        FictionalPreset(
            title = "Maya Lin (Fictional)",
            subtitle = "Stable salaried • Low debt",
            applicantLabel = "Maya Lin (Demo)",
            annualIncome = "92000",
            requestedLoanAmount = "18000",
            loanTermMonths = "36",
            creditGood = true,
            existingMonthlyDebt = "650",
            employment = EmploymentType.SALARIED,
            ownership = PropertyOwnership.MORTGAGE
        ),
        FictionalPreset(
            title = "David Okafor (Fictional)",
            subtitle = "Self-employed • Moderate load",
            applicantLabel = "David Okafor (Demo)",
            annualIncome = "64000",
            requestedLoanAmount = "28000",
            loanTermMonths = "48",
            creditGood = true,
            existingMonthlyDebt = "1450",
            employment = EmploymentType.SELF_EMPLOYED,
            ownership = PropertyOwnership.RENT
        ),
        FictionalPreset(
            title = "Alex Rivera (Fictional)",
            subtitle = "High debt • Prior delinquency",
            applicantLabel = "Alex Rivera (Demo)",
            annualIncome = "38000",
            requestedLoanAmount = "26000",
            loanTermMonths = "60",
            creditGood = false,
            existingMonthlyDebt = "1380",
            employment = EmploymentType.CONTRACT,
            ownership = PropertyOwnership.RENT
        )
    )
}
