# Release builds: drop debug/verbose logging (detection timings, package names).
# Warnings and errors stay.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
