package app.unreel.data

/**
 * Phone makers whose battery managers are known to kill background services, each with the
 * steps that keep Unreel alive there. Pure logic (unit-tested); intents live in the UI.
 */
enum class Oem(val label: String) {
    XIAOMI("Xiaomi"),
    SAMSUNG("Samsung"),
    HUAWEI("Huawei"),
    /** Oppo, Realme and OnePlus share ColorOS. */
    OPPO("Oppo"),
    VIVO("vivo"),
    OTHER(""),
    ;

    /** What the user should change, in order. */
    val steps: List<ReliabilityStep>
        get() = when (this) {
            XIAOMI, HUAWEI, OPPO, VIVO ->
                listOf(ReliabilityStep.BATTERY, ReliabilityStep.AUTOSTART, ReliabilityStep.LOCK_RECENTS)
            SAMSUNG -> listOf(ReliabilityStep.BATTERY, ReliabilityStep.LOCK_RECENTS)
            OTHER -> listOf(ReliabilityStep.BATTERY)
        }

    /** Worth suggesting the guide on the Home even if the service hasn't been killed yet. */
    val aggressive: Boolean get() = this != OTHER

    companion object {
        /** From android.os.Build.MANUFACTURER (and BRAND, for sub-brands sold under another maker). */
        fun of(manufacturer: String, brand: String = ""): Oem {
            val m = "$manufacturer $brand".lowercase()
            return when {
                listOf("xiaomi", "redmi", "poco").any { it in m } -> XIAOMI
                "samsung" in m -> SAMSUNG
                listOf("huawei", "honor").any { it in m } -> HUAWEI
                listOf("oppo", "realme", "oneplus").any { it in m } -> OPPO
                listOf("vivo", "iqoo").any { it in m } -> VIVO
                else -> OTHER
            }
        }
    }
}

enum class ReliabilityStep { BATTERY, AUTOSTART, LOCK_RECENTS }
