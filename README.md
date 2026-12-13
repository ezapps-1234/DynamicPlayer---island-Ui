# DynamicPlayer - island UI

A Dynamic Island-style floating music controller for Android.
A small "island" stays at the top of your screen at all times — tap it and it
expands into a music card where you can control whatever is playing, in
Spotify or any other media app.

![UI mockup](docs/ui-mockup-en.png)

![Island](docs/screenshot-island.png)
![Expanded card](docs/screenshot-card.png)

*Real screenshots from a motorola razr 60d. Mockup: ① collapsed island ② expanded card (Liquid Glass style)
③ expanded card (black) ④ idle state with "Open Spotify" button.
Replace this with real screenshots later if you like.*

## Features

- **Always-visible island** at the top of the screen, even when nothing is playing
- **Tap to expand** into a music card with a smooth, springy morph animation
  (or instant pop, if you prefer)
- **Works with Spotify and every other media app** — playback info comes from
  Android's MediaSession API, so YouTube, Apple Music, podcast apps, etc.
  all work the same way
- Album artwork, track title and artist
- Previous / play-pause / next buttons (sent to the playing app's MediaSession)
- Seek bar with elapsed/total time (`1:21 / 3:00`), draggable to seek
- Small media-volume slider
- Tap the artwork to open the app that is playing
- When nothing is playing, the card shows an **"Open Spotify"** button
- Dark design, with a **Liquid Glass-style** translucent card or a plain black card
- UI language follows your device language (Japanese / English; other languages use English)
- Hidden automatically in landscape and on the lock screen
- Very light on battery: the island is a static drawing, and the seek bar only
  updates while the card is expanded

## Customization

In the app's settings screen you can adjust:

- Island appearance: black / transparent
- Expanded card style: Liquid Glass style / black
- Island position (horizontal / vertical offset — it can overlap the status bar)
- Island shape when black (width / height / corner radius)
- Expanded card position (independent horizontal / vertical offset, handy for
  avoiding a punch-hole camera)
- Animation behavior: instant pop / iPhone-style animated expansion

## Installation

1. Download `DynamicPlayer-v1.1.apk` from the
   [Releases](https://github.com/ezapps-1234/DynamicPlayer---island-Ui/releases)
   page and install it (you may need to allow installing from your browser).
2. Open the app and grant the permissions below, in order:
   1. **Display over other apps** — so the island can float above other apps
   2. **Notification access** — required by Android to read the active media
      session (what's playing). DynamicPlayer does not read your notifications'
      contents for any other purpose.
   3. **Accessibility service** (optional, recommended) — lets the island sit
      *inside* the status bar area and still receive taps there. The service
      is declared with window-content retrieval disabled: **it does not read
      your screen content**. It only provides a higher overlay layer.
      - If Android blocks it as a "restricted setting", go to
        Settings → Apps → DynamicPlayer → ⋮ menu → "Allow restricted settings"
        first, then enable the accessibility service.
3. Tap "Show island (start service)".

Requires Android 8.0 (API 26) or later. Developed and tested on a
Motorola razr 60d (Android 16).

## Known limitations

- The Liquid Glass look is a visual imitation (translucent gradient + gloss
  highlight + glowing edge). Real background blur over other apps is not
  possible due to Android restrictions.
- On Spotify's free plan, the "previous" button may not work — that's a
  Spotify-side restriction; the command is still sent.
- No support for foldable cover displays.

## Building from source

Pure Java, no Gradle, no AndroidX. The UI is drawn with a custom `View`.

You need JDK 17 and the Android SDK (platform 34 / build-tools 34.0.0)
placed under `toolchain/` as `toolchain/jdk-17.0.21.1+2` and
`toolchain/sdk` (adjust the paths at the top of `build.sh` if yours differ),
then:

```sh
./build.sh
# -> ./DynamicPlayer-v1.1.apk (debug-signed)
```

The script runs aapt2 → javac → d8 → zipalign → apksigner.
minSdk 26 / targetSdk 34, package `com.ezapps.dp`.

## Credits

Built with Muse AI — designed and tested by ezapps-1234.

## License

[MIT](LICENSE)

## Disclaimer

Dynamic Island is a trademark of Apple Inc. This app is an independent
project and is not affiliated with or endorsed by Apple.
Spotify is a trademark of Spotify AB; this app is not affiliated with Spotify.
"Liquid Glass" is used descriptively for the visual style only.

---

# 日本語

Android向けの、Dynamic Island風フローティング音楽コントローラーです。
画面上部に小さな「島」が常時表示され、タップすると音楽カードに展開して、
Spotifyを含むすべてのメディアアプリの再生を操作できます。

![UIモックアップ](docs/ui-mockup-ja.png)

*モックアップ: ①収縮時の島 ②展開カード（LiquidGlass風）
③展開カード（黒背景）④未再生時の「Spotifyを開く」ボタン*

## 機能

- 何も再生していないときも**島が常時表示**
- タップでスプリングっぽいアニメーションで展開（パッと出す設定も可）
- **Spotify含む全メディアアプリ対応**（MediaSession経由）
- ジャケット、曲名・アーティスト、前へ／再生・停止／次へ
- シーク可能な再生位置バー＋`1:21 / 3:00`形式の時間表示
- 小さめのメディア音量バー
- ジャケットタップで再生元アプリを開く
- 未再生時は「Spotifyを開く」ボタン
- LiquidGlass風（半透明＋光沢）／黒背景のカード、ダークデザイン
- UI言語は端末言語に自動追従（日本語／英語、それ以外は英語）
- 横画面・ロック画面では自動で非表示
- 電池消費は最小限（島は静止描画、位置バー更新は展開中のみ）

## 設定項目

- 島の見た目: 黒 / 透明
- 展開UI: LiquidGlass風 / 黒背景
- 島の配置（横・縦オフセット。ステータスバーに重ねることも可能）
- 島の形（黒の場合: 幅・高さ・角丸）
- 展開UIの位置（島とは独立。パンチホール回避用）
- 挙動: パッと出る / iPhone風アニメーション

## インストール手順

1. [Releases](https://github.com/ezapps-1234/DynamicPlayer---island-Ui/releases)
   から `DynamicPlayer-v1.1.apk` をダウンロードしてインストール
2. アプリを開き、順に許可する
   1. **他のアプリの上に表示**（島を浮かせるため）
   2. **通知アクセス**（再生中セッション取得に必要）
   3. **ユーザー補助**（任意・推奨。島をステータスバー内に置いても
      タップできるようにするため。**画面の内容は読み取りません**。
      「制限付き設定」でブロックされる場合は
      設定→アプリ→DynamicPlayer→右上メニュー→「制限付き設定を許可」を先に）
3. 「島を表示（サービス開始）」を押す

Android 8.0（API 26）以上。Motorola razr 60d（Android 16）で開発・動作確認。

## 注意

- LiquidGlassは疑似再現です（他アプリ上の本物の背景ぼかしはAndroidの制約で不可）
- Spotify無料版では「前へ」が効かない場合があります（コマンドは送信しています）
- Dynamic IslandはApple Inc.の商標です。本アプリはAppleとは無関係の
  独立したプロジェクトです。SpotifyはSpotify ABの商標です。

## クレジット

Muse AIで作成しました。設計と実機テストはezapps-1234によるものです。

## ライセンス

[MIT](LICENSE)
