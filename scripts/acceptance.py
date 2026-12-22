"""Run against a disposable, running mysql,demo instance. Python standard library only.

Credentials: DEMO_ADMIN_PASSWORD / DEMO_USER_PASSWORD (never printed).
Leaves uniquely named history/soft-deleted assets for restart inspection; rerunnable.
"""
import datetime as dt
import http.cookiejar
import json
import os
import sys
import urllib.error
import urllib.request
import uuid

BASE = os.environ.get("ACCEPTANCE_BASE_URL", "http://localhost:8080").rstrip("/")


def check(condition, message):
    if not condition:
        raise AssertionError(message)


class Browser:
    def __init__(self):
        self.cookies = http.cookiejar.CookieJar()
        self.http = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(self.cookies))
        self.csrf = None

    def call(self, method, path, body=None, expected=200, error=None, csrf=True, raw=None):
        headers = {"Origin": "http://localhost:5173"}
        if csrf and self.csrf and method not in ("GET", "OPTIONS"):
            headers[self.csrf["headerName"]] = self.csrf["token"]
        payload = raw if raw is not None else (json.dumps(body).encode() if body is not None else None)
        if payload is not None:
            headers["Content-Type"] = "application/json"
        request = urllib.request.Request(BASE + path, data=payload, headers=headers, method=method)
        try:
            response = self.http.open(request, timeout=15)
        except urllib.error.HTTPError as exc:
            response = exc
        with response:
            content = response.read()
            check(response.status == expected, f"{method} {path}: expected {expected}, got {response.status}")
            check(response.headers.get("Access-Control-Allow-Origin") == headers["Origin"], "CORS origin")
            check(response.headers.get("Access-Control-Allow-Credentials") == "true", "CORS credentials")
            if expected == 204:
                check(not content, "204 must have an empty body")
                return None
            result = json.loads(content)
            check(isinstance(result.get("message"), str), "message envelope")
            if error:
                check(result.get("errorCode") == error, f"{path}: expected {error}")
            else:
                check("data" in result, "data envelope")
            return result

    def bootstrap(self):
        self.csrf = self.call("GET", "/api/auth/csrf")["data"]

    def login(self, username, password, role):
        self.bootstrap()
        old_cookie = next(c.value for c in self.cookies if c.name == "JSESSIONID")
        old_csrf = self.csrf
        account = self.call("POST", "/api/auth/login", {"username": username, "password": password})["data"]
        check(set(account) == {"id", "username", "firstName", "lastName", "name", "role"} and account["role"] == role, "account DTO")
        check(next(c.value for c in self.cookies if c.name == "JSESSIONID") != old_cookie, "session rotation")
        self.csrf = old_csrf
        self.call("POST", "/api/auth/logout", expected=403, error="FORBIDDEN")
        self.bootstrap()
        check(self.call("GET", "/api/auth/me")["data"] == account, "session restoration")
        return account


