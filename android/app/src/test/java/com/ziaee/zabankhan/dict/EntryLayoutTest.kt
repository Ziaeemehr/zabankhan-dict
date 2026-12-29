package com.ziaee.zabankhan.dict

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EntryLayoutTest {
    private fun entry(word: String, pos: String, gender: String = "", forms: Map<String, List<String>> = emptyMap(), senses: List<Sense> = emptyList(), id: Long = 1) =
        Entry(id, word, pos, 1, "", gender, "", senses, forms, emptyList(), emptyList())

    @Test fun frenchVerbFactsLeadAndAreNotRepeatedInTheForms() {
        val lang = Languages.FRENCH
        val aimer = entry("aimer", "verb", forms = mapOf(
            "infinitive" to listOf("aimer"), "auxiliary" to listOf("avoir"), "present_participle" to listOf("aimant"), "past_participle" to listOf("aimé"),
            "present" to listOf("aime", "aimes", "aime", "aimons", "aimez", "aiment"), "future" to List(6) { "aimerai" }))
        val facts = entryKeyFacts(aimer, lang)
        assertEquals(listOf("aimé", "en aimant", "j'aime", "j'aimerai"), facts.facts.map { it.value })
        assertEquals("avoir", facts.facts.first().auxiliary)
        assertEquals("nous aimons", facts.facts[2].note)
        assertEquals(1, frenchVerbGroup(aimer, lang))
        // Only the two tense tables remain.
        assertEquals(2, dictionaryFormCount(aimer, lang, facts.shownForms))
    }

    @Test fun nounFactsCarryArticles() {
        fun values(entry: Entry, lang: LanguageSpec) = entryKeyFacts(entry, lang).facts.map { it.value }
        assertEquals(listOf("les amis", "l'amie"), values(entry("ami", "noun", "m", mapOf("plural" to listOf("amis"), "feminine" to listOf("amie"))), Languages.FRENCH))
        assertEquals(listOf("die Häuser", "Hauses"), values(entry("Haus", "noun", "n", mapOf("plural" to listOf("Häuser"), "genitive" to listOf("Hauses"))), Languages.GERMAN))
        val egg = entry("uovo", "noun", "m", mapOf("plural" to listOf("uova"), "plural_feminine" to listOf("uova")))
        assertEquals(listOf("le uova"), values(egg, Languages.ITALIAN))
        assertEquals(0, dictionaryFormCount(egg, Languages.ITALIAN, entryKeyFacts(egg, Languages.ITALIAN).shownForms))
        assertEquals("la maison", entry("maison", "noun", "f").displayDictionaryHeadword(Languages.FRENCH))
        assertEquals("héros", entry("héros", "noun", "m").displayDictionaryHeadword(Languages.FRENCH))
        assertEquals("child", entry("child", "noun").displayDictionaryHeadword(Languages.ENGLISH))
        assertNull(entry("parler", "verb").headwordArticle(Languages.FRENCH))
    }

    @Test fun russianFactsUseAspectPartnerAndGenderedPast() {
        val go = entry("пойти", "verb", forms = mapOf("aspect" to listOf("perfective"), "aspect_partner" to listOf("идти́"),
            "future" to listOf("пойду́", "", "", "пойдём"), "past" to listOf("пошёл", "пошла́")))
        assertEquals(listOf("идти́", "я пойду́", "пошёл"), entryKeyFacts(go, Languages.RUSSIAN).facts.map { it.value })
        assertEquals("пошла́", entryKeyFacts(go, Languages.RUSSIAN).facts.last().note)
    }

    @Test fun meaningRowsFallBackToEnglishAndToDefinitions() {
        val senses = listOf(Sense("arm", "بازو", emptyList(), emptyList(), listOf("limb")), Sense("branch", "", emptyList(), emptyList(), emptyList()))
        val arm = entry("arm", "noun", senses = senses)
        assertEquals(listOf("بازو", "branch"), arm.meaningRows("fa", false).map { it.text })
        assertEquals(listOf("limb"), arm.relatedWords({ it.synonyms }, { it.synonyms }))
        val only = entry("mot", "noun").copy(monolingualDefinitions = listOf(MonolingualSense("Une définition.", emptyList(), "Un exemple.")))
        assertEquals("Un exemple.", only.meaningRows("fa", false).single().example?.text)
    }

    @Test fun familyPairsNegatedWordsOnceAndLeadsWithTheOwnOpposite() {
        val possible = entry("possible", "adjective", id = 1).copy(opposite = DictionaryHeadword("impossible", "adjective"))
        val impossible = entry("impossible", "adjective", id = 2).copy(opposite = DictionaryHeadword("possible", "adjective"), negative = true)
        val noun = entry("possibilité", "noun", id = 3).copy(opposite = DictionaryHeadword("impossibilité", "noun"))
        val negated = entry("impossibilité", "noun", id = 4).copy(opposite = DictionaryHeadword("possibilité", "noun"), negative = true)
        val groups = familyGroups(impossible, listOf(possible, noun, negated))
        assertEquals(listOf(true, false), groups.map { it.first })
        assertEquals(listOf(listOf("possible" to "impossible"), listOf("possibilité" to "impossibilité")),
            groups.map { (_, pairs) -> pairs.map { it.first.word to it.second?.word } })
    }
}
