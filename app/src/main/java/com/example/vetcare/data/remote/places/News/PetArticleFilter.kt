package com.example.vetcare.data.remote.places.News

object PetArticleFilter {

    // Must contain at least one clear pet/vet phrase as a whole word in the TITLE
    private val petTitleRegex = Regex(
        pattern = """\b(dog|dogs|doggy|puppy|puppies|pup|canine|canines|hound|labrador|golden retriever|retriever|beagle|pug|bulldog|poodle|husky|rottweiler|shih tzu|german shepherd|dachshund|corgi|chihuahua|pomeranian|indie dog|cat|cats|kitten|kittens|feline|felines|persian cat|siamese|maine coon|ragdoll|pet|pets|pet care|pet parent|pet owner|pet food|pet nutrition|pet health|pet hygiene|veterinary|veterinarian|veterinarians|vet|vets|vet clinic|animal hospital|deworm|deworming|rabies|dog vaccination|cat vaccination|pet vaccination|puppy vaccination|kitten vaccination|flea|tick|dog grooming|cat grooming|pet grooming|puppy grooming|litter box|dog food|cat food|kibble|obedience|leash|potty training)\b""",
        option = RegexOption.IGNORE_CASE
    )

    // Blocks government, space, finance, sports, entertainment & entrance-exam noise
    private val blockedTextRegex = Regex(
        pattern = """\b(government|govt|parliament|election|elections|minister|prime minister|president|senate|congress|bjp|modi|trump|nasa|isro|spacex|spacecraft|astronaut|rocket|satellite|moon mission|mars|missile|stock|stocks|ipo|crypto|bitcoin|billionaire|richest|gdp|inflation|cricket|ipl|football|soccer|box office|movie|trailer|bollywood|hollywood|web series|murder|terrorist|scam|lawsuit|topper|percentile|entrance exam|cat exam|competitive exam|board exam|iim|mba|admit card|mock test|coaching|syllabus|cut[- ]?off|caterpillar|cat[- ]?scan|catwalk|copycat|hot[- ]?dog|watchdog|underdog|wildcat|bobcat|dog whistle)\b""",
        option = RegexOption.IGNORE_CASE
    )

    private val blockedUrlRegex = Regex(
        pattern = """/(education|exams?|politics|elections?|business|markets?|stocks?|sports?|cricket|football|entertainment|movies?|bollywood|hollywood|space)/""",
        option = RegexOption.IGNORE_CASE
    )

    // Catches standalone uppercase "CAT" (exam/acronym) unless animal context exists
    private val uppercaseCatAcronymRegex = Regex("""\bCAT\b""")
    private val animalContextRegex = Regex(
        pattern = """\b(dog|dogs|puppy|puppies|kitten|kittens|feline|felines|canine|rescue|rescued|stray|shelter|adopt|adoption|pet|pets|vet|veterinary|breed|breeds|litter|meow|bark|paw|paws)\b""",
        option = RegexOption.IGNORE_CASE
    )

    fun isStrictlyPetArticle(article: NewsCatcherArticleDto): Boolean {
        val title = article.title?.trim().orEmpty()
        if (title.isBlank()) return false

        // 1. Keep English articles only when language metadata is present
        val lang = article.language?.trim().orEmpty()
        if (lang.isNotEmpty() && !lang.equals("en", ignoreCase = true)) return false

        // 2. Drop non-English or garbled-encoding headlines (allows punctuation like ’ — ₹)
        val letters = title.filter { it.isLetter() }
        if (letters.isEmpty()) return false
        val asciiRatio = letters.count { it in 'a'..'z' || it in 'A'..'Z' }.toFloat() / letters.length
        if (asciiRatio < 0.85f) return false

        // 3. Reject blocked URL sections
        val url = article.url.orEmpty()
        if (url.isNotBlank() && blockedUrlRegex.containsMatchIn(url)) return false

        // 4. Reject blocked words in title or snippet
        val combinedText = "$title ${article.snippet.orEmpty()}"
        if (blockedTextRegex.containsMatchIn(combinedText)) return false

        // 5. Reject uppercase "CAT" acronym headlines without animal context
        if (uppercaseCatAcronymRegex.containsMatchIn(title) && !animalContextRegex.containsMatchIn(combinedText)) {
            return false
        }

        // 6. Require a clear pet/vet term inside the title itself
        return petTitleRegex.containsMatchIn(title)
    }
}