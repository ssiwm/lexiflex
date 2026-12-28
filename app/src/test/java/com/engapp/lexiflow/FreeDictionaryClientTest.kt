package com.engapp.lexiflow

import com.engapp.lexiflow.data.remote.FreeDictionaryClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FreeDictionaryClientTest {

    private val client = FreeDictionaryClient()

    @Test
    fun parseDictionaryJsonAcceptsHttpsUkAudioAndRejectsHttp() {
        val json = """
            [
              {
                "word": "ubiquitous",
                "phonetic": "/juːˈbɪk.wɪ.təs/",
                "phonetics": [
                  { "audio": "http://insecure.example.com/ubiquitous-uk.mp3" },
                  { "audio": "https://cdn.example.com/ubiquitous-us.mp3" },
                  { "audio": "https://cdn.example.com/ubiquitous-uk.mp3" }
                ],
                "meanings": [
                  {
                    "partOfSpeech": "adjective",
                    "synonyms": ["omnipresent", null, "pervasive"],
                    "definitions": [
                      {
                        "definition": "Present everywhere.",
                        "example": "Smartphones are ubiquitous.",
                        "synonyms": ["universal"]
                      }
                    ]
                  }
                ]
              }
            ]
        """.trimIndent()

        val result = client.parseDictionaryJson("fallback", json)
        assertEquals("ubiquitous", result.term)
        assertEquals("https://cdn.example.com/ubiquitous-uk.mp3", result.audioUkUrl)
        assertEquals("adjective", result.partOfSpeech)
        assertTrue(result.synonyms.contains("omnipresent"))
        assertTrue(result.synonyms.contains("pervasive"))
        assertTrue(result.synonyms.contains("universal"))
    }

    @Test
    fun parseDictionaryJsonDropsInsecureHttpOnlyUkAudio() {
        val json = """
            [
              {
                "word": "test",
                "phonetics": [
                  { "audio": "http://insecure.example.com/test-uk.mp3" }
                ],
                "meanings": []
              }
            ]
        """.trimIndent()
        val result = client.parseDictionaryJson("fallback", json)
        assertEquals("", result.audioUkUrl)
    }
}
