# Mat Aventuras

[![OpenSSF Baseline](https://www.bestpractices.dev/projects/16162/baseline)](https://www.bestpractices.dev/projects/16162)

Offline math and literacy game for Android, for children aged 3 to 8.

Counting, shapes, numbers, early arithmetic, logic, memory, letters, and
thirteen prize games. The child sees and hears **Portuguese from Portugal**.
A parent can change that to Brazilian Portuguese, English, Spanish, or French.
Profiles, scores, and the parent PIN stay on the phone or tablet.

The app needs **Android 8.0 or newer**.

![Ícone de Mat Aventuras](docs/branding/app-icon.png)

## Age bands

A parent, or the child with a parent nearby, picks one band. Each band has
five categories, and each category mixes several games.

| Band | Categories | Prize games |
| --- | --- | --- |
| 3 a 5 anos | Números, Formas e cores, Lógica, Memória, Letras e sons | Plataforma, subir letras, labirinto, balões, pesca, pintar, bolhas |
| 6 a 8 anos | Números e contas, Multiplicar e dividir, Dia a dia, Lógica e formas, Letras e palavras | Plataforma, subir letras, labirinto, invasores, corrida, cobra, blocos, torre, portas |

A prize opens every 5, 10, or 15 right answers. The parent chooses. What
changed in each version is in the [changelog](CHANGELOG.md).

## Install

Install **0.11.2** `app-release.apk` from
[GitHub Releases](https://github.com/pirlruc/mat-aventuras/releases/latest).
That file is signed. Do not use the 0.1.0 debug APK for daily use.
Also download `app-release.apk.sha256` and `app-release.cdx.json` (the
dependency bill).

Check the file before you install it. `apksigner` is in the Android SDK
build-tools.

```bash
sha256sum -c app-release.apk.sha256
apksigner verify --print-certs app-release.apk
```

`sha256sum` checks that the APK matches the published checksum.
`apksigner` checks the signature and prints the signer certificate.
The SHA-256 fingerprint of that certificate is `DB:C6:F8:DE:63:DE:E6:26:D8:F0:25:B3:78:BD:0C:67:F9:84:93:69:65:F5:BF:D1:B9:8A:4D:F6:59:5F:F6:40`.

The app is not on a store. Android will ask you to allow an install from
your browser or the Files app:

1. Download the APK.
2. Open **Settings → Apps → Special app access → Install unknown apps**.
3. Choose the app you used to download the file (Chrome, or Files) and turn
   **Allow from this source** on.
4. Open the APK and tap **Install**.

You can turn that permission off again after the install.

## Parent area

The home screen has **Pais**. The first visit asks you to hold
the button and answer a two-digit multiplication, then choose a PIN of four
numbers. Later visits ask for that PIN. Five wrong attempts pause the check
for a minute. If the tablet restarts during that pause, the pause ends at
the clock time you were given.

If the device key for the PIN fails, the same hold and multiplication let
you choose a new PIN. Clearing the app's storage, or uninstalling it,
deletes the profiles and the PIN.

The parent area shows sessions, points, and badges for the children on this
device. It does not send them anywhere. A parent can also delete a child there.

The children's records are encrypted. If the device loses the key, for example
after a repair, nobody can read them again, and the parent can start over.

A parent can set how long a prize lasts: 1, 2, or 3 minutes. The default is
2 minutes. Turning the screen does not start that time again. The same screen
sets how often a prize opens: every 5, 10, or 15 finished activities. The
default is 10. A wrong answer that stays on the same board does not reset
that count.

## Privacy

- No account, no advert, and no internet permission. The only permission is vibration, used by the prize games.
- The app reads aloud with the voices of the device. Install a text-to-speech voice for the chosen language in the device settings if the prompts are silent.
- The children's names and results are stored encrypted, with a key that stays in the device.
- The parent PIN is stored as a hash, never as the four digits.
- Android backup and device-to-device transfer are off, so a profile is not
  copied to another tablet.

## Screens

The first screen asks for an age band, a name, and a friend.

![Ecrã de entrada](docs/branding/screen-entry.png)

The home screen shows the five categories of that band.

![Ecrã inicial](docs/branding/screen-home.png)

A question reads itself aloud, and the answers are large cards.

![Uma pergunta](docs/branding/screen-lesson.png)

## Build from source

Open the folder in Android Studio and press **Run**. A debug build installs
beside the released app.

On the command line you need JDK 17 or newer and an Android SDK.

```bash
echo "sdk.dir=/path/to/Android/Sdk" > local.properties
./gradlew :app:assembleDebug
```

The APK is `app/build/outputs/apk/debug/app-debug.apk`. A signed release APK
comes only from GitHub Releases.

## Problems?

If a lesson or a prize misbehaves, open a
[GitHub issue](https://github.com/pirlruc/mat-aventuras/issues). For a
security problem, use the private form in [SECURITY.md](SECURITY.md).

To remove the app: **Settings → Apps → Mat Aventuras → Uninstall**.
**Storage → Clear storage** resets the profiles and the parent PIN without
uninstalling.

## For contributors

Open a [GitHub issue](https://github.com/pirlruc/mat-aventuras/issues) for a
bug or an idea. Propose a code change as a pull request. The app, comments,
and docs are in English. A text the child sees or hears goes in all five
language packs.

- [Architecture](docs/architecture.md)
- [Maintainers](docs/MAINTAINERS.md)
- [Decision log](https://github.com/pirlruc/mat-aventuras/issues?q=label%3Aepic)

## License

GNU General Public License version 3 only. See [LICENSE](LICENSE) and
<https://www.gnu.org/licenses/gpl-3.0.txt>.
[NOTICE](NOTICE) reserves commercial text-and-data-mining. The pictures and
sounds of the prize games are listed in [media licences](docs/media-licences.md).
