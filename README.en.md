# TermKite

**[Download Android APK][tk-android]** · **[Download Windows x64 installer][tk-windows]** · [All files for v1.1.0-beta.2 (pre-release)][tk-release]

[简体中文](README.md) · [Watch the demo](docs/demo/TermKite.mp4) · [Build guide in Chinese](docs/构建.md) · [Test report](docs/测试报告.md) · [License](LICENSE)

![TermKite, an offline course library and assignment organizer for Android and Windows](docs/images/hero.jpg)

**A semester on your terms.** Name classes and sections freely. Reuse a checklist for a lab report, package a drawing with a design brief, or mark a rehearsal complete without submitting a file. The interface includes 18 covers, a night palette and reduced motion.

[![New course shelves](docs/images/desktop-campus.png)](docs/demo/TermKite-campus.mp4)

[Watch the new interface](docs/demo/TermKite-campus.mp4) in an offline desktop browser connected to the local app engine. To try six fictional courses, restore `TermKite-1.1.0-beta.2-campus.shelf.zip` in an empty library. Restore merges records. The older two-device film below shows beta.1.

**“Do question 6 instead of 5.”** The correction is in a screenshot. The exercises are in a PDF. The solution is one of two Word documents with the same name.

TermKite brings those pieces together. Share files from your phone, find a screenshot by a phrase, group everything for one assignment on Windows, then check the chosen draft on your phone offline.

The user interface is in Simplified Chinese. Both apps work independently. No account, hosted service, third-party sync client or paid API is required.

[![Real UI excerpts showing mobile capture, Chinese OCR search and choosing a draft](docs/images/demo.gif)](docs/demo/TermKite.mp4)

[53-second walkthrough](docs/demo/TermKite.mp4) · [English subtitles](docs/demo/TermKite.en.srt) · [Chinese subtitles](docs/demo/TermKite.zh-CN.srt)

## Try the beta

Choose a download below and verify it against the [SHA-256 checksums][tk-checksums]. GitHub’s **Code → Download ZIP** provides the [source code](docs/构建.md).

| Platform | Direct download | Requirements and notes |
| --- | --- | --- |
| Android 9+ | [APK · 41.6 MiB][tk-android] | arm64-v8a, armeabi-v7a or x86_64 |
| Windows 10/11 x64 | [EXE · 78.6 MiB][tk-windows] | Unsigned fix.1 installer. Requires .NET Framework 4.8 and WebView2. Java is bundled. |
| Mac and other desktop browsers (trial) | [Portable ZIP · 22.6 MiB][tk-portable] | Includes offline Chinese OCR. |
| iPhone compatibility trial | [Lite ZIP · 5.8 MiB][tk-lite] | Requires a local HTML viewer that runs JavaScript. No OCR. |

The two [portable editions](portable/README.md) open directly from a local HTML file after extraction. Browser data can disappear if the file is moved, the viewer changes or site data is removed. Full and Lite may share one library in the same browser profile. Use an empty, separate profile for demonstrations. Test reopening and exporting a backup with fictional documents first. Only the Android and Windows apps support automatic LAN sync. Portable editions exchange `.shelf.zip` manually. They have been tested on Chrome and WebKit on Windows. Real Mac and iPhone compatibility remains unverified.

For the shipped APK use the beta.2 source asset. The Windows installer uses beta.2.fix.1. This repository contains the patched shared core, plus the portable.1 source under `portable/`. See the [release matrix](docs/releases/首次公开预览.md).

The APK is signed. If WebView2 is missing, the Windows installer offers Microsoft's online bootstrapper.

For a quick tour, import `TermKite-1.1.0-beta.2-sample.shelf.zip` through Settings → Restore in an empty test library. This merges 15 fictional documents and their collections into the current library. The sample deadlines are illustrative.

Upgrading from Shelf? First make a full backup outside the library and exit the older client. Keep both devices on the new version. The Android application ID and Windows data location are unchanged. Older releases cannot interpret all new fields.

