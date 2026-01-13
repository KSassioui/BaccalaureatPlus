package com.baccalaureatplus.service;

import com.baccalaureatplus.dao.ValidatedWordDAO;
import com.baccalaureatplus.model.Category;
import com.baccalaureatplus.model.ValidatedWord;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Service de validation des mots via APIs externes multiples
 * Supporte plusieurs APIs avec système de fallback automatique
 * 
 * APIs supportées:
 * - Wiktionnaire FR (dictionnaire français complet)
 * - Free Dictionary API (anglais/multi-langues)
 * - Datamuse (synonymes, rimes, mots associés)
 * - Wikipedia/Wikidata (noms propres, pays, villes)
 * - REST Countries API (pays du monde)
 * - GeoNames (villes et géographie)
 */
public class WordValidationService {
    
    private static final Logger logger = LoggerFactory.getLogger(WordValidationService.class);
    private static WordValidationService instance;
    
    private final ValidatedWordDAO validatedWordDAO;
    private final HttpClient httpClient;
    
    // Configuration API
    private String primaryLanguage;
    private int timeout;
    private boolean fallbackEnabled;
    private List<String> fallbackOrder;
    
    // APIs externes gratuites
    private static final String WIKTIONARY_FR_API = "https://fr.wiktionary.org/w/api.php";
    private static final String WIKTIONARY_EN_API = "https://en.wiktionary.org/w/api.php";
    private static final String DICTIONARY_API_EN = "https://api.dictionaryapi.dev/api/v2/entries/en/";
    private static final String DICTIONARY_API_FR = "https://api.dictionaryapi.dev/api/v2/entries/fr/";
    private static final String DATAMUSE_API = "https://api.datamuse.com/words";
    private static final String WIKIPEDIA_FR_API = "https://fr.wikipedia.org/api/rest_v1/page/summary/";
    private static final String WIKIPEDIA_EN_API = "https://en.wikipedia.org/api/rest_v1/page/summary/";
    private static final String REST_COUNTRIES_API = "https://restcountries.com/v3.1/";
    private static final String GEONAMES_API = "http://api.geonames.org/searchJSON";
    private static final String WIKIDATA_API = "https://www.wikidata.org/w/api.php";
    private static final String WIKIDATA_SPARQL_API = "https://query.wikidata.org/sparql";

    // Wikidata type QIDs (classes)
    private static final String WDQ_COUNTRY = "Q6256";
    private static final String WDQ_CITY = "Q515";
    private static final String WDQ_HUMAN = "Q5";
    private static final String WDQ_FILM = "Q11424";
    private static final String WDQ_BRAND = "Q431289";
    private static final String WDQ_COMPANY = "Q783794";
    private static final String WDQ_ORGANIZATION = "Q43229";
    private static final String WDQ_BUSINESS = "Q4830453";
    private static final String WDQ_SPORT = "Q349";
    private static final String WDQ_OCCUPATION = "Q12737077";
    private static final String WDQ_PROFESSION = "Q28640";
    private static final String WDQ_COLOR = "Q1075";
    private static final String WDQ_ANIMAL = "Q729";
    private static final String WDQ_FRUIT = "Q3314483";
    private static final String WDQ_VEGETABLE = "Q11004";
    private static final String WDQ_FLOWER = "Q506";
    private static final String WDQ_CLOTHING = "Q11460";
    private static final String WDQ_GIVEN_NAME = "Q202444";

    // Listes de mots de base validés (vocabulaire courant)
    // Listes de mots de base validés (vocabulaire courant)
    private static final Set<String> BASE_FRENCH_COLORS = Set.of(
        "blanc",
        "noir",
        "rouge",
        "vert",
        "bleu",
        "jaune",
        "orange",
        "violet",
        "rose",
        "marron",
        "brun",
        "gris",
        "beige",
        "turquoise",
        "cyan",
        "magenta",
        "pourpre",
        "indigo",
        "or",
        "dore",
        "doré",
        "argent",
        "argente",
        "argenté"
    );
    
    private static final Set<String> BASE_FRENCH_FRUITS = Set.of(
        "pomme", "poire", "banane", "orange", "citron", "fraise", "framboise",
        "cerise", "abricot", "pêche", "prune", "raisin", "melon", "pastèque",
        "ananas", "mangue", "kiwi", "papaye", "grenade", "figue", "datte",
        "coco", "noix", "noisette", "amande", "châtaigne", "pruneau", "myrtille",
        "mûre", "groseille", "cassis", "pamplemousse", "mandarine", "clémentine",
        "brugnon", "nectarine", "litchi", "fruit", "agrume", "baie"
    );
    
    private static final Set<String> BASE_FRENCH_ANIMALS = Set.of(
        "chat", "chien", "cheval", "vache", "cochon", "mouton", "chèvre",
        "poule", "coq", "canard", "oie", "lapin", "souris", "rat", "hamster",
        "lion", "tigre", "éléphant", "girafe", "zèbre", "singe", "gorille",
        "ours", "loup", "renard", "cerf", "daim", "sanglier", "écureuil",
        "hérisson", "taupe", "serpent", "lézard", "crocodile", "tortue",
        "grenouille", "crapaud", "poisson", "requin", "baleine", "dauphin",
        "aigle", "corbeau", "pigeon", "moineau", "hirondelle", "chouette",
        "hibou", "perroquet", "perruche", "canari", "abeille", "guêpe",
        "papillon", "coccinelle", "fourmi", "araignée", "mouche", "moustique"
    );
    
    private static final Set<String> BASE_FRENCH_CLOTHES = Set.of(
        "pantalon", "chemise", "tshirt", "pull", "veste", "manteau", "blouson",
        "robe", "jupe", "short", "jean", "sweat", "gilet", "cardigan",
        "chaussure", "botte", "basket", "sandale", "escarpin", "talon",
        "chaussette", "collant", "bas", "caleçon", "slip", "culotte", "soutiengorge",
        "bonnet", "chapeau", "casquette", "écharpe", "foulard", "cravate",
        "gant", "moufle", "ceinture", "bretelle", "pyjama", "nuisette"
    );
    
