package com.ziaee.zabankhan.dict

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertFails

class OwnDictionaryTest {


    @Test fun savedLanguageDefaultsToFrenchAndRecentKeysAreSeparate() {
        assertEquals(Languages.FRENCH, Languages.byCode(null))
        assertEquals(Languages.FRENCH, Languages.byCode("unknown"))
        assertEquals(Languages.SPANISH, Languages.byCode("es"))
        assertEquals("recent", Languages.FRENCH.recentKey)
        assertEquals("recent_es", Languages.SPANISH.recentKey)
        assertEquals(Languages.GERMAN, Languages.byCode("DE"))
        assertEquals("recent_de", Languages.GERMAN.recentKey)
        assertEquals(listOf("fr", "en", "es", "de", "it", "ru"), Languages.learnable.map { it.code })
        assertEquals(Languages.RUSSIAN, Languages.byCode("ru"))
    }

    @Test fun spanishSearchFallsBackToEnyeButLookupKeepsSpellingsSeparate() = runTest {
        val lang = Languages.SPANISH
        val split = setOf("an", "pi")
        assertEquals("ano", dictionaryShardKey("año", split))
        assertEquals("ano", dictionaryShardKey("an\u0303o", split))
        assertEquals("nu", dictionaryShardKey("ñu", split))
        assertEquals("pin", dictionaryShardKey("pingüino", split))
        assertEquals(listOf("el ano", "ano"), dictionaryLookupCandidates("¿«el año»?", lang))

        val fs = FileSystem.SYSTEM
        val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dictionary-spanish-${Random.nextLong()}"
        val http = HttpClient(MockEngine { request ->
            respond(when (request.url.encodedPath.substringAfterLast("/es/v2/")) {
                "index.json" -> """{"lang":"es","format":2,"version":1,"shards":["ni"]}"""
                "ni.json" -> """{"entries":[[1,"niño","noun",5,"","m"],[2,"nino","noun",1,"","m"]]}"""
                else -> error("Unexpected request: ${request.url}")
            })
        })
        try {
            val dictionary = OwnDictionary(http, root, fs, readAsset = { error("No Spanish assets") })
            assertEquals(listOf("nino", "niño"), dictionary.search("nino", lang).map { it.word })
            assertEquals(listOf("niño"), dictionary.search("nin\u0303o", lang).map { it.word })
            assertEquals(listOf("niño"), dictionary.completeHeadwords("¿niñ?", lang))
            assertEquals(listOf("nino"), dictionary.lookup("nino", lang).entries.map { it.word })
            assertEquals(listOf("niño"), dictionary.lookup("¿el niño?", lang).entries.map { it.word })
            dictionary.downloadAll(lang) { _, _ -> }
            assertTrue(dictionary.status(lang).complete)
            assertFalse(lang.isOfflineReady(dictionary.status(lang), null))
            assertTrue(fs.exists(root / "es" / "v2" / "ni.json"))
            assertFalse(dictionary.status(Languages.FRENCH).complete)
            fs.createDirectories(root / "fr" / "v2")
            fs.write(root / "fr" / "v2" / "ni.json") { writeUtf8("French cache") }
            dictionary.delete(lang)
            assertFalse(dictionary.status(lang).complete)
            assertTrue(fs.exists(root / "fr" / "v2" / "ni.json"))
        } finally {
            http.close()
            fs.deleteRecursively(root, mustExist = false)
        }
    }

    @Test fun spanishDefinitionsKeepEnyeSeparateAndDownloadIndependently() = runTest {
        val lang = Languages.SPANISH
        val fs = FileSystem.SYSTEM
        val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dictionary-spanish-definitions-${Random.nextLong()}"
        var definitionsAvailable = false
        val http = HttpClient(MockEngine { request ->
            when (request.url.encodedPath.substringAfter("/es/")) {
                "v2/index.json" -> respond("""{"lang":"es","format":2,"version":1,"shards":["an"]}""")
                "v2/an.json" -> respond("""{"entries":[[1,"año","noun",5],[2,"ano","noun",1]]}""")
                "monolingual/v1/index.json" -> if (definitionsAvailable) {
                    respond("""{"lang":"es","format":1,"version":1,"shards":["an"]}""")
                } else respond("offline", HttpStatusCode.ServiceUnavailable)
                "monolingual/v1/an.json" -> respond("""
                    {"entries":[
                        {"word":"año","pos":"noun","senses":[{"definition":"Período de doce meses.","tags":["masculine"]}]},
                        {"word":"ano","pos":"noun","senses":[{"definition":"Orificio del recto."}]}
                    ]}
                """.trimIndent())
                else -> error("Unexpected request: ${request.url}")
            }
        })
        try {
            val dictionary = OwnDictionary(http, root, fs, readAsset = { error("No Spanish assets") })
            dictionary.downloadAll(lang) { _, _ -> }
            assertFails { dictionary.downloadAllMonolingual(lang) { _, _ -> } }
            assertTrue(dictionary.status(lang).complete)
            assertFalse(dictionary.monolingualStatus(lang).complete)

            definitionsAvailable = true
            dictionary.downloadAllMonolingual(lang) { _, _ -> }
            assertTrue(lang.isOfflineReady(dictionary.status(lang), dictionary.monolingualStatus(lang)))
            val year = dictionary.lookup("el an\u0303o", lang).entries.single()
            assertEquals("año", year.word)
            assertEquals(MonolingualSense("Período de doce meses.", listOf("masculine")),
                year.monolingualDefinitions.single())
            val other = dictionary.lookup("ano", lang).entries.single()
            assertEquals("Orificio del recto.", other.monolingualDefinitions.single().definition)
            assertEquals("Período de doce meses.",
                dictionary.search("año", lang, target = lang.code).single().shortMeaning(lang.code, lang))
        } finally {
            http.close()
            fs.deleteRecursively(root, mustExist = false)
        }
    }

