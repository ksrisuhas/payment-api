"""Exercise a disposable local demo. No third-party libraries needed."""
import json
import os
import uuid
from decimal import Decimal
from urllib.request import Request, urlopen
from urllib.error import HTTPError

base = "http://127.0.0.1:" + os.getenv("PAY_PORT", "8080")
headers = {"Content-Type": "application/json"}


def call(path, data=None, status=200, key=None):
    extra = {"Idempotency-Key": key} if key else {}
    request = Request(base + "/api/v1" + path, json.dumps(data).encode() if data else None,
                      {**headers, **extra})
    try:
        response = urlopen(request, timeout=10)
    except HTTPError as err:
        response = err
    with response:
        body = json.load(response, parse_float=Decimal)
        print(response.status, path, body.get("code", "") if isinstance(body, dict) else "")
        assert response.status == status and response.headers.get("X-Request-Id")
        return body


if __name__ == "__main__":
    with urlopen(base + "/demo.html", timeout=15) as demo:
        assert b"Retry same key" in demo.read()
    with urlopen(base + "/v3/api-docs", timeout=15) as response:
        assert len(json.load(response)["paths"]) >= 9
    call("/accounts", status=401)
    token = call("/auth/login", {"email": "asha@example.test", "password": "Demo-wallet-2026"})
    headers["Authorization"] = "Bearer " + token["accessToken"]
    initial = call("/accounts/101/balance")["balance"]
    key = str(uuid.uuid4())
    data = {"fromAccountId": 101, "toAccountId": 102, "amount": 5}
    created = call("/transfers", data, 201, key)
    assert call("/transfers", data, 200, key) == created
    call("/transfers", dict(data, amount=6), 409, key)
    call("/transfers", dict(data, amount=99999999), 422, key + "-new")
    assert call("/accounts/101/balance")["balance"] == initial - 5
    assert call("/accounts/101/transactions?reference=" + created["transferId"]) == [created]
    call("/accounts/102", status=404)
    print("Demo passed. One debit, one receipt, one replay.")
