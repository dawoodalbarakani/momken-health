#!/usr/bin/env python3
"""Local development launcher. Reads key=value pairs without shell evaluation."""
import os
import pathlib

for raw in pathlib.Path(".env").read_text().splitlines():
    line = raw.strip()
    if not line or line.startswith("#") or "=" not in line:
        continue
    key, value = line.split("=", 1)
    value = value.strip()
    if len(value) >= 2 and value[0] == value[-1] and value[0] in ("'", '"'):
        value = value[1:-1]
    os.environ.setdefault(key.strip(), value)

os.environ.setdefault("APP_ENV", "development")
os.environ.setdefault("DEV_OTP_CODE", "246810")
os.environ.setdefault("PORT", "18083")
os.execvp("go", ["go", "run", "./cmd/api"])
