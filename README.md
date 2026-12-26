![Buff, a workout and skincare tracker for Android](docs/preview.png)

# Buff: workout and skincare tracker for Android

Buff is a free, open-source gym log for Android. Log your lifts between sets, with a moving 3D body that shows how each exercise is done. It also tracks your skincare routine, and it works offline.

### [Download Buff for Android](https://github.com/alok-xavier/buff/releases/latest/download/Buff.apk)

Needs Android 13 or newer. Open the file on your phone and allow the install when Android asks. To update, install the newer file over the old one; your log stays.

**Your data stays on your phone.** There is no account, and the app has no internet permission. It saves a backup file to your Downloads folder after each workout.

![The app in its dark look](docs/dark.png)

## Workouts

- **22 exercises in 3D.** The body does the lift on its machine, with the working muscles lit. Turn it, pause it, and read how to set up, what to avoid and when to stop.
- **One tap for a set.** Weight and reps are filled in from last time. The app suggests warm-ups, shows which plates to load, and says when to go heavier or lighter.
- **Rest timer on the lock screen**, with the next set and a Log button.
- **Push, pull, legs, or your own split.** It suggests the next day by order, not by weekday, so a missed day doesn't matter.
- **A map of your week.** See which muscles got enough sets and which didn't.
- **Body weight, body fat, protein and calories**, if you want them.
- **Plans from an AI app you already use.** Copy the request, paste the answer, and approve each line. The app checks every weight first.

## Skincare

- **After waking and before sleep** instead of morning and night, so it also works with odd hours.
- **Spacing rules** for strong products, such as a retinoid twice a week and never two nights in a row, and a warning for pairs that don't go together.
- **Home screen widgets** for the next skincare step and the next workout.

![The app in its light look](docs/light.png)

## Build it yourself

You need JDK 17 and the Android SDK.

```sh
./gradlew assembleDebug        # starts with an invented log, for trying things out
./gradlew testDebugUnitTest    # quick tests
sh scripts/test.sh             # all tests, on an emulator only
```

The scripts expect Windows with Git Bash. It's written in Kotlin with Jetpack Compose, Glance for the widgets, Room for the data and three.js for the 3D page.

| Where | What |
|---|---|
| `app/src/main` | The app |
| `app/src/debug` | Invented starting data for development and tests |
| `app/src/friends` | Starting data of the version to download: exercises and a basic routine, no log |
| `app/src/main/assets/three` | The 3D body, machines and movements |
| `design` | Scripts that make the pictures, the exercise guides and the icon |

## Credits

- 3D body: human-muscle-rig © 2026 Robin Neubauer, licensed under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Adapted from BodyParts3D, © The Database Center for Life Science licensed under [CC Attribution 4.0 International](https://dbarchive.biosciencedbc.jp/en/bodyparts3d/). Changed for this app; see [NOTICE.md](app/src/main/assets/three/NOTICE.md).
- [three.js](https://threejs.org), MIT License.
- Archivo typeface, [SIL Open Font License](design/Archivo-OFL.txt).

The exercise and skincare texts are general guidance, not medical advice.

## Contributing

Ideas and fixes are welcome. [CONTRIBUTING.md](CONTRIBUTING.md) shows how to send one.

## Licence

The code is under the [MIT License](LICENSE). The 3D body, three.js and the typeface keep their own licences, listed under Credits.
