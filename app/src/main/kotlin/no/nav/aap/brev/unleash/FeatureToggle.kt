package no.nav.aap.brev.unleash

interface FeatureToggle {
    fun key(): String
}

enum class BrevFeature : FeatureToggle {
    // Se: https://aap-unleash-web.iap.nav.cloud.nais.io/projects/default
    Vedtak1112Arena,
    ;

    override fun key(): String = name
}
