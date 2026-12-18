import asyncio
import json
import os
import tempfile

from fastapi import FastAPI, File, Form, HTTPException, UploadFile

from .analyzers import analyze_video

app = FastAPI(title="MindMuscle Exercise Analysis", version="2.0.0")
analysis_lock = asyncio.Lock()
MAX_FILE_SIZE = 50 * 1024 * 1024
ALLOWED_EXTENSIONS = {".mp4", ".mov", ".m4v", ".webm"}


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "UP", "service": "exercise-analysis"}


@app.post("/analyze")
async def analyze(
    file: UploadFile = File(...),
    exercise: str = Form(...),
    config: str = Form(...),
) -> dict:
    suffix = os.path.splitext(file.filename or "")[1].lower()
    if suffix not in ALLOWED_EXTENSIONS:
        raise HTTPException(status_code=400, detail="仅支持 MP4、MOV、M4V 或 WebM 视频")
    temporary = tempfile.NamedTemporaryFile(prefix="exercise-", suffix=suffix, delete=False)
    try:
        size = 0
        while chunk := await file.read(1024 * 1024):
            size += len(chunk)
            if size > MAX_FILE_SIZE:
                raise HTTPException(status_code=400, detail="视频不能超过 50MB")
            temporary.write(chunk)
        temporary.flush()
        temporary.close()
        if size == 0:
            raise HTTPException(status_code=400, detail="视频文件不能为空")
        try:
            exercise_config = json.loads(config)
        except json.JSONDecodeError as error:
            raise ValueError("动作配置不是有效的 JSON") from error
        async with analysis_lock:
            return await asyncio.to_thread(analyze_video, temporary.name, exercise.upper(), exercise_config)
    except ValueError as error:
        raise HTTPException(status_code=422, detail=str(error)) from error
    finally:
        await file.close()
        temporary.close()
        if os.path.exists(temporary.name):
            os.remove(temporary.name)