    @Test fun spanishPackSupportsPersianSearchAndInflectionLookup() = runTest {
        val lang = Languages.SPANISH
        val repository = java.io.File("../..")
        val fs = FileSystem.SYSTEM
        val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dictionary-spanish-pack-${Random.nextLong()}"
        val http = HttpClient(MockEngine { request ->
            val path = request.url.encodedPath
            assertTrue(path.contains("/es/"), path)
            respond(repository.resolve(path.substringAfter("/zabankhan-dict/")).readText())
        })
        try {
            val dictionary = OwnDictionary(http, root, fs, readAsset = { error("No Spanish assets") })
            val hits = dictionary.searchPersian("آب", lang)
            assertTrue(hits.any { it.headword.word == "agua" && it.displayWord == "el agua" })
            assertTrue(dictionary.search("¿fue?", lang).any { it.word == "ser" })
            val fue = dictionary.lookup("¿fue?", lang)
            assertTrue(fue.via.any { it.lemma == "ser" && it.labels.any { label -> "preterite" in label } })
            assertTrue(fue.entries.any { it.word == "ser" && it.forms["preterite"]?.getOrNull(2) == "fue" })
            val selected = dictionary.lookup("¿fue?", lang, exactEntry = DictionaryHeadword("ser", "verb"))
            assertEquals(listOf("ser"), selected.entries.map { it.word })
            assertTrue(selected.via.isNotEmpty() && selected.via.all { it.lemma == "ser" })
            val casas = dictionary.lookup("casas", lang)
            assertTrue(casas.via.any { it.lemma == "casa" && "pl" in it.labels })
            assertTrue(casas.entries.any { it.displayDictionaryHeadword(lang) == "la casa" })
            val moto = dictionary.lookup("moto", lang).entries.first { it.word == "moto" }
            assertEquals("f", moto.gender)
            assertEquals("la moto", moto.displayDictionaryHeadword(lang))
            assertTrue(dictionary.lookup("año", lang).entries.first().monolingualDefinitions.first().definition.startsWith("Intervalo de tiempo"))
        } finally {
            http.close()
            fs.deleteRecursively(root, mustExist = false)
        }
    }

    @Test fun germanPackSupportsCasePreferenceInflectionsAndPersianSearch() = runTest {
        val lang = Languages.GERMAN
        val repository = java.io.File("../..")
        val fs = FileSystem.SYSTEM
        val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dictionary-german-pack-${Random.nextLong()}"
        val http = HttpClient(MockEngine { request ->
            val path = request.url.encodedPath
            assertTrue(path.contains("/de/"), path)
            respond(repository.resolve(path.substringAfter("/zabankhan-dict/")).readText())
        })
        try {
            val dictionary = OwnDictionary(http, root, fs, readAsset = { error("No German assets") })
            for ((query, expected) in mapOf(
                "Essen" to "Essen", "essen" to "essen", "das Essen" to "Essen",
                "wäre" to "sein", "Ware" to "Ware", "wa\u0308re" to "sein",
            )) {
                val lookup = dictionary.lookup(query, lang).entries
                assertEquals(expected, lookup.first().word, query)
                val search = dictionary.search(query, lang)
                assertEquals(expected, search.first().word, query)
                if (query.equals("Essen", ignoreCase = true)) {
                    assertTrue(lookup.any { it.word != expected && it.word.equals(expected, ignoreCase = true) })
                    assertTrue(search.any { it.word != expected && it.word.equals(expected, ignoreCase = true) })
                }
            }

            for ((form, lemma) in mapOf("Ihnen" to "Sie", "ihnen" to "sie")) {
                assertEquals(lemma, dictionary.lookup(form, lang).via.first().lemma)
                assertEquals(form, dictionary.search(form, lang).first().word)
            }

            val haus = dictionary.lookup("Haus", lang).entries.first { it.pos == "noun" }
            assertEquals("n", haus.gender)
            assertEquals("das Haus", haus.displayDictionaryHeadword(lang))
            assertEquals("der/das Haus", haus.copy(gender = "m/n").displayDictionaryHeadword(lang))
            assertTrue(dictionary.search("Ha", lang).any { it.word == "Haus" })
            assertTrue(dictionary.searchPersian("خانه", lang).any {
                it.headword.word == "Haus" && it.displayWord == "das Haus"
            })

            val ging = dictionary.lookup("ging", lang)
            assertTrue(ging.via.any { it.lemma == "gehen" && "ind.past" in it.labels })
            val gehen = ging.entries.first { it.word == "gehen" }
            assertEquals("ging", gehen.forms["preterite"]?.first())
            assertEquals(listOf("sein"), gehen.forms["auxiliary"])
            for (form in listOf("Häuser", "Haeuser")) {
                val plural = dictionary.lookup(form, lang)
                assertTrue(plural.via.any { it.lemma == "Haus" && "pl" in it.labels })
                assertTrue(plural.entries.any { it.id == haus.id })
            }
            assertEquals("straße", normalizeDictionaryQuery("Straße"))
            assertTrue(dictionary.lookup("Strasse", lang).via.any { it.lemma == "Straße" })
            assertTrue(dictionary.lookup("Haus", lang).entries.first().monolingualDefinitions.first().definition.contains("Gebäude"))
        } finally {
            http.close()
            fs.deleteRecursively(root, mustExist = false)
        }
    }

    @Test fun olderSiblingPackNeverReplacesANewerOne() = runTest {
        val fs = FileSystem.SYSTEM
        val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dictionary-peer-${Random.nextLong()}"
        val own = """{"lang":"de","format":2,"version":2,"shards":["ha"]}"""
        val http = HttpClient(MockEngine { error("No network expected") })
        try {
            fs.createDirectories(root / "de" / "v2")
            fs.write(root / "de" / "v2" / "index.json") { writeUtf8(own) }
            val dictionary = OwnDictionary(http, root, fs, readAsset = { error("No German assets") }, readPeer = { path ->
                if (path.endsWith("index.json")) """{"lang":"de","format":2,"version":1,"shards":["ha"]}""" else "{}"
            })
            assertFalse(dictionary.adoptPeerPacks(Languages.GERMAN) { _, _ -> })
            assertEquals(own, fs.read(root / "de" / "v2" / "index.json") { readUtf8() })
        } finally {
            http.close()
            fs.deleteRecursively(root, mustExist = false)
        }
    }

    @Test fun siblingPackOlderThanTheWebsiteIsNotAdopted() = runTest {
        val fs = FileSystem.SYSTEM
        for ((published, adopted) in listOf(2 to false, 1 to true, null to true)) {
            val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dictionary-stale-peer-${Random.nextLong()}"
            val http = HttpClient(MockEngine {
                if (published == null) respond("offline", HttpStatusCode.ServiceUnavailable)
                else respond("""{"lang":"de","format":2,"version":$published,"shards":["ha"]}""")
            })
            try {
                val dictionary = OwnDictionary(http, root, fs, readAsset = { error("No German assets") }, readPeer = { path ->
                    when (path) {
                        "de/v2/index.json" -> """{"lang":"de","format":2,"version":1,"shards":["ha"]}"""
                        "de/v2/ha.json" -> """{"entries":[]}"""
                        else -> null
                    }
                })
                assertEquals(adopted, dictionary.adoptPeerPacks(Languages.GERMAN) { _, _ -> }, "published $published")
            } finally {
                http.close()
                fs.deleteRecursively(root, mustExist = false)
            }
        }
    }

