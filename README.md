# ARTO: Architectural Tools

ARTO is an Android app for architects in India: the day at a glance, projects with their clients and contractors, tasks, a schedule, and a set of tools. It is laid out for an upright phone. The dashboard and notes can also be used in the browser of a PC on the same Wi-Fi.

- **Home** has the time with the tithi, which opens to show the whole Panchānga; the weather and air quality; and the daily focus timer.
- **Projects** keeps each project with its site, stage, client and contractors, and a list each of clients and contractors.
- **Tasks** holds tasks and follow-ups.
- **Schedule** has a month calendar of meetings and site visits. It can be kept the same as one Google Calendar, through the phone's own calendar storage (`CalendarSync.java`): off until it is chosen, and only with the calendar permission.
- **Tools** opens the five below.
- **Sun path and wind** shows the sun's path, the shadows and the usual wind over a house on any day, set with a month and a date slider. **Edit the model** sets the building's shape, size and storeys of 3 m, and a building, trees or nothing on each of its four sides. Below are the sun paths of the whole year; and the hottest and coldest days of the last five years. The past weather is Open-Meteo's ERA5 archive, fetched once for a city.
- **Bye-laws** opens straight on the parameters, and is also kept inside each project. What is typed under Tools can be saved under a project or by a name of its own, and exported. It works out FAR, coverage, setbacks, building lines and parking for a plot by the rules of 15 planning authorities in Karnataka, with a drawing of the plot, the amendments, definitions and papers to file, and a PDF. The rules come from BYLO. `tests/ByloTest.java` compares them with answers from BYLO itself, and `tests/ByloFormTest.java` tries thousands of random and extreme forms. It is a preliminary calculation, not an approval.
- **Calculator** adds, multiplies and converts lengths, areas and volumes in feet, inches and metres. **=** saves a line to the tape.
- **Notes** holds blank notes, site measurements and selection lists, each of which can be saved as a PDF. A site measurement multiplies nos × length × breadth × height and totals the rows. A size box takes a calculation such as `2+3+(4×3)−6`, which is noted in the description.
- **Site measurements** are kept in the project they belong to, or under **No project**, and can be moved from one to the other. They can be of your own items, which are saved as a PDF, or against the rate list of a contractor who uses [COBIT](https://github.com/HolagundiWorks/COBIT): open the file the contractor sent, enter the project code, measure its items and send the file back. With **GPS** switched on, each measurement is sealed with its place and time. **Correction copy** keeps the original and highlights what was changed.
- **Voice** takes commands such as "open notes" and "add task call the plumber". The microphone is on only while the panel is open, and speech is turned into words on the phone.

The **profile** of the architect and the company, with its logo, stands on Home and at the head of the PDFs.

Personal information stays on the phone, unless Google Calendar or Google Drive is connected; no account is needed.

## City and Panchānga

**City**, in the settings, sets the place for the weather, air quality, sun path and Panchānga. 95 Indian cities are on the phone, and any other place in India can be searched for online.

The **Panchānga** can be switched off. It is calculated on the phone for the chosen city (`Panchanga.java`: positions of the sun and moon after Meeus, Lahiri ayanamsa, values at sunrise), with months ending at the new moon or at the full moon. Nothing about it is fetched.

The calculation is checked against NASA/JPL Horizons for 2026 and 2027: tithis change within about 1.3 minutes of it. It has not been compared with the printed Rashtriya Panchang, and does not give the solar day numbers of the Tamil, Malayalam, Bengali or Odia calendars.

## Use on a PC

**Use on a PC**, in the settings, serves ARTO to a browser on the same Wi-Fi, at the address and with the six-digit code the phone shows. Nothing is installed on the PC. The page is one file, `assets/web.html`, written to the [Carbon Design System](https://carbondesignsystem.com/) by hand so that it needs no internet. It switches itself off after two hours without use.

## Security

- **On the phone** projects, clients, contractors, the profile, notes, site measurements, tasks, the schedule and the calculator tape are encrypted with AES-256-GCM. The key is sealed by one in Android's key store that cannot leave the phone (`Vault.java`). If the phone loses its key, as a reset of its security can cause, only a backup brings the data back.
- **On the network** the PC page is HTTPS only, TLS 1.2 or 1.3, with a self-signed certificate made on the phone (`Tls.java`, `SelfSigned.java`). No authority vouches for an address inside a home or office, so the browser warns once; the phone shows the certificate's SHA-256 fingerprint to compare.
- **Backups** are encrypted once a password is set under Backup (PBKDF2 with 200,000 rounds, AES-256-GCM). Without one, whoever has the file can read it. A forgotten password cannot be recovered.
- PDFs and measurement files that are sent to others are not encrypted.

## Backup

**Daily backup** is on from the start. On each day with changes it saves one file in Downloads/ARTO and keeps the last 30. **Connect**, beside Google Drive, also keeps one file there up to date; this needs the Google Drive app. A backup made by ARLU, the launcher ARTO shares its tools with, can be restored too.

## Build on Windows

The app is plain Java with Material Components, built directly with the Android SDK tools, without Gradle. Place these in `tools`, which is not committed:

```text
tools/jdk/<JDK 17 distribution>/
tools/build-tools/android-14/        aapt2.exe, d8.bat, zipalign.exe, apksigner.bat
tools/platform/android-12/android.jar
tools/libs/                          the files listed in libs.txt, with their sizes and addresses
tools/voice/assets/voice-model/      the contents of the folder in vosk-model-small-en-in-0.4.zip
```

The voice model is at [alphacephei.com](https://alphacephei.com/vosk/models/vosk-model-small-en-in-0.4.zip). Then:

```powershell
.\Build-Arto.ps1
.\Test-Arto.ps1
adb install -r ARTO.apk
```

The first build makes a signing key, `signing.jks`, which is not committed. Keep it: an update installs only if it is signed with the same key.

## Design

The screens are Material 3 in the colours of the Carbon Design System, in a light and a dark theme. [docs/design-standard.md](docs/design-standard.md) says how, and lists the exceptions.

## Licence

ARTO is open source under the [Apache License 2.0](LICENSE). See also [NOTICE](NOTICE).

## Developer

Developed by Holagundi Works, [office@hcworks.in](mailto:office@hcworks.in). Source code: [github.com/HolagundiWorks](https://github.com/HolagundiWorks).

## Third-party assets

- [Open-Meteo](https://open-meteo.com/) supplies weather, modelled air quality and the city search (CC BY 4.0). The places are from [GeoNames](https://www.geonames.org/) (CC BY 4.0).
- [NASA Scientific Visualization Studio](https://svs.gsfc.nasa.gov/) supplies the Moon's pictures and data, and [NASA/JPL Horizons](https://ssd.jpl.nasa.gov/horizons/) the positions the Panchānga is tested against.
- [Vosk](https://github.com/alphacep/vosk-api) and its Indian English model (Apache 2.0) and [JNA](https://github.com/java-native-access/jna) (Apache 2.0 or LGPL 2.1) turn speech into words.
- [Noto Sans](assets/NotoSans-LICENSE.txt), [IBM Plex Sans](assets/IBMPlexSans-LICENSE.txt) and [IBM Plex Mono](assets/IBMPlexMono-LICENSE.txt), SIL Open Font License
- [Material Symbols](assets/MaterialSymbols-LICENSE.md) and [Carbon icons](assets/Carbon-Icons-LICENSE.txt), Apache 2.0
- The libraries in `libs.txt`, mostly Apache 2.0
