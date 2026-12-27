import threading
import time

import pytest

from integrations import mobile


def test_start_connection_uses_single_pkce_flow_and_reports_safe_state(monkeypatch):
    started = threading.Event()
    release = threading.Event()

    class Registry:
        def oauth(self, provider):
            assert provider == "github"
            return object()

    def fake_connect(provider):
        assert provider == "github"
        started.set()
        release.wait(2)

    monkeypatch.setattr(mobile, "ProviderRegistry", Registry)
    monkeypatch.setattr(mobile, "connect", fake_connect)

    result = mobile.start_connection("github")
    assert result == {"provider": "github", "state": "connecting"}
    assert started.wait(1)

    with pytest.raises(RuntimeError, match="already in progress"):
        mobile.start_connection("reddit")

    release.set()
    deadline = time.time() + 2
    while time.time() < deadline:
        state = mobile.connection_status().get("github", {})
        if state.get("state") == "connected":
            break
        time.sleep(0.01)

    assert state == {"state": "connected", "error": ""}
    assert "access_token" not in state


def test_start_connection_rejects_unknown_provider():
    with pytest.raises(ValueError, match="Unsupported provider"):
        mobile.start_connection("not-a-provider")
