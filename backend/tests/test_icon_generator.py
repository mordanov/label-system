import base64
from io import BytesIO
from types import SimpleNamespace

import httpx
import openai
import pytest
from PIL import Image

from app.services.icon_generator import generate


def model_error(error_type, status, code):
    response = httpx.Response(status, request=httpx.Request("POST", "https://example.test"))
    return error_type("image API error", response=response, body={"code": code})


def test_generation_uses_next_model_when_versions_are_missing(monkeypatch):
    models = []
    png = BytesIO()
    Image.new("RGB", (20, 20), "white").save(png, format="PNG")

    def generate_image(*, model, **kwargs):
        models.append(model)
        if len(models) < 3:
            raise model_error(openai.NotFoundError, 404, "model_not_found")
        return SimpleNamespace(data=[SimpleNamespace(b64_json=base64.b64encode(png.getvalue()))])

    monkeypatch.setattr(openai, "OpenAI", lambda **kwargs: SimpleNamespace(
        images=SimpleNamespace(generate=generate_image),
    ))
    assert Image.open(BytesIO(generate("apple", "test-key"))).size == (160, 160)
    assert models == ["gpt-image-2", "gpt-image-2.5-flare", "gpt-image-2.6-flare"]


def test_generation_does_not_retry_invalid_prompt(monkeypatch):
    def generate_image(*, model, **kwargs):
        assert model == "gpt-image-2"
        raise model_error(openai.BadRequestError, 400, "content_policy_violation")

    monkeypatch.setattr(openai, "OpenAI", lambda **kwargs: SimpleNamespace(
        images=SimpleNamespace(generate=generate_image),
    ))
    with pytest.raises(openai.BadRequestError):
        generate("apple", "test-key")
