"""Start the built JAR, run HTTP acceptance, restart, and verify persistence.

Requires DB_URL pointing to a dedicated disposable MySQL database and Java on PATH
or JAVA_HOME. Does not create/drop databases. Generates temporary demo passwords
unless both are already supplied. Run from backend: python scripts/local_acceptance.py
"""
import os
from pathlib import Path
import secrets
import subprocess
import time
import urllib.error
import urllib.request

import acceptance


def main():
    if not os.environ.get("DB_URL", "").startswith("jdbc:mysql:"):
        raise RuntimeError("Set DB_URL to a dedicated disposable MySQL database first")
    root = Path(__file__).resolve().parents[1]
    jar = root / "target/asset-lending-0.0.1-SNAPSHOT.jar"
    if not jar.is_file():
        raise RuntimeError("Run mvnw.cmd verify first")
    os.environ.setdefault("DEMO_ADMIN_PASSWORD", secrets.token_urlsafe(24))
    os.environ.setdefault("DEMO_USER_PASSWORD", secrets.token_urlsafe(24))
    os.environ.setdefault("SERVER_PORT", "18085")
    acceptance.BASE = f"http://127.0.0.1:{os.environ['SERVER_PORT']}"
    java = str(Path(os.environ["JAVA_HOME"]) / "bin/java.exe") if os.environ.get("JAVA_HOME") else "java"
    process = None

    def stop():
        if process is not None and process.poll() is None:
            process.terminate()
            try:
                process.wait(timeout=15)
            except subprocess.TimeoutExpired:
                process.kill()
                process.wait(timeout=5)

    def start(log):
        # Popen launches only this owned child; no shell or unrelated processes.
        child = subprocess.Popen([java, "-jar", str(jar), "--spring.profiles.active=mysql,demo"],
                                 cwd=root, stdout=log, stderr=subprocess.STDOUT)
        deadline = time.monotonic() + 60
        try:
            while time.monotonic() < deadline:
                if child.poll() is not None:
                    raise RuntimeError("Application exited; inspect target/phase5-http-*.log")
                try:
                    with urllib.request.urlopen(acceptance.BASE + "/actuator/health", timeout=2) as response:
                        if response.status == 200:
                            return child
                except (OSError, urllib.error.URLError):
                    time.sleep(0.5)
            raise RuntimeError("Application startup exceeded 60 seconds")
        except BaseException:
            child.terminate()
            child.wait(timeout=15)
            raise

    try:
        with (root / "target/phase5-http-start.log").open("w") as log:
            process = start(log)
            fixture = acceptance.main()
            stale = acceptance.Browser()
            stale.login("user@example.com", os.environ["DEMO_USER_PASSWORD"], "USER")
            stop()
        with (root / "target/phase5-http-restart.log").open("w") as log:
            process = start(log)
            stale.call("GET", "/api/auth/me", expected=401, error="UNAUTHENTICATED")
            user = acceptance.Browser()
            user.login("user@example.com", os.environ["DEMO_USER_PASSWORD"], "USER")
            detail = user.call("GET", f"/api/requisitions/me/{fixture['request']}")["data"]
            acceptance.check(detail["status"] == "RETURNED" and len(detail["statusHistory"]) == 3, "persisted history after restart")
            acceptance.check(user.call("GET", f"/api/assets?search={fixture['tag']}")["data"] == [], "persisted soft deletion")
            print("PASS: restart preserves accounts/history/soft deletion and invalidates old sessions")
    finally:
        stop()


if __name__ == "__main__":
    main()