    @Test fun persianSearchRanksAndDeduplicatesWhileKeepingTheMatchingMeaning() {
        val rows = decodeReverseDictionaryShard("""[
            ["کتابخوان",1,"lecteur","noun",2,"","کتاب‌خوان"],
            ["کتابخوان",2,"liseur","noun",3,"","کتاب‌خوان"],
            ["کتابخوانحرفهای",1,"lecteur","noun",2,"","کتاب‌خوان حرفه‌ای"],
            ["کتابخواندن",3,"lire","verb",5,"","کتاب خواندن"]
        ]""")
        assertTrue(hasPersianSearchInput("كِتاب خوان"))
        assertFalse(hasPersianSearchInput("lire"))
        assertEquals("زیبایی", normalizePersianSearch("زِيبَايى"))
        val exact = rows.searchPersian(normalizePersianSearch("كِتاب خوان"), 10)
        assertEquals(listOf("liseur", "lecteur", "lire"), exact.map { it.headword.word })
        assertEquals("کتاب‌خوان", exact.first().meaning)
        assertEquals(listOf("lire"), rows.searchPersian("کتابخو", 1).map { it.headword.word })
        assertEquals(listOf("lire"), rows.searchPersian(normalizePersianSearch("کتاب‌خواند"), 10).map { it.headword.word })
    }

    @Test fun legacyOfflinePackUpgradesAdditivelyAndDownloadsPersianSearch() = runTest {
        val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dictionary-persian-search-${Random.nextLong()}"
        val fs = FileSystem.SYSTEM
        val lang = Languages.FRENCH
        var online = true
        var published = false
        var forwardRequests = 0
        val http = HttpClient(MockEngine { request ->
            check(online) { "Offline" }
            when (request.url.encodedPath.substringAfterLast('/')) {
                "index.json" -> {
                    val reverse = if (published) ""","reverse":{"fa":["reverse-fa-0632"]}""" else ""
                    respond("""{"lang":"fr","format":2,"version":1,"shards":["jo"]$reverse}""")
                }
                "reverse-fa-0632.json" -> respond("""[["زیبا",7,"joli","adjective",4,"","زیبا"]]""")
                "jo.json" -> {
                    forwardRequests++
                    respond("""{"entries":[[7,"joli","adjective",4,"","","",[["nice","دلپذیر"],["pretty","زیبا"]]]]}""")
                }
                else -> respond("", HttpStatusCode.NotFound)
            }
        })
        try {
            val dictionary = OwnDictionary(http, root, fs, readAsset = ::bundled)
            dictionary.downloadAll(lang) { _, _ -> }
            assertTrue(dictionary.status(lang).complete)
            assertFalse(dictionary.status(lang).supportsPersianSearch)
            online = false
            assertTrue(dictionary.searchPersian("زیبا", lang).isEmpty())
            assertEquals("joli", dictionary.search("joli", lang).first().word)
            online = true
            published = true
            val progress = mutableListOf<Pair<Int, Int>>()
            dictionary.downloadAll(lang) { done, total -> progress += done to total }
            assertEquals(listOf(0 to 2, 1 to 2, 2 to 2), progress)
            assertTrue(dictionary.status(lang).complete)
            assertTrue(dictionary.status(lang).supportsPersianSearch)
            assertEquals(1, forwardRequests)
            online = false
            val restarted = OwnDictionary(http, root, fs, readAsset = ::bundled)
            val hit = restarted.searchPersian("زيبا", lang).single()
            assertEquals("زیبا", hit.meaning)
            val entry = restarted.lookup(hit.headword.word, lang, exactEntry = hit.headword).entries.single()
            assertEquals(listOf("دلپذیر", "زیبا"), entry.persian)
            restarted.delete(lang)
            assertEquals(0, restarted.status(lang).total)
        } finally {
            http.close()
            fs.deleteRecursively(root, mustExist = false)
        }
    }

    @Test fun frenchSearchPreviewsLoadOnDemandMatchPartOfSpeechAndStayCached() = runTest {
        val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dictionary-french-preview-${Random.nextLong()}"
        val fs = FileSystem.SYSTEM
        val lang = Languages.FRENCH
        var offline = false
        var offlineRequests = 0
        val http = HttpClient(MockEngine { request ->
            if (offline) { offlineRequests++; error("Cached French previews must not need network") }
            val path = request.url.encodedPath
            when {
                path.endsWith("/index.json") -> {
                    val format = if ("/v2/" in path) 2 else 1
                    respond("""{"lang":"fr","format":$format,"version":1,"shards":["so"]}""")
                }
                "/v2/" in path -> respond("""{"entries":[[1,"soir","noun",5,"","m","",[["evening","عصر"]]],
                    [2,"soir","verb",1,"","","",[["to suit",""]]],
                    [3,"soirée","noun",4,"","f","",[["evening party",""]]],
                    [4,"soirée arrosée","noun",1,"","f","",[["drunken evening",""]]]]}""")
                "/learner/" in path -> respond("""{"entries":[{"word":"soir","pos":"noun","senses":[{"d":"Fin de la journée."}]}]}""")
                else -> respond("""{"entries":[{"word":"soir","pos":"verb","senses":[{"definition":"Variante de seoir."}]},
                    {"word":"soirée","pos":"noun","senses":[{"definition":"Période avant la nuit."}]}]}""")
            }
        })
        try {
            val dictionary = OwnDictionary(http, root, fs, readAsset = ::bundled)
            val french = dictionary.search("soir", lang, target = lang.code)
            assertEquals(listOf("Fin de la journée.", "Variante de seoir.", "Période avant la nuit.", ""),
                french.map { it.shortMeaning(lang.code, lang) })
            assertEquals("evening", french.first().wordFamilyMeaning(Languages.ENGLISH.code, lang))
            assertEquals("عصر", french.first().wordFamilyMeaning(Languages.PERSIAN.code, lang))
            assertEquals("drunken evening", french.last().wordFamilyMeaning(Languages.ENGLISH.code, lang))
            offline = true
            val restarted = OwnDictionary(http, root, fs, readAsset = ::bundled)
            assertEquals(french, restarted.search("soir", lang, target = lang.code))
            assertEquals(0, offlineRequests)
        } finally {
            http.close()
            fs.deleteRecursively(root, mustExist = false)
        }
    }

