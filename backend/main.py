from typing import Dict, List, Optional
import math
import numpy as np
import pandas as pd
from fastapi import FastAPI, File, HTTPException, UploadFile
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field
from sklearn.cluster import KMeans
from sklearn.metrics import silhouette_score
from sklearn.preprocessing import StandardScaler

app = FastAPI(
    title="SEGMENTIQ AI — ML Clustering Service",
    description="Companion FastAPI microservice providing Pandas, NumPy, and Scikit-learn K-Means segmentation.",
    version="1.0.0",
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_methods=["*"],
    allow_headers=["*"],
)


class SegmentRequest(BaseModel):
    dataset_name: str = Field(default="uploaded_dataset.csv")
    features: List[str]
    rows: List[List[float]]
    k: int = Field(default=4, ge=2, le=10)
    normalize: bool = True


class ElbowPoint(BaseModel):
    k: int
    inertia: float
    silhouette_score: float


class SegmentResponse(BaseModel):
    k: int
    recommended_k: int
    inertia: float
    silhouette_score: float
    iterations: int
    labels: List[int]
    centroids: List[Dict[str, float]]
    elbow_curve: List[ElbowPoint]


@app.get("/health")
def health():
    return {
        "status": "ok",
        "engine": "Python FastAPI + Scikit-learn KMeans",
        "version": "1.0.0",
    }


@app.post("/api/v1/segment", response_model=SegmentResponse)
def segment_customers(payload: SegmentRequest):
    if len(payload.rows) < 3 or len(payload.features) == 0:
        raise HTTPException(status_code=400, detail="Provide at least 3 rows and 1 numeric feature.")

    df = pd.DataFrame(payload.rows, columns=payload.features)
    if df.isnull().any().any():
        df = df.fillna(df.median(numeric_only=True))

    matrix = df.to_numpy(dtype=np.float64)
    if payload.normalize:
        scaler = StandardScaler()
        scaled = scaler.fit_transform(matrix)
    else:
        scaled = matrix

    max_k = min(8, len(df) - 1)
    safe_k = max(2, min(payload.k, max_k))

    elbow: List[ElbowPoint] = []
    for candidate_k in range(2, max_k + 1):
        model_k = KMeans(n_clusters=candidate_k, init="k-means++", n_init=10, random_state=42)
        labels_k = model_k.fit_predict(scaled)
        sil_k = float(silhouette_score(scaled, labels_k)) if len(set(labels_k)) > 1 else 0.0
        elbow.append(
            ElbowPoint(
                k=candidate_k,
                inertia=float(model_k.inertia_),
                silhouette_score=round(sil_k, 4),
            )
        )

    best_pt = max(elbow, key=lambda p: p.silhouette_score + (0.015 if 3 <= p.k <= 5 else 0.0))

    final_model = KMeans(n_clusters=safe_k, init="k-means++", n_init=10, max_iter=300, random_state=42)
    labels = final_model.fit_predict(scaled)
    sil = float(silhouette_score(scaled, labels)) if len(set(labels)) > 1 else 0.0

    centroids: List[Dict[str, float]] = []
    for cid in range(safe_k):
        mask = labels == cid
        if np.any(mask):
            means = matrix[mask].mean(axis=0)
            centroids.append({feat: round(float(val), 4) for feat, val in zip(payload.features, means)})
        else:
            centroids.append({feat: 0.0 for feat in payload.features})

    return SegmentResponse(
        k=safe_k,
        recommended_k=best_pt.k,
        inertia=round(float(final_model.inertia_), 4),
        silhouette_score=round(sil, 4),
        iterations=int(final_model.n_iter_),
        labels=[int(x) for x in labels.tolist()],
        centroids=centroids,
        elbow_curve=elbow,
    )


@app.post("/api/v1/upload")
async def upload_and_inspect(file: UploadFile = File(...)):
    filename = file.filename or "dataset.csv"
    ext = filename.rsplit(".", 1)[-1].lower()
    if ext not in {"csv", "xlsx", "xls"}:
        raise HTTPException(status_code=400, detail="Only CSV, XLSX, and XLS files are supported.")

    content = await file.read()
    try:
        if ext == "csv":
            df = pd.read_csv(pd.io.common.BytesIO(content))
        else:
            df = pd.read_excel(pd.io.common.BytesIO(content))
    except Exception as exc:
        raise HTTPException(status_code=400, detail=f"Failed to parse dataset: {exc}")

    return {
        "filename": filename,
        "rows": int(len(df)),
        "columns": int(len(df.columns)),
        "column_names": [str(c) for c in df.columns.tolist()],
        "missing_cells": int(df.isna().sum().sum()),
        "duplicate_rows": int(df.duplicated().sum()),
    }