    private static final Set<String> BASE_FRENCH_COUNTRIES = Set.of(
        "france", "allemagne", "italie", "espagne", "portugal", "belgique",
        "suisse", "autriche", "grèce", "norvège", "suède", "finlande",
        "danemark", "pologne", "russie", "ukraine", "roumanie", "bulgarie",
        "turquie", "maroc", "algérie", "tunisie", "égypte", "libye",
        "chine", "japon", "inde", "corée", "vietnam", "thaïlande",
        "australie", "canada", "mexique", "brésil", "argentine", "chili",
        "pérou", "colombie", "venezuela", "cuba", "haïti", "sénégal",
        "nigeria", "kenya", "congo", "mali", "niger", "cameroun"
    );
    
    // Cache en mémoire pour réduire les appels API
    private final Map<String, Boolean> validationCache = new HashMap<>();
    private static final int CACHE_MAX_SIZE = 10000;
    
    // APIs supportées
    public enum ApiType {
        WIKTIONARY_FR("wiktionary_fr", "Wiktionnaire FR"),
        WIKTIONARY_EN("wiktionary_en", "Wiktionary EN"),
        DICTIONARY_API_FR("dictionary_fr", "Dictionary API FR"),
        DICTIONARY_API_EN("dictionary_en", "Dictionary API EN"),
        DATAMUSE("datamuse", "Datamuse"),
        WIKIPEDIA_FR("wikipedia_fr", "Wikipedia FR"),
        WIKIPEDIA_EN("wikipedia_en", "Wikipedia EN"),
        REST_COUNTRIES("rest_countries", "REST Countries"),
        GEONAMES("geonames", "GeoNames"),
        WIKIDATA("wikidata", "Wikidata"),
        ALL("all", "Toutes les APIs");
        
        private final String code;
        private final String displayName;
        
        ApiType(String code, String displayName) {
            this.code = code;
            this.displayName = displayName;
        }
        
        public String getCode() { return code; }
        public String getDisplayName() { return displayName; }
        
        public static ApiType fromCode(String code) {
            for (ApiType type : values()) {
                if (type.code.equalsIgnoreCase(code)) {
                    return type;
                }
            }
            return WIKTIONARY_FR;
        }
    }
    
    private WordValidationService() {
        this.validatedWordDAO = new ValidatedWordDAO();
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        loadConfiguration();
    }
    
    public static synchronized WordValidationService getInstance() {
        if (instance == null) {
            instance = new WordValidationService();
        }
        return instance;
    }
    