    @Test fun learnerPackDecodesFullAndMinimalEntries() {
        val entries = decodeLearnerShard(Json.parseToJsonElement("""{"entries":[{"word":"abandonner","pos":"verb","senses":[{"d":"Renoncer.","ex":"Il abandonne.","reg":"familier","syn":["quitter"],"ant":["continuer"]}],"more":["Cesser de soutenir."],"phrases":[{"p":"abandonner à","d":"Laisser."}],"pattern":"abandonner qqn","note":"Attention.","family":["abandon"]},{"word":"abri","pos":"noun","senses":[{"d":"Lieu protégé."}]}]}"""))
        assertEquals(2, entries.size)
        assertEquals(LearnerSense("Renoncer.", "Il abandonne.", "familier", listOf("quitter"), listOf("continuer")), entries[0].senses.single())
        assertEquals(LearnerPhrase("abandonner à", "Laisser."), entries[0].phrases.single())
        assertEquals(listOf("Cesser de soutenir."), entries[0].more)
        assertEquals("abandonner qqn", entries[0].pattern)
        assertEquals("Attention.", entries[0].note)
        assertEquals(listOf("abandon"), entries[0].family)
        assertEquals(LearnerEntry("abri", "noun", listOf(LearnerSense("Lieu protégé.")), emptyList(), emptyList(), "", "", emptyList()), entries[1])
    }

    @Test fun splitAwareShardKeysMatchBuilderRule() {
        val split = setOf("se", "de", "a_", "_i")
        assertEquals("des", dictionaryShardKey("des", split))
        assertEquals("des", dictionaryShardKey("désormais", split))
        assertEquals("se_", dictionaryShardKey("se rendre compte", split))
        assertEquals("a__", dictionaryShardKey("à", split))
        assertEquals("_il", dictionaryShardKey("œil", split))
        assertEquals("se", dictionaryShardKey("se rendre compte"))
        assertEquals("de", dictionaryShardKey("désormais"))
        assertEquals("de", dictionaryShardKey("des"))
        assertEquals("a_", dictionaryShardKey("à"))
        assertEquals("_i", dictionaryShardKey("œil"))
    }

    @Test fun decodesCompactEntryAndAudioPrefix() {
        val shard = decodeDictionaryShard(Json.parseToJsonElement("""{"entries":[[7,"prendre","verb",5,"/pʁɑ̃dʁ/","",[0,"take.mp3"],[["to take","گرفتن",["transitive"],["saisir"],[["prends ma main","take my hand",""]]]],{"past_participle":"pris"},["prendre feu"],[]]],"form_labels":[],"redirects":{},"targets":{}}"""), listOf("https://audio/"))
        val entry = shard.entries.single()
        assertEquals(7L, entry.id)
        assertEquals("https://audio/take.mp3", entry.audio)
        assertEquals(listOf("pris"), entry.forms["past_participle"])
        assertEquals("take my hand", entry.senses.single().examples.single().en)
        assertEquals(listOf("prendre feu"), entry.expressions)
    }

    @Test fun redirectResolutionAndFormLabelsDecodeFromCompactShard() {
        val shard = decodeDictionaryShard(Json.parseToJsonElement("""{"entries":[],"form_labels":["imp.2s;ind.pres.1s,2s"],"redirects":{"prends":[[7,0]]},"targets":{"7":["prendre","verb"]}}"""))
        val redirect = shard.redirects.getValue("prends").single()
        assertEquals("prendre", redirect.lemma)
        assertEquals("verb", redirect.pos)
        assertEquals(listOf("imp.2s", "ind.pres.1s,2s"), redirect.labels)
        assertEquals(listOf(listOf("imp", "2s"), listOf("ind", "pres", "1s", "2s")), formLabelTokens(redirect.labels.joinToString(";")))
        assertEquals("imperative 2nd singular; indicative present 1st singular 2nd singular", formLabelText(redirect.labels.joinToString(";")))
        val lemmaShard = decodeDictionaryShard(Json.parseToJsonElement("""{"entries":[[7,"prendre","verb",5,"","","",[],{},[],[]]],"form_labels":[],"redirects":{},"targets":{}}"""))
        assertEquals("prendre", resolveDictionaryRedirects(shard, lemmaShard).single().word)
    }

    @Test fun idiomsMatchOrderedWords() {
        assertTrue(dictionaryIdiomMatches("prendre soin de", "Il faut prendre grand soin de soi."))
        assertFalse(dictionaryIdiomMatches("prendre soin de", "de soin prendre"))
    }

    @Test fun dictionaryLookupFallsBackFromLeadingArticleToHeadword() {
        assertEquals(listOf("le monde", "monde"), dictionaryLookupCandidates("le monde", Languages.FRENCH))
        assertEquals(listOf("l'homme", "homme"), dictionaryLookupCandidates("l’homme", Languages.FRENCH))
        assertEquals(listOf("the world", "world"), dictionaryLookupCandidates("the world", Languages.ENGLISH))
    }

    @Test fun lookupWithLeadingArticleLoadsHeadwordShard() = runTest {
        val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dictionary-article-${Random.nextLong()}"
        val fs = FileSystem.SYSTEM
        val http = HttpClient(MockEngine { request ->
            when {
                request.url.encodedPath.endsWith("/index.json") -> respond("""{"lang":"fr","format":2,"version":1,"entries":1,"persian":1,"shards":["mo"],"split":{},"audio_prefixes":[]}""")
                request.url.encodedPath.endsWith("/mo.json") -> respond("""{"entries":[[1,"monde","noun",5,"/mɔ̃d/","","",[["world","جهان",[],[],[]]],{},[],[]]],"form_labels":[],"redirects":{},"targets":{}}""")
                else -> error("Unexpected dictionary request: ${request.url}")
            }
        })
        try {
            val dictionary = OwnDictionary(http, root, fs, readAsset = ::bundled)
            assertEquals("monde", dictionary.lookup("le monde", Languages.FRENCH).entries.single().word)
            assertEquals("monde", dictionary.search("le monde", Languages.FRENCH).single().word)
        } finally {
            http.close()
            fs.deleteRecursively(root, mustExist = false)
        }
    }


