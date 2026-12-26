import os
import sqlite3
from datetime import datetime, timezone
from typing import Dict, List, Literal
import numpy as np
import pandas as pd
from fastapi import FastAPI, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field
from sklearn.compose import ColumnTransformer
from sklearn.impute import SimpleImputer
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import accuracy_score, confusion_matrix, f1_score, precision_score, recall_score, roc_auc_score
from sklearn.model_selection import train_test_split
from sklearn.pipeline import Pipeline
from sklearn.preprocessing import OneHotEncoder, StandardScaler
from sklearn.tree import DecisionTreeClassifier

DB_PATH = os.getenv("LOANWISE_DB_PATH", "loanwise_assessments.db")

app = FastAPI(
    title="LOANWISE AI — Educational Loan Risk ML API",
    description="Educational FastAPI + Pandas + Scikit-learn + SQLite backend. Outputs are synthetic and NOT real lending decisions.",
    version="1.0.0",
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=os.getenv("ALLOWED_ORIGINS", "*").split(","),
    allow_methods=["*"],
    allow_headers=["*"],
)


def init_db() -> None:
    with sqlite3.connect(DB_PATH) as conn:
        conn.execute(
            """
            CREATE TABLE IF NOT EXISTS assessments (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                created_at TEXT NOT NULL,
                applicant_label TEXT NOT NULL,
                annual_income REAL NOT NULL,
                requested_loan_amount REAL NOT NULL,
                loan_term_months INTEGER NOT NULL,
                credit_history INTEGER NOT NULL,
                existing_monthly_debt REAL NOT NULL,
                employment_type TEXT NOT NULL,
                property_ownership TEXT NOT NULL,
                model_used TEXT NOT NULL,
                risk_probability REAL NOT NULL,
                risk_score_100 INTEGER NOT NULL,
                risk_band TEXT NOT NULL,
                debt_to_income_ratio REAL NOT NULL,
                loan_to_income_ratio REAL NOT NULL
            )
            """
        )


def generate_synthetic_dataframe(n_samples: int = 420, seed: int = 2026) -> pd.DataFrame:
    rng = np.random.default_rng(seed)
    employment = rng.choice(["SALARIED", "SELF_EMPLOYED", "CONTRACT", "UNEMPLOYED"], size=n_samples, p=[0.56, 0.24, 0.14, 0.06])
    ownership = rng.choice(["OWN", "MORTGAGE", "RENT", "OTHER"], size=n_samples, p=[0.24, 0.38, 0.30, 0.08])
    income = np.where(
        employment == "UNEMPLOYED",
        rng.uniform(8000, 34000, n_samples),
        rng.uniform(28000, 155000, n_samples),
    )
    term = rng.choice([12, 24, 36, 48, 60], size=n_samples)
    loan = np.clip(income * rng.uniform(0.12, 0.88, n_samples), 2500, 120000)
    debt = (income / 12.0) * rng.uniform(0.04, 0.48, n_samples)
    credit = (rng.random(n_samples) < 0.72).astype(float)

    dti = debt / np.maximum(income / 12.0, 1.0)
    lti = loan / np.maximum(income, 1.0)
    emp_pen = pd.Series(employment).map({"SALARIED": -0.35, "SELF_EMPLOYED": 0.22, "CONTRACT": 0.38, "UNEMPLOYED": 1.55}).to_numpy()
    own_pen = pd.Series(ownership).map({"OWN": -0.45, "MORTGAGE": -0.10, "RENT": 0.32, "OTHER": 0.40}).to_numpy()
    logit = -0.35 + np.where(credit < 0.5, 2.15, -1.15) + (dti - 0.25) * 5.2 + (lti - 0.42) * 3.1 + emp_pen + own_pen + rng.normal(0, 0.65, n_samples)
    prob = 1.0 / (1.0 + np.exp(-logit))
    label = (prob >= 0.5).astype(int)

    df = pd.DataFrame({
        "annual_income": income,
        "requested_loan_amount": loan,
        "loan_term_months": term.astype(float),
        "credit_history": credit,
        "existing_monthly_debt": debt,
        "employment_type": employment,
        "property_ownership": ownership,
        "elevated_risk": label,
    })
    # Intentional missing values to exercise preprocessing imputer
    df.loc[df.index % 37 == 0, "annual_income"] = np.nan
    df.loc[df.index % 43 == 0, "existing_monthly_debt"] = np.nan
    return df


def build_preprocessor() -> ColumnTransformer:
    numeric_cols = ["annual_income", "requested_loan_amount", "loan_term_months", "credit_history", "existing_monthly_debt"]
    cat_cols = ["employment_type", "property_ownership"]
    return ColumnTransformer([
        ("num", Pipeline([("imputer", SimpleImputer(strategy="median")), ("scaler", StandardScaler())]), numeric_cols),
        ("cat", Pipeline([("imputer", SimpleImputer(strategy="most_frequent")), ("onehot", OneHotEncoder(handle_unknown="ignore"))]), cat_cols),
    ])


