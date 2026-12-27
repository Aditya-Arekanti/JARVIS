"""Background OAuth launcher for the Android companion.

The existing Authorization Code + PKCE callback server remains authoritative.
Only provider names and safe connection states cross the local HTTP bridge.
"""
import threading

from .__main__ import connect
from .providers import PROVIDERS, ProviderRegistry

_LOCK = threading.RLock()
_STATE = {}
_ACTIVE = False


def start_connection(provider):
    global _ACTIVE
    key = str(provider or "").strip().lower()
    if key not in PROVIDERS:
        raise ValueError("Unsupported provider.")

    with _LOCK:
        if _ACTIVE:
            raise RuntimeError("Another provider authorization is already in progress.")
        _ACTIVE = True
        try:
            # Validate credentials before reporting that a browser flow has started.
            ProviderRegistry().oauth(key)
        except Exception:
            _ACTIVE = False
            raise
        _STATE[key] = {"state": "connecting", "error": ""}

    def run():
        global _ACTIVE
        try:
            # Reuse the established PKCE + state-validated loopback callback.
            # This opens the provider consent page through Termux:API.
            connect(key)
        except Exception as exc:
            with _LOCK:
                _STATE[key] = {
                    "state": "failed",
                    "error": str(exc)[:180] or "Authorization failed.",
                }
        else:
            with _LOCK:
                _STATE[key] = {"state": "connected", "error": ""}
        finally:
            with _LOCK:
                _ACTIVE = False

    worker = threading.Thread(
        target=run, name="jarvis-oauth-" + key, daemon=True
    )
    worker.start()
    return {"provider": key, "state": "connecting"}


def connection_status():
    """Return safe in-memory state; never expose authorization URLs or tokens."""
    with _LOCK:
        return {key: dict(value) for key, value in _STATE.items()}
