# LOANWISE AI — Companion Python FastAPI + Scikit-learn Backend

Educational microservice implementing:
- **Logistic Regression** & **Decision Tree Classifier** via Scikit-learn
- **Pandas** synthetic dataset preprocessing with median/mode `SimpleImputer`, `StandardScaler`, and `OneHotEncoder`
- **SQLite** persistent assessment history (`LOANWISE_DB_PATH` env variable)
- **FastAPI** validated REST endpoints (`/health`, `/api/v1/models`, `/api/v1/predict`, `/api/v1/history`)

## Run Locally

```bash
cd backend
python -m venv .venv
source .venv/bin/activate  # On Windows: .venv\Scripts\activate
pip install -r requirements.txt
uvicorn main:app --host 0.0.0.0 --port 8000
```

## Connect from LoanWise AI Android App

1. Open **Settings & About**.
2. Enable **Use Remote FastAPI Inference**.
3. Set the URL (default `http://10.0.2.2:8000/` for Android Emulator localhost) and tap **Test Backend Connection**.
4. If unreachable, the app falls back seamlessly to its real **On-Device Kotlin ML Engine** (L2 Logistic Regression + CART Decision Tree).

> **Educational Notice:** Synthetic model outputs must not be used for real lending decisions.
