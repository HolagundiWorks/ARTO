# ARTO: Architectural Tools

ARTO is an Android app for architects in India: the day at a glance, projects with their clients and contractors, tasks, a schedule, and a set of tools. It is laid out for an upright phone. The dashboard and notes can also be used in the browser of a PC on the same Wi-Fi.

- **Home** has the time with the tithi, which opens to show the whole Panchānga; the weather and air quality; and the daily focus timer. The button at the top lays it on its side as a **desk display**, for a phone standing on a desk: the screen stays on for as long as that is open, so keep it plugged in. Four widgets go on the phone's home screen (Settings, Widgets): Today, Tasks, Coming up and Tools.
- **Projects** keeps each project with its site, stage, client and contractors, and a list each of clients, contractors and consultants. A project has four parts: **Overview**, **Work**, **Site** and **Fees**. **Needs attention** over the list of projects gathers what is late, critical or due within a week in all of them.
- **Minutes of meeting** are kept in the project: who was present, what was discussed and decided, and who does what by when. They can be begun from a meeting in Schedule. The actions stand in Tasks too, one's own as tasks and those of others as follow-ups, and a tick in either place finishes them in both.
- **Site visit report** holds observations with photos, and instructions to the contractor with a date.
- **Snag list**, one for each project, holds the defects by room, each with photos, the contractor who puts it right, a date, and whether it is open or closed. The PDF can be of all, of the open ones, or of one contractor's.
- **Overview** also has the brief: what the client wants, the plot and what is on site.
- **Work** keeps tasks (in Tasks and Follow-up too), the list of drawings with their revisions and files, transmittals, approvals, decisions, the programme, selections, letters and bye-laws.
- **Site** keeps a daily site log, queries (RFI), submittals, site instructions, material orders, and levels with their rooms, which are offered when a snag is written. Snags can be marked Attention or Critical.
- **Fees** keeps fee proposals with their stages, which can also be made out as an agreement, invoices with receipts and TDS, and time spent. An invoice can be begun from a stage of an accepted proposal. Amounts are before tax.
- Each record goes through its own steps, keeps when each was taken, and can be shared as a PDF, as can most lists. The kinds, their fields and steps are all in `Record.java`. The file of a drawing stays where it is on the phone; ARTO keeps only the way to it, so it is not in the backups. PDFs and pictures open inside ARTO.
- **Tasks** holds tasks and follow-ups.
- **Schedule** has a month calendar of meetings and site visits. It can be kept the same as one Google Calendar, through the phone's own calendar storage (`CalendarSync.java`): off until it is chosen, and only with the calendar permission.
- **Tools** opens the five below.
- **Sun path and wind** shows the sun's path, the shadows and the usual wind over a house on any day, set with a month and a date slider. **Edit the model** sets the building's shape, size and storeys of 3 m, and a building, trees or nothing on each of its four sides. Below are the sun paths of the whole year; and the hottest and coldest days of the last five years. The past weather is Open-Meteo's ERA5 archive, fetched once for a city.
- **Bye-laws** opens straight on the parameters, and is also kept inside each project. What is typed under Tools can be saved under a project or by a name of its own, and exported. It works out FAR, coverage, setbacks, building lines and parking for a plot by the rules of 15 planning authorities in Karnataka, with a drawing of the plot, the amendments, definitions and papers to file, and a PDF. The rules come from BYLO. `tests/ByloTest.java` compares them with answers from BYLO itself, and `tests/ByloFormTest.java` tries thousands of random and extreme forms. It is a preliminary calculation, not an approval.
- **Calculator** adds, multiplies and converts lengths, areas and volumes in feet, inches and metres. **=** saves a line to the tape.
- **Notes** holds blank notes, site measurements and selection lists, each of which can be saved as a PDF. A site measurement multiplies nos × length × breadth × height and totals the rows. A size box takes a calculation such as `2+3+(4×3)−6`, which is noted in the description.
- **Site measurements** are kept in the project they belong to, or under **No project**, and can be moved from one to the other. They can be of your own items, which are saved as a PDF, or against the rate list of a contractor who uses [COBIT](https://github.com/HolagundiWorks/COBIT): open the file the contractor sent, enter the project code, measure its items and send the file back. With **GPS** switched on, each measurement is sealed with its place and time. **Correction copy** keeps the original and highlights what was changed.
- **Voice** takes commands such as "open notes" and "add task call the plumber". The microphone is on only while the panel is open, and speech is turned into words on the phone.

A tap on a photo opens it to be marked: freehand, with an arrow, a circle or a few words. The marks are kept beside the photo, which stays as it was taken, and show in the PDF.

Photos are taken in ARTO (`CameraPage.java`), which needs no other camera app, or picked from the phone. Each is made smaller, to 1280 pixels, under a strip with ARTO's logo, the architect, the project, the GPS position and the time. The same is written into the photo file as EXIF data (`Exif.java`). The position is known only for a photo taken in ARTO with **GPS on photos** switched on; what is not known is left out.

The **profile** of the architect and the company, with its logo, stands on Home and at the head of the PDFs.

Personal information stays on the phone, unless Google Calendar or Google Drive is connected; no account is needed.

## City and Panchānga

**City**, in the settings, sets the place for the weather, air quality, sun path and Panchānga. 95 Indian cities are on the phone, and any other place in India can be searched for online.

The **Panchānga** can be switched off. It is calculated on the phone for the chosen city (`Panchanga.java`: positions of the sun and moon after Meeus, Lahiri ayanamsa, values at sunrise), with months ending at the new moon or at the full moon. Nothing about it is fetched.

The calculation is checked against NASA/JPL Horizons for 2026 and 2027: tithis change within about 1.3 minutes of it. It has not been compared with the printed Rashtriya Panchang, and does not give the solar day numbers of the Tamil, Malayalam, Bengali or Odia calendars.

## Use on a PC

**Use on a PC**, in the settings, serves ARTO to a browser on the same Wi-Fi, at the address and with the six-digit code the phone shows. Nothing is installed on the PC. The page is one file, `assets/web.html`, written to the [Carbon Design System](https://carbondesignsystem.com/) by hand so that it needs no internet. It switches itself off after two hours without use.

## ARTO at the office

The phone app can work with [ARTO on the desktop](https://github.com/HolagundiWorks/Esti-Desktop), the program for estimates and final bills. Under **Settings, ARTO at the office**, enter the address that ARTO on the main PC shows under **Administration, Network sharing**, compare the fingerprint, sign in as a company user and choose the projects to join.

- **To the office:** tasks, drawings, snags, site visits, minutes, the daily log, queries and running bills measured against the contractor's agreement.
- **From the office:** the agreed items and rates, quantities billed before, replies and statuses, and the state and amount of each running bill.

It syncs every minute while ARTO is open on Wi-Fi; away from the office, changes wait on the phone. If both sides change the same status or reply, the office's stands. The connection is TLS, tied to the fingerprint you confirmed. Fees, contacts and photos are not sent. The office prices and certifies the bill; the amount on the phone is a guide.

## Security

- **On the phone** projects, clients, contractors, the profile, minutes, site visits, snags and their photos, notes, site measurements, tasks, the schedule and the calculator tape are encrypted with AES-256-GCM. The key is sealed by one in Android's key store that cannot leave the phone (`Vault.java`). If the phone loses its key, as a reset of its security can cause, only a backup brings the data back.
- **On the network** the PC page is HTTPS only, TLS 1.2 or 1.3, with a self-signed certificate made on the phone (`Tls.java`, `SelfSigned.java`). No authority vouches for an address inside a home or office, so the browser warns once; the phone shows the certificate's SHA-256 fingerprint to compare.
- **Backups** are encrypted once a password is set under Backup (PBKDF2 with 200,000 rounds, AES-256-GCM). Without one, whoever has the file can read it. A forgotten password cannot be recovered.
- **The camera** is used only while its page is open, and only with the phone's permission, asked for at the first photo. What it takes is encrypted before it is stored, and is not in the phone's gallery.
- PDFs and measurement files that are sent to others are not encrypted.

## Backup

**Daily backup** is on from the start. On each day with changes it saves one file in Downloads/ARTO and keeps the last 30. **Connect**, beside Google Drive, also keeps one file there up to date; this needs the Google Drive app. Photos are not in these backups, which would grow too large: **Export** beside **Photos** saves them all in one ZIP file, encrypted if a backup password is set, and **Restore** takes that file too. A backup made by ARLU, the launcher ARTO shares its tools with, can be restored too.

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

The screens are Material 3 in the colours of the Carbon Design System, in one light theme. [docs/design-standard.md](docs/design-standard.md) says how, and lists the exceptions.

## Licence

ARTO is open source under the [Apache License 2.0](LICENSE). See also [NOTICE](NOTICE).

## Developer

Developed by Holagundi Works, [office@hcworks.in](mailto:office@hcworks.in). Source code: [github.com/HolagundiWorks](https://github.com/HolagundiWorks).

## Third-party assets

- [Open-Meteo](https://open-meteo.com/) supplies weather, modelled air quality and the city search (CC BY 4.0). The places are from [GeoNames](https://www.geonames.org/) (CC BY 4.0).
- [NASA Scientific Visualization Studio](https://svs.gsfc.nasa.gov/) supplies the Moon's pictures and data, and [NASA/JPL Horizons](https://ssd.jpl.nasa.gov/horizons/) the positions the Panchānga is tested against.
- [Vosk](https://github.com/alphacep/vosk-api) and its Indian English model (Apache 2.0) and [JNA](https://github.com/java-native-access/jna) (Apache 2.0 or LGPL 2.1) turn speech into words.
- [Noto Sans](assets/NotoSans-LICENSE.txt), SIL Open Font License
- [Material Symbols](assets/MaterialSymbols-LICENSE.md) and [Carbon icons](assets/Carbon-Icons-LICENSE.txt), Apache 2.0
- The libraries in `libs.txt`, mostly Apache 2.0

The kinds of project record and the first text of a fee proposal (`ProposalText.java`) are adapted from [AORMS-Mobile](https://github.com/HolagundiWorks/AORMS-Mobile) (MIT, Holagundi Works). That text is a draft to be reviewed, not a form of the Council of Architecture.
