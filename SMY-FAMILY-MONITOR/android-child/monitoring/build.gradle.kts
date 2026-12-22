plugins { alias(libs.plugins.android.library) }

dependencies {
    api(project(":data"))
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
