package com.ziaee.zabankhan.dict

import kotlin.test.Test
import kotlin.test.assertEquals

class DictionaryPresentationTest {
    @Test
    fun savedMeaningTargetsRoundTripAndNativeFollowsTheLearningLanguage() {
        for (target in MeaningTarget.entries) {
            assertEquals(target, MeaningTarget.fromPreference(target.storedValue))
        }
        assertEquals("fa", MeaningTarget.fromPreference(null).storedValue)
        assertEquals("fa", MeaningTarget.fromPreference("unknown").storedValue)
        assertEquals("fa", MeaningTarget.fromPreference("fa").resolve(Languages.SPANISH))
        assertEquals("en", MeaningTarget.fromPreference("en").resolve(Languages.GERMAN))
        val migrated = MeaningTarget.fromPreference("fr")
        assertEquals("native", migrated.storedValue)
        val restored = MeaningTarget.fromPreference(migrated.storedValue)
        assertEquals("fr", restored.resolve(Languages.FRENCH))
        assertEquals("es", restored.resolve(Languages.SPANISH))
        assertEquals("de", restored.resolve(Languages.GERMAN))
        assertEquals("fa", restored.resolve(Languages.SPANISH.copy(monolingualPackId = null)))
    }

    @Test
    fun tagsUseLocalizedNamesAndPreserveUnknownTags() {
        val names = parseSenseTagNames(arrayOf("regional|منطقه‌ای", "transitive|گذرا", "invalid", "empty|"))
        assertEquals("منطقه‌ای، گذرا، empty، unknown",
            translateSenseTags(listOf("Regional", "transitive", "empty", "unknown"), names, "، "))
        assertEquals("Regional, unknown", translateSenseTags(listOf("Regional", "unknown"), emptyMap(), ", "))
    }

    @Test
    fun combinedProgressDoesNotResetWhenDefinitionsStart() {
        assertEquals(0.25f, packProgress(0, 2, 5, 10))
        assertEquals(packProgress(0, 2, 10, 10), packProgress(1, 2, 0, 120))
        assertEquals(0.75f, packProgress(1, 2, 60, 120))
        assertEquals(1f, packProgress(1, 2, 120, 120))
        assertEquals(0.5f, packProgress(0, 1, 5, 10))
    }
}