def main():
    admin_password = os.environ["DEMO_ADMIN_PASSWORD"]
    user_password = os.environ["DEMO_USER_PASSWORD"]
    admin, user, anonymous = Browser(), Browser(), Browser()
    anonymous.call("GET", "/api/auth/me", expected=401, error="UNAUTHENTICATED")
    anonymous.call("POST", "/api/auth/login", {}, expected=403, error="FORBIDDEN", csrf=False)
    admin.login("admin@example.com", admin_password, "ADMIN")
    account = user.login("user@example.com", user_password, "USER")
    user.call("GET", "/api/admin/requisitions", expected=403, error="FORBIDDEN")
    admin.call("GET", "/api/assets", expected=403, error="FORBIDDEN")
    tag = "accept-" + uuid.uuid4().hex[:12]
    category = admin.call("POST", "/api/admin/categories", {"name": tag}, 201)["data"]["id"]
    admin.call("POST", "/api/admin/categories", {"name": tag}, 409, "DUPLICATE_CATEGORY_NAME")
    admin.call("PUT", f"/api/admin/categories/{category}", {"name": tag + "-renamed"})
    check(len(user.call("GET", f"/api/categories?search={tag}")["data"]) == 1, "category search")
    asset_body = {"code": tag, "name": tag, "categoryId": category, "availabilityStatus": "AVAILABLE"}
    asset = admin.call("POST", "/api/admin/assets", asset_body, 201)["data"]["id"]
    admin.call("POST", "/api/admin/assets", asset_body, 409, "DUPLICATE_ASSET_CODE")
    admin.call("PUT", f"/api/admin/assets/{asset}", asset_body)
    today = dt.datetime.now(dt.timezone(dt.timedelta(hours=7))).date()
    tomorrow = today + dt.timedelta(days=1)
    def submit(start, end):
        return user.call("POST", "/api/requisitions", {
            "assetId": asset, "borrowDate": str(start), "returnDueDate": str(end),
            "necessityRemarks": "Acceptance walkthrough", "requestedBy": {"id": -1}, "status": "APPROVED"
        }, 201)["data"]
    first, second = submit(today, tomorrow), submit(today, tomorrow)
    check(first["requestedBy"]["id"] == account["id"] and first["status"] == "PENDING", "server identity/status")
    decision = lambda ident, action, code=200, error=None: admin.call(
        "POST", f"/api/admin/requisitions/{ident}/{action}", {"notes": " Reviewed "}, code, error)
    admin.call("DELETE", f"/api/admin/assets/{asset}", expected=409, error="ASSET_HAS_ACTIVE_REQUISITIONS")
    decision(first["id"], "approve")
    decision(second["id"], "approve", 409, "ASSET_DATE_CONFLICT")
    decision(second["id"], "reject")
    decision(second["id"], "reject", 409, "INVALID_STATUS_TRANSITION")
    user.call("POST", f"/api/admin/requisitions/{first['id']}/return", expected=403, error="FORBIDDEN")
    admin.call("PUT", f"/api/admin/assets/{asset}", {**asset_body, "availabilityStatus": "UNAVAILABLE"}, 409, "ASSET_HAS_ACTIVE_REQUISITIONS")
    for path in ("/api/admin/assets", "/api/admin/requisitions", "/api/assets", "/api/requisitions/me"):
        browser = admin if "/admin/" in path else user
        result = browser.call("GET", path + f"?search={tag}&size=1")
        expected_total = 2 if "requisitions" in path else 1
        check(result["pagination"] == {"page": 0, "size": 1, "totalElements": expected_total, "totalPages": expected_total}, "pagination totals")
        check(len(result["data"]) == 1 and "statusHistory" not in result["data"][0], "list DTO")
        empty = browser.call("GET", path + f"?search={tag}&page=99")
        check(empty["data"] == [] and empty["pagination"]["totalElements"] == expected_total, "empty page totals")
    admin.call("GET", f"/api/admin/requisitions/{first['id']}")
    admin.call("POST", f"/api/admin/requisitions/{first['id']}/return")
    decision(first["id"], "return", 409, "INVALID_STATUS_TRANSITION")
    detail = user.call("GET", f"/api/requisitions/me/{first['id']}")["data"]
    check([h["status"] for h in detail["statusHistory"]] == ["PENDING", "APPROVED", "RETURNED"], "chronological history")
    check(detail["returnedAt"].endswith("+07:00") and detail["requestedAt"].endswith("+07:00"), "timestamp offsets")
    check(detail["statusHistory"][1]["notes"] == "Reviewed", "normalized decision notes")
    # Confirmed returns release today and the remaining scheduled dates immediately.
    today_browse = user.call("GET", f"/api/assets?search={tag}&borrowDate={today}&returnDueDate={today}")["data"][0]
    check(today_browse["borrowingAvailable"] and today_browse["borrowingStatus"] == "AVAILABLE", "return releases today")
    browse = user.call("GET", f"/api/assets?search={tag}&borrowDate={tomorrow}&returnDueDate={tomorrow}")["data"][0]
    check(browse["borrowingAvailable"] and browse["availabilityStatus"] == "AVAILABLE", "return releases future dates")
    admin.call("DELETE", f"/api/admin/assets/{asset}", expected=204)
    user.call("GET", f"/api/requisitions/me/{first['id']}")
    admin.call("POST", "/api/admin/assets", asset_body, 409, "DUPLICATE_ASSET_CODE")
    admin.call("DELETE", f"/api/admin/categories/{category}", expected=204)
    check(user.call("GET", "/api/categories?search=" + tag)["data"] == [], "deleted category hidden")
    user.call("GET", f"/api/requisitions/me/{first['id']}")
    spare = admin.call("POST", "/api/admin/categories", {"name": tag + "-empty"}, 201)["data"]["id"]
    admin.call("DELETE", f"/api/admin/categories/{spare}", expected=204)
    admin.call("GET", "/api/admin/assets?size=101", expected=400, error="VALIDATION_ERROR")
    admin.call("POST", "/api/admin/categories", expected=400, error="VALIDATION_ERROR", raw=b"{")
    user.call("GET", "/api/requisitions/me/9223372036854775807", expected=404, error="NOT_FOUND")
    for browser in (admin, user):
        browser.call("POST", "/api/auth/logout", expected=204)
        browser.call("GET", "/api/auth/me", expected=401, error="UNAUTHENTICATED")
    print(f"PASS: all 20 endpoints; lifecycle, cookies/CSRF/CORS, filters, errors, history. Fixture: {tag}")
    return {"request": first["id"], "asset": asset, "category": category, "tag": tag}


if __name__ == "__main__":
    try:
        main()
    except (AssertionError, KeyError, OSError, ValueError) as exc:
        print(f"FAIL: {exc}", file=sys.stderr)
        sys.exit(1)