    @Test fun cachedWordFamilyResolvesInflectionsAndHomographsWithMeaningsForEachTab() = runTest {
        val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dictionary-family-${Random.nextLong()}"
        val fs = FileSystem.SYSTEM
        val lang = Languages.FRENCH.copy(monolingualPackId = null, learnerPackId = null)
        val directory = root / lang.code / "v2"
        fs.createDirectories(directory)
        fs.write(directory / "index.json") {
            writeUtf8("""{"lang":"fr","format":2,"version":1,"shards":["ca","pa"]}""")
        }
        fs.write(directory / "ca.json") {
            writeUtf8("""{"entries":[[1,"calmer","verb",5,"","","",[["to calm","آرام کردن"]],{},[],[],["Rendre calme."],[["paisible","adjective"],["calmer","verb"]]]],"form_labels":["ind.impf.3s"],"redirects":{"calmait":[[1,0]]},"targets":{"1":["calmer","verb"]}}""")
        }
        fs.write(directory / "pa.json") {
            writeUtf8("""{"entries":[[2,"paisible","noun",3,"","m","",[["person"]]],
                [3,"paisible","adjective",4,"","","",[["peaceful","آرام"]],{},[],[],["Qui vit en paix."]]]}""")
        }
        var indexRequests = 0
        val http = HttpClient(MockEngine { request ->
            if (request.url.encodedPath.endsWith("/index.json")) indexRequests++
            respond("offline", HttpStatusCode.ServiceUnavailable)
        })
        try {
            val dictionary = OwnDictionary(http, root, fs, readAsset = ::bundled)
            val base = dictionary.lookup("calmait", lang).entries.single()
            val family = dictionary.wordFamily(base, lang)
            assertEquals(listOf(3L), family.map { it.id })
            assertEquals(0, indexRequests, "A complete dictionary resolves word families without fetching an index")
            val relative = family.first()
            assertEquals("peaceful", relative.wordFamilyMeaning(Languages.ENGLISH.code, lang))
            assertEquals("آرام", relative.wordFamilyMeaning(Languages.PERSIAN.code, lang))
            assertEquals("Qui vit en paix.", relative.wordFamilyMeaning(lang.code, lang))
            assertEquals(relative.id, dictionary.lookup(relative.word, lang,
                exactEntry = DictionaryHeadword(relative.word, relative.pos)).entries.single().id)
            assertTrue(dictionary.wordFamily(relative, lang).isEmpty())
        } finally {
            http.close()
            fs.deleteRecursively(root, mustExist = false)
        }
    }

    @Test fun familyLookupDoesNotUseDefinitionsFromAnotherPartOfSpeech() = runTest {
        val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dictionary-family-pos-${Random.nextLong()}"
        val fs = FileSystem.SYSTEM
        val lang = Languages.FRENCH.copy(learnerPackId = null)
        val http = HttpClient(MockEngine { request ->
            val path = request.url.encodedPath
            val body = when {
                path.endsWith("/v2/index.json") ->
                    """{"lang":"${lang.code}","format":2,"version":1,"shards":["pa"]}"""
                path.endsWith("/v2/pa.json") ->
                    """{"entries":[[1,"paisible","noun",5],[2,"paisible","adjective",4]]}"""
                path.endsWith("/v1/index.json") ->
                    """{"lang":"${lang.code}","format":1,"version":1,"shards":["pa"]}"""
                path.endsWith("/v1/pa.json") ->
                    """{"entries":[{"word":"paisible","pos":"noun","gender":"m","senses":[{"definition":"Une personne."}]}]}"""
                else -> error("Unexpected dictionary request: $path")
            }
            respond(body)
        })
        try {
            val dictionary = OwnDictionary(http, root, fs, readAsset = ::bundled)
            val exact = DictionaryHeadword("paisible", "adjective")
            val entry = dictionary.lookup(exact.word, lang, exactEntry = exact).entries.single()
            assertEquals(2L, entry.id)
            assertEquals("", entry.gender)
            assertTrue(entry.monolingualDefinitions.isEmpty())
        } finally {
            http.close()
            fs.deleteRecursively(root, mustExist = false)
        }
    }


    @Test fun bundledAdverbLinksEnrichCachedHeadwordsInBothDirections() = runTest {
        val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dictionary-adverbs-${Random.nextLong()}"
        val fs = FileSystem.SYSTEM
        val lang = Languages.FRENCH.copy(monolingualPackId = null, learnerPackId = null)
        val directory = root / lang.code / "v2"
        fs.createDirectories(directory)
        fs.write(directory / "index.json") {
            writeUtf8("""{"lang":"fr","format":2,"version":1,"shards":["ra","de"]}""")
        }
        fs.write(directory / "ra.json") {
            writeUtf8("""{"entries":[[1,"rapide","adjective",5,"","","",[],{},[],[],[],[["décélérer","verb"],["rapidité","noun"]]],[2,"rapide","noun",4],[3,"rapidement","adverb",4],[4,"rapidité","noun",4]]}""")
        }
        fs.write(directory / "de.json") {
            writeUtf8("""{"entries":[[5,"décélérer","verb",4,"","","",[],{},[],[],[],[["rapide","adjective"]]]]}""")
        }
        val http = HttpClient(MockEngine { respond("offline", HttpStatusCode.ServiceUnavailable) })
        try {
            val dictionary = OwnDictionary(http, root, fs, readAsset = ::bundled,
                readFamilyExclusions = { "rapide\tadjective\tdécélérer\tverb" }) { "rapide\tadjective\trapidement" }
            val entries = dictionary.lookup("rapide", lang).entries
            val adjective = entries.single { it.pos == "adjective" }
            val noun = entries.single { it.pos == "noun" }
            val adverb = dictionary.lookup("rapidement", lang).entries.single()
            assertEquals(listOf("rapidité", "rapidement"), dictionary.wordFamily(adjective, lang).map { it.word })
            val unrelated = dictionary.lookup("décélérer", lang).entries.single()
            assertTrue(dictionary.wordFamily(unrelated, lang).isEmpty())
            assertEquals(listOf("rapide"), dictionary.wordFamily(adverb, lang).map { it.word })
            assertTrue(noun.wordFamily.isEmpty())
        } finally {
            http.close()
            fs.deleteRecursively(root, mustExist = false)
        }
    }

