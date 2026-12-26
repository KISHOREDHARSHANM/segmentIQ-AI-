# SEGMENTIQ AI — Companion Python FastAPI ML Backend

This deployable microservice provides server-side **Pandas + NumPy + Scikit-learn** K-Means++ clustering (including `.xls` legacy Excel support via `xlrd`).

## Run Locally

```bash
cd backend
python -m venv .venv
source .venv/bin/activate  # On Windows: .venv\Scripts\activate
pip install -r requirements.txt
uvicorn main:app --host 0.0.0.0 --port 8000
```

## Connect from the Android App

1. Open **Settings** inside SegmentIQ AI.
2. Enable **Use Remote FastAPI Engine**.
3. Set the URL (e.g., `http://10.0.2.2:8000/` for Android Emulator localhost, or your deployed HTTPS endpoint).
4. Tap **Test Backend Health**.

If the remote service is unreachable, the app automatically falls back to its real **On-Device Kotlin K-Means++** engine.
