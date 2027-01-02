#!/usr/bin/env python3
"""Owner-run provisioning for the independent, persistent Renewed INDEV signer."""
import base64
import getpass
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys

REPO = "github.com/JIUBlE/Renewed-Pixel-Dungeon"
ALIAS = "renewed-indev"
PIN = "RENEWED_INDEV_CERT_SHA256"
KEY = "RENEWED_INDEV_KEYSTORE_B64"
PASSWORD = "RENEWED_INDEV_STORE_PASSWORD"
KEY_FILE = Path.home() / ".renewed-indev-signing" / "indev.p12"


def run(args, *, data=None, env=None):
    result = subprocess.run(args, input=data, env=env, capture_output=True, check=False)
    if result.returncode:
        # Do not print subprocess arguments, credentials, or program output.
        raise RuntimeError(f"{args[0]} failed (exit {result.returncode}); check authentication, permissions or key password and retry.")
    return result.stdout


def gh(*args, data=None):
    return run(["gh", *args, "--repo", REPO], data=data)


def keytool(key_file, password, *args):
    env = dict(os.environ)
    env[PASSWORD] = password
    return run(["keytool", *args, "-alias", ALIAS, "-storetype", "PKCS12",
                "-keystore", str(key_file), "-storepass:env", PASSWORD], env=env)


def pinned_state(pin, secret_names, key_exists):
    if pin is not None:
        if not re.fullmatch(r"[0-9a-f]{64}", pin):
            raise RuntimeError("Existing certificate pin is invalid. Do not overwrite it; inspect the repository configuration.")
        if not key_exists:
            raise RuntimeError("A fixed certificate already exists. Restore the ORIGINAL local key from backup; never generate a replacement.")
    elif {KEY, PASSWORD} & set(secret_names):
        raise RuntimeError("A signing secret exists without its certificate pin. Stop and recover the original configuration.")


def main():
    for command in ("gh", "keytool"):
        if not shutil.which(command):
            raise RuntimeError(f"Install {command} (GitHub CLI or JDK) and ensure it is in PATH.")
    run(["gh", "auth", "status", "--hostname", "github.com"])
    repo = json.loads(run(["gh", "repo", "view", REPO, "--json", "nameWithOwner,viewerPermission"]))
    if repo["nameWithOwner"].lower() != "jiuble/renewed-pixel-dungeon" or repo["viewerPermission"] != "ADMIN":
        raise RuntimeError("Owner/admin access to the exact Renewed repository is required.")
    variables = json.loads(gh("variable", "list", "--json", "name,value"))
    existing_pin = next((v["value"] for v in variables if v["name"] == PIN), None)
    names = {v["name"] for v in json.loads(gh("secret", "list", "--app", "actions", "--json", "name"))}
    if KEY_FILE.is_symlink() or KEY_FILE.parent.is_symlink():
        raise RuntimeError("Refusing a symlink for the signing key or its directory.")
    exists = KEY_FILE.is_file()
    pinned_state(existing_pin, names, exists)
    print(f"Target: {REPO}\nPrivate key file: {KEY_FILE}")
    if exists:
        print("Reusing the original local key. No key rotation.")
        password = getpass.getpass("Existing keystore password: ")
    else:
        print("Creating the first fixed INDEV key; keep the file and password backed up privately.")
        password = getpass.getpass("New keystore password (16+ printable ASCII characters): ")
        if len(password) < 16 or any(not 32 < ord(c) < 127 for c in password):
            raise RuntimeError("Choose 16+ printable non-space ASCII characters.")
        if password != getpass.getpass("Confirm password: "):
            raise RuntimeError("Passwords do not match.")
    if not password:
        raise RuntimeError("A password is required.")
    if input("Type RENEWED to approve provisioning for this repository: ") != "RENEWED":
        raise RuntimeError("Cancelled; nothing uploaded.")
    if not exists:
        KEY_FILE.parent.mkdir(mode=0o700, parents=True, exist_ok=True)
        if os.name == "posix":
            KEY_FILE.parent.chmod(0o700)
            os.umask(0o077)
        keytool(KEY_FILE, password, "-genkeypair", "-keyalg", "RSA", "-keysize", "3072",
                "-validity", "10000", "-dname", "CN=Renewed INDEV, O=Renewed Pixel Dungeon",
                "-keypass:env", PASSWORD)
    if os.name == "posix":
        KEY_FILE.chmod(0o600)
    digest = hashlib.sha256(keytool(KEY_FILE, password, "-exportcert")).hexdigest()
    if existing_pin is not None and existing_pin != digest:
        raise RuntimeError("Local certificate does not match the existing pin; refusing to change anything.")
    print(f"Public certificate SHA-256: {digest}")
    print("Back up the encrypted key file and password separately, now.")
    if input("Type BACKEDUP after storing your private backup: ") != "BACKEDUP":
        raise RuntimeError("Stopped before sending anything to GitHub; rerun with the same key.")
    encoded = base64.b64encode(KEY_FILE.read_bytes())
    if len(encoded) > 48 * 1024:
        raise RuntimeError("Encoded key exceeds GitHub's secret size limit.")
    # Set the public pin first. If an upload fails, rerun with the same local key;
    # never generate or pin another key to recover from a partial upload.
    if existing_pin is None:
        gh("variable", "set", PIN, "--body", digest)
    gh("secret", "set", KEY, "--app", "actions", data=encoded)
    gh("secret", "set", PASSWORD, "--app", "actions", data=password.encode("ascii"))
    verified = json.loads(gh("variable", "list", "--json", "name,value"))
    if not any(v["name"] == PIN and v["value"] == digest for v in verified):
        raise RuntimeError("Certificate pin verification failed.")
    names = {v["name"] for v in json.loads(gh("secret", "list", "--app", "actions", "--json", "name"))}
    if not {KEY, PASSWORD} <= names:
        raise RuntimeError("Secret-name verification failed.")
    print("Provisioned. Keep this key and password permanently; rerun the INDEV CI and verify its APK.")


if __name__ == "__main__":
    try:
        main()
    except (RuntimeError, OSError, ValueError, KeyboardInterrupt, EOFError) as exc:
        print(f"Stopped: {exc}", file=sys.stderr)
        sys.exit(1)
