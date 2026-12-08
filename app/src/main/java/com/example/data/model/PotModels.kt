package com.example.data.model

import androidx.annotation.DrawableRes
import com.example.R

/**
 * Extensible pot geometry family. Currently supports ROUND_TERRACOTTA using the user's
 * top-down asset family, while keeping a clean registration surface for SQUARE_PLANTER and future shapes.
 */
enum class PotShape(
    val displayName: String,
    val shortLabel: String,
    val isCurrentlyAvailable: Boolean
) {
    ROUND_TERRACOTTA("Round Terracotta", "Round", true),
    SQUARE_PLANTER("Square Ceramic (Future)", "Square (Soon)", false),
    HEX_PLANTER("Hexagonal Stone (Future)", "Hex (Soon)", false)
}

enum class PotLifecycleStage(val label: String) {
    EMPTY("Empty Pot"),
    SOIL_ONLY("Soil Only"),
    PLANTED("Planted")
}

enum class PotVisualState(val label: String) {
    EMPTY("Empty Container"),
    SOIL_ONLY("Soil Ready"),
    PLANTED_NORMAL("Healthy • On Track"),
    PLANTED_YELLOW_WARNING("Warning • Due in ≤ 2 Days"),
    PLANTED_RED_DUE("Action Needed • Treatment Due")
}

object PotAssetProvider {
    @DrawableRes
    fun drawableFor(shape: PotShape, state: PotVisualState): Int {
        return when (shape) {
            PotShape.ROUND_TERRACOTTA,
            PotShape.SQUARE_PLANTER,
            PotShape.HEX_PLANTER -> when (state) {
                PotVisualState.EMPTY -> R.drawable.pot_round_empty
                PotVisualState.SOIL_ONLY -> R.drawable.pot_round_soil
                PotVisualState.PLANTED_NORMAL -> R.drawable.pot_round_planted_normal
                PotVisualState.PLANTED_YELLOW_WARNING -> R.drawable.pot_round_planted_yellow
                PotVisualState.PLANTED_RED_DUE -> R.drawable.pot_round_planted_red
            }
        }
    }
}

enum class LightLevelRequirement(
    val label: String,
    val minRecommendedLux: Int,
    val maxRecommendedLux: Int
) {
    FULL_SUN("Full Sun (6+ hrs direct)", 18_000, 90_000),
    BRIGHT_INDIRECT("Bright Indirect Sun", 6_500, 22_000),
    PARTIAL_SHADE("Partial Shade / Morning Sun", 2_500, 10_000),
    LOW_LIGHT("Low Light Tolerant", 800, 4_500)
}

enum class TreatmentCategory(val label: String) {
    FOLIAR_SPRAY("Foliar Spray"),
    DIRECT_FERTILIZER("Direct Fertilizer"),
    HUMIC_ACID("Humic Acid"),
    NUTRITIONAL_SPRAY("Nutritional Spray"),
    PEST_SHIELD("Pest Control")
}

enum class QatarSoilType(
    val displayName: String,
    val shortLabel: String,
    val retentionMultiplier: Double,
    val qatarNote: String
) {
    LOAM_SAND_FERTILIZER_MIX(
        displayName = "Loam, Sand & Fertilizer Mix",
        shortLabel = "Loam + Sand + Fertilizer",
        retentionMultiplier = 1.05,
        qatarNote = "Rich local Qatar loam blended with sand & fertilizer; holds steady moisture—flush salts monthly."
    ),
    POTTING_SOIL_PERLITE_MIX(
        displayName = "Potting Soil & Perlite Mix",
        shortLabel = "Potting Soil + Perlite",
        retentionMultiplier = 1.0,
        qatarNote = "Balanced aerated potting blend for indoor & shaded patio containers."
    ),
    POTTING_SOIL_SAND_PERLITE_MIX(
        displayName = "Potting Soil, Sand & Perlite Mix",
        shortLabel = "Potting + Sand + Perlite",
        retentionMultiplier = 0.80,
        qatarNote = "Extra fast-draining mix for Qatar sun, citrus, herbs, and desert-hardy plants."
    ),
    OTHER(
        displayName = "Other",
        shortLabel = "Other",
        retentionMultiplier = 0.95,
        qatarNote = "Custom substrate blend; monitor topsoil 2–3 cm deep between Qatar waterings."
    );

    companion object {
        fun fromNameOrNull(raw: String?): QatarSoilType? = when (raw) {
            null -> null
            "QATAR_GARDEN_LOAM" -> LOAM_SAND_FERTILIZER_MIX
            "COCO_PERLITE_POTTING" -> POTTING_SOIL_PERLITE_MIX
            "DESERT_SANDY_MIX", "CITRUS_ACIDIC_MIX" -> POTTING_SOIL_SAND_PERLITE_MIX
            else -> runCatching { valueOf(raw) }.getOrNull()
        }

        fun recommendedFor(speciesId: String?, isOutdoor: Boolean): QatarSoilType {
            return when (speciesId) {
                "aloe_vera", "jojoba", "bougainvillea", "snake_plant", "string_of_pearls",
                "kumquat", "lime", "meyer_lemon" -> POTTING_SOIL_SAND_PERLITE_MIX
                "tomato", "cucumber", "cabbage", "green_chilli", "okra", "watermelon",
                "pomegranate", "kashmiri_jasmine", "hibiscus", "garden_rose" -> {
                    if (isOutdoor) LOAM_SAND_FERTILIZER_MIX else POTTING_SOIL_PERLITE_MIX
                }
                else -> POTTING_SOIL_PERLITE_MIX
            }
        }
    }
}

