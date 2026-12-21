plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}

// Local signing material is restored from 1Password. CI can build without it.
val localSigningKey = file(".local/omamori_pet.keystore")
val localSigningProperties = file(".local/signing.properties")
if (file(".local/omamori.keystore").exists() && !localSigningKey.exists()) {
    throw GradleException("Legacy signing key found. Verify its certificate before migrating to the Omamori Pet signing setup.")
}
if (localSigningKey.exists() != localSigningProperties.exists()) {
    throw GradleException("Incomplete local signing setup. Restore the key and signing.properties from 1Password.")
}
if (localSigningKey.isFile && localSigningProperties.isFile) {
    val signingProperties = java.util.Properties().apply {
        localSigningProperties.inputStream().use { load(it) }
    }
    val keyStore = java.security.KeyStore.getInstance("PKCS12").apply {
        localSigningKey.inputStream().use { load(it, signingProperties.getProperty("storePassword").toCharArray()) }
    }
    val certificate = keyStore.getCertificate(signingProperties.getProperty("keyAlias"))
        ?: throw GradleException("Local signing alias not found.")
    val fingerprint = java.security.MessageDigest.getInstance("SHA-256")
        .digest(certificate.encoded).joinToString("") { "%02x".format(it) }
    if (fingerprint != "13647521654d138ee7a49bc20e3b0b6f659102d6effb2ff94662a43ca4d8a5f0") {
        throw GradleException("Local signing certificate does not match the Omamori Pet certificate.")
    }
    extra["omamoriSigningProperties"] = signingProperties
    extra["omamoriSigningKey"] = localSigningKey
}