    @Test fun moreFrequentPartOfSpeechLeadsEvenWithFewerSenses() = runTest {
        val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dictionary-pos-order-${Random.nextLong()}"
        val fs = FileSystem.SYSTEM
        val lang = Languages.FRENCH.copy(monolingualPackId = null, learnerPackId = null)
        val directory = root / lang.code / "v2"
        fs.createDirectories(directory)
        fs.write(directory / "index.json") { writeUtf8("""{"lang":"fr","format":2,"version":1,"shards":["pe"]}""") }
        fs.write(directory / "pe.json") {
            writeUtf8("""{"entries":[[1,"pendant","noun",2,"","m","",[["pendant"],["counterpart"]]],[2,"pendant","preposition",5,"","","",[["during"]]]]}""")
        }
        val http = HttpClient(MockEngine { respond("offline", HttpStatusCode.ServiceUnavailable) })
        try {
            val dictionary = OwnDictionary(http, root, fs, readAsset = ::bundled, readNegationLinks = { "" }) { "" }
            assertEquals(listOf("preposition", "noun"), dictionary.lookup("pendant", lang).entries.map { it.pos })
        } finally {
            http.close()
            fs.deleteRecursively(root, mustExist = false)
        }
    }

    @Test fun negationLinksPairOppositesInsideTheWordFamily() = runTest {
        val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dictionary-negations-${Random.nextLong()}"
        val fs = FileSystem.SYSTEM
        val lang = Languages.FRENCH.copy(monolingualPackId = null, learnerPackId = null)
        val directory = root / lang.code / "v2"
        fs.createDirectories(directory)
        fs.write(directory / "index.json") {
            writeUtf8("""{"lang":"fr","format":2,"version":1,"shards":["co","in"]}""")
        }
        fs.write(directory / "co.json") {
            writeUtf8("""{"entries":[[1,"comprendre","verb",5,"","","",[],{},[],[],[],[["compréhensible","adjective"]]],[2,"compréhensible","adjective",4]]}""")
        }
        fs.write(directory / "in.json") {
            writeUtf8("""{"entries":[[3,"incompréhensible","adjective",3]]}""")
        }
        val http = HttpClient(MockEngine { respond("offline", HttpStatusCode.ServiceUnavailable) })
        try {
            val dictionary = OwnDictionary(http, root, fs, readAsset = ::bundled,
                readNegationLinks = { "# header\ncompréhensible\tadjective\tincompréhensible" }) { "" }
            val verb = dictionary.lookup("comprendre", lang).entries.single()
            val family = dictionary.wordFamily(verb, lang)
            assertEquals(listOf("compréhensible", "incompréhensible"), family.map { it.word })
            assertEquals("incompréhensible", family[0].opposite?.word)
            assertTrue(family[1].negative)

            val negative = dictionary.lookup("incompréhensible", lang).entries.single()
            assertEquals(DictionaryHeadword("compréhensible", "adjective"), negative.opposite)
            assertTrue(negative.negative)
            assertEquals(listOf("compréhensible"), dictionary.wordFamily(negative, lang).map { it.word })
        } finally {
            http.close()
            fs.deleteRecursively(root, mustExist = false)
        }
    }

    @Test fun dictionaryAutocompleteFindsHeadwordsUnderSplitPrefix() = runTest {
        val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dictionary-autocomplete-${Random.nextLong()}"
        val fs = FileSystem.SYSTEM
        val lang = Languages.FRENCH
        val directory = root / lang.code / "v2"
        fs.createDirectories(directory)
        fs.write(directory / "index.json") {
            writeUtf8("""{"lang":"fr","format":2,"version":1,"shards":["cal","cas"],"split":{"ca":["cal","cas"]}}""")
        }
        fs.write(directory / "cal.json") {
            writeUtf8("""{"entries":[[1,"calme","noun",5],[2,"calme","adjective",5],[3,"calmement","adverb",4]]}""")
        }
        fs.write(directory / "cas.json") {
            writeUtf8("""{"entries":[[4,"cas","noun",5]]}""")
        }
        val http = HttpClient(MockEngine { respond("offline", HttpStatusCode.ServiceUnavailable) })
        try {
            val dictionary = OwnDictionary(http, root, fs, readAsset = ::bundled)
            assertEquals(listOf("calme", "calmement", "cas"), dictionary.completeHeadwords("CA", lang))
            assertEquals(listOf("calmement"), dictionary.completeHeadwords("calme", lang))
            assertEquals(setOf("calme", "calmement", "cas"), dictionary.search("ca", lang).map { it.word }.toSet())
        } finally {
            http.close()
            fs.deleteRecursively(root, mustExist = false)
        }
    }


    @Test fun invalidIndexRefreshLeavesCachedDictionaryUsable() = runTest {
        val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dictionary-index-${Random.nextLong()}"
        val lang = Languages.FRENCH.copy(monolingualPackId = null, learnerPackId = null)
        val index = root / lang.code / "v2" / "index.json"
        val http = HttpClient(MockEngine { respond("<html>Maintenance</html>") })
        val fs = FileSystem.SYSTEM
        try {
            fs.createDirectories(index.parent!!)
            fs.write(index) { writeUtf8("""{"lang":"fr","format":2,"version":1,"shards":["pa"]}""") }
            fs.write(index.parent!! / "pa.json") { writeUtf8("""{"entries":[[1,"page","noun",5]]}""") }
            val dictionary = OwnDictionary(http, root, fs, readAsset = ::bundled)
            assertEquals("page", dictionary.lookup("page", lang).entries.single().word)
            assertTrue(fs.read(index) { readUtf8() }.startsWith("{"))
        } finally {
            http.close()
            fs.deleteRecursively(root, mustExist = false)
        }
    }

    @Test fun invalidDefinitionsIndexPreservesDownloadedDefinitions() = runTest {
        val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dictionary-definitions-index-${Random.nextLong()}"
        val lang = Languages.FRENCH.copy(learnerPackId = null)
        val fs = FileSystem.SYSTEM
        val bilingual = root / lang.code / "v2"
        val definitions = root / lang.code / "monolingual" / "v1"
        val http = HttpClient(MockEngine { respond("<html>Maintenance</html>") })
        try {
            fs.createDirectories(bilingual)
            fs.createDirectories(definitions)
            fs.write(bilingual / "index.json") { writeUtf8("""{"lang":"fr","format":2,"version":1,"shards":[]}""") }
            fs.write(definitions / "index.json") { writeUtf8("""{"lang":"fr","format":1,"version":1,"shards":["ap"]}""") }
            fs.write(definitions / "ap.json") {
                writeUtf8("""{"entries":[{"word":"approfondi","pos":"adjective","senses":[{"definition":"Examiné à fond."}]}]}""")
            }
            val dictionary = OwnDictionary(http, root, fs, readAsset = ::bundled)
            val entry = dictionary.lookup("approfondi", lang).entries.single()
            assertEquals("Examiné à fond.", entry.monolingualDefinitions.single().definition)
            assertTrue(fs.exists(definitions / "ap.json"))
        } finally {
            http.close()
            fs.deleteRecursively(root, mustExist = false)
        }
    }

