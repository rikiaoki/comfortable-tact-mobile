# ProGuard ルール（将来リリースビルドで難読化する際に使用）
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
