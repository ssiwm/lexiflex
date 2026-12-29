package com.engapp.lexiflow

import com.engapp.lexiflow.data.local.EntryType
import com.engapp.lexiflow.data.local.SeedFile
import com.engapp.lexiflow.ui.viewmodel.QuickLookupViewModel
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class QuickLookupViewModelTest {

    @Test
    fun defaultTrackIdForMapsAllBandAndTypeCombinationsToRealCatalogTracks() {
        fun locateAsset(name: String): File = listOf(
            File("src/main/assets/$name"),
            File("app/src/main/assets/$name")
        ).firstOrNull { it.exists() } ?: error("Could not locate $name")

        val gson = Gson()
        val allTrackIds = (
            gson.fromJson(locateAsset("seed_b1_b2.json").readText(Charsets.UTF_8), SeedFile::class.java).tracks +
                gson.fromJson(locateAsset("seed_c1_c2.json").readText(Charsets.UTF_8), SeedFile::class.java).tracks
            ).map { it.id }.toSet()

        val cases = listOf(
            Triple(EntryType.IDIOM, "B1", "b1_b2_idioms"),
            Triple(EntryType.IDIOM, "B2", "b1_b2_idioms"),
            Triple(EntryType.IDIOM, "C1", "native_idioms"),
            Triple(EntryType.IDIOM, "C2", "native_idioms"),
            Triple(EntryType.PHRASAL_VERB, "B1", "b1_b2_phrasals"),
            Triple(EntryType.PHRASAL_VERB, "B2", "b1_b2_phrasals"),
            Triple(EntryType.PHRASAL_VERB, "C1", "phrasal_mastery"),
            Triple(EntryType.PHRASAL_VERB, "C2", "phrasal_mastery"),
            Triple(EntryType.WORD, "B1", "b1_b2_core"),
            Triple(EntryType.WORD, "B2", "b1_b2_core"),
            Triple(EntryType.WORD, "C1", "cpe_core"),
            Triple(EntryType.WORD, "C2", "cpe_core")
        )

        cases.forEach { (type, cefr, expectedId) ->
            val actual = QuickLookupViewModel.defaultTrackIdFor(type, cefr)
            assertEquals("Mismatch for ($type, $cefr)", expectedId, actual)
            assertTrue("Track ID '$actual' does not exist in bundled seed tracks", actual in allTrackIds)
        }
    }
}