    @Test fun downloadReusesCachedShardsWithoutCreatingCopies() = runTest {
        val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dictionary-download-${Random.nextLong()}"
        val fs = FileSystem.SYSTEM
        val lang = Languages.FRENCH
        var shardRequests = 0
        val http = HttpClient(MockEngine { request ->
            if (request.url.encodedPath.endsWith("/index.json")) {
                respond("""{"lang":"fr","format":2,"version":1,"shards":["ca"]}""")
            } else {
                shardRequests++
                respond("""{"entries":[]}""")
            }
        })
        try {
            val dictionary = OwnDictionary(http, root, fs, readAsset = ::bundled)
            dictionary.downloadAll(lang) { _, _ -> }
            val downloaded = dictionary.status(lang)
            dictionary.downloadAll(lang) { _, _ -> }
            assertTrue(downloaded.complete)
            assertEquals(downloaded, dictionary.status(lang))
            assertEquals(1, shardRequests)
            assertEquals(setOf("ca.json", "index.json"), fs.list(root / lang.code / "v2").map { it.name }.toSet())
        } finally {
            http.close()
            fs.deleteRecursively(root, mustExist = false)
        }
    }

    @Test fun partialDownloadsCheckEachIndexOnlyOnceWhileOffline() = runTest {
        val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dictionary-session-${Random.nextLong()}"
        val fs = FileSystem.SYSTEM
        val requests = mutableListOf<String>()
        val http = HttpClient(MockEngine { request ->
            requests += request.url.encodedPath
            respond("offline", HttpStatusCode.ServiceUnavailable)
        })
        try {
            for (pack in listOf("v2", "monolingual/v1", "learner/v1")) {
                val directory = root / "fr" / pack
                fs.createDirectories(directory)
                val format = if (pack == "v2") 2 else 1
                fs.write(directory / "index.json") {
                    writeUtf8("""{"lang":"fr","format":$format,"version":1,"shards":["pa","zz"]}""")
                }
                fs.write(directory / "pa.json") {
                    writeUtf8(if (format == 2) """{"entries":[[1,"page","noun",5]]}""" else """{"entries":[]}""")
                }
            }
            val dictionary = OwnDictionary(http, root, fs, readAsset = ::bundled)
            repeat(2) {
                assertEquals("page", dictionary.search("page", Languages.FRENCH).single().word)
                assertEquals("page", dictionary.lookup("page", Languages.FRENCH).entries.single().word)
            }
            assertEquals(3, requests.size)
            assertEquals(3, requests.distinct().size)
            assertTrue(requests.all { it.endsWith("/index.json") })
        } finally {
            http.close()
            fs.deleteRecursively(root, mustExist = false)
        }
    }

    @Test fun completedDownloadsAreUsedAfterRestartWithoutNetwork() = runTest {
        val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dictionary-complete-${Random.nextLong()}"
        val fs = FileSystem.SYSTEM
        val lang = Languages.FRENCH
        var networkAllowed = true
        var offlineRequests = 0
        val http = HttpClient(MockEngine { request ->
            if (!networkAllowed) {
                offlineRequests++
                respond("offline", HttpStatusCode.ServiceUnavailable)
            } else {
                val path = request.url.encodedPath
                val format = if ("/v2/" in path) 2 else 1
                when {
                    path.endsWith("/index.json") ->
                        respond("""{"lang":"fr","format":$format,"version":1,"shards":["pa"]}""")
                    format == 2 -> respond("""{"entries":[[1,"page","noun",5]]}""")
                    "/monolingual/" in path -> respond(
                        """{"entries":[{"word":"page","pos":"noun","senses":[{"definition":"Face d'un feuillet."}]}]}"""
                    )
                    else -> respond("""{"entries":[]}""")
                }
            }
        })
        try {
            val dictionary = OwnDictionary(http, root, fs, readAsset = ::bundled)
            dictionary.downloadAll(lang) { _, _ -> }
            dictionary.downloadAllMonolingual(lang) { _, _ -> }
            networkAllowed = false
            val restarted = OwnDictionary(http, root, fs, readAsset = ::bundled)
            val word = restarted.search("page", lang).single().word
            val entry = restarted.lookup(word, lang).entries.single()
            assertEquals("Face d'un feuillet.", entry.monolingualDefinitions.single().definition)
            assertEquals(0, offlineRequests)
        } finally {
            http.close()
            fs.deleteRecursively(root, mustExist = false)
        }
    }

    @Test fun frenchDefinitionsAreIncompleteUntilBothPackIndexesAreCached() = runTest {
        val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dictionary-partial-${Random.nextLong()}"
        val fs = FileSystem.SYSTEM
        val lang = Languages.FRENCH
        val directory = root / lang.code / "monolingual" / "v1"
        fs.createDirectories(directory)
        fs.write(directory / "index.json") {
            writeUtf8("""{"lang":"fr","format":1,"shards":["ca"]}""")
        }
        fs.write(directory / "ca.json") { writeUtf8("""{"entries":[]}""") }
        val http = HttpClient(MockEngine { error("Reading cached status must stay offline") })
        try {
            val status = OwnDictionary(http, root, fs, readAsset = ::bundled).monolingualStatus(lang)
            assertEquals(1, status.completed)
            assertFalse(status.complete)
        } finally {
            http.close()
            fs.deleteRecursively(root, mustExist = false)
        }
    }

    @Test fun lookupReportsShardDownloadFailureInsteadOfEmptyResult() = runTest {
        val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dictionary-offline-${Random.nextLong()}"
        val fs = FileSystem.SYSTEM
        val http = HttpClient(MockEngine { request ->
            if (request.url.encodedPath.endsWith("/index.json")) {
                respond("""{"lang":"fr","format":2,"version":1,"entries":1,"persian":1,"shards":["mo"],"split":{},"audio_prefixes":[]}""")
            } else respond("offline", HttpStatusCode.ServiceUnavailable)
        })
        try {
            val dictionary = OwnDictionary(http, root, fs, readAsset = ::bundled)
            assertFails { dictionary.lookup("monde", Languages.FRENCH) }
        } finally {
            http.close()
            fs.deleteRecursively(root, mustExist = false)
        }
    }

