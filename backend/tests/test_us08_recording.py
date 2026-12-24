"""US-08 (re-scoped in the Sprint 1 review): As a subscriber, I can have a recorded
call converted to text so that its content can be analysed.

Acceptance criteria:
- A recording (m4a, mp3, wav, ogg, amr; up to 25 MB) is turned into Turkish text.
- The transcript, the call length and the processing time are returned and saved
  as a Call with its transcript (domain model: Call.transcript, Call.duration).
- Files that are not audio, empty or too large are refused with a clear message.
"""
import io

import pytest

FRAUD_CALL = (
    "Merhaba ben Emniyet Müdürlüğü'nden komiser Ahmet. Adınız bir terör soruşturmasına karıştı. "
    "Bu görüşmeyi kimseye söylemeyin. Evdeki altınları bir poşete koyup kapıya gelecek memura teslim edin."
)


def upload(client, auth, data=b"RIFF....WAVEfmt fake audio", name="kayit.m4a", ctype="audio/mp4", caller=""):
    return client.post(
        "/calls/recording",
        files={"file": (name, io.BytesIO(data), ctype)},
        data={"callerNumber": caller},
        headers=auth,
    )


def test_recording_is_transcribed_and_saved_as_a_call(rec_client, rec_auth, fake_transcriber):
    fake_transcriber.text = "Merhaba anne, akşam yemeğe geliyorum."
    resp = upload(rec_client, rec_auth)
    assert resp.status_code == 200, resp.text
    body = resp.json()
    assert body["transcript"] == "Merhaba anne, akşam yemeğe geliyorum."
    assert body["durationSeconds"] == 42.0
    assert "processingSeconds" in body
    assert body["riskLevel"] == "LOW"
    assert fake_transcriber.calls == 1


def test_fraud_call_recording_is_high_risk(rec_client, rec_auth, fake_transcriber):
    fake_transcriber.text = FRAUD_CALL
    body = upload(rec_client, rec_auth).json()
    assert body["riskLevel"] == "HIGH"
    names = {s["scenarioName"] for s in body["scenarios"]}
    assert {"Sahte polis veya savcı", "Altın veya para teslimi"} <= names


def test_caller_number_adds_its_records(rec_client, rec_auth, fake_transcriber):
    fake_transcriber.text = "Merhaba, toplantı saat üçte."
    body = upload(rec_client, rec_auth, caller="+905550000001").json()  # 4 complaints
    assert body["phoneNumber"] == "+905550000001"
    assert body["riskLevel"] == "HIGH"
    assert any("şikayet" in r for r in body["reasons"])


def test_empty_speech_is_reported(rec_client, rec_auth, fake_transcriber):
    fake_transcriber.text = ""
    body = upload(rec_client, rec_auth).json()
    assert body["riskLevel"] == "LOW"
    assert body["reasons"][0] == "Kayıtta anlaşılır bir konuşma bulunamadı."


@pytest.mark.parametrize("name,ctype,data,status", [
    ("notlar.txt", "text/plain", b"hello", 415),
    ("kayit.m4a", "audio/mp4", b"", 400),
    ("kayit.m4a", "audio/mp4", b"0" * (25 * 1024 * 1024 + 1), 413),
], ids=["not-audio", "empty", "over-25-MB"])
def test_bad_files_are_refused(rec_client, rec_auth, fake_transcriber, name, ctype, data, status):
    resp = upload(rec_client, rec_auth, data=data, name=name, ctype=ctype)
    assert resp.status_code == status
    assert fake_transcriber.calls == 0


def test_invalid_caller_number_is_refused_before_transcribing(rec_client, rec_auth, fake_transcriber):
    assert upload(rec_client, rec_auth, caller="abc").status_code == 400
    assert fake_transcriber.calls == 0


def test_missing_speech_engine_gives_a_clear_error(rec_auth, rec_client, fake_transcriber):
    from siper.transcriber import TranscriberUnavailable

    def broken(path):
        raise TranscriberUnavailable("Konuşmayı metne çevirme modülü kurulu değil.")

    fake_transcriber.transcribe = broken
    resp = upload(rec_client, rec_auth)
    assert resp.status_code == 503
    assert "kurulu değil" in resp.json()["detail"]


def test_recording_needs_login(rec_client):
    assert upload(rec_client, {}).status_code == 401


def test_whisper_transcriber_reads_a_real_audio_file(tmp_path):
    """Opt-in check of the real engine: set SIPER_TEST_WHISPER=1 (downloads the "tiny" model once)."""
    import os
    import wave

    if os.environ.get("SIPER_TEST_WHISPER") != "1":
        pytest.skip("set SIPER_TEST_WHISPER=1 to test the real speech-to-text engine")

    from siper.transcriber import TranscriberUnavailable, WhisperTranscriber

    t = WhisperTranscriber(model_size=os.environ.get("SIPER_WHISPER_MODEL", "tiny"))
    if not t.available:
        pytest.skip("faster-whisper is not installed")
    path = tmp_path / "silence.wav"
    with wave.open(str(path), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(16000)
        w.writeframes(b"\x00\x00" * 16000 * 2)  # two seconds of silence
    try:
        result = t.transcribe(path)
    except TranscriberUnavailable as e:
        pytest.skip(f"model not available here: {e}")
    assert result.duration_seconds == pytest.approx(2.0, abs=0.1)
    assert result.language == "tr"
