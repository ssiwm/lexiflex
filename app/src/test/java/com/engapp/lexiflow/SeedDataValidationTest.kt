package com.engapp.lexiflow

import com.engapp.lexiflow.data.local.EntryType
import com.engapp.lexiflow.data.local.SeedFile
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SeedDataValidationTest {

    private val validScenes = setOf(
        "radar", "mist", "balance", "compass", "lens", "prism", "shield", "sword",
        "hourglass", "bridge", "spark", "quill", "chess", "wave", "mountain", "key",
        "gears", "mask", "knot", "seed", "anchor", "tightrope", "lantern", "megaphone"
    )

    @Test
    fun seedFileContains1000UniqueC1C2EntriesAcross10TracksWithRichMetadataAndArt() {
        val candidatePaths = listOf(
            File("src/main/assets/seed_c1_c2.json"),
            File("app/src/main/assets/seed_c1_c2.json")
        )
        val file = candidatePaths.firstOrNull { it.exists() }
            ?: error("Could not locate seed_c1_c2.json")

        val seed = Gson().fromJson(file.readText(Charsets.UTF_8), SeedFile::class.java)

        val expectedTracks = setOf(
            "cpe_core",
            "executive_business",
            "academic_rhetoric",
            "british_culture_media",
            "psychology_society",
            "native_idioms",
            "phrasal_mastery",
            "law_diplomacy",
            "literature_style",
            "everyday_uk_native"
        )
        val actualTrackIds = seed.tracks.map { it.id }.toSet()
        assertEquals(expectedTracks, actualTrackIds)

        assertEquals("Expected exact 1000 seed entries", 1000, seed.entries.size)

        val typeCounts = seed.entries.groupingBy { it.entryType }.eachCount()
        assertEquals(600, typeCounts[EntryType.WORD])
        assertEquals(200, typeCounts[EntryType.IDIOM])
        assertEquals(200, typeCounts[EntryType.PHRASAL_VERB])

        val seenTerms = mutableSetOf<String>()
        val seenRanks = mutableSetOf<Int>()
        val trackUsage = mutableMapOf<String, Int>()
        var trapCount = 0
        var bespokeArtCount = 0
        val validTypes = setOf(EntryType.WORD, EntryType.IDIOM, EntryType.PHRASAL_VERB)
        val validLevels = setOf("C1", "C2", "C1/C2")

        val artDir = File(file.parentFile, "art")
        assertTrue("Missing assets/art directory at ${artDir.path}", artDir.exists() && artDir.isDirectory)
        validScenes.forEach { scene ->
            val webp = File(artDir, "$scene.webp")
            assertTrue("Missing 3D scene artwork: ${webp.name}", webp.exists() && webp.length() > 1000L)
        }

        for (entry in seed.entries) {
            val normalized = entry.term.trim().lowercase()
            assertTrue("Duplicate term: ${entry.term}", seenTerms.add(normalized))
            assertTrue("Invalid frequencyRank ${entry.frequencyRank} in ${entry.term}", entry.frequencyRank in 1..1000)
            assertTrue("Duplicate frequencyRank ${entry.frequencyRank} in ${entry.term}", seenRanks.add(entry.frequencyRank))
            assertTrue("Invalid entryType in ${entry.term}", entry.entryType in validTypes)
            assertTrue("Invalid cefrLevel in ${entry.term}", entry.cefrLevel in validLevels)
            assertTrue("Empty phoneticUk in ${entry.term}", entry.phoneticUk.isNotBlank())
            assertTrue("Empty definitionEn in ${entry.term}", entry.definitionEn.isNotBlank())
            assertTrue("Raw backtick in definitionEn of ${entry.term}", !entry.definitionEn.contains('`'))
            assertTrue("Empty translationPl in ${entry.term}", entry.translationPl.isNotBlank())
            assertTrue("Empty nuanceNote in ${entry.term}", entry.nuanceNote.isNotBlank())
            assertTrue("Raw backtick in nuanceNote of ${entry.term}", !entry.nuanceNote.contains('`'))
            assertTrue("Empty wordFamily in ${entry.term}", entry.wordFamily.isNotBlank())
            assertTrue("Empty imagePrompt in ${entry.term}", entry.imagePrompt.isNotBlank())
            if (entry.polishTrap.isNotBlank()) {
                assertTrue("Raw backtick in polishTrap of ${entry.term}", !entry.polishTrap.contains('`'))
                trapCount++
            }
            assertTrue("Expected >= 4 collocations in ${entry.term}, got ${entry.collocations.size}", entry.collocations.size >= 4)
            assertTrue("Expected >= 3 examples in ${entry.term}, got ${entry.examples.size}", entry.examples.size >= 3)
            assertTrue("Invalid visualScene '${entry.visualScene}' in ${entry.term}", entry.visualScene in validScenes)
            assertTrue("Empty visualMetaphor in ${entry.term}", entry.visualMetaphor.isNotBlank())
            if (entry.artAssetKey.isNotBlank()) {
                val bespoke = File(artDir, "${entry.artAssetKey}.webp")
                assertTrue("Missing bespoke art ${bespoke.name} for ${entry.term}", bespoke.exists() && bespoke.length() > 1000L)
                bespokeArtCount++
            }
            assertTrue("Missing trackIds in ${entry.term}", entry.trackIds.isNotEmpty())
            entry.trackIds.forEach { tid ->
                assertTrue("Unknown trackId $tid in ${entry.term}", tid in expectedTracks)
                trackUsage[tid] = (trackUsage[tid] ?: 0) + 1
            }
        }

        assertEquals(1000, seenRanks.size)
        assertTrue("Expected >= 150 entries with polishTrap, got $trapCount", trapCount >= 150)
        assertTrue("Expected >= 560 bespoke 1:1 artworks bundled, got $bespokeArtCount", bespokeArtCount >= 560)
        assertEquals(11, com.engapp.lexiflow.data.local.SeedImporter.SEED_VERSION)

        expectedTracks.forEach { tid ->
            val count = trackUsage[tid] ?: 0
            assertTrue("Track $tid should have >= 45 entries, got $count", count >= 45)
        }
    }
}
