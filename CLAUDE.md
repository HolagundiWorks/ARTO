# Rules for AI agents

ARTO is an ordinary Android app, not a launcher, in plain Java without Gradle.

- **Design**: follow [docs/design-standard.md](docs/design-standard.md). Change it first when a decision changes, then the code.
- **Font**: Noto Sans is the one font of every app of the suite: screens, PDFs, pictures and PC pages. Do not add another, and do not bring back IBM Plex, which Carbon would use. The standard lists the exceptions.
- **Theme**: light only, in the app, its widgets and on the PC page. Do not add a dark theme or a choice of one.
- **Colours**: Material 3 on Android and Carbon on the PC page, with Carbon's colours from `Tokens.java` in both.
- **Check**: build with `Build-Arto.ps1`, then run `Test-Arto.ps1`.
- **This repository is public**: commit no personal data, no `*.jks` key and no APK. The contact is office@hcworks.in.
- **Do not commit or push** unless the user asks for it.
