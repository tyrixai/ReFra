package com.dot.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * This test class generates a basic startup baseline profile for the target package.
 *
 * We recommend you start with this but add important user flows to the profile to improve their performance.
 * Refer to the [baseline profile documentation](https://d.android.com/topic/performance/baselineprofiles)
 * for more information.
 *
 * You can run the generator with the Generate Baseline Profile run configuration,
 * or directly with `generateBaselineProfile` Gradle task:
 * ```
 * ./gradlew :app:generateReleaseBaselineProfile -Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.enabledRules=BaselineProfile
 * ```
 * The run configuration runs the Gradle task and applies filtering to run only the generators.
 *
 * Check [documentation](https://d.android.com/topic/performance/benchmarking/macrobenchmark-instrumentation-args)
 * for more information about available instrumentation arguments.
 *
 * After you run the generator, you can verify the improvements running the [StartupBenchmarks] benchmark.
 **/
@RunWith(AndroidJUnit4::class)
@LargeTest
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    /* PELLICULE 2026-11-28 : paquet du build « nonMinifiedRelease » (fr.tyrix.pellicule), surchargeable
       par l'argument d'instrumentation pelliculePaquet */
    private val paquetCible: String =
        InstrumentationRegistry.getArguments().getString("pelliculePaquet") ?: "fr.tyrix.pellicule"

    @Test
    fun generate() {
        rule.collect(
            packageName = paquetCible,
            includeInStartupProfile = true
        ) {
            /* PELLICULE 2026-11-28 : trajet complet (démarrage, défilement de la chronologie, ouverture
               d'une photo) pour que ces chemins soient précompilés à l'installation */
            listOf(
                "android.permission.READ_EXTERNAL_STORAGE",
                "android.permission.READ_MEDIA_IMAGES",
                "android.permission.READ_MEDIA_VIDEO",
                "android.permission.ACCESS_MEDIA_LOCATION",
                "android.permission.POST_NOTIFICATIONS",
            ).forEach { permission -> device.executeShellCommand("pm grant $packageName $permission") }

            pressHome()
            startActivityAndWait { intention ->
                intention.putExtra("pellicule_benchmark_sauter_assistant", true)
            }

            val grille = device.wait(Until.findObject(By.scrollable(true)), 10_000L)
            if (grille != null) {
                /* Grille recherchée avant chaque geste : elle est recomposée pendant le défilement */
                listOf(Direction.DOWN, Direction.DOWN, Direction.DOWN, Direction.UP).forEach { direction ->
                    runCatching {
                        device.findObject(By.scrollable(true))?.apply {
                            setGestureMargin(device.displayWidth / 5)
                            fling(direction)
                        }
                    }
                    device.waitForIdle()
                }
                device.click(device.displayWidth / 6, device.displayHeight * 2 / 5)
                device.waitForIdle()
                Thread.sleep(1_000L)
                device.pressBack()
                device.waitForIdle()
            }
        }
    }
}
