# Contributing to Buff

Thanks for helping. For anything bigger than a small fix, open an issue first, so we agree on the idea before you spend time on it.

## Make a change

1. Fork this repository and clone your fork.
2. Make a branch: `git switch -c short-name-for-the-change`
3. Build it with JDK 17 and the Android SDK: `./gradlew assembleDebug`
4. Install `app/build/outputs/apk/debug/app-debug.apk`. It is a separate app from the one on the Releases page, so your own log there is safe. It starts with an invented log.
5. Run the quick tests: `./gradlew testDebugUnitTest`
6. Push your branch and open a pull request against `main`.

`sh scripts/test.sh` runs all tests. It needs Windows with Git Bash and a running emulator. Never run the device tests on a phone you use: they uninstall the debug app and its data afterwards. If you can't run them, say so in the pull request.

## What makes a pull request easy to merge

- One change at a time, with a sentence on what it does and why.
- A screenshot in both the light and the dark look, if something on screen changes.
- A test, if you change how something is counted, suggested or saved.
- A source for exercise or skincare advice.

## Please don't

- Commit personal data, backups, signing keys or passwords.
- Add internet access, accounts or tracking. Everything stays on the phone.
- Raise the version number. That happens with each release.

Commits show your email address to everyone. GitHub can give you a no-reply address instead, under Settings, Emails.

By contributing, you agree that your work is shared under the [MIT License](LICENSE).
