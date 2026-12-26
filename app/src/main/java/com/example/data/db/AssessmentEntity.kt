package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "loan_assessments")
data class AssessmentEntity(
    @PrimaryKey val id: String,
    val timestampMillis: Long,
    val applicantLabel: String,
    val annualIncome: Double,
    val requestedLoanAmount: Double,
    val loanTermMonths: Int,
    val creditHistoryCode: Double,
    val existingMonthlyDebt: Double,
    val employmentType: String,
    val propertyOwnership: String,
    val modelUsed: String,
    val engineSource: String,
    val riskProbability: Double,
    val riskScore100: Int,
    val riskBand: String,
    val debtToIncomeRatio: Double,
    val loanToIncomeRatio: Double,
    val estimatedMonthlyPayment: Double,
    val contributionsJson: String
)