    @Test fun italianHeadwordsAndPluralsTakeTheRightArticle() {
        val lang = Languages.ITALIAN
        fun shown(word: String, gender: String, pos: String = "noun") =
            Entry(1, word, pos, 1, "", gender, "", emptyList(), emptyMap(), emptyList(), emptyList()).displayDictionaryHeadword(lang)
        assertEquals(listOf("il libro", "lo studente", "lo zio", "l'amico", "l'hotel", "la casa", "la scuola", "l'arte", "l'insegnante", "lo/la psicologo", "il/la cantante"),
            listOf(shown("libro", "m"), shown("studente", "m"), shown("zio", "m"), shown("amico", "m"), shown("hotel", "m"), shown("casa", "f"),
                shown("scuola", "f"), shown("arte", "f"), shown("insegnante", "mf"), shown("psicologo", "mf"), shown("cantante", "mf")))
        assertEquals("Roma", shown("Roma", "f", "proper noun"))
        assertEquals(listOf("i libri", "gli studenti", "gli amici", "le arti", "gli/le insegnanti"),
            listOf(withPluralArticle("libri", "m", lang), withPluralArticle("studenti", "m", lang), withPluralArticle("amici", "m", lang),
                withPluralArticle("arti", "f", lang), withPluralArticle("insegnanti", "mf", lang)))
        assertEquals("los libros", withPluralArticle("libros", "m", Languages.SPANISH))
    }

    @Test fun italianAndRussianPacksComeFromTheirRepositoryAndFoldAccentsAndStress() = runTest {
        val fs = FileSystem.SYSTEM
        val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dictionary-it-ru-${Random.nextLong()}"
        val http = HttpClient(MockEngine { request ->
            respond(when (request.url.encodedPath) {
                "/zabankhan-langs/it/v2/index.json" -> """{"lang":"it","format":2,"version":1,"shards":["pe"]}"""
                "/zabankhan-langs/it/v2/pe.json" -> """{"entries":[[1,"perché","adverb",5,"","","",[["why","چرا",[],[],[],["poiché"]]],{"auxiliary":"both"}]]}"""
                "/zabankhan-langs/ru/v2/index.json" -> """{"lang":"ru","format":2,"version":1,"shards":["mo","re"]}"""
                "/zabankhan-langs/ru/v2/mo.json" -> """{"entries":[[1,"молоко","noun",5,"","n","",[],{"stressed":["молоко́"]}],[2,"мой","pronoun",5]]}"""
                "/zabankhan-langs/ru/v2/re.json" -> """{"entries":[[3,"ребёнок","noun",5,"","m"]]}"""
                else -> error("Unexpected request: ${request.url}")
            })
        })
        try {
            val dictionary = OwnDictionary(http, root, fs, readAsset = { error("No assets") })
            for (typed in listOf("perché", "perchè", "perche")) {
                assertEquals(listOf("perché"), dictionary.search(typed, Languages.ITALIAN).map { it.word }, typed)
            }
            val why = dictionary.lookup("perché", Languages.ITALIAN).entries.single()
            assertEquals(listOf("poiché"), why.senses.single().antonyms)
            assertEquals(listOf("avere", "essere"), why.forms["auxiliary"])
            assertEquals("молоко́", dictionary.lookup("молоко́", Languages.RUSSIAN).entries.single().displayDictionaryHeadword(Languages.RUSSIAN))
            assertEquals(listOf("ребёнок"), dictionary.search("ребенок", Languages.RUSSIAN).map { it.word })
            assertEquals(listOf("мой"), dictionary.lookup("мо\u0438\u0306", Languages.RUSSIAN).entries.map { it.word })
        } finally {
            http.close()
            fs.deleteRecursively(root, mustExist = false)
        }
    }

    @Test fun russianShardKeysCasesAndPronouns() {
        assertEquals(listOf("id", "mol", "wu"), listOf(dictionaryShardKey("идти"), dictionaryShardKey("молоко", setOf("mo")), dictionaryShardKey("щука")))
        val rows = russianCaseRows(mapOf("genitive" to listOf("дома", "домов"), "nominative" to listOf("дом")))
        assertEquals(listOf("nominative" to listOf("дом", ""), "genitive" to listOf("дома", "домов")), rows)
        assertEquals(listOf("он", "она", "оно", "они"), tensePronouns("past", Languages.RUSSIAN))
        assertEquals("я", tensePronouns("present", Languages.RUSSIAN).first())
    }

    @Test fun englishPackShowsItsOwnMeaningsAndSearchesPersianByTwoLetters() = runTest {
        val lang = Languages.ENGLISH
        val repository = java.io.File("../..")
        val fs = FileSystem.SYSTEM
        val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dictionary-english-pack-${Random.nextLong()}"
        val http = HttpClient(MockEngine { request ->
            respond(repository.resolve(request.url.encodedPath.substringAfter("/zabankhan-dict/")).readText())
        })
        try {
            val dictionary = OwnDictionary(http, root, fs, readAsset = { error("No English assets") })
            assertFalse(lang.isNativeTarget("en"))
            assertEquals("fa", MeaningTarget.NATIVE.resolve(lang))
            val went = dictionary.lookup("went", lang)
            assertTrue(went.via.any { it.lemma == "go" && it.pos == "verb" })
            val child = dictionary.lookup("children", lang).entries.first { it.word == "child" && it.pos == "noun" }
            assertTrue(child.monolingualDefinitions.isEmpty())
            assertEquals("/tʃaɪld/", child.ipa)
            assertTrue(child.ipaUk.startsWith("/tʃ"))
            assertTrue("childhood" in child.familyWords)
            assertTrue(child.wordFamilyMeaning("en", lang).startsWith("A person"))
            assertTrue(child.wordFamilyMeaning("fa", lang).startsWith("کودک"))
            assertTrue(dictionary.searchPersian("بازو", lang).any { it.headword.word == "arm" })
        } finally {
            http.close()
            fs.deleteRecursively(root, mustExist = false)
        }
    }

    @Test fun tappedWordsKeepStressMarksAndEnglishContractions() {
        assertEquals("иду́т", wordAt("Э́ти часы́ не иду́т.", 15, Languages.RUSSIAN))
        assertEquals("don't", wordAt("I don't know", 3, Languages.ENGLISH))
        assertEquals("John", wordAt("John's 'book'", 1, Languages.ENGLISH))
        assertEquals("book", wordAt("John's 'book'", 9, Languages.ENGLISH))
        assertEquals("homme", wordAt("l'homme", 4, Languages.FRENCH))
    }
}

/** Unit tests run from the module directory, so the bundled link files are readable from disk. */
private fun bundled(path: String): String = java.io.File("src/main/assets/$path").readText()
