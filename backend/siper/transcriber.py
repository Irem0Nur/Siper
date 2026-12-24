"""US-08: turn a recorded call into Turkish text.

Android does not let ordinary apps hear a phone call while it happens, so the
subscriber records the call with the phone's own call recorder (Samsung phones
have one) and shares the recording with Siper. The server converts it to text
with faster-whisper, an open Whisper speech-to-text model that runs on a normal
CPU. The model is downloaded once, on first use (about 460 MB for "small").

The rest of the code only knows the Transcriber interface, so tests use a fake
transcriber and another engine could be plugged in later.
"""
import os
import time
from dataclasses import dataclass
from pathlib import Path
from typing import Protocol


@dataclass
class Transcript:
    text: str
    duration_seconds: float
    language: str
    processing_seconds: float


class TranscriberUnavailable(Exception):
    """The speech-to-text engine is not installed or its model cannot be loaded."""


class Transcriber(Protocol):
    def transcribe(self, audio_path: Path) -> Transcript: ...


class WhisperTranscriber:
    """faster-whisper on the CPU. The model loads lazily, at the first recording."""

    def __init__(self, model_size: str | None = None, language: str = "tr"):
        self.model_size = model_size or os.environ.get("SIPER_WHISPER_MODEL", "small")
        self.language = language
        self._model = None

    @property
    def available(self) -> bool:
        try:
            import faster_whisper  # noqa: F401
        except ImportError:
            return False
        return True

    def _load(self):
        if self._model is None:
            try:
                from faster_whisper import WhisperModel
            except ImportError as e:
                raise TranscriberUnavailable(
                    "Konuşmayı metne çevirme modülü kurulu değil (pip install -r requirements.txt)."
                ) from e
            try:
                # int8 keeps memory low and is fast enough on a laptop CPU.
                self._model = WhisperModel(self.model_size, device="cpu", compute_type="int8")
            except Exception as e:  # download or file errors
                raise TranscriberUnavailable(f"Konuşma modeli yüklenemedi: {e}") from e
        return self._model

    def transcribe(self, audio_path: Path) -> Transcript:
        model = self._load()
        started = time.perf_counter()
        try:
            segments, info = model.transcribe(
                str(audio_path),
                language=self.language,
                vad_filter=True,  # skips silence, which is common in call recordings
                beam_size=5,
            )
            text = " ".join(s.text.strip() for s in segments).strip()
        except Exception as e:  # unreadable or unsupported audio
            raise ValueError("Ses dosyası okunamadı; m4a, mp3, wav, ogg ya da amr kaydı gönderin.") from e
        return Transcript(
            text=text,
            duration_seconds=round(float(info.duration), 1),
            language=info.language,
            processing_seconds=round(time.perf_counter() - started, 1),
        )
