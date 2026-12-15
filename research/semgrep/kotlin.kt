// Synthetic Semgrep fixture, outside Android app source sets.
fun examples(settings: WebSettings, context: Context, builder: OkHttpClient.Builder) {
    // ruleid: android-webview-mixed-content-always
    settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
    // ok: android-webview-mixed-content-always
    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
    // ruleid: android-world-readable-preferences
    context.getSharedPreferences("fixture", Context.MODE_WORLD_READABLE)
    // ok: android-world-readable-preferences
    context.getSharedPreferences("fixture", Context.MODE_PRIVATE)
    // ruleid: android-insecure-tls-hostname
    builder.hostnameVerifier { _, _ -> true }
    // ok: android-insecure-tls-hostname
    builder.hostnameVerifier { host, session -> verify(host, session) }
}
class FixtureClient : WebViewClient() {
    override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
        // ruleid: android-ssl-error-proceed
        handler.proceed()
        // ok: android-ssl-error-proceed
        handler.cancel()
    }
}