def train_models() -> Dict:
    df = generate_synthetic_dataframe()
    missing_count = int(df.isna().sum().sum())
    X = df.drop(columns=["elevated_risk"])
    y = df["elevated_risk"]
    X_train, X_test, y_train, y_test = train_test_split(X, y, test_size=0.25, stratify=y, random_state=42)

    lr_pipe = Pipeline([("prep", build_preprocessor()), ("clf", LogisticRegression(max_iter=1000, random_state=42))])
    dt_pipe = Pipeline([("prep", build_preprocessor()), ("clf", DecisionTreeClassifier(max_depth=5, min_samples_leaf=5, random_state=42))])

    lr_pipe.fit(X_train, y_train)
    dt_pipe.fit(X_train, y_train)

    def evaluate(name: str, pipe: Pipeline) -> Dict:
        probs = pipe.predict_proba(X_test)[:, 1]
        preds = (probs >= 0.5).astype(int)
        tn, fp, fn, tp = confusion_matrix(y_test, preds).ravel()
        return {
            "model_name": name,
            "accuracy": round(float(accuracy_score(y_test, preds)), 4),
            "precision": round(float(precision_score(y_test, preds, zero_division=0)), 4),
            "recall": round(float(recall_score(y_test, preds, zero_division=0)), 4),
            "f1_score": round(float(f1_score(y_test, preds, zero_division=0)), 4),
            "roc_auc": round(float(roc_auc_score(y_test, probs)), 4),
            "confusion_matrix": {"tn": int(tn), "fp": int(fp), "fn": int(fn), "tp": int(tp)},
        }

    return {
        "total_records": len(df),
        "train_records": len(X_train),
        "test_records": len(X_test),
        "missing_values_imputed": missing_count,
        "lr_pipe": lr_pipe,
        "dt_pipe": dt_pipe,
        "models": [
            evaluate("Logistic Regression", lr_pipe),
            evaluate("Decision Tree Classifier", dt_pipe),
        ],
    }


init_db()
STATE = train_models()


class PredictRequest(BaseModel):
    applicant_label: str = Field(..., min_length=2, max_length=80)
    annual_income: float = Field(..., gt=0)
    requested_loan_amount: float = Field(..., ge=500)
    loan_term_months: int = Field(..., ge=6, le=360)
    credit_history: Literal[0, 1]
    existing_monthly_debt: float = Field(..., ge=0)
    employment_type: Literal["SALARIED", "SELF_EMPLOYED", "CONTRACT", "UNEMPLOYED"]
    property_ownership: Literal["OWN", "MORTGAGE", "RENT", "OTHER"]
    model_type: Literal["logistic_regression", "decision_tree"] = "logistic_regression"


@app.get("/health")
def health():
    return {
        "status": "ok",
        "engine": "Python FastAPI + Scikit-learn + SQLite",
        "dataset_records": STATE["total_records"],
        "disclaimer": "Educational synthetic model only.",
    }


@app.get("/api/v1/models")
def get_models():
    return {
        "total_records": STATE["total_records"],
        "train_records": STATE["train_records"],
        "test_records": STATE["test_records"],
        "missing_values_imputed": STATE["missing_values_imputed"],
        "models": STATE["models"],
    }


@app.post("/api/v1/predict")
def predict(req: PredictRequest):
    sample = pd.DataFrame([{
        "annual_income": req.annual_income,
        "requested_loan_amount": req.requested_loan_amount,
        "loan_term_months": float(req.loan_term_months),
        "credit_history": float(req.credit_history),
        "existing_monthly_debt": req.existing_monthly_debt,
        "employment_type": req.employment_type,
        "property_ownership": req.property_ownership,
    }])

    pipe = STATE["lr_pipe"] if req.model_type == "logistic_regression" else STATE["dt_pipe"]
    model_label = "Logistic Regression" if req.model_type == "logistic_regression" else "Decision Tree Classifier"
    prob = float(pipe.predict_proba(sample)[0, 1])
    score = int(round(prob * 100))
    band = "LOW" if score < 38 else ("MODERATE" if score < 66 else "HIGH")
    dti = (req.existing_monthly_debt / max(req.annual_income / 12.0, 1.0)) * 100.0
    lti = req.requested_loan_amount / max(req.annual_income, 1.0)

    with sqlite3.connect(DB_PATH) as conn:
        conn.execute(
            """
            INSERT INTO assessments (
                created_at, applicant_label, annual_income, requested_loan_amount,
                loan_term_months, credit_history, existing_monthly_debt, employment_type,
                property_ownership, model_used, risk_probability, risk_score_100,
                risk_band, debt_to_income_ratio, loan_to_income_ratio
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            (
                datetime.now(timezone.utc).isoformat(),
                req.applicant_label, req.annual_income, req.requested_loan_amount,
                req.loan_term_months, req.credit_history, req.existing_monthly_debt,
                req.employment_type, req.property_ownership, model_label,
                prob, score, band, dti, lti,
            ),
        )

    return {
        "model_used": model_label,
        "risk_probability": round(prob, 4),
        "risk_score_100": score,
        "risk_band": band,
        "debt_to_income_ratio": round(dti, 2),
        "loan_to_income_ratio": round(lti, 2),
        "disclaimer": "Educational demonstration output only; not a real loan approval or rejection.",
    }


@app.get("/api/v1/history")
def list_history():
    with sqlite3.connect(DB_PATH) as conn:
        conn.row_factory = sqlite3.Row
        rows = conn.execute("SELECT * FROM assessments ORDER BY id DESC LIMIT 100").fetchall()
    return [dict(r) for r in rows]


@app.delete("/api/v1/history/{assessment_id}")
def delete_history(assessment_id: int):
    with sqlite3.connect(DB_PATH) as conn:
        cur = conn.execute("DELETE FROM assessments WHERE id = ?", (assessment_id,))
        if cur.rowcount == 0:
            raise HTTPException(status_code=404, detail="Assessment not found.")
    return {"deleted": assessment_id}
