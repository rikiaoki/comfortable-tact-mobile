# Comfortable TACT Mobile

東海国立大学機構の LMS「**TACT**」（`https://tact.ac.thers.ac.jp`）のモバイル表示を快適にするためのプロジェクトです。  
**Comfortable Sakai** の思想をベースに、共通の JavaScript / CSS コアから **Android アプリ（WebView）** と **iOS Safari 用 Userscript** の両方を生成できます。

---

## 主な機能

1. **科目一覧の締切色付け＆残り時間バッジ**
   - TACT のモバイル表示（お気に入り一覧・サイト一覧ドロワー）にある各科目に対し、未完了の課題・小テストの最短締切に応じて自動で色分けします。
   - **24時間以内**: 赤 ／ **5日以内**: オレンジ ／ **14日以内**: 緑 ／ **それ以降**: 青
2. **モバイル最適化された課題・小テスト一覧（ボトムシート）**
   - 画面右下の「課題一覧」ボタンから、全科目の課題・小テストを締切順で一覧表示。
   - 「すべて / 課題 / 小テスト / 完了済み」フィルタ、完了チェックボックス、科目ページへのジャンプ対応。
3. **サーバー負荷を抑えるキャッシュ**
   - 課題は 2 分間、小テストは 10 分間ローカルにキャッシュし、不要なリクエストを防止します（手動「更新」ボタンあり）。
4. **Android アプリ独自機能**
   - TACT のレスポンシブ表示をそのまま利用（SSO ログイン・課題のファイル提出・講義資料 PDF のダウンロード・引っ張り更新・戻るボタン対応）。

---

## ディレクトリ構成

```text
comfortable-tact-mobile/
├── core/
│   ├── comfortable-tact.js         # 共通コアロジック（API取得・色付け・UI）
│   └── comfortable-tact.css        # 共通スタイル
├── scripts/
│   └── build.py                    # 共通コアから Userscript と Android アセットを生成
├── dist/
│   └── comfortable-tact.user.js    # ★ iOS Safari / Android Firefox 用 Userscript
├── android/                        # ★ Android WebView アプリ本体 (Kotlin / Gradle)
│   └── app/src/main/
│       ├── assets/comfortable-tact.js
│       └── java/jp/thers/comfortabletact/MainActivity.kt
├── demo/
│   └── mock-tact.html              # オフラインで見た目・動作を確認できるモック画面
└── .github/workflows/
    └── build-apk.yml               # GitHub Actions で自動 APK ビルド
```

---

## 使い方・導入手順

### 1. PC で今すぐ見た目を確認する（モック画面）
`demo/mock-tact.html` をそのまま Chrome / Edge などで開くと、TACT にログインしなくても科目色付けと課題一覧ボトムシートの動作を確認できます。

### 2. iPhone（iOS Safari）で使う方法（無料・Mac 不要）
1. App Store から無料の Safari 拡張機能 **[Userscripts](https://apps.apple.com/app/userscripts/id1463298887)** をインストールします。
2. iPhone の「設定」→「アプリ」→「Safari」→「機能拡張」→「Userscripts」をオンにし、`tact.ac.thers.ac.jp` へのアクセスを許可します。
3. `dist/comfortable-tact.user.js` を iPhone の「ファイル」アプリで Userscripts の保存先フォルダに配置します。
4. Safari で `https://tact.ac.thers.ac.jp` にログインすると、自動で色付けと右下の「課題一覧」ボタンが表示されます。

### 3. Android アプリ（APK）を手に入れる方法

#### 方法A: GitHub Actions で自動ビルド（おすすめ・PC に Android Studio 不要）
1. このフォルダを GitHub に新規リポジトリとしてプッシュします。
2. GitHub の「**Actions**」タブを開き、`Build Android APK` ワークフローの実行完了を待ちます。
3. 完了後、画面下部の **Artifacts** から `comfortable-tact-mobile-apk` をダウンロードし、中身の `app-debug.apk` を Android スマホで開いてインストールします。

#### 方法B: Android Studio でローカルビルド
1. Android Studio で `android/` フォルダを開きます。
2. メニューの `Build` → `Build Bundle(s) / APK(s)` → `Build APK(s)` を実行します。

---

## コア機能の修正・再ビルド手順

`core/comfortable-tact.js` や `core/comfortable-tact.css` を編集したら、以下を実行するだけで iOS 用 Userscript と Android アセットの両方が最新化されます。

```bash
python scripts/build.py
```

---

## 注意事項

- 本ツールは東海国立大学機構の公式アプリではありません。ご自身の責任の範囲でご利用ください。
- 実際の TACT のアップデートによりモバイル画面の HTML クラス名が変更された場合は、`core/comfortable-tact.js` 内の `highlightCourseLists()` のセレクタを調整してください。
