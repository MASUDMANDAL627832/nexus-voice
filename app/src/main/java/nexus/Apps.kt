package nexus

val defaultApps = setOf("com.openai.chatgpt", "com.anthropic.claude", "com.google.android.apps.bard",
    "com.microsoft.copilot", "ai.perplexity.app.android", "com.deepseek.chat", "com.android.chrome")

fun isMoneyApp(pkg: String) = listOf("bank", "bkash", "nagad", "upay", "wallet", "paisa", "paypal").any { pkg.lowercase().contains(it) }

fun allowedApps(): Set<String> = Player.prefs.getStringSet("apps", defaultApps)!!.filterNot(::isMoneyApp).toSet()
