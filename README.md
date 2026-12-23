# melonDS Kids
A version of [melonDS for Android](https://github.com/rafaelvcaetano/melonDS-android) for kids of about 4 to 5 years. Games start from an icon on the home screen, are
played mostly by touching the picture, and continue where they were left. The menus of the emulator stay out of reach.

It was made with a Redmi Pad SE 8.7 4G in mind, needs a 64 bit ARM device, and can be installed beside melonDS. Games aren't included.

# Guide for parents

### Setting up
1.  Open melonDS Kids and choose the folder with your games. No system files of the DS are needed.
2.  When the games have been found, choose which ones to add to the home screen, and confirm each icon. On Xiaomi devices, icons may first have to be allowed in the
    permissions of the app ("Home screen shortcuts").
3.  Give the tablet to your kid.

You can add an icon later from the details of a game, which can also use a picture of your choice instead of the small icon of the game.

### How kids play
*  **Moving:** in most games, drag a finger anywhere on the top screen, like a joystick. In games such as Pokémon the character walks towards the finger.
*  **Main button:** tap the top screen, or touch it with a second finger while moving. Hold the second finger for higher jumps.
*  **Touch screen:** touching it always works like the stylus.
*  **Racing:** hold a finger on the top screen to accelerate, slide it to steer, and tap with a second finger to use an item.
*  **Button with two screens:** makes the other screen big.

Games start with controls that suit them. Mario, Sonic, Kirby, Yoshi, Mario Kart, Pokémon, Zelda and many touch and puzzle games are known by their title. Other games
get general controls, which you can change.

### The menu for grown-ups
Hold the faint lock beside the screens for three seconds and answer the question. There you can change for each game how to move, the buttons, the size of the screens
and more. Other options are:
*  **Sharper picture:** draws 3D games in a higher resolution. Turn it off if the game gets slow.
*  **Show game speed:** full speed is about 60.
*  **Use only the fast cores:** helps on some devices and hurts on others. Compare the speed with and without it.
*  **Close the DS:** a few puzzles need this, such as one in Zelda: Phantom Hourglass.
*  **Turn off kid mode:** goes back to the usual controls and menus of melonDS. It can be turned on again in the pause menu or in the general settings.

If the sound crackles, try another audio latency in the settings.

### Good to know
*  Leaving a game in any way remembers the exact moment, and its icon continues from there. After an update of the app, games start from their last save instead, so also
   save inside of the games.
*  Achievements are off in kid mode.
*  Android doesn't let apps block the home gesture. To keep kids in the game, use app pinning, which is in the security settings of Android.

# About melonDS for Android
Everything below comes from the original project, with small changes for this version.

# Missing Features
*  Local Multiplayer
*  DSi SD card support
*  Customizable button skins
*  More display filters

# Performance
Performance is solid on 64 bit devices with thread rendering and JIT enabled, and should run at full speed on flagship devices. Performance on older devices, specially
32 bit devices, is very poor due to the lack of JIT support.

# Integration with third-party frontends
It's possible to launch melonDS from third part frontends. For that, you will need to have the ROMs you want to launch already scanned by melonDS. Then, you can configure your
third-party frontend with the following configuration:
*  Package name: `me.magnum.melonds.kids`
*  Activity name: `me.magnum.melonds.ui.emulator.EmulatorActivity`
*  Parameters (choose one):
    * Intent data (preferred) - a URI of the NDS ROM (ZIP and 7z files are supported). Ensure [read permission is granted](https://developer.android.com/reference/android/content/Intent#FLAG_GRANT_READ_URI_PERMISSION)
    * `uri` (deprecated) - a string with the [SAF](https://developer.android.com/guide/topics/providers/create-document-provider) URI of the NDS ROM (ZIP and 7z files are supported)
    * `PATH` (deprecated) - a string with the absolute path to the NDS ROM (ZIP and 7z files are supported)

### Pegasus metadata files
* [melonds.metadata.txt](./.github/pegasus/melonds.metadata.txt) 
* [melonds-nightly.metadata.txt](./.github/pegasus/melonds-nightly.metadata.txt) 

### Info regarding save files
When launching ROMs from third-party frontends, if melonDS hasn't scanned that particular ROM previously, it won't be able to create the save file next to the ROM file if the
option "Save next to ROM file" is enabled in the settings or the save file directory is not set. Instead, melonDS will create a save file in
`Android/data/me.magnum.melonds.kids/files/saves`

# Building
To build the project you will need Android SDK, NDK and CMake.

## Build steps:
1.  Clone the project, including submodules with:
    
    `git clone --recurse-submodules https://github.com/Drakircen/melonDSKids.git`
2.  Install the Android SDK, NDK and CMake
3.  Build with:
    1.  Unix: `./gradlew :app:assemblePlayStoreProdDebug`
    2.  Windows: `gradlew.bat :app:assemblePlayStoreProdDebug`
4.  The generated APK can be found at `app/build/outputs/apk/playStoreProd/debug`

If you want to create a release build, you will need to modify your `local.properties` file to include the following fields:  
*  `MELONDS_KEYSTORE=<path_to_your_keystore>`
*  `MELONDS_KEYSTORE_PASSWORD=<keystore_password>`
*  `MELONDS_KEY_ALIAS=<name_of_your_key_alias>`
*  `MELONDS_KEY_PASSWORD=<key_alias_password>`