data class PlantSpeciesGuide(
    val id: String,
    val commonName: String,
    val scientificName: String,
    val category: String,
    val lightRequirement: LightLevelRequirement,
    val propagationMonths: List<Int>, // 1..12
    val propagationWindowSummary: String,
    val propagationMethod: String,
    val propagationSteps: List<String>,
    val pruningTiming: String,
    val pruningRules: List<String>,
    val harvestOrReadinessCues: List<String>,
    val proTips: List<String>,
    val soilMixNote: String,
    val wateringCadenceDays: Int
)

object PlantCatalog {
    val categories: List<String> = listOf(
        "All",
        "Vegetables",
        "Fruits & Citrus",
        "Flowers",
        "Herbs & Desert",
        "Indoor & Foliage"
    )

    val species: List<PlantSpeciesGuide> = listOf(
        // === QATAR & HOME VEGETABLES ===
        PlantSpeciesGuide(
            id = "tomato",
            commonName = "Tomatoes",
            scientificName = "Solanum lycopersicum",
            category = "Vegetables",
            lightRequirement = LightLevelRequirement.FULL_SUN,
            propagationMonths = listOf(9, 10, 11, 12, 1, 2),
            propagationWindowSummary = "Qatar Cool Season (Sep–Feb)",
            propagationMethod = "Seed sowing in seedling trays or rooted side-sucker cuttings",
            propagationSteps = listOf(
                "Sow seeds 5 mm deep in moist coco-perlite mix; transplant seedlings after 2 pairs of true leaves.",
                "Bury stem up to the lowest leaves when potting so extra adventitious roots form.",
                "In Qatar peak heat (May–Aug), move under 40% shade net or grow indoors with bright sun."
            ),
            pruningTiming = "Weekly sucker removal during active fruiting",
            pruningRules = listOf(
                "Pinch out diagonal suckers between main stem and side branches for bigger fruit.",
                "Remove bottom leaves touching soil to stop fungal splash.",
                "Top the main leader 4 weeks before summer heat arrives to ripen remaining fruit."
            ),
            harvestOrReadinessCues = listOf(
                "Skin turns glossy deep crimson or golden-orange with slight give to gentle thumb pressure.",
                "Fruit separates easily at the calyx knuckle with a light upward twist."
            ),
            proTips = listOf(
                "Consistent deep watering + calcium-magnesium spray prevents blossom-end rot in Qatar heat.",
                "Tap flower clusters gently at noon to boost pollination in sheltered balconies."
            ),
            soilMixNote = "Rich vegetable compost + coco peat + 20% perlite + slow-release calcium",
            wateringCadenceDays = 2
        ),
        PlantSpeciesGuide(
            id = "cucumber",
            commonName = "Cucumber",
            scientificName = "Cucumis sativus",
            category = "Vegetables",
            lightRequirement = LightLevelRequirement.FULL_SUN,
            propagationMonths = listOf(9, 10, 11, 2, 3),
            propagationWindowSummary = "Autumn & Early Spring (Sep–Nov, Feb–Mar)",
            propagationMethod = "Direct seeding in deep pot (cucumbers dislike root disturbance)",
            propagationSteps = listOf(
                "Sow 2 seeds 1.5 cm deep directly into the final 30+ cm deep terracotta pot.",
                "Keep soil warm and evenly damp; germination occurs in 4–6 days.",
                "Insert a vertical trellis or bamboo stake before tendrils begin climbing."
            ),
            pruningTiming = "Every 7–10 days once vine reaches 60 cm",
            pruningRules = listOf(
                "Remove flowers and side shoots on the lowest 30 cm so early energy builds strong roots.",
                "Trim old yellowing basal leaves for airy desert airflow."
            ),
            harvestOrReadinessCues = listOf(
                "Pick crisp, bright green cucumbers at 12–16 cm before skins turn dull or seedy.",
                "Harvesting every 2 days triggers continuous new female blooms."
            ),
            proTips = listOf(
                "Never let soil dry out completely or fruit turns bitter.",
                "Morning watering prevents powdery mildew; protect from harsh afternoon west sun in May."
            ),
            soilMixNote = "Moisture-retentive composted loam + vermicompost + 15% perlite",
            wateringCadenceDays = 2
        ),
        PlantSpeciesGuide(
            id = "cabbage",
            commonName = "Cabbage",
            scientificName = "Brassica oleracea var. capitata",
            category = "Vegetables",
            lightRequirement = LightLevelRequirement.FULL_SUN,
            propagationMonths = listOf(10, 11, 12, 1),
            propagationWindowSummary = "Qatar Winter Crop (Oct–Jan)",
            propagationMethod = "Nursery seed starting & transplanting at 4-leaf stage",
            propagationSteps = listOf(
                "Sow seeds in shaded trays in October once Qatar daytime highs dip below 33°C.",
                "Transplant sturdy seedlings into wide, nutrient-rich pots spaced 35 cm apart."
            ),
            pruningTiming = "Remove only yellowed outer wrapper leaves",
            pruningRules = listOf(
                "Keep all healthy broad outer wrapper leaves—they power head formation.",
                "Clear any slug-chewed or yellowing base leaves promptly."
            ),
            harvestOrReadinessCues = listOf(
                "Central head feels rock-solid and dense when squeezed gently with both palms.",
                "Harvest immediately when tight to prevent splitting after heavy watering."
            ),
            proTips = listOf(
                "Heavy nitrogen + humic acid feeder during leafy frame stage.",
                "Use neem oil foliar spray in the evening if cabbage looper caterpillars appear."
            ),
            soilMixNote = "Heavy fertile garden loam + aged compost + balanced organic NPK",
            wateringCadenceDays = 3
        ),
        PlantSpeciesGuide(
            id = "green_chilli",
            commonName = "Green Chilli",
            scientificName = "Capsicum annuum",
            category = "Vegetables",
            lightRequirement = LightLevelRequirement.FULL_SUN,
            propagationMonths = listOf(9, 10, 11, 2, 3, 4),
            propagationWindowSummary = "Autumn & Spring (Sep–Nov, Feb–Apr)",
            propagationMethod = "Seed sowing in warm soil (germinates in 8–14 days)",
            propagationSteps = listOf(
                "Soak seeds 6 hours in warm water before sowing 5 mm deep in sterile seed mix.",
                "Transplant into sunny terracotta pots once seedlings are 12 cm tall."
            ),
            pruningTiming = "Pinch top tip at 20 cm height for bushy canopy",
            pruningRules = listOf(
                "Pinch off the very first 2–3 flower buds on young plants to double final pepper yield.",
                "Lightly trim leggy branches after winter harvest to trigger a spring flush."
            ),
            harvestOrReadinessCues = listOf(
                "Pods are glossy emerald green, firm, and snap cleanly off the stem.",
                "Regular green picking encourages continuous flowering."
            ),
            proTips = listOf(
                "Thrives in Qatar sun; provide light afternoon shade net during July–August.",
                "Slightly drier soil between waterings concentrates spicy capsaicin heat."
            ),
            soilMixNote = "Loamy potting soil + perlite + potassium-rich compost",
            wateringCadenceDays = 3
        ),
        PlantSpeciesGuide(
            id = "okra",
            commonName = "Okra (Bamia)",
            scientificName = "Abelmoschus esculentus",
            category = "Vegetables",
            lightRequirement = LightLevelRequirement.FULL_SUN,
            propagationMonths = listOf(2, 3, 4, 8, 9),
            propagationWindowSummary = "Qatar Warm Seasons (Feb–Apr, Aug–Sep)",
            propagationMethod = "Pre-soaked seeds sown directly in deep sunny pots",
            propagationSteps = listOf(
                "Soak hard seeds overnight in room-temperature water to speed germination.",
                "Plant 2 cm deep in warm soil; thin to the strongest upright stalk."
            ),
            pruningTiming = "Lightly trim lower leaves below fruiting nodes",
            pruningRules = listOf(
                "Snip spent lower leaves below harvested pods to channel energy upward.",
                "Top tall plants at 1.2 m if growing in balcony containers."
            ),
            harvestOrReadinessCues = listOf(
                "Harvest tender pods at 6–9 cm (4–5 days after flowering) before fibers turn woody.",
                "Tip of pod should snap crisply without bending."
            ),
            proTips = listOf(
                "One of the best heat-loving vegetables for Umm Ebairiya & Qatar patios.",
                "Loves full desert sun and deep morning watering."
            ),
            soilMixNote = "Deep sandy loam + composted manure + pumice",
            wateringCadenceDays = 2
        ),

        // === FRUITS & CITRUS ===
        PlantSpeciesGuide(
            id = "kumquat",
            commonName = "Kumquat",
            scientificName = "Citrus japonica",
            category = "Fruits & Citrus",
            lightRequirement = LightLevelRequirement.FULL_SUN,
            propagationMonths = listOf(3, 4, 5, 9),
            propagationWindowSummary = "Spring & Early Autumn (Mar–May, Sep)",
            propagationMethod = "Air-layering or grafted nursery stock onto sour orange rootstock",
            propagationSteps = listOf(
                "Select a healthy pencil-thick semi-hardwood branch for air-layering with damp sphagnum.",
                "Keep wrapped in foil against intense desert sun; pot after 8–10 weeks of white roots."
            ),
            pruningTiming = "Late winter just before spring bloom",
            pruningRules = listOf(
                "Keep a compact rounded crown; remove dead inward twigs and rootstock suckers.",
                "Lightly pinch wild vertical shoots after summer."
            ),
            harvestOrReadinessCues = listOf(
                "Fruit turns bright tangerine-orange with sweet aromatic edible skin.",
                "Roll fruit gently between fingers to release peel oils before eating whole."
            ),
            proTips = listOf(
                "One of the most resilient container citrus trees for Qatar patios.",
                "Apply chelated iron + humic acid monthly to prevent yellow leaf chlorosis in alkaline water."
            ),
            soilMixNote = "Slightly acidic citrus mix + lava rock + coco coir",
            wateringCadenceDays = 4
        ),
        PlantSpeciesGuide(
            id = "lime",
            commonName = "Gulf / Key Lime",
            scientificName = "Citrus aurantiifolia",
            category = "Fruits & Citrus",
            lightRequirement = LightLevelRequirement.FULL_SUN,
            propagationMonths = listOf(3, 4, 5, 9, 10),
            propagationWindowSummary = "Spring & Autumn (Mar–May, Sep–Oct)",
            propagationMethod = "Air-layering or semi-hardwood cuttings under mist",
            propagationSteps = listOf(
                "Take 15 cm semi-ripe cuttings with 3–4 leaves; dip in rooting hormone.",
                "Root in warm coarse perlite under bright filtered light for 6–8 weeks."
            ),
            pruningTiming = "Early spring after main winter/spring harvest",
            pruningRules = listOf(
                "Open center branches to allow breeze and reduce citrus leafminer damage.",
                "Trim thorny crossing twigs cleanly at the collar."
            ),
            harvestOrReadinessCues = listOf(
                "Limes feel heavy, smooth-skinned, and shift from dark green to bright chartreuse-yellow.",
                "Slight gentle yield under finger pressure indicates peak juice content."
            ),
            proTips = listOf(
                "Spray seaweed + micronutrient foliar feed in early morning when new tender flushes emerge.",
                "Mulch terracotta pot surface with bark chips to keep roots cool in Qatar summer."
            ),
            soilMixNote = "Well-draining acidic citrus blend + coarse sand + compost",
            wateringCadenceDays = 4
        ),
        PlantSpeciesGuide(
            id = "watermelon",
            commonName = "Watermelon",
            scientificName = "Citrullus lanatus",
            category = "Fruits & Citrus",
            lightRequirement = LightLevelRequirement.FULL_SUN,
            propagationMonths = listOf(2, 3, 4, 9),
            propagationWindowSummary = "Qatar Spring & Early Autumn (Feb–Apr, Sep)",
            propagationMethod = "Direct seeding in large 40+ cm container (mini/bush cultivars)",
            propagationSteps = listOf(
                "Sow 2–3 seeds 2.5 cm deep in warm composted sandy loam.",
                "Thin to 1 vigorous vine and provide a sturdy sling if trailing vertically."
            ),
            pruningTiming = "Pinch main vine after 4–5 fruit set",
            pruningRules = listOf(
                "Limit container vines to 2–3 developing melons so fruits reach full sweetness.",
                "Pinch sterile side runners once fruits reach tennis-ball size."
            ),
            harvestOrReadinessCues = listOf(
                "Curly tendril closest to the fruit stem dries completely brown.",
                "Underside resting spot shifts from pale white to creamy butter-yellow, with a hollow thump."
            ),
            proTips = listOf(
                "Loves full Qatar sun; boost potassium fertilizer once flowering begins for high sugar.",
                "Reduce watering slightly in the final 7 days before harvest to intensify sweetness."
            ),
            soilMixNote = "Sandy desert loam + aged compost + high-potassium organic boost",
            wateringCadenceDays = 2
        ),
        PlantSpeciesGuide(
            id = "pomegranate",
            commonName = "Pomegranate",
            scientificName = "Punica granatum",
            category = "Fruits & Citrus",
            lightRequirement = LightLevelRequirement.FULL_SUN,
            propagationMonths = listOf(1, 2, 3, 11, 12),
            propagationWindowSummary = "Dormant Winter Hardwood (Nov–Mar)",
            propagationMethod = "Hardwood dormant cuttings (roots easily without mist)",
            propagationSteps = listOf(
                "Cut 20 cm pencil-thick dormant stems in late winter.",
                "Insert two-thirds into sandy perlite mix and keep evenly moist until spring buds sprout."
            ),
            pruningTiming = "Late winter dormancy (Jan–Feb)",
            pruningRules = listOf(
                "Train as a clean single trunk or multi-stem vase of 3–5 strong branches.",
                "Remove basal root suckers regularly so fruiting spurs stay vigorous."
            ),
            harvestOrReadinessCues = listOf(
                "Rind turns deep ruby-red or warm blush-amber and develops 5–6 flattened angular sides.",
                "Tapping the rind produces a crisp metallic ring."
            ),
            proTips = listOf(
                "Thrives naturally in Qatar's heat, sun, and calcareous soils.",
                "Keep watering consistent during fruit swell to prevent skin splitting."
            ),
            soilMixNote = "Gritty mineral loam + desert sand + composted manure",
            wateringCadenceDays = 5
        ),
        PlantSpeciesGuide(
            id = "meyer_lemon",
            commonName = "Dwarf Meyer Lemon",
            scientificName = "Citrus × meyeri",
            category = "Fruits & Citrus",
            lightRequirement = LightLevelRequirement.FULL_SUN,
            propagationMonths = listOf(5, 6, 7, 8),
            propagationWindowSummary = "Late Spring – Late Summer (May–Aug)",
            propagationMethod = "Semi-hardwood cuttings with bottom heat or air-layering",
            propagationSteps = listOf(
                "Select green-to-brown semi-ripe wood from current season growth.",
                "Use rooting hormone and bottom heat (24°C) in coarse perlite.",
                "Keep misted under bright filtered sun for 6–8 weeks."
            ),
            pruningTiming = "Late winter / early spring after main fruit harvest",
            pruningRules = listOf(
                "Remove vertical water sprouts and suckers below the graft union.",
                "Thin dense interior branches to let direct sunlight reach central fruit.",
                "Limit structural pruning to ≤ 20% canopy per year."
            ),
            harvestOrReadinessCues = listOf(
                "Rind shifts from pale yellow to warm egg-yolk gold with slight orange blush.",
                "Fruit yields gently to light thumb squeeze and feels heavy for its size.",
                "Floral oil glands on peel release sweet citrus aroma when brushed."
            ),
            proTips = listOf(
                "Citrus thrives on humic acid + chelated iron + magnesium foliar nutrition.",
                "Postpone outdoor foliar sprays before heavy rain so micronutrients aren't washed off.",
                "Maintain slightly acidic soil pH (6.0–6.5) for dark glossy foliage."
            ),
            soilMixNote = "Acidic citrus mix with lava rock & coarse sand",
            wateringCadenceDays = 5
        ),

        // === FLOWERS & QATAR PATIO BLOOMERS ===
        PlantSpeciesGuide(
            id = "kashmiri_jasmine",
            commonName = "Kashmiri Jasmine",
            scientificName = "Jasminum grandiflorum",
            category = "Flowers",
            lightRequirement = LightLevelRequirement.FULL_SUN,
            propagationMonths = listOf(2, 3, 4, 9, 10),
            propagationWindowSummary = "Spring & Autumn (Feb–Apr, Sep–Oct)",
            propagationMethod = "Semi-hardwood stem cuttings or simple ground layering",
            propagationSteps = listOf(
                "Select 15 cm healthy stems with 3–4 nodes; strip lower leaves and dip in rooting powder.",
                "Root in moist coco-perlite under bright shade for 3–4 weeks."
            ),
            pruningTiming = "Late winter & lightly after major bloom waves",
            pruningRules = listOf(
                "Cut back leggy canes by one-third in February to trigger dense flower-bearing shoots.",
                "Deadhead spent flower clusters to extend fragrant summer blooming."
            ),
            harvestOrReadinessCues = listOf(
                "Plump pink-tipped white buds open at dusk releasing intense sweet fragrance.",
                "Harvest buds just before full evening unfurling for garlands or indoor bowls."
            ),
            proTips = listOf(
                "Loves Qatar sun in winter/spring; light afternoon shade helps buds last longer in July.",
                "Monthly phosphorus + humic acid drench keeps blooms abundant and leaves deep green."
            ),
            soilMixNote = "Fertile loamy mix + coco coir + aged compost + iron chelate",
            wateringCadenceDays = 3
        ),
        PlantSpeciesGuide(
            id = "bougainvillea",
            commonName = "Bougainvillea",
            scientificName = "Bougainvillea glabra",
            category = "Flowers",
            lightRequirement = LightLevelRequirement.FULL_SUN,
            propagationMonths = listOf(3, 4, 5, 9, 10),
            propagationWindowSummary = "Warm Spring & Autumn (Mar–May, Sep–Oct)",
            propagationMethod = "Semi-hardwood woody cuttings in coarse sand & perlite",
            propagationSteps = listOf(
                "Cut 15 cm woody stems with 4 nodes; gently score the bottom 1 cm bark.",
                "Root in fast-draining sand-perlite mix without waterlogging."
            ),
            pruningTiming = "After each colorful bract flush fades",
            pruningRules = listOf(
                "Pinch soft growing tips to keep a dense, colorful patio dome.",
                "Wear thick gloves for thorns; prune old canes cleanly after winter."
            ),
            harvestOrReadinessCues = listOf(
                "Paper-thin magenta, orange, or white bracts glow vibrantly around tiny white true flowers.",
                "Heavy blooming peaks when pot is slightly root-bound in fierce sun."
            ),
            proTips = listOf(
                "Queen of Qatar outdoor sun—thrives even in 45°C heat once established.",
                "Avoid excess nitrogen (causes only green leaves); use bloom-booster potassium & dry cycles."
            ),
            soilMixNote = "Gritty sandy cactus/loam blend (sharp drainage essential)",
            wateringCadenceDays = 5
        ),
        PlantSpeciesGuide(
            id = "hibiscus",
            commonName = "Tropical Hibiscus",
            scientificName = "Hibiscus rosa-sinensis",
            category = "Flowers",
            lightRequirement = LightLevelRequirement.FULL_SUN,
            propagationMonths = listOf(3, 4, 5, 9, 10),
            propagationWindowSummary = "Spring & Autumn (Mar–May, Sep–Oct)",
            propagationMethod = "Green-wood tip cuttings in moist perlite under bright shade",
            propagationSteps = listOf(
                "Snip 12 cm softwood stem tips and trim large leaves in half to reduce moisture loss.",
                "Keep humid and warm (24–28°C) until roots anchor in 4–5 weeks."
            ),
            pruningTiming = "Early spring before heavy summer flush",
            pruningRules = listOf(
                "Cut branches back by 25–30% in February above outward-facing buds.",
                "Remove dead flowers daily to keep the shrub tidy and pest-free."
            ),
            harvestOrReadinessCues = listOf(
                "Large trumpet blooms unfurl at dawn with rich velvet petals.",
                "Glossy dark-green foliage indicates ideal iron and potassium nutrition."
            ),
            proTips = listOf(
                "Best in morning/east Qatar sun with filtered afternoon shelter in peak summer.",
                "Use high-potassium, low-phosphorus feed and neem foliar spray against whiteflies."
            ),
            soilMixNote = "Rich acidic loam + coco peat + 20% perlite",
            wateringCadenceDays = 3
        ),
        PlantSpeciesGuide(
            id = "garden_rose",
            commonName = "Patio Miniature Rose",
            scientificName = "Rosa chinensis 'Minima'",
            category = "Flowers",
            lightRequirement = LightLevelRequirement.FULL_SUN,
            propagationMonths = listOf(6, 7, 8, 9),
            propagationWindowSummary = "Summer Softwood (Jun–Sep)",
            propagationMethod = "Semi-ripe stem cuttings under humidity dome",
            propagationSteps = listOf(
                "Cut 12 cm stem just below a 5-leaflet node after bloom fades.",
                "Dip in rooting gel and insert in damp sand-perlite mix.",
                "Rooting completes in 4–5 weeks in bright shade."
            ),
            pruningTiming = "Late winter hard prune + summer deadheading",
            pruningRules = listOf(
                "Cut 45° outward above an outward-facing 5-leaflet bud.",
                "Deadhead spent blooms promptly to trigger continuous summer flushes."
            ),
            harvestOrReadinessCues = listOf(
                "Cut blooms for vases when outer petals just start unfurling from tight bud.",
                "Stems feel firm and thorn-green with zero powdery mildew."
            ),
            proTips = listOf(
                "Needs ≥ 6 hours direct outdoor sun and strong airflow.",
                "Delay neem/foliar sprays if rain or >35°C heatwave is forecast."
            ),
            soilMixNote = "Rich rose loam + compost + mycorrhizal boost",
            wateringCadenceDays = 3
        ),

        // === HERBS & DESERT NATIVES ===
        PlantSpeciesGuide(
            id = "mint",
            commonName = "Mint (Nana)",
            scientificName = "Mentha spicata",
            category = "Herbs & Desert",
            lightRequirement = LightLevelRequirement.PARTIAL_SHADE,
            propagationMonths = listOf(1, 2, 3, 4, 9, 10, 11, 12),
            propagationWindowSummary = "Year-Round Indoors / Cool Qatar Months (Sep–Apr)",
            propagationMethod = "Stem cuttings in water (roots in 5–7 days) or stolon division",
            propagationSteps = listOf(
                "Cut 10 cm fresh mint sprigs just below a node and strip lower leaves.",
                "Root in a glass of water by a bright window; pot once white roots reach 3 cm."
            ),
            pruningTiming = "Weekly harvesting keeps stems lush and bushy",
            pruningRules = listOf(
                "Cut stems down by half just above a node before flower spikes open.",
                "Keep mint in its own dedicated pot—invasive stolons crowd neighboring herbs."
            ),
            harvestOrReadinessCues = listOf(
                "Aromatic crinkled leaves feel cool, crisp, and vibrant green.",
                "Harvest early morning before midday sun evaporates essential oils."
            ),
            proTips = listOf(
                "Loves bright morning Qatar sun and afternoon shade to avoid scorching.",
                "Never let pot dry to dusty bone-dry; consistent moisture gives tender tea leaves."
            ),
            soilMixNote = "Moisture-holding compost + coco coir + 15% perlite",
            wateringCadenceDays = 2
        ),
        PlantSpeciesGuide(
            id = "aloe_vera",
            commonName = "Aloe Vera",
            scientificName = "Aloe barbadensis miller",
            category = "Herbs & Desert",
            lightRequirement = LightLevelRequirement.BRIGHT_INDIRECT,
            propagationMonths = listOf(3, 4, 5, 9, 10),
            propagationWindowSummary = "Spring & Autumn Pup Separation (Mar–May, Sep–Oct)",
            propagationMethod = "Basal offset pup division (allow cut root to callus 2 days)",
            propagationSteps = listOf(
                "Gently separate 10+ cm basal pups with intact roots from the mother rosette.",
                "Let pups air-dry in shade for 48 hours before potting into dry sandy cactus mix."
            ),
            pruningTiming = "Harvest mature outer leaves at base as needed",
            pruningRules = listOf(
                "Always cut the outermost, thickest lower leaves close to the stem.",
                "Leave the central upright rosette untouched for steady growth."
            ),
            harvestOrReadinessCues = listOf(
                "Outer blades are plump, gel-filled, and show tiny pale teeth along smooth margins.",
                "Reddish-brown leaf tint signals too much harsh direct Qatar midday sun—shift to bright shade."
            ),
            proTips = listOf(
                "Terracotta pots are ideal for Aloe Vera—breathable clay prevents root rot.",
                "Water deeply only after soil is 100% dry down to 6 cm."
            ),
            soilMixNote = "50% mineral grit/sand + 50% succulent potting mix",
            wateringCadenceDays = 14
        ),
        PlantSpeciesGuide(
            id = "jojoba",
            commonName = "Jojoba",
            scientificName = "Simmondsia chinensis",
            category = "Herbs & Desert",
            lightRequirement = LightLevelRequirement.FULL_SUN,
            propagationMonths = listOf(3, 4, 5, 10, 11),
            propagationWindowSummary = "Spring & Autumn (Mar–May, Oct–Nov)",
            propagationMethod = "Direct seed sowing or semi-hardwood cuttings with rooting hormone",
            propagationSteps = listOf(
                "Soak large acorn-like jojoba seeds 24 hours and sow 2.5 cm deep in tall deep pots.",
                "Jojoba forms a deep taproot rapidly—avoid shallow containers."
            ),
            pruningTiming = "Late winter light shaping",
            pruningRules = listOf(
                "Pinch young tips lightly to create a dense grey-green ornamental desert hedge.",
                "Only remove dead wood or stray crossing shoots."
            ),
            harvestOrReadinessCues = listOf(
                "Leathery oval grey-green leaves sit vertically to reflect intense desert sunlight.",
                "Mature female shrubs set olive-shaped seed capsules rich in liquid wax esters."
            ),
            proTips = listOf(
                "Built for Qatar's arid desert climate, extreme heat, and brackish water tolerance.",
                "Once established, overwatering is its only enemy—keep soil fast-draining and lean."
            ),
            soilMixNote = "Deep sandy desert grit + 25% volcanic pumice (zero standing water)",
            wateringCadenceDays = 10
        ),
        PlantSpeciesGuide(
            id = "basil",
            commonName = "Sweet Basil",
            scientificName = "Ocimum basilicum",
            category = "Herbs & Desert",
            lightRequirement = LightLevelRequirement.FULL_SUN,
            propagationMonths = listOf(3, 4, 5, 6, 7, 8, 9),
            propagationWindowSummary = "Spring – Early Autumn (Mar–Sep)",
            propagationMethod = "Soft-stem tip cuttings in water (roots in 7–10 days)",
            propagationSteps = listOf(
                "Snip a 10 cm non-flowering stem just below a leaf node.",
                "Strip the lower two sets of leaves cleanly.",
                "Place in bright warm water; transplant to potting soil once roots are 4 cm."
            ),
            pruningTiming = "Continuous weekly pinching once 15 cm tall",
            pruningRules = listOf(
                "Always cut 5 mm above a pair of lateral leaf buds to double bushiness.",
                "Pinch off flower spikes immediately or leaves turn bitter.",
                "Never harvest more than one-third of the plant at once."
            ),
            harvestOrReadinessCues = listOf(
                "Leaves are plump, cupped, fragrant, and vibrant matte green.",
                "Best essential oil concentration occurs mid-morning after dew dries.",
                "Stems snap crisply rather than bending limply."
            ),
            proTips = listOf(
                "Needs ≥ 6 hours of direct sun; indoors pair with south window.",
                "Avoid foliar sprays during midday heatwave to prevent leaf burn.",
                "Use balanced organic nitrogen fertilizer lightly every 14 days."
            ),
            soilMixNote = "Rich composted herb mix + 20% perlite",
            wateringCadenceDays = 3
        ),

        // === INDOOR & ARCHITECTURAL FOLIAGE ===
        PlantSpeciesGuide(
            id = "monstera",
            commonName = "Monstera Deliciosa",
            scientificName = "Monstera deliciosa",
            category = "Indoor & Foliage",
            lightRequirement = LightLevelRequirement.BRIGHT_INDIRECT,
            propagationMonths = listOf(4, 5, 6, 7, 8),
            propagationWindowSummary = "Late Spring – Summer (Apr–Aug)",
            propagationMethod = "Stem cutting with aerial node in water or sphagnum moss",
            propagationSteps = listOf(
                "Locate a healthy stem with at least one visible brown root node and 1–2 leaves.",
                "Sanitize shears and cut cleanly 2 cm below the node.",
                "Root in room-temperature filtered water changed every 5 days until secondary roots reach 5 cm."
            ),
            pruningTiming = "Spring to mid-summer during active flush",
            pruningRules = listOf(
                "Never remove more than 20–25% of total leaf canopy in a single session.",
                "Cut yellowed or leggy lower petioles 2.5 cm from the main vine.",
                "Trim unruly aerial roots back only if necessary; tucking into soil boosts vigor."
            ),
            harvestOrReadinessCues = listOf(
                "New leaves unfurl glossy lime-green and stiffen to deep emerald within 10 days.",
                "Fenestrations deepen when light meets ≥ 6,500 lux consistently.",
                "Propagated cuttings are pot-ready when roots branch laterally."
            ),
            proTips = listOf(
                "Rotate pot 90° every 10 days so broad leaves face light evenly.",
                "Wipe dust from leaves monthly so foliar sprays absorb efficiently.",
                "Avoid direct midday west sun through glass—it scorches leaf margins."
            ),
            soilMixNote = "Chunky aroid bark + perlite + coco coir (fast draining)",
            wateringCadenceDays = 7
        ),
        PlantSpeciesGuide(
            id = "fiddle_leaf",
            commonName = "Fiddle Leaf Fig",
            scientificName = "Ficus lyrata",
            category = "Indoor & Foliage",
            lightRequirement = LightLevelRequirement.BRIGHT_INDIRECT,
            propagationMonths = listOf(5, 6, 7),
            propagationWindowSummary = "Warm Peak Growth (May–Jul)",
            propagationMethod = "Apical tip cutting or air-layering on woody stems",
            propagationSteps = listOf(
                "Take a 15 cm stem tip cutting with 2–3 firm leaves and strip the bottom leaf.",
                "Dip the cut stem in rooting hormone and place in warm moist perlite under bright indirect light.",
                "Expect root callusing in 3–4 weeks; keep humidity above 60%."
            ),
            pruningTiming = "Early spring before bud break",
            pruningRules = listOf(
                "Pinch or snip the apical bud just above a node to encourage double branching.",
                "Wear gloves—milky latex sap irritates skin.",
                "Remove inward-crossing twigs to keep canopy airflow open."
            ),
            harvestOrReadinessCues = listOf(
                "Healthy new growth emerges upright and papery-sheathed without brown edema spots.",
                "Soil top 5 cm feels dry and crumbly before next deep watering.",
                "Air-layered bark wrap shows thick white roots before severing."
            ),
            proTips = listOf(
                "Dislikes cold HVAC drafts and sudden room relocations.",
                "Humic acid drenches every 30 days prevent root salt lockout.",
                "Mist canopy only in morning hours so leaves dry before nightfall."
            ),
            soilMixNote = "Well-aerated loam + 25% pumice & pine bark",
            wateringCadenceDays = 8
        ),
        PlantSpeciesGuide(
            id = "pothos",
            commonName = "Golden Pothos",
            scientificName = "Epipremnum aureum",
            category = "Indoor & Foliage",
            lightRequirement = LightLevelRequirement.PARTIAL_SHADE,
            propagationMonths = listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12),
            propagationWindowSummary = "Year-Round (Fastest Apr–Sep)",
            propagationMethod = "Single-node vine cuttings in water or moist soil",
            propagationSteps = listOf(
                "Cut vine into segments each containing 1 leaf and 1 dark root bump.",
                "Submerge node in water while keeping leaf blade dry above rim.",
                "Plant 4–6 rooted cuttings together for a lush full pot."
            ),
            pruningTiming = "Anytime vines exceed desired shelf length",
            pruningRules = listOf(
                "Cut 1 cm past a leaf node to prompt new side shoots near the crown.",
                "Trim solid-green reverted runners if you want strong golden variegation."
            ),
            harvestOrReadinessCues = listOf(
                "Variegation stays marbled gold under 2,500–8,000 lux.",
                "Leaves curl slightly inward when thirsty—water promptly for fast rebound."
            ),
            proTips = listOf(
                "Thrives in interior hallways or east rooms where sunbeams skim across.",
                "Light half-strength liquid fertilizer monthly keeps vines vigorous."
            ),
            soilMixNote = "Standard airy indoor potting mix + 20% perlite",
            wateringCadenceDays = 8
        ),
        PlantSpeciesGuide(
            id = "peace_lily",
            commonName = "Peace Lily",
            scientificName = "Spathiphyllum wallisii",
            category = "Indoor & Foliage",
            lightRequirement = LightLevelRequirement.LOW_LIGHT,
            propagationMonths = listOf(3, 4, 5),
            propagationWindowSummary = "Spring Repotting (Mar–May)",
            propagationMethod = "Crown clump division during repotting",
            propagationSteps = listOf(
                "Gently tease apart root crowns so each division keeps at least 3–4 shoots.",
                "Pot immediately into damp peat-free indoor mix without burying crown bases.",
                "Keep shaded and evenly moist for 2 weeks while roots settle."
            ),
            pruningTiming = "Year-round maintenance",
            pruningRules = listOf(
                "Snip spent white spathes as soon as they turn green or papery brown.",
                "Trim browned leaf tips following the natural leaf curve."
            ),
            harvestOrReadinessCues = listOf(
                "White blooms rise cleanly above dark glossy foliage.",
                "Slight dramatic leaf droop signals immediate watering need."
            ),
            proTips = listOf(
                "Sensitive to tap-water chlorine and fluoride; filtered water prevents tip burn.",
                "Thrives in low-to-medium shade away from harsh western windows."
            ),
            soilMixNote = "Moisture-retentive coco peat + 15% perlite",
            wateringCadenceDays = 6
        ),
        PlantSpeciesGuide(
            id = "snake_plant",
            commonName = "Snake Plant",
            scientificName = "Dracaena trifasciata",
            category = "Indoor & Foliage",
            lightRequirement = LightLevelRequirement.LOW_LIGHT,
            propagationMonths = listOf(4, 5, 6, 7, 8),
            propagationWindowSummary = "Warm Months (Apr–Aug)",
            propagationMethod = "Rhizome division (preserves yellow edge) or leaf cuttings",
            propagationSteps = listOf(
                "Divide offshoot pups with intact white rhizome roots using a clean knife.",
                "For leaf cuttings, cut 10 cm sections, let callus 3 days, and insert bottom-down."
            ),
            pruningTiming = "Minimal—only damaged blades",
            pruningRules = listOf(
                "Cut damaged or rotting blades cleanly at soil line.",
                "Never top-trim healthy sword tips—they stop growing vertically."
            ),
            harvestOrReadinessCues = listOf(
                "Blades feel stiff, waxy, and upright with zero wrinkling.",
                "Pup offsets are ready to separate once they reach 12 cm height."
            ),
            proTips = listOf(
                "Overwatering is the #1 hazard—wait until soil dries completely.",
                "Handles both low interior corners and bright indirect patios."
            ),
            soilMixNote = "Gritty cactus/succulent mix with 40% pumice",
            wateringCadenceDays = 16
        ),
        PlantSpeciesGuide(
            id = "bird_of_paradise",
            commonName = "Bird of Paradise",
            scientificName = "Strelitzia nicolai",
            category = "Indoor & Foliage",
            lightRequirement = LightLevelRequirement.FULL_SUN,
            propagationMonths = listOf(4, 5, 6),
            propagationWindowSummary = "Spring Division (Apr–Jun)",
            propagationMethod = "Clump division of mature basal suckers",
            propagationSteps = listOf(
                "Separate suckers with thick fleshy roots intact using a sharp serrated saw.",
                "Dust cut root surfaces with cinnamon or sulfur to prevent rot.",
                "Pot snugly—slightly root-bound containers encourage sturdier stems."
            ),
            pruningTiming = "Spring or when lower leaves split heavily",
            pruningRules = listOf(
                "Cut aging outer stalks cleanly near the soil collar.",
                "Do not trim natural wind-splits—they prevent leaf tearing."
            ),
            harvestOrReadinessCues = listOf(
                "Tight central spear leaf unfurls smoothly without sticking.",
                "Requires ≥ 18,000 lux to sustain thick upright petioles."
            ),
            proTips = listOf(
                "Needs high light and generous summer nutrition.",
                "Mist spear leaves occasionally to ease unfurling in dry AC rooms."
            ),
            soilMixNote = "Deep loamy mix + coarse bark + perlite",
            wateringCadenceDays = 7
        ),
        PlantSpeciesGuide(
            id = "string_of_pearls",
            commonName = "String of Pearls",
            scientificName = "Curio rowleyanus",
            category = "Indoor & Foliage",
            lightRequirement = LightLevelRequirement.BRIGHT_INDIRECT,
            propagationMonths = listOf(3, 4, 5, 6, 9),
            propagationWindowSummary = "Spring & Early Fall (Mar–Jun, Sep)",
            propagationMethod = "Coil-pinning trailing stems onto gritty soil surface",
            propagationSteps = listOf(
                "Coil a 12 cm healthy strand over dry cactus soil without burying pearls.",
                "Mist top soil lightly every 4 days until nodes anchor with fine roots."
            ),
            pruningTiming = "Spring to keep crown dense",
            pruningRules = listOf(
                "Snip bare or tangled strands cleanly between pearls.",
                "Lay trimmed strands back onto the pot crown to thicken foliage."
            ),
            harvestOrReadinessCues = listOf(
                "Pearls stay plump and spherical; translucent slit windows appear bright green.",
                "Matte or slightly puckered pearls indicate it is time to water."
            ),
            proTips = listOf(
                "Light must hit the TOP of the pot crown, not just hanging strands.",
                "Avoid heavy overhead foliar sprays during humid weather."
            ),
            soilMixNote = "60% mineral grit/perlite + 40% light potting soil",
            wateringCadenceDays = 12
        )
    )

    fun byId(id: String?): PlantSpeciesGuide {
        return species.firstOrNull { it.id == id } ?: species.first()
    }
}
