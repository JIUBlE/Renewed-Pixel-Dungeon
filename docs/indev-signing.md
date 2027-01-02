# Persistent Android INDEV signing (owner-controlled)

Only the experimental `feature/content-plan-v2` branch is in scope. This is not a production signing key, release, or change to the formal development branch.

## One-time owner setup

1. On a trusted personal computer, install Python 3, JDK (including `keytool`), and GitHub CLI (`gh`).
2. Authenticate GitHub CLI locally with `gh auth login --hostname github.com`. Do not send tokens or credentials in chat.
3. From a checkout of the experimental branch (or after downloading its provisioning script), run `python3 tools/indev-signing/provision.py` (Windows: `py tools/indev-signing/provision.py`). The script is restricted to the exact Renewed repository. It checks admin permission, generates or reuses a password-protected PKCS12 signing key under the user's home directory, and prompts for explicit confirmation and private backup.
4. Keep the encrypted key file `~/.renewed-indev-signing/indev.p12` and password in separate, secure private backups. Never commit them or share them with the agent. Do not generate a replacement key after provisioning.
5. The script sets the repository Actions secrets `RENEWED_INDEV_KEYSTORE_B64` and `RENEWED_INDEV_STORE_PASSWORD` via GitHub CLI's encrypted secret interface, plus the public variable `RENEWED_INDEV_CERT_SHA256` (lowercase hex, 64 characters). It will not rotate a previously pinned certificate. If interrupted, rerun with the original key and password.
6. Rerun the failed Android workflow job on the experimental branch. Confirm that its verified APK uses the pinned single signer, package `io.github.jiuble.shatteredpdworkshop.indev`, version `1.0.0-INDEV`, versionCode 938 (or higher for later builds), and that BUILD_INFO.txt contains the certificate digest. Do not distribute any build until the check passes.

## Updating a phone

Old ephemeral debug APKs use different signing certificates and cannot normally be updated in place without their original signing key. If the owner has no old save to keep, uninstall the old test app once **after** the first verified fixed-signature APK is available, and install that APK. If the owner has saves to keep, stop and plan a backup or migration before uninstalling.

For all subsequent builds, keep the same package name, same signing certificate, and nondecreasing Android versionCode. Keep the INDEV suffix so the existing test-mode gate remains enabled. Install the next APK directly over the installed one (or use `adb install -r APK`); do not uninstall or clear app data. Android's update mechanism retains app data, but changes to save serialization still need ordinary compatibility testing. Verify with a disposable save across two signed builds before claiming device-level confirmation.

The display/base version is 1.0.0; versionCode 938 is deliberately higher than the prior 937. Keep it nondecreasing and normally increment it for each distributed build; do not reset it to 100. The package and certificate are installation identity, not the display version.

## Build guard

Local Android packaging requires the owner's `RENEWED_INDEV_KEYSTORE_FILE`, `RENEWED_INDEV_STORE_PASSWORD` and `RENEWED_INDEV_CERT_SHA256` environment variables. Missing configuration or a wrong certificate fails before packaging; CI additionally checks the output APK signature before publishing its artifact. Compilation-only tasks need no key. The CI key is materialized only in the runner's temporary directory with restrictive permissions and removed on exit. Review future workflows before running them because repository Actions secrets are available to authorized workflows. Do not print the key, base64, or password, use debug fallback, or modify the pin to bypass a mismatch. The formal branch and production signing are unchanged.
