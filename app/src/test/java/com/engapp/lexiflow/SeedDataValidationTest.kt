package com.engapp.lexiflow

import com.engapp.lexiflow.data.local.EntryType
import com.engapp.lexiflow.data.local.SeedFile
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
            assertTrue("Empty phoneticUs in ${entry.term}", entry.phoneticUs.isNotBlank())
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
        assertTrue("Expected >= 999 bespoke 1:1 artworks bundled, got $bespokeArtCount", bespokeArtCount >= 999)
        assertEquals(20, com.engapp.lexiflow.data.local.SeedImporter.SEED_VERSION)
        assertEquals(1980, com.engapp.lexiflow.data.local.SeedImporter.MIN_EXPECTED_ENTRIES)

        expectedTracks.forEach { tid ->
            val count = trackUsage[tid] ?: 0
            assertTrue("Track $tid should have >= 45 entries, got $count", count >= 45)
        }
    }

    @Test
    fun seedB1B2FileContains1000UniqueEntriesAcross10TracksAndZeroOverlapWithC1C2() {
        fun locateAsset(name: String): File = listOf(
            File("src/main/assets/$name"),
            File("app/src/main/assets/$name")
        ).firstOrNull { it.exists() } ?: error("Could not locate $name")

        val b12File = locateAsset("seed_b1_b2.json")
        val c12File = locateAsset("seed_c1_c2.json")
        val b12Seed = Gson().fromJson(b12File.readText(Charsets.UTF_8), SeedFile::class.java)
        val c12Seed = Gson().fromJson(c12File.readText(Charsets.UTF_8), SeedFile::class.java)

        val expectedTracks = setOf(
            "b1_b2_core",
            "b1_b2_everyday_life",
            "b1_b2_work_career",
            "b1_b2_education_exams",
            "b1_b2_media_tech",
            "b1_b2_people_mind",
            "b1_b2_idioms",
            "b1_b2_phrasals",
            "b1_b2_opinions_debate",
            "b1_b2_polish_traps"
        )
        assertEquals(expectedTracks, b12Seed.tracks.map { it.id }.toSet())
        assertEquals("Expected exact 1000 B1-B2 seed entries", 1000, b12Seed.entries.size)

        val typeCounts = b12Seed.entries.groupingBy { it.entryType }.eachCount()
        assertEquals(600, typeCounts[EntryType.WORD])
        assertEquals(200, typeCounts[EntryType.IDIOM])
        assertEquals(200, typeCounts[EntryType.PHRASAL_VERB])

        val c12Terms = c12Seed.entries.map { it.term.trim().lowercase() }.toSet()
        val seenTerms = mutableSetOf<String>()
        val seenRanks = mutableSetOf<Int>()
        val trackUsage = mutableMapOf<String, Int>()
        val validTypes = setOf(EntryType.WORD, EntryType.IDIOM, EntryType.PHRASAL_VERB)
        val validLevels = setOf("B1", "B2", "B1/B2")
        val bannedTrademarks = Regex(
            "\\b(pixar|dreamworks|disney|bbc|financial times|the economist|the guardian|cambridge proficiency|wordup|apple)\\b",
            RegexOption.IGNORE_CASE
        )
        var trapCount = 0

        for (entry in b12Seed.entries) {
            val normalized = entry.term.trim().lowercase()
            assertTrue("Duplicate B1-B2 term: ${entry.term}", seenTerms.add(normalized))
            assertTrue("Overlap between B1-B2 and C1-C2: ${entry.term}", normalized !in c12Terms)
            assertTrue("Invalid frequencyRank ${entry.frequencyRank} in ${entry.term}", entry.frequencyRank in 1..1000)
            assertTrue("Duplicate frequencyRank ${entry.frequencyRank} in ${entry.term}", seenRanks.add(entry.frequencyRank))
            assertTrue("Invalid entryType in ${entry.term}", entry.entryType in validTypes)
            assertTrue("Invalid cefrLevel ${entry.cefrLevel} in ${entry.term}", entry.cefrLevel in validLevels)
            assertTrue("Empty phoneticUk in ${entry.term}", entry.phoneticUk.isNotBlank())
            assertTrue("Empty phoneticUs in ${entry.term}", entry.phoneticUs.isNotBlank())
            assertTrue("Empty definitionEn in ${entry.term}", entry.definitionEn.isNotBlank())
            assertTrue("Raw backtick in definitionEn of ${entry.term}", !entry.definitionEn.contains('`'))
            assertTrue("Empty translationPl in ${entry.term}", entry.translationPl.isNotBlank())
            assertTrue("Empty nuanceNote in ${entry.term}", entry.nuanceNote.isNotBlank())
            assertTrue("Raw backtick in nuanceNote of ${entry.term}", !entry.nuanceNote.contains('`'))
            assertTrue("Empty wordFamily in ${entry.term}", entry.wordFamily.isNotBlank())
            assertTrue("Empty imagePrompt in ${entry.term}", entry.imagePrompt.isNotBlank())
            assertTrue("Expected >= 4 collocations in ${entry.term}", entry.collocations.size >= 4)
            assertTrue("Expected >= 3 examples in ${entry.term}", entry.examples.size >= 3)
            assertTrue("Invalid visualScene '${entry.visualScene}' in ${entry.term}", entry.visualScene in validScenes)
            assertTrue("Empty visualMetaphor in ${entry.term}", entry.visualMetaphor.isNotBlank())
            if (entry.polishTrap.isNotBlank()) {
                assertTrue("Raw backtick in polishTrap of ${entry.term}", !entry.polishTrap.contains('`'))
                trapCount++
            }
            val textBlob = listOf(
                entry.term, entry.definitionEn, entry.nuanceNote, entry.polishTrap, entry.imagePrompt,
                entry.examples.joinToString(" ") { it.sentence }
            ).joinToString(" ")
            assertTrue("Banned trademark in B1-B2 entry ${entry.term}", !bannedTrademarks.containsMatchIn(textBlob))
            assertTrue("Missing trackIds in ${entry.term}", entry.trackIds.isNotEmpty())
            entry.trackIds.forEach { tid ->
                assertTrue("Unknown B1-B2 trackId $tid in ${entry.term}", tid in expectedTracks)
                trackUsage[tid] = (trackUsage[tid] ?: 0) + 1
            }
        }

        assertEquals(2000, c12Terms.size + seenTerms.size)
        val c12UserFacingTrademarks = Regex(
            "\\b(BBC|Financial Times|The Economist|The Guardian|Cambridge Proficiency|WordUp)\\b"
        )
        for (entry in c12Seed.entries) {
            val userBlob = listOf(
                entry.term, entry.definitionEn, entry.nuanceNote, entry.polishTrap,
                entry.examples.joinToString(" ") { it.sentence }
            ).joinToString(" ")
            assertTrue(
                "User-facing trademark in C1-C2 entry ${entry.term}: ${c12UserFacingTrademarks.find(userBlob)?.value}",
                !c12UserFacingTrademarks.containsMatchIn(userBlob)
            )
        }
        assertEquals(1000, seenRanks.size)
        val b12BespokeArtCount = b12Seed.entries.count { it.artAssetKey.isNotBlank() }
        assertTrue("Expected >= 581 B1-B2 bespoke artworks bundled, got $b12BespokeArtCount", b12BespokeArtCount >= 581)
        assertTrue("Expected >= 200 B1-B2 polishTraps, got $trapCount", trapCount >= 200)
        expectedTracks.forEach { tid ->
            val count = trackUsage[tid] ?: 0
            assertTrue("B1-B2 track $tid should have >= 45 entries, got $count", count >= 45)
        }
    }

    @Test
    fun seedImporterRejectsPartialOrEmptySeedLoads() {
        val dummyEntry = com.engapp.lexiflow.data.local.SeedEntry(
            term = "sample",
            definitionEn = "Def",
            translationPl = "Pl"
        )
        val valid = com.engapp.lexiflow.data.local.SeedFile(entries = listOf(dummyEntry))
        val empty = com.engapp.lexiflow.data.local.SeedFile(entries = emptyList())
        assertFalse(com.engapp.lexiflow.data.local.SeedImporter.areAllSeedsValid(2, listOf(valid)))
        assertFalse(com.engapp.lexiflow.data.local.SeedImporter.areAllSeedsValid(2, listOf(valid, empty)))
        assertTrue(com.engapp.lexiflow.data.local.SeedImporter.areAllSeedsValid(2, listOf(valid, valid)))
    }

    @Test
    fun allBundledArtKeysMatchRegexAndNoOrphanWebpFilesExist() {
        fun locateAsset(name: String): File = listOf(
            File("src/main/assets/$name"),
            File("app/src/main/assets/$name")
        ).firstOrNull { it.exists() } ?: error("Could not locate $name")

        val c12Seed = Gson().fromJson(locateAsset("seed_c1_c2.json").readText(Charsets.UTF_8), SeedFile::class.java)
        val b12Seed = Gson().fromJson(locateAsset("seed_b1_b2.json").readText(Charsets.UTF_8), SeedFile::class.java)
        val artDir = File(locateAsset("seed_c1_c2.json").parentFile, "art")
        val artKeyRegex = Regex("^[a-z0-9_]{1,64}$")

        val referencedKeys = mutableSetOf<String>()
        (c12Seed.entries + b12Seed.entries).forEach { entry ->
            if (entry.artAssetKey.isNotBlank()) {
                assertTrue("Invalid artAssetKey '${entry.artAssetKey}' on '${entry.term}'", artKeyRegex.matches(entry.artAssetKey))
                val webp = File(artDir, "${entry.artAssetKey}.webp")
                assertTrue("Missing bundled artwork file '${webp.name}' for '${entry.term}'", webp.exists() && webp.length() > 0L)
                referencedKeys.add(entry.artAssetKey)
            }
        }
        val expectedBasenames = validScenes + referencedKeys
        val webpFiles = artDir.listFiles { f -> f.isFile && f.extension.equals("webp", ignoreCase = true) }.orEmpty()
        val orphanFiles = webpFiles.map { it.nameWithoutExtension }.filter { it !in expectedBasenames }
        assertTrue("Orphan WebP files in assets/art/: $orphanFiles", orphanFiles.isEmpty())
    }
}