    private void loadConfiguration() {
        Properties props = new Properties();
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("config/api.properties")) {
            if (input == null) {
                logger.warn("Fichier api.properties non trouvé, utilisation des valeurs par défaut");
                setDefaultConfiguration();
                return;
            }
            props.load(input);
            
            primaryLanguage = props.getProperty("api.language", "fr");
            timeout = Integer.parseInt(props.getProperty("api.timeout", "5"));
            fallbackEnabled = Boolean.parseBoolean(props.getProperty("api.fallback.enabled", "true"));
            
            String fallbackOrderStr = props.getProperty("api.fallback.order", 
                "wiktionary_fr,dictionary_fr,datamuse,wikipedia_fr");
            fallbackOrder = Arrays.asList(fallbackOrderStr.split(","));
            
            logger.info("Configuration API chargée - Langue: {}, Fallback: {}", primaryLanguage, fallbackEnabled);
        } catch (IOException e) {
            logger.error("Erreur lors du chargement de la configuration API", e);
            setDefaultConfiguration();
        }
    }
    
    private void setDefaultConfiguration() {
        primaryLanguage = "fr";
        timeout = 5;
        fallbackEnabled = true;
        // NOTE: Datamuse est souvent trop permissif pour des catégories FR.
        fallbackOrder = Arrays.asList("wiktionary_fr", "dictionary_fr", "wikipedia_fr", "wikidata");
    }
    
    /**
     * Valider un mot pour une catégorie donnée
     * 1. Vérifie d'abord dans les listes de base
     * 2. Vérifie dans le cache mémoire
     * 3. Vérifie dans la base locale
     * 4. Si non trouvé, vérifie via les APIs externes avec fallback
     * 5. Si validé, enregistre dans la base locale et le cache
     */
    public ValidationResult validateWord(String word, Category category) throws java.util.concurrent.ExecutionException, InterruptedException {
        if (word == null || word.trim().isEmpty()) {
            return new ValidationResult(false, "Mot vide", ValidationSource.LOCAL, null);
        }
        
        word = word.trim().toLowerCase();

        // Filtre simple anti-gibberish: évite de valider des suites de consonnes ou des codes très courts.
        // Objectif: ne pas accepter des entrées comme "xx", "ctyfv", etc.
        if (word.length() < 2 || !containsVowel(word)) {
            return new ValidationResult(false, "Mot invalide (forme)", ValidationSource.LOCAL, null);
        }

        // 1. Vérifier dans les listes de base (vocabulaire courant)
        if (isInBaseWordList(word, category)) {
            logger.debug("Mot trouvé dans la liste de base: {} pour catégorie: {}", word, category.getName());
            return new ValidationResult(true, "Mot de vocabulaire courant", ValidationSource.LOCAL, "base_list");
        }

        String categoryName = category.getName() != null ? category.getName() : "";
        String cacheKey = word + "_" + categoryName.toLowerCase();
        
        // 2. Vérifier dans le cache mémoire
        if (validationCache.containsKey(cacheKey)) {
            boolean cached = validationCache.get(cacheKey);
            logger.debug("Mot trouvé en cache mémoire: {} - valid: {}", word, cached);
            return new ValidationResult(cached, "Cache mémoire", ValidationSource.CACHE, null);
        }
        
        // 3. Vérifier dans Firebase par nom de catégorie (plus fiable que l'ID)
        ValidatedWord existingWord = validatedWordDAO.findByWordAndCategoryName(word, categoryName);
        // Fallback: chercher aussi par ID pour compatibilité
        if (existingWord == null) {
            existingWord = validatedWordDAO.findByWordAndCategory(word, category.getId());
        }
        if (existingWord != null) {
            // TOUJOURS faire confiance aux mots déjà validés dans Firebase
            // Si le mot existe avec valid=true, on l'accepte directement
            validationCache.put(cacheKey, existingWord.isValid());
            logger.debug("Mot trouvé en base Firebase: {} - valid: {}", word, existingWord.isValid());
            return new ValidationResult(
                existingWord.isValid(),
                existingWord.isValid() ? "Mot trouvé en base locale" : "Mot rejeté (cache)",
                ValidationSource.DATABASE,
                existingWord.getValidationSource()
            );
        }
        
        // 4. Valider via les APIs externes avec système de fallback
        ValidationApiResult apiResult = validateViaMultipleApis(word, category);
        
        // 5. Enregistrer le résultat dans Firebase avec le nom de catégorie
        ValidatedWord newWord = new ValidatedWord(word, category.getId(), apiResult.isValid(), apiResult.getApiSource());
        newWord.setCategoryName(categoryName);
        newWord.setValidatedAt(LocalDateTime.now());
        validatedWordDAO.createOrUpdateWithCategoryName(newWord, categoryName);
        
        // Gérer la taille du cache
        if (validationCache.size() >= CACHE_MAX_SIZE) {
            validationCache.clear();
        }
        validationCache.put(cacheKey, apiResult.isValid());
        
        return new ValidationResult(
            apiResult.isValid(),
            apiResult.getMessage(),
            ValidationSource.API,
            apiResult.getApiSource()
        );
    }
    
    /**
     * Vérifie si un mot fait partie du vocabulaire de base pour une catégorie
     */
    private boolean isInBaseWordList(String word, Category category) {
        if (category == null || category.getName() == null) {
            logger.debug("Base list: catégorie absente pour '{}'", word);
            return false;
        }

        String categoryName = category.getName().toLowerCase(Locale.ROOT);
        boolean match = false;

        if (categoryName.contains("fruit")) {
            match = BASE_FRENCH_FRUITS.contains(word);
        } else if (categoryName.contains("animal") || categoryName.contains("bête")) {
            match = BASE_FRENCH_ANIMALS.contains(word);
        } else if (categoryName.contains("vêtement") || categoryName.contains("habit")) {
            match = BASE_FRENCH_CLOTHES.contains(word);
        } else if (categoryName.contains("pays")) {
            match = BASE_FRENCH_COUNTRIES.contains(word);
        } else if (categoryName.contains("couleur")) {
            match = BASE_FRENCH_COLORS.contains(word);
        }

        if (match) {
            logger.debug("Base list: '{}' accepté pour catégorie '{}'", word, category.getName());
        }
        return match;
    }

    private boolean shouldTrustDatabaseCache(Category category, String validationSource) {
        if (!isStrictCategory(category)) {
            return true;
        }
        if (validationSource == null) {
            return false;
        }
        String src = validationSource.toLowerCase(Locale.ROOT);
        // Sources “strictes” que l’on accepte en cache DB.
        if (src.contains("wikidata_type") || src.contains("color_strict") || src.contains("local_color")) {
            return true;
        }
        // Les anciennes validations wikidata/wikipedia/wiktionary/datamuse ne sont plus fiables pour ces catégories.
        return false;
    }

    private boolean isStrictCategory(Category category) {
        String catName = category.getName() == null ? "" : category.getName().toLowerCase(Locale.ROOT);
        return catName.contains("métier")
            || catName.contains("metier")
            || catName.contains("profession")
            || catName.contains("couleur")
            || catName.contains("color")
            || catName.contains("célébrit")
            || catName.contains("celebrite")
            || catName.contains("celebrity")
            || catName.contains("pays")
            || catName.contains("country")
            || catName.contains("ville")
            || catName.contains("city")
            || catName.contains("capitale")
            || catName.contains("animal")
            || catName.contains("fruit")
            || catName.contains("légume")
            || catName.contains("legume")
            || catName.contains("fleur")
            || catName.contains("plante")
            || catName.contains("vêtement")
            || catName.contains("vetement")
            || catName.contains("sport")
            || catName.contains("marque")
            || catName.contains("brand")
            || catName.contains("film")
            || catName.contains("série")
            || catName.contains("serie")
            || catName.contains("prénom")
            || catName.contains("nom")
            || catName.contains("name");
    }
    
    /**
     * Valider via plusieurs APIs avec système de fallback automatique
     */
    private ValidationApiResult validateViaMultipleApis(String word, Category category) {
        // Déterminer les APIs à utiliser selon la catégorie
        List<String> apisToTry = getApisForCategory(category);
        
        for (String apiCode : apisToTry) {
            try {
                logger.debug("Tentative de validation via: {} pour '{}'", apiCode, word);
                
                boolean isValid = switch (apiCode.toLowerCase()) {
                    case "wiktionary_fr" -> validateViaWiktionaryFr(word);
                    case "wiktionary_en" -> validateViaWiktionaryEn(word);
                    case "dictionary_fr" -> validateViaDictionaryApi(word, "fr");
                    case "dictionary_en" -> validateViaDictionaryApi(word, "en");
                    case "datamuse" -> validateViaDatamuse(word);
                    case "wikipedia_fr" -> validateViaWikipedia(word, "fr");
                    case "wikipedia_en" -> validateViaWikipedia(word, "en");
                    case "rest_countries" -> validateViaRestCountries(word);
                    case "geonames" -> validateViaGeoNames(word, category);
                    case "wikidata" -> validateViaWikidata(word, category);
                    case "wikidata_type_country" -> validateViaWikidataType(word, WDQ_COUNTRY);
                    case "wikidata_type_city" -> validateViaWikidataType(word, WDQ_CITY);
                    case "wikidata_type_human" -> validateViaWikidataType(word, WDQ_HUMAN);
                    case "wikidata_type_film" -> validateViaWikidataType(word, WDQ_FILM);
                    case "wikidata_type_brand" -> validateViaWikidataType(word, WDQ_BRAND);
                    case "wikidata_type_company" -> validateViaWikidataType(word, WDQ_COMPANY);
                    case "wikidata_type_business" -> validateViaWikidataType(word, WDQ_BUSINESS);
                    case "wikidata_type_organization" -> validateViaWikidataType(word, WDQ_ORGANIZATION);
                    case "wikidata_type_sport" -> validateViaWikidataType(word, WDQ_SPORT);
                    case "wikidata_type_occupation" -> validateViaWikidataType(word, WDQ_OCCUPATION);
                    case "wikidata_type_profession" -> validateViaWikidataType(word, WDQ_PROFESSION);
                    case "wikidata_type_animal" -> validateViaWikidataType(word, WDQ_ANIMAL);
                    case "wiktionary_fr_animal" -> validateViaWiktionaryFrAnimal(word);
                    case "wikidata_type_fruit" -> validateViaWikidataType(word, WDQ_FRUIT);
                    case "wikidata_type_vegetable" -> validateViaWikidataType(word, WDQ_VEGETABLE);
                    case "wikidata_type_flower" -> validateViaWikidataType(word, WDQ_FLOWER);
                    case "wikidata_type_clothing" -> validateViaWikidataType(word, WDQ_CLOTHING);
                    case "wikidata_type_given_name" -> validateViaWikidataType(word, WDQ_GIVEN_NAME);
                    case "color_strict" -> validateColorStrict(word);
                    case "wiktionary_fr_profession" -> validateViaWiktionaryFrProfession(word);
                    default -> false;
                };
                
                if (isValid) {
                    logger.info("Mot '{}' validé via {}", word, apiCode);
                    return new ValidationApiResult(true, "Validé via " + apiCode, apiCode);
                } else {
                    logger.debug("Mot '{}' rejeté par {}", word, apiCode);
                }
                
            } catch (Exception e) {
                logger.warn("Erreur API {} pour '{}': {}", apiCode, word, e.getMessage());
                // Continuer avec la prochaine API
            }
        }
        
        logger.debug("Mot '{}' non trouvé dans aucune API", word);
        return new ValidationApiResult(false, "Mot non trouvé", "none");
    }
    
    /**
     * Obtenir les APIs appropriées selon la catégorie
     */
    private List<String> getApisForCategory(Category category) {
        String catName = category.getName() == null ? "" : category.getName().toLowerCase(Locale.ROOT);
        
        // APIs spécialisées selon la catégorie
        if (catName.contains("pays") || catName.contains("country")) {
            // Strict: pays doit être réellement un pays
            return Arrays.asList("rest_countries", "wikidata_type_country");
        }
        if (catName.contains("ville") || catName.contains("city") || catName.contains("capitale")) {
            // Strict: ville doit être une ville
            return Arrays.asList("geonames", "wikidata_type_city");
        }
        if (catName.contains("animal")) {
            // Mode souple: Wiktionary FR d'abord, puis Wikidata, puis Wikipedia FR en fallback
            return Arrays.asList("wiktionary_fr_animal", "wikidata_type_animal", "wikipedia_fr");
        }
        if (catName.contains("fruit")) {
            // Mode souple: Wiktionary FR d'abord (vocabulaire courant), puis Wikidata
            return Arrays.asList("wiktionary_fr", "wikidata_type_fruit");
        }
        if (catName.contains("légume") || catName.contains("legume")) {
            return Arrays.asList("wiktionary_fr", "wikidata_type_vegetable");
        }
        if (catName.contains("fleur") || catName.contains("plante")) {
            return Arrays.asList("wiktionary_fr", "wikidata_type_flower");
        }
        if (catName.contains("prénom") || catName.contains("prenom") || catName.contains("name")) {
            // Prénom: essayer Wikidata puis Wikipedia FR en fallback
            return Arrays.asList("wikidata_type_given_name", "wikipedia_fr");
        }
        if (catName.contains("métier") || catName.contains("metier") || catName.contains("profession")) {
            // Métier: plusieurs fallbacks pour trouver les professions
            return Arrays.asList("wikidata_type_occupation", "wikidata_type_profession", "wiktionary_fr_profession", "wiktionary_fr");
        }

        if (catName.contains("couleur") || catName.contains("color")) {
            // Strict couleurs: liste FR + fallback Wikidata type couleur.
            return Arrays.asList("color_strict");
        }

        if (catName.contains("célébrit") || catName.contains("celebrite") || catName.contains("celebrity")) {
            // Strict: personne humaine (évite des mots inventés)
            return Arrays.asList("wikidata_type_human");
        }

        if (catName.contains("film") || catName.contains("série") || catName.contains("serie")) {
            // Film: Wikidata + Wikipedia FR en fallback pour les films populaires
            return Arrays.asList("wikidata_type_film", "wikipedia_fr");
        }

        if (catName.contains("marque") || catName.contains("brand")) {
            // STRICT: une "marque" peut apparaître comme marque, entreprise ou organisation sur Wikidata.
            // Exemple: Chanel peut être classé comme maison de couture/entreprise.
            return Arrays.asList("wikidata_type_brand", "wikidata_type_company", "wikidata_type_business", "wikidata_type_organization");
        }

        if (catName.contains("sport")) {
            return Arrays.asList("wikidata_type_sport");
        }

        if (catName.contains("vêtement") || catName.contains("vetement") || catName.contains("clothing")) {
            return Arrays.asList("wikidata_type_clothing");
        }

        if (catName.contains("objet") || catName.contains("object") || catName.contains("chose")) {
            // Objet: valider via Wiktionary FR (accepte les noms communs) puis Wikipedia
            return Arrays.asList("wiktionary_fr", "wikipedia_fr");
        }
        
        // APIs générales par défaut (dictionnaires) - plus permissif avec Wikipedia en fallback
        return Arrays.asList("wiktionary_fr", "wiktionary_en", "wikipedia_fr");
    }

    private boolean validateColorStrict(String word) throws IOException, InterruptedException {
        // Supporte les formes simples et composées: "blanc", "blanc et noir", "bleu-vert".
        String normalized = normalizeForCompare(word);
        if (normalized.isEmpty()) return false;

        // Découpe: espaces/traits d'union, et supprime des stopwords.
        String[] rawTokens = normalized.split("[\\s\\-]+");
        List<String> tokens = new ArrayList<>();
        for (String t : rawTokens) {
            if (t.isBlank()) continue;
            if (t.equals("et") || t.equals("ou") || t.equals("de") || t.equals("des") || t.equals("du") || t.equals("d")) continue;
            tokens.add(t);
        }
        if (tokens.isEmpty()) return false;

        boolean allBase = true;
        for (String token : tokens) {
            if (!BASE_FRENCH_COLORS.contains(token) && !BASE_FRENCH_COLORS.contains(token.replace("é", "e"))) {
                allBase = false;
                break;
            }
        }
        if (allBase) {
            return true;
        }

        // Fallback: Wikidata type couleur (FR), exact label match
        return validateViaWikidataType(word, WDQ_COLOR);
    }

    private boolean containsVowel(String word) {
        for (int i = 0; i < word.length(); i++) {
            char c = Character.toLowerCase(word.charAt(i));
            if (c == 'a' || c == 'e' || c == 'i' || c == 'o' || c == 'u' || c == 'y' || c == 'à' || c == 'â' || c == 'ä' || c == 'é' || c == 'è' || c == 'ê' || c == 'ë' || c == 'î' || c == 'ï' || c == 'ô' || c == 'ö' || c == 'ù' || c == 'û' || c == 'ü') {
                return true;
            }
        }
        return false;
    }

    /**
     * Vérifie si un mot ressemble à une abréviation/acronyme
     */
    private boolean isAbbreviation(String word) {
        if (word == null) {
            return false;
        }
        // Mots très courts (1-2 lettres) souvent des abréviations
        if (word.length() <= 2) {
            return true;
        }
        // Tout en majuscules (ex: "NASA", "ONU")
        if (word.equals(word.toUpperCase(Locale.ROOT))) {
            return true;
        }
        // Contient des points (ex: "Dr.", "etc.")
        if (word.contains(".")) {
            return true;
        }
        return false;
    }
    
    // ==================== APIs de Dictionnaires ====================
    
    /**
     * Validation via Wiktionnaire français (le plus complet pour le français)
     */
    private boolean validateViaWiktionaryFr(String word) throws IOException, InterruptedException {
        String encodedWord = URLEncoder.encode(word, StandardCharsets.UTF_8);
        String url = WIKTIONARY_FR_API + "?action=query&titles=" + encodedWord + 
                     "&prop=revisions&rvprop=content&format=json&rvslots=main";
        
        HttpResponse<String> response = sendGetRequest(url);
        
        if (response.statusCode() == 200) {
            JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
            JsonObject pages = json.getAsJsonObject("query").getAsJsonObject("pages");
            
            // Si la page n'existe pas, l'ID sera "-1"
            for (String pageId : pages.keySet()) {
                if (!pageId.equals("-1")) {
                    JsonObject page = pages.getAsJsonObject(pageId);
                    // Vérifier que c'est bien un mot français (contient "== {{langue|fr}} ==")
                    if (page.has("revisions")) {
                        JsonArray revisions = page.getAsJsonArray("revisions");
                        if (!revisions.isEmpty()) {
                            JsonObject slots = revisions.get(0).getAsJsonObject().getAsJsonObject("slots");
                            if (slots != null && slots.has("main")) {
                                String content = slots.getAsJsonObject("main").get("*").getAsString();
                                
                                // Vérifier que c'est dans une section "{{langue|fr}}"
                                if (content.contains("{{langue|fr}}") || content.contains("{{fr}}")) {
                                    // Rejeter les acronymes/abréviations évidents
                                    if (isAbbreviation(word)) {
                                        return false;
                                    }
                                    
                                    // Rejeter les abréviations marquées explicitement
                                    if (content.contains("(sigle)") || content.contains("(abréviation)") || 
                                        content.contains("{{sigle") || content.contains("{{abréviation")) {
                                        return false;
                                    }
                                    
                                    // Accepter les mots avec contenu valide (définition présente)
                                    // Mode souple: on accepte si le mot existe en français
                                    return true;
                                }
                            }
                        }
                    }
                    return false;
                }
            }
        }
        return false;
    }

    /**
     * Validation Wiktionnaire FR spécialisée "métier":
     * on accepte seulement si le contenu contient des indices qu'il s'agit d'une profession/activité.
     * Objectif: accepter "docteur" mais rejeter des noms communs comme "banque".
     */
    private boolean validateViaWiktionaryFrProfession(String word) throws IOException, InterruptedException {
        String encodedWord = URLEncoder.encode(word, StandardCharsets.UTF_8);
        String url = WIKTIONARY_FR_API + "?action=query&titles=" + encodedWord +
                     "&prop=revisions&rvprop=content&format=json&rvslots=main";

        HttpResponse<String> response = sendGetRequest(url);
        if (response.statusCode() != 200) {
            return false;
        }

        JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
        JsonObject pages = json.getAsJsonObject("query").getAsJsonObject("pages");
        for (String pageId : pages.keySet()) {
            if (pageId.equals("-1")) {
                return false;
            }
            JsonObject page = pages.getAsJsonObject(pageId);
            if (!page.has("revisions")) {
                return false;
            }
            JsonArray revisions = page.getAsJsonArray("revisions");
            if (revisions.isEmpty()) {
                return false;
            }
            JsonObject slots = revisions.get(0).getAsJsonObject().getAsJsonObject("slots");
            if (slots == null || !slots.has("main")) {
                return false;
            }
            String content = slots.getAsJsonObject("main").get("*").getAsString().toLowerCase(Locale.ROOT);

            // S'assure qu'il y a une section français
            if (!(content.contains("{{langue|fr}}") || content.contains("{{fr}}"))) {
                return false;
            }

            // Indices forts dans le Wiktionnaire (définitions) qu'il s'agit d'un métier.
            // On garde une liste courte et prudente.
            String[] strongSignals = new String[] {
                "{{s|métier",
                "{{s|metier",
                "{{s|profession",
                "{{s|droit",
                "{{s|justice",
                "profession ",
                "métier ",
                "metier ",
                "médecin",
                "medecin",
                "personne qui",
                "spécialiste",
                "specialiste",
                "travail",
                "activité professionnelle",
                "activite professionnelle",
                "officier public",
                "officier ministériel",
                "auxiliaire de justice",
                "praticien",
                "exerce",
                "emploi",
                "fonction",
                "charge de"
            };

            for (String signal : strongSignals) {
                if (content.contains(signal)) {
                    return true;
                }
            }

            return false;
        }
        return false;
    }

    /**
     * Validation Wiktionnaire FR spécialisée "animal".
     * Objectif: accepter des noms communs évidents (ex: "chat") tout en rejetant des mots hors-catégorie.
     */
    private boolean validateViaWiktionaryFrAnimal(String word) throws IOException, InterruptedException {
        String encodedWord = URLEncoder.encode(word, StandardCharsets.UTF_8);
        String url = WIKTIONARY_FR_API + "?action=query&titles=" + encodedWord +
                     "&prop=revisions&rvprop=content&format=json&rvslots=main";

        HttpResponse<String> response = sendGetRequest(url);
        if (response.statusCode() != 200) {
            return false;
        }

        JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
        JsonObject pages = json.getAsJsonObject("query").getAsJsonObject("pages");
        for (String pageId : pages.keySet()) {
            if (pageId.equals("-1")) {
                return false;
            }
            JsonObject page = pages.getAsJsonObject(pageId);
            if (!page.has("revisions")) {
                return false;
            }
            JsonArray revisions = page.getAsJsonArray("revisions");
            if (revisions.isEmpty()) {
                return false;
            }
            JsonObject slots = revisions.get(0).getAsJsonObject().getAsJsonObject("slots");
            if (slots == null || !slots.has("main")) {
                return false;
            }

            String content = slots.getAsJsonObject("main").get("*").getAsString().toLowerCase(Locale.ROOT);

            // S'assure qu'il y a une section français
            if (!(content.contains("{{langue|fr}}") || content.contains("{{fr}}"))) {
                return false;
            }

            // Éviter les faux positifs botaniques
            String[] negativeSignals = new String[] {
                "{{s|botanique",
                "plante",
                "arbre",
                "fleur",
                "fruit"
            };
            for (String neg : negativeSignals) {
                if (content.contains(neg)) {
                    // On ne rejette pas systématiquement (certains animaux peuvent mentionner "fruit"),
                    // mais on continue pour trouver des signaux zoologiques forts.
                    break;
                }
            }

            // Indices forts "animal" dans Wiktionnaire.
            String[] strongSignals = new String[] {
                "{{s|zoologie",
                "{{s|animaux",
                "mammif",
                "oiseau",
                "poisson",
                "reptile",
                "amphib",
                "insecte",
                "arachn",
                "félin",
                "felin",
                "canid",
                "animal",
                "cétacé",
                "cetace",
                "crustac",
                "mollusque",
                "invertébr",
                "vertebr",
                "carnivore",
                "herbivore",
                "omnivore",
                "prédateur",
                "predateur",
                "proie",
                "espèce animale",
                "faune",
                "bête",
                "bete"
            };

            for (String signal : strongSignals) {
                if (content.contains(signal)) {
                    return true;
                }
            }

            return false;
        }
        return false;
    }
    
    /**
     * Validation via Wiktionary anglais
     */
    private boolean validateViaWiktionaryEn(String word) throws IOException, InterruptedException {
        String encodedWord = URLEncoder.encode(word, StandardCharsets.UTF_8);
        String url = WIKTIONARY_EN_API + "?action=query&titles=" + encodedWord + "&format=json";
        
        HttpResponse<String> response = sendGetRequest(url);
        
        if (response.statusCode() == 200) {
            JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
            JsonObject pages = json.getAsJsonObject("query").getAsJsonObject("pages");
            
            for (String pageId : pages.keySet()) {
                if (!pageId.equals("-1")) {
                    return true;
                }
            }
        }
        return false;
    }
    
    /**
     * Validation via Free Dictionary API (multi-langues)
     */
    private boolean validateViaDictionaryApi(String word, String lang) throws IOException, InterruptedException {
        String baseUrl = lang.equals("fr") ? DICTIONARY_API_FR : DICTIONARY_API_EN;
        String url = baseUrl + URLEncoder.encode(word, StandardCharsets.UTF_8);
        
        HttpResponse<String> response = sendGetRequest(url);
        
        if (response.statusCode() == 200) {
            String body = response.body();
            return body.startsWith("[") && body.contains("\"word\"");
        }
        return false;
    }
    
    /**
     * Validation via Datamuse API (excellent pour les mots anglais et synonymes)
     */
    private boolean validateViaDatamuse(String word) throws IOException, InterruptedException {
        String url = DATAMUSE_API + "?sp=" + URLEncoder.encode(word, StandardCharsets.UTF_8) + "&max=5";
        
        HttpResponse<String> response = sendGetRequest(url);
        
        if (response.statusCode() == 200) {
            JsonArray results = JsonParser.parseString(response.body()).getAsJsonArray();
            for (JsonElement elem : results) {
                String foundWord = elem.getAsJsonObject().get("word").getAsString();
                if (foundWord.equalsIgnoreCase(word)) {
                    return true;
                }
            }
        }
        return false;
    }
    
    // ==================== APIs Encyclopédiques ====================
    
    /**
     * Validation via Wikipedia (excellent pour noms propres)
     */
    private boolean validateViaWikipedia(String word, String lang) throws IOException, InterruptedException {
        String baseUrl = lang.equals("fr") ? WIKIPEDIA_FR_API : WIKIPEDIA_EN_API;
        String url = baseUrl + URLEncoder.encode(word, StandardCharsets.UTF_8);
        
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(timeout))
                .header("Accept", "application/json")
                .header("User-Agent", "BaccalaureatPlus/1.0")
                .GET()
                .build();
        
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        
        if (response.statusCode() == 200) {
            JsonObject result = JsonParser.parseString(response.body()).getAsJsonObject();
            return result.has("title") && result.has("extract") && 
                   !result.get("extract").getAsString().isEmpty();
        }
        return false;
    }
    
    /**
     * Validation via Wikidata (base de connaissances structurée)
     */
    private boolean validateViaWikidata(String word, Category category) throws IOException, InterruptedException {
        String encodedWord = URLEncoder.encode(word, StandardCharsets.UTF_8);
        String url = WIKIDATA_API + "?action=wbsearchentities&search=" + encodedWord + 
                     "&language=fr&format=json&limit=5";
        
        HttpResponse<String> response = sendGetRequest(url);
        
        if (response.statusCode() == 200) {
            JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
            JsonArray results = json.getAsJsonArray("search");
            
            if (results != null && !results.isEmpty()) {
                for (JsonElement elem : results) {
                    JsonObject item = elem.getAsJsonObject();
                    String label = item.has("label") ? item.get("label").getAsString().toLowerCase() : "";
                    if (label.equalsIgnoreCase(word)) {
                        return true;
                    }
                }
                // IMPORTANT: ne pas accepter juste parce qu'il y a des résultats.
                return false;
            }
        }
        return false;
    }

    /**
     * Validation stricte via Wikidata: le mot doit correspondre (label FR) ET être du bon type.
     * Exemple: Métier -> occupation; Couleur -> color; Ville -> city; etc.
     */
    private boolean validateViaWikidataType(String word, String requiredTypeQid) throws IOException, InterruptedException {
        List<WikidataSearchHit> hits = searchWikidata(word, "fr", 10);
        if (hits.isEmpty()) {
            return false;
        }

        String target = normalizeForCompare(word);
        for (WikidataSearchHit hit : hits) {
            if (hit.id == null || hit.label == null) continue;
            String normalizedLabel = normalizeForCompare(hit.label);
            // Accepter si le label contient le mot recherché OU si le mot contient le label
            // Cela permet de valider "nemo" même si le label est "Finding Nemo" ou "Le Monde de Nemo"
            // Et "nicolas" même si le label est "Nicolas"
            boolean matches = normalizedLabel.equals(target) || 
                              normalizedLabel.contains(target) || 
                              normalizedLabel.startsWith(target + " ") ||
                              normalizedLabel.endsWith(" " + target);
            if (!matches) continue;
            if (askWikidataType(hit.id, requiredTypeQid)) {
                return true;
            }
        }
        return false;
    }

    private List<WikidataSearchHit> searchWikidata(String word, String language, int limit) throws IOException, InterruptedException {
        String encodedWord = URLEncoder.encode(word, StandardCharsets.UTF_8);
        String url = WIKIDATA_API + "?action=wbsearchentities&search=" + encodedWord +
                     "&language=" + URLEncoder.encode(language, StandardCharsets.UTF_8) +
                     "&format=json&limit=" + limit;

        HttpResponse<String> response = sendGetRequest(url);
        if (response.statusCode() != 200) {
            return List.of();
        }

        JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
        JsonArray results = json.getAsJsonArray("search");
        if (results == null || results.isEmpty()) {
            return List.of();
        }

        List<WikidataSearchHit> hits = new ArrayList<>();
        for (JsonElement elem : results) {
            JsonObject item = elem.getAsJsonObject();
            String id = item.has("id") ? item.get("id").getAsString() : null;
            String label = item.has("label") ? item.get("label").getAsString() : null;
            hits.add(new WikidataSearchHit(id, label));
        }
        return hits;
    }

    private boolean askWikidataType(String entityQid, String requiredTypeQid) throws IOException, InterruptedException {
        // ASK { wd:Qxxx wdt:P31/wdt:P279* wd:Qyyy . }
        String query = "ASK { wd:" + entityQid + " wdt:P31/wdt:P279* wd:" + requiredTypeQid + " . }";
        String url = WIKIDATA_SPARQL_API + "?query=" + URLEncoder.encode(query, StandardCharsets.UTF_8) + "&format=json";

        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(url))
            .timeout(Duration.ofSeconds(Math.min(timeout, 5)))
            .header("Accept", "application/sparql-results+json")
            .header("User-Agent", "BaccalaureatPlus/1.0 (Educational Game)")
            .GET()
            .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            return false;
        }

        JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
        return json.has("boolean") && json.get("boolean").getAsBoolean();
    }

    private String normalizeForCompare(String value) {
        if (value == null) return "";
        String lower = value.trim().toLowerCase(Locale.ROOT);
        // Normalise accents
        String normalized = Normalizer.normalize(lower, Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "");
        // Keep letters, spaces, apostrophes, hyphens
        normalized = normalized.replaceAll("[^a-z\\s'\\-]", " ");
        normalized = normalized.replaceAll("\\s+", " ").trim();
        return normalized;
    }

    private static class WikidataSearchHit {
        final String id;
        final String label;

        WikidataSearchHit(String id, String label) {
            this.id = id;
            this.label = label;
        }
    }
    
    // ==================== APIs Spécialisées ====================
    
    /**
     * Validation via REST Countries API (pour les pays)
     */
    private boolean validateViaRestCountries(String word) throws IOException, InterruptedException {
        // Rechercher par nom
        String url = REST_COUNTRIES_API + "name/" + URLEncoder.encode(word, StandardCharsets.UTF_8) + "?fullText=false";
        
        HttpResponse<String> response = sendGetRequest(url);
        
        if (response.statusCode() == 200) {
            JsonArray countries = JsonParser.parseString(response.body()).getAsJsonArray();
            for (JsonElement elem : countries) {
                JsonObject country = elem.getAsJsonObject();
                
                // Vérifier nom commun
                if (country.has("name")) {
                    JsonObject name = country.getAsJsonObject("name");
                    String common = name.has("common") ? name.get("common").getAsString() : "";
                    String official = name.has("official") ? name.get("official").getAsString() : "";
                    
                    if (common.toLowerCase().contains(word.toLowerCase()) ||
                        official.toLowerCase().contains(word.toLowerCase())) {
                        return true;
                    }
                    
                    // Vérifier traductions (français notamment)
                    if (name.has("nativeName")) {
                        JsonObject nativeNames = name.getAsJsonObject("nativeName");
                        for (String lang : nativeNames.keySet()) {
                            JsonObject langName = nativeNames.getAsJsonObject(lang);
                            String nativeCommon = langName.has("common") ? langName.get("common").getAsString() : "";
                            if (nativeCommon.toLowerCase().contains(word.toLowerCase())) {
                                return true;
                            }
                        }
                    }
                }
                
                // Vérifier traductions françaises
                if (country.has("translations") && country.getAsJsonObject("translations").has("fra")) {
                    JsonObject fraTrans = country.getAsJsonObject("translations").getAsJsonObject("fra");
                    String fraCommon = fraTrans.has("common") ? fraTrans.get("common").getAsString() : "";
                    if (fraCommon.toLowerCase().contains(word.toLowerCase())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
    
    /**
     * Validation via GeoNames API (pour villes et géographie)
     */
    private boolean validateViaGeoNames(String word, Category category) throws IOException, InterruptedException {
        // Note: GeoNames nécessite un compte gratuit pour l'API
        // Username par défaut: demo (limité)
        String url = GEONAMES_API + "?q=" + URLEncoder.encode(word, StandardCharsets.UTF_8) + 
                     "&maxRows=10&username=demo&style=SHORT";
        
        try {
            HttpResponse<String> response = sendGetRequest(url);
            
            if (response.statusCode() == 200) {
                JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
                
                if (json.has("geonames")) {
                    JsonArray geonames = json.getAsJsonArray("geonames");
                    for (JsonElement elem : geonames) {
                        JsonObject place = elem.getAsJsonObject();
                        String name = place.has("name") ? place.get("name").getAsString() : "";
                        String toponymName = place.has("toponymName") ? place.get("toponymName").getAsString() : "";
                        
                        if (name.equalsIgnoreCase(word) || toponymName.equalsIgnoreCase(word)) {
                            return true;
                        }
                    }
                }
            }
        } catch (Exception e) {
            logger.debug("GeoNames API error: {}", e.getMessage());
        }
        return false;
    }
    
    // ==================== Utilitaires ====================
    
    /**
     * Envoyer une requête GET
     */
    private HttpResponse<String> sendGetRequest(String url) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(timeout))
                .header("Accept", "application/json")
                .header("User-Agent", "BaccalaureatPlus/1.0 (Educational Game)")
                .GET()
                .build();
        
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }
    
    /**
     * Validation rapide en parallèle (pour améliorer les performances)
     */
    public CompletableFuture<ValidationResult> validateWordAsync(String word, Category category) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return validateWord(word, category);
            } catch (java.util.concurrent.ExecutionException | InterruptedException e) {
                logger.error("Erreur lors de la validation asynchrone: {}", word, e);
                return new ValidationResult(false, "Erreur de validation", ValidationSource.LOCAL, null);
            }
        });
    }
    
    /**
     * Vider le cache
     */
    public void clearCache() {
        validationCache.clear();
        logger.info("Cache de validation vidé");
    }
    
    /**
     * Obtenir les statistiques du cache
     */
    public int getCacheSize() {
        return validationCache.size();
    }
    
    public String getPrimaryLanguage() { return primaryLanguage; }
    public int getTimeout() { return timeout; }
    public boolean isFallbackEnabled() { return fallbackEnabled; }
    public List<String> getFallbackOrder() { return fallbackOrder; }
    
    /**
     * Mettre à jour la configuration
     */
    public void updateConfiguration(String language, int timeout, boolean fallback, List<String> fallbackOrder) {
        this.primaryLanguage = language;
        this.timeout = timeout;
        this.fallbackEnabled = fallback;
        this.fallbackOrder = fallbackOrder;
        logger.info("Configuration API mise à jour - Langue: {}", language);
    }
    
    // ==================== Classes internes ====================
    
    /**
     * Résultat d'une validation API
     */
    private static class ValidationApiResult {
        private final boolean valid;
        private final String message;
        private final String apiSource;
        
        public ValidationApiResult(boolean valid, String message, String apiSource) {
            this.valid = valid;
            this.message = message;
            this.apiSource = apiSource;
        }
        
        public boolean isValid() { return valid; }
        public String getMessage() { return message; }
        public String getApiSource() { return apiSource; }
    }
    
    /**
     * Résultat de validation complet
     */
    public static class ValidationResult {
        private final boolean valid;
        private final String message;
        private final ValidationSource source;
        private final String apiSource;
        
        public ValidationResult(boolean valid, String message, ValidationSource source, String apiSource) {
            this.valid = valid;
            this.message = message;
            this.source = source;
            this.apiSource = apiSource;
        }
        
        public boolean isValid() { return valid; }
        public String getMessage() { return message; }
        public ValidationSource getSource() { return source; }
        public String getApiSource() { return apiSource; }
    }
    
    /**
     * Source de validation
     */
    public enum ValidationSource {
        LOCAL,      // Refusé localement (mot vide, etc.)
        CACHE,      // Trouvé en cache mémoire
        DATABASE,   // Trouvé en base de données
        API         // Validé via API externe
    }
}