![Six course covers, a version group and an assignment available offline on a phone](docs/images/devices.jpg)

## A small end-to-end test

1. With the desktop client closed, share the [exercise PDF and screenshot](test/fixtures/手机) to TermKite on Android. If a source app cannot share the files, save them to the device and use the picker.
2. On a trusted local network, ask the desktop client for a pairing code. Check the selection on your phone, then enter the eight digits. New phone copies join sync by default. Desktop imports are local by default.
3. Use `Ctrl + K` on Windows to search for **改做**. On-device OCR finds the correction in the screenshot. Drop the [group list and solution](test/fixtures/电脑) into the inbox. Group all four items into an assignment, choose a deadline and select the Word file as the draft.
4. Confirm sync for that assignment. Once all four files are available offline, exit the desktop app and take the phone offline. Check the selected document with fingerprint prefix `0c9d3b5b`.

Files are identified by SHA-256. Identical bytes keep multiple sources. Different bytes with identical names stay separate. Choose a version, optionally rename the outgoing copy and share only that file. You can export a calendar reminder. Mark submission manually after receiving confirmation. Changing the draft calls for a new check.

## Scope and privacy

- A phone pairs directly with one PC over TLS. Interrupted files resume. Changes merge by field and conflicting values remain available for review. Neither client exchanges a live SQLite database.
- Indexes and watched folder paths stay local. A shared file includes its source labels and related organization history. Clear the sync selection or unpair to stop future exchange. Already received copies remain.
- The phone continues sync on returning to the foreground. Local removal, clearing temporary copies and synchronized trash are separate actions. Keep an independent backup. Local data and backup ZIPs have no additional app-level encryption.

A physical Android phone and a Windows 11 PC exchanged documents over the phone's hotspot using a manually entered address. The trial covered Android system sharing, screenshot search on Windows, grouping, and return of the selected Word draft to the phone. Separate tests used an Android 15 x86_64 emulator over loopback. Full network disconnection on the phone, automatic discovery, and individual chat apps remain unverified. OCR can misread handwriting and math. The peer protocol has not undergone an independent audit.

## Build on Windows x64

Install JDK 17, Android SDK Platform 35 and Build Tools 35.0.0, Node.js 24 with npm, and Python 3.11 or newer. Set `JAVA_HOME` and `ANDROID_HOME`. The first build needs internet access to fetch dependencies.

~~~powershell
python build/build.py
python test/check_package.py
python test/run.py
~~~

Look in `release/`. A first build makes a local Android signing key in `private/`. Protect that key. A build signed with a different key cannot update an existing app in place. The Vue UI relies on the native hosts for library operations.

See the [design and upstream references](docs/技术设计与上游.md), [data handling](PRIVACY.md), [security reporting](SECURITY.md) and [contribution guide](CONTRIBUTING.md).

Original project code is distributed under the [MIT License](LICENSE). Models, fonts, runtimes and third-party components have [separate terms](notices/00-第三方声明.md). When redistributing the Windows package, include the matching OpenJDK sources and notices.

[tk-release]: https://github.com/anylortel0823-droid/TermKite/releases/tag/v1.1.0-beta.2
[tk-android]: https://github.com/anylortel0823-droid/TermKite/releases/download/v1.1.0-beta.2/TermKite-1.1.0-beta.2-Android.apk
[tk-windows]: https://github.com/anylortel0823-droid/TermKite/releases/download/v1.1.0-beta.2/TermKite-1.1.0-beta.2.fix.1-Windows-x64-Setup.exe
[tk-portable]: https://github.com/anylortel0823-droid/TermKite/releases/download/v1.1.0-beta.2/TermKite-Portable.zip
[tk-lite]: https://github.com/anylortel0823-droid/TermKite/releases/download/v1.1.0-beta.2/TermKite-Portable-Lite.zip
[tk-checksums]: https://github.com/anylortel0823-droid/TermKite/releases/download/v1.1.0-beta.2/SHA256SUMS.txt
