package com.uniye.mysticartifacts;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;

@Mod.EventBusSubscriber(modid = MysticArtifacts.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class Config
{
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    private static final ForgeConfigSpec.IntValue AIRBURST_NUMBER = BUILDER
            .comment("Number of bullets in Airburst phase 1")
            .defineInRange("AirBurstNumber", 12, 1, 255);
    private static final ForgeConfigSpec.IntValue AIRBURST_NUMBER_RANDOM = BUILDER
            .comment("Random range for Airburst phase 1 bullets")
            .defineInRange("AirBurstNumberRandom", 8, 1, 255);
    private static final ForgeConfigSpec.IntValue AIRBURST_NUMBER_2 = BUILDER
            .comment("Number of bullets in Airburst phase 2")
            .defineInRange("AirBurstNumber2", 3, 1, 255);
    private static final ForgeConfigSpec.IntValue AIRBURST_NUMBER_2_RANDOM = BUILDER
            .comment("Random range for Airburst phase 2 bullets")
            .defineInRange("AirBurstNumber2Random", 3, 1, 255);
    private static final ForgeConfigSpec.ConfigValue<Double> AIRBURST_PROXIMITY_RADIUS = BUILDER
            .comment("Airburst proximity detonation radius (blocks)")
            .defineInRange("AirBurstProximityRadius", 3.0, 0.0, 1024.0);
    private static final ForgeConfigSpec.IntValue TNT_ARROW_BOUNCES = BUILDER
            .comment("Slime Arrow bounces")
            .defineInRange("TNTArrowBounces", 3, 1, 255);
    private static final ForgeConfigSpec.ConfigValue<Double> TNT_ARROW_DAMAGE = BUILDER
            .comment("Slime Arrow direct hit damage")
            .defineInRange("TNTArrowDamage", 1.0, 0.0, 255.0);
    private static final ForgeConfigSpec.ConfigValue<Double> TNT_ARROW_MIN_VELOCITY = BUILDER
            .comment("Slime Arrow minimum velocity to bounce")
            .defineInRange("TNTArrowMinVelocity", 0.5, 0.0, 255.0);
    private static final ForgeConfigSpec.ConfigValue<Double> TNT_ARROW_GLOW_RADIUS = BUILDER
            .comment("Slime Arrow glowing effect radius")
            .defineInRange("TNTArrowGlowRadius", 10.0, 0.0, 255.0);

    private static final ForgeConfigSpec.ConfigValue<Double> ENDER_KUNAI_MAX_DISTANCE = BUILDER
            .comment("Ender Kunai max teleport distance (blocks)")
            .defineInRange("EnderKunaiMaxDistance", 1000.0, 0.0, 100000.0);

    private static final ForgeConfigSpec.IntValue TWO_DRAGONS_MAX_BOUNCES = BUILDER
            .comment("Two Dragons Play Ball max bounces (target seeking count)")
            .defineInRange("TwoDragonsMaxBounces", 6, 1, 100);
    private static final ForgeConfigSpec.IntValue TWO_DRAGONS_ROTATION_TIME = BUILDER
            .comment("Two Dragons Play Ball rotation time (ticks)")
            .defineInRange("TwoDragonsRotationTime", 800, 0, 10000);
    private static final ForgeConfigSpec.IntValue TWO_DRAGONS_COOLDOWN = BUILDER
            .comment("Two Dragons Play Ball item cooldown (ticks)")
            .defineInRange("TwoDragonsCooldown", 40, 0, 10000);

    private static final ForgeConfigSpec.IntValue KATANA_PERFECT_BLOCK_WINDOW = BUILDER
            .comment("Katana perfect block window (ticks)")
            .defineInRange("KatanaPerfectBlockWindow", 20, 0, 100);
    private static final ForgeConfigSpec.ConfigValue<Double> KATANA_DASH_DAMAGE_MULTIPLIER = BUILDER
            .comment("Katana iaido dash damage multiplier (1.0 = one normal attack)")
            .defineInRange("KatanaDashDamageMultiplier", 1.0, 0.0, 1000.0);
    private static final ForgeConfigSpec.IntValue KATANA_MAX_CHARGE = BUILDER
            .comment("Katana max charge (shown on durability bar). Left click hits and perfect parries add charge; a full charge is required for the iaido dash that enters Ghost mode.")
            .defineInRange("KatanaMaxCharge", 15, 1, 1000);
    private static final ForgeConfigSpec.IntValue KATANA_GHOST_DURATION_TICKS = BUILDER
            .comment("Katana Ghost mode duration in ticks. Default 300 = 15s.")
            .defineInRange("KatanaGhostDurationTicks", 300, 1, 12000);
    private static final ForgeConfigSpec.IntValue KATANA_GHOST_AUTO_PARRY_MAX = BUILDER
            .comment("Katana Ghost mode auto perfect-parry uses per activation. 0 disables auto parry.")
            .defineInRange("KatanaGhostAutoParryMax", 3, 0, 100);
    private static final ForgeConfigSpec.ConfigValue<Double> KATANA_GHOST_SLASH_RANGE = BUILDER
            .comment("Katana Ghost mode sword qi range in blocks. Default 12.")
            .defineInRange("KatanaGhostSlashRange", 12.0, 5.0, 64.0);
    private static final ForgeConfigSpec.ConfigValue<Double> KATANA_IMPERFECT_PARRY_REDUCTION = BUILDER
            .comment("Katana imperfect parry damage reduction (0.0~1.0). Default 0.5 = take 50% damage while blocking outside the perfect window.")
            .defineInRange("KatanaImperfectParryReduction", 0.5, 0.0, 1.0);

    private static final ForgeConfigSpec.ConfigValue<Double> POKER_CARD_RETRIEVAL_DISTANCE = BUILDER
            .comment("Poker Card retrieval distance")
            .defineInRange("PokerCardRetrievalDistance", 20.0, 0.0, 255.0);
    private static final ForgeConfigSpec.IntValue POKER_CARD_COOLDOWN = BUILDER
            .comment("Poker Card left click cooldown (ticks)")
            .defineInRange("PokerCardCooldown", 13, 0, 1000);

    private static final ForgeConfigSpec.ConfigValue<Double> DEATH_SCYTHE_ATTACK_DAMAGE = BUILDER
            .comment("Death Scythe attack damage")
            .defineInRange("DeathScytheAttackDamage", 8.0, 0.0, 1000.0);
    private static final ForgeConfigSpec.IntValue DEATH_SCYTHE_ENERGY_TICKS = BUILDER
            .comment("Death Scythe energy duration (ticks)")
            .defineInRange("DeathScytheEnergyTicks", 100, 1, 6000);
    private static final ForgeConfigSpec.IntValue DEATH_SCYTHE_RIGHT_CLICK_COOLDOWN = BUILDER
            .comment("Death Scythe right-click cooldown (ticks)")
            .defineInRange("DeathScytheRightClickCooldown", 20, 1, 600);
    private static final ForgeConfigSpec.IntValue DEATH_SCYTHE_SLASH_EFFECT_TICKS = BUILDER
            .comment("Death Scythe slash effect duration (ticks)")
            .defineInRange("DeathScytheSlashEffectTicks", 10, 1, 60);

    private static final ForgeConfigSpec.IntValue FLAG_SPEAR_THROW_COOLDOWN = BUILDER
            .comment("Flag Spear right-click throw cooldown (ticks)")
            .defineInRange("FlagSpearThrowCooldown", 20, 0, 1000);
    private static final ForgeConfigSpec.ConfigValue<Double> FLAG_SPEAR_BURST_RANGE = BUILDER
            .comment("Flag Spear burst damage radius (blocks) while planted. Default 5.0, same as its melee AoE.")
            .defineInRange("FlagSpearBurstRange", 5.0, 1.0, 64.0);
    private static final ForgeConfigSpec.IntValue FLAG_SPEAR_BURST_INTERVAL = BUILDER
            .comment("Ticks between two Flag Spear bursts while planted. Default 20 = 1s.")
            .defineInRange("FlagSpearBurstInterval", 20, 1, 600);
    private static final ForgeConfigSpec.IntValue FLAG_SPEAR_GROUND_DURATION = BUILDER
            .comment("Ticks a planted Flag Spear keeps bursting before dropping as an item. Default 200 = 10s.")
            .defineInRange("FlagSpearGroundDuration", 200, 20, 12000);

    private static final ForgeConfigSpec.ConfigValue<Double> SPEAR_MOB_SPAWN_CHANCE = BUILDER
            .comment("Chance for a zombie/piglin-type mob to spawn holding the Amethyst Spear. 0 disables it.")
            .defineInRange("SpearMobSpawnChance", 0.05, 0.0, 1.0);
    private static final ForgeConfigSpec.ConfigValue<Double> SPEAR_MOB_GRIEFER_CHANCE = BUILDER
            .comment("When a mob spawns with a spear, chance that it is the Griefer Spear instead of the normal spear. 0 = never, 1 = always.")
            .defineInRange("SpearMobGrieferChance", 0.25, 0.0, 1.0);
    private static final ForgeConfigSpec.ConfigValue<Double> SPEAR_MOB_DROP_CHANCE = BUILDER
            .comment("Drop chance of a mob-spawned spear when that mob dies.")
            .defineInRange("SpearMobDropChance", 0.02, 0.0, 2.0);

    private static final ForgeConfigSpec.ConfigValue<Double> DEATH_EYE_RENDER_RANGE = BUILDER
            .comment("Death Eye execution line render range")
            .defineInRange("DeathEyeRenderRange", 36.0, 0.0, 255.0);

    private static final ForgeConfigSpec.IntValue QUANTUM_KEY_EXPIRATION = BUILDER
            .comment("Quantum Key expiration time (ticks)")
            .defineInRange("QuantumKeyExpiration", 1200, 0, 100000);

    private static final ForgeConfigSpec.ConfigValue<Double> DEMONIC_GESTATION_ATTACK_RANGE = BUILDER
            .comment("Demonic Gestation target detection range around the player (blocks)")
            .defineInRange("DemonicGestationAttackRange", 8.0, 1.0, 64.0);
    private static final ForgeConfigSpec.ConfigValue<Double> DEMONIC_GESTATION_DAMAGE = BUILDER
            .comment("Demonic Gestation charge damage per hit")
            .defineInRange("DemonicGestationDamage", 6.0, 0.0, 1000.0);
    private static final ForgeConfigSpec.IntValue DEMONIC_GESTATION_ATTACK_COOLDOWN = BUILDER
            .comment("Demonic Gestation cooldown between charges (ticks)")
            .defineInRange("DemonicGestationAttackCooldown", 40, 1, 600);
    private static final ForgeConfigSpec.ConfigValue<Double> DEMONIC_GESTATION_CHARGE_SPEED = BUILDER
            .comment("Demonic Gestation charge speed (blocks per tick)")
            .defineInRange("DemonicGestationChargeSpeed", 2.2, 0.5, 8.0);
    private static final ForgeConfigSpec.ConfigValue<Double> DEMONIC_GESTATION_CHARGE_RANGE = BUILDER
            .comment("Demonic Gestation max straight-line charge distance (blocks)")
            .defineInRange("DemonicGestationChargeRange", 24.0, 2.0, 128.0);

    private static final ForgeConfigSpec.ConfigValue<Double> SPIRIT_FOLLOW_DISTANCE = BUILDER
            .comment("Artifact Spirit follow distance from player (blocks)")
            .defineInRange("SpiritFollowDistance", 2.0, 0.5, 5.0);
    private static final ForgeConfigSpec.ConfigValue<Double> SPIRIT_ATTACK_RANGE = BUILDER
            .comment("Artifact Spirit attack detection range (blocks)")
            .defineInRange("SpiritAttackRange", 5.0, 1.0, 20.0);
    private static final ForgeConfigSpec.ConfigValue<Double> SPIRIT_DAMAGE = BUILDER
            .comment("Artifact Spirit base damage")
            .defineInRange("SpiritDamage", 8.0, 0.0, 1000.0);
    private static final ForgeConfigSpec.IntValue SPIRIT_ATTACK_COOLDOWN = BUILDER
            .comment("Artifact Spirit attack cooldown (ticks)")
            .defineInRange("SpiritAttackCooldown", 40, 10, 200);
    private static final ForgeConfigSpec.ConfigValue<Double> SPIRIT_MOVE_SPEED = BUILDER
            .comment("Artifact Spirit movement speed when attacking")
            .defineInRange("SpiritMoveSpeed", 0.8, 0.1, 3.0);

    private static final ForgeConfigSpec.ConfigValue<Double> SURVIVAL_JADE_DECAY_PER_SECOND = BUILDER
            .comment("Survival Jade phantom decay amount per second. Default 2.0 = 2 phantom lost per second.")
            .defineInRange("SurvivalJadeDecayPerSecond", 2.0, 0.0, 1000.0);

    private static final ForgeConfigSpec.ConfigValue<Double> SURVIVAL_JADE_CONVERSION_RATIO = BUILDER
            .comment("Survival Jade damage-to-heal conversion ratio (0.0~1.0). Default 0.25 = 25% of dealt damage heals phantom.")
            .defineInRange("SurvivalJadeConversionRatio", 0.25, 0.0, 1.0);

    public enum PhantomCapMode { CAP, AUTO }

    private static final ForgeConfigSpec.EnumValue<PhantomCapMode> SURVIVAL_JADE_PHANTOM_CAP_MODE = BUILDER
            .comment("Survival Jade phantom cap mode. CAP: phantom is capped at SurvivalJadeMaxPhantom (absorption-like independent temp HP, capped value independent of current health). AUTO: no cap, phantom stacks freely and the HUD wraps into extra rows of 10 hearts.")
            .defineEnum("SurvivalJadePhantomCapMode", PhantomCapMode.CAP);

    private static final ForgeConfigSpec.IntValue SURVIVAL_JADE_MAX_PHANTOM = BUILDER
            .comment("Survival Jade max phantom value in CAP mode (2 per heart, default 20 = 10 hearts).")
            .defineInRange("SurvivalJadeMaxPhantom", 20, 1, 1000000);

    private static final ForgeConfigSpec.ConfigValue<Double> ANCESTORS_LETTER_VIRTUE_CHANCE = BUILDER
            .comment("Ancestor's Letter: chance to enter Virtue (otherwise Torment) when a lethal hit is immunized. Default 0.5.")
            .defineInRange("AncestorsLetterVirtueChance", 0.5, 0.0, 1.0);
    private static final ForgeConfigSpec.ConfigValue<Double> ANCESTORS_LETTER_VIRTUE_DAMAGE_REDUCTION = BUILDER
            .comment("Ancestor's Letter: damage taken reduction while in Virtue. Default 0.25 = -25%.")
            .defineInRange("AncestorsLetterVirtueDamageReduction", 0.25, 0.0, 1.0);
    private static final ForgeConfigSpec.ConfigValue<Double> ANCESTORS_LETTER_VIRTUE_REFUSE_CHANCE = BUILDER
            .comment("Ancestor's Letter: chance to refuse death (full heal, back to Normal) when dying in Virtue. Default 0.75.")
            .defineInRange("AncestorsLetterVirtueRefuseChance", 0.75, 0.0, 1.0);
    private static final ForgeConfigSpec.IntValue ANCESTORS_LETTER_VIRTUE_DURATION = BUILDER
            .comment("Ancestor's Letter: Virtue duration in ticks. 24000 = one game day.")
            .defineInRange("AncestorsLetterVirtueDurationTicks", 24000, 1, 8760000);
    private static final ForgeConfigSpec.ConfigValue<Double> ANCESTORS_LETTER_TORMENT_DAMAGE_BONUS = BUILDER
            .comment("Ancestor's Letter: damage taken bonus while in Torment. Default 0.15 = +15%.")
            .defineInRange("AncestorsLetterTormentDamageBonus", 0.15, 0.0, 10.0);
    private static final ForgeConfigSpec.ConfigValue<Double> ANCESTORS_LETTER_TORMENT_DEATH_CHANCE = BUILDER
            .comment("Ancestor's Letter: chance to die instantly (bypasses totem) when hurt in Torment. Default 0.25.")
            .defineInRange("AncestorsLetterTormentDeathChance", 0.25, 0.0, 1.0);
    private static final ForgeConfigSpec.IntValue ANCESTORS_LETTER_ICON_Y_OFFSET = BUILDER
            .comment("Ancestor's Letter: HUD icon Y offset in pixels above the experience bar. Default 36 = two icon heights above XP bar.")
            .defineInRange("AncestorsLetterIconYOffset", 36, 0, 500);

    private static final ForgeConfigSpec.IntValue SWORD_SWARM_MAX_STORED = BUILDER
            .comment("Sword Swarm Charm (King's Treasury) max stored swords")
            .defineInRange("SwordSwarmMaxStored", 100, 1, 10000);
    private static final ForgeConfigSpec.IntValue SWORD_SWARM_REGEN_INTERVAL = BUILDER
            .comment("Sword Swarm Charm regen interval (ticks, 20 = 1s). Default 100 = 5s. Each interval restores swords equal to devoured sword count.")
            .defineInRange("SwordSwarmRegenIntervalTicks", 100, 1, 6000);

    public static final ForgeConfigSpec.IntValue SCULK_VIBRATION_RADIUS = BUILDER
            .comment("Sculk Symbiote vibration listener radius in blocks.")
            .defineInRange("SculkSymbioteVibrationRadius", 16, 1, 64);
    public static final ForgeConfigSpec.IntValue SCULK_EXPOSURE_PER_EVENT = BUILDER
            .comment("Sculk Symbiote exposure added by each vibration from a living entity.")
            .defineInRange("SculkSymbioteExposurePerEvent", 10, 1, 100);
    public static final ForgeConfigSpec.IntValue SCULK_EXPOSURE_MAX = BUILDER
            .comment("Sculk Symbiote exposure required before sonic boom.")
            .defineInRange("SculkSymbioteExposureMax", 100, 1, 10000);
    public static final ForgeConfigSpec.IntValue SCULK_SONIC_BOOM_COOLDOWN = BUILDER
            .comment("Sculk Symbiote sonic boom cooldown per source in ticks.")
            .defineInRange("SculkSymbioteSonicBoomCooldown", 40, 0, 12000);
    public static final ForgeConfigSpec.IntValue SCULK_MAX_TRACKED_SOURCES = BUILDER
            .comment("Maximum vibration sources tracked by one Sculk Symbiote.")
            .defineInRange("SculkSymbioteMaxTrackedSources", 128, 1, 4096);
    public static final ForgeConfigSpec.IntValue SCULK_MAX_MARKERS_PER_TICK = BUILDER
            .comment("Maximum vibration markers sent to one Sculk Symbiote wearer per tick.")
            .defineInRange("SculkSymbioteMaxMarkersPerTick", 32, 1, 256);

    private static final ForgeConfigSpec.IntValue FIENDISH_SODA_DURATION = BUILDER
            .comment("Fiendish Soda: duration of the Fiendish effect in ticks. Default 300 = 15s.")
            .defineInRange("FiendishSodaDurationTicks", 300, 1, 12000);
    private static final ForgeConfigSpec.ConfigValue<Double> FIENDISH_DAMAGE_MULTIPLIER = BUILDER
            .comment("Fiendish Soda: damage multiplier for the next hit while the Fiendish effect is active. Default 1.8.")
            .defineInRange("FiendishDamageMultiplier", 1.8, 0.0, 100.0);

    private static final ForgeConfigSpec.ConfigValue<Double> HEAVY_AXE_LAUNCH_HORIZONTAL = BUILDER
            .comment("Heavy Axe: horizontal launch speed away from the attacker. Default 1.2.")
            .defineInRange("HeavyAxeLaunchHorizontal", 1.2, 0.0, 10.0);
    private static final ForgeConfigSpec.ConfigValue<Double> HEAVY_AXE_LAUNCH_VERTICAL = BUILDER
            .comment("Heavy Axe: vertical launch speed. Default 0.9.")
            .defineInRange("HeavyAxeLaunchVertical", 0.9, 0.0, 10.0);
    private static final ForgeConfigSpec.IntValue HEAVY_AXE_FALL_AMP_DURATION = BUILDER
            .comment("Heavy Axe: ticks after a hit during which the target's fall damage is amplified. Default 100 = 5s.")
            .defineInRange("HeavyAxeFallAmpDurationTicks", 100, 1, 1200);
    private static final ForgeConfigSpec.ConfigValue<Double> HEAVY_AXE_FALL_DAMAGE_MULTIPLIER = BUILDER
            .comment("Heavy Axe: fall damage multiplier applied to a launched target. Default 1.5.")
            .defineInRange("HeavyAxeFallDamageMultiplier", 1.5, 1.0, 100.0);

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    public static int AirBurstNumber;
    public static int AirBurstNumberRandom;
    public static int AirBurstNumber2;
    public static int AirBurstNumber2Random;
    public static double AirBurstProximityRadius;
    public static int TNTArrowBounces;
    public static double TNTArrowDamage;
    public static double TNTArrowMinVelocity;
    public static double TNTArrowGlowRadius;
    
    public static double EnderKunaiMaxDistance;
    
    public static int TwoDragonsMaxBounces;
    public static int TwoDragonsRotationTime;
    public static int TwoDragonsCooldown;
    
    public static int KatanaPerfectBlockWindow;
    public static double KatanaDashDamageMultiplier;
    public static int KatanaMaxCharge;
    public static int KatanaGhostDurationTicks;
    public static int KatanaGhostAutoParryMax;
    public static double KatanaGhostSlashRange;
    public static double KatanaImperfectParryReduction;
    
    public static double PokerCardRetrievalDistance;
    public static int PokerCardCooldown;

    public static double DeathScytheAttackDamage;
    public static int DeathScytheEnergyTicks;
    public static int DeathScytheRightClickCooldown;
    public static int DeathScytheSlashEffectTicks;

    public static int FlagSpearThrowCooldown;
    public static double FlagSpearBurstRange;
    public static int FlagSpearBurstInterval;
    public static int FlagSpearGroundDuration;

    public static double SpearMobSpawnChance;
    public static double SpearMobGrieferChance;
    public static double SpearMobDropChance;
    
    public static double DeathEyeRenderRange;

    public static int QuantumKeyExpiration;
    
    public static double DemonicGestationAttackRange;
    public static double DemonicGestationDamage;
    public static int DemonicGestationAttackCooldown;
    public static double DemonicGestationChargeSpeed;
    public static double DemonicGestationChargeRange;

    public static double SpiritFollowDistance;
    public static double SpiritAttackRange;
    public static double SpiritDamage;
    public static int SpiritAttackCooldown;
    public static double SpiritMoveSpeed;

    public static double SurvivalJadeDecayPerSecond;
    public static double SurvivalJadeConversionRatio;
    public static PhantomCapMode SurvivalJadePhantomCapMode;
    public static int SurvivalJadeMaxPhantom;

    public static double AncestorLetterVirtueChance;
    public static double AncestorLetterVirtueDamageReduction;
    public static double AncestorLetterVirtueRefuseChance;
    public static int AncestorLetterVirtueDurationTicks;
    public static double AncestorLetterTormentDamageBonus;
    public static double AncestorLetterTormentDeathChance;
    public static int AncestorLetterIconYOffset;
    public static int SwordSwarmMaxStored;
    public static int SwordSwarmRegenIntervalTicks;

    public static int FiendishSodaDurationTicks = 300;
    public static double FiendishDamageMultiplier = 1.8D;
    public static double HeavyAxeLaunchHorizontal = 1.2D;
    public static double HeavyAxeLaunchVertical = 0.9D;
    public static int HeavyAxeFallAmpDurationTicks = 100;
    public static double HeavyAxeFallDamageMultiplier = 1.5D;

    @SubscribeEvent
    static void onLoad(final ModConfigEvent event)
    {
        if (event.getConfig().getSpec() != SPEC) {
            return;
        }
        AirBurstNumber = AIRBURST_NUMBER.get();
        AirBurstNumberRandom = AIRBURST_NUMBER_RANDOM.get();
        AirBurstNumber2 = AIRBURST_NUMBER_2.get();
        AirBurstNumber2Random = AIRBURST_NUMBER_2_RANDOM.get();
        AirBurstProximityRadius = AIRBURST_PROXIMITY_RADIUS.get();
        TNTArrowBounces = TNT_ARROW_BOUNCES.get();
        TNTArrowDamage = TNT_ARROW_DAMAGE.get();
        TNTArrowMinVelocity = TNT_ARROW_MIN_VELOCITY.get();
        TNTArrowGlowRadius = TNT_ARROW_GLOW_RADIUS.get();
        
        EnderKunaiMaxDistance = ENDER_KUNAI_MAX_DISTANCE.get();
        
        TwoDragonsMaxBounces = TWO_DRAGONS_MAX_BOUNCES.get();
        TwoDragonsRotationTime = TWO_DRAGONS_ROTATION_TIME.get();
        TwoDragonsCooldown = TWO_DRAGONS_COOLDOWN.get();
        
        KatanaPerfectBlockWindow = KATANA_PERFECT_BLOCK_WINDOW.get();
        KatanaDashDamageMultiplier = KATANA_DASH_DAMAGE_MULTIPLIER.get();
        KatanaMaxCharge = KATANA_MAX_CHARGE.get();
        KatanaGhostDurationTicks = KATANA_GHOST_DURATION_TICKS.get();
        KatanaGhostAutoParryMax = KATANA_GHOST_AUTO_PARRY_MAX.get();
        KatanaGhostSlashRange = KATANA_GHOST_SLASH_RANGE.get();
        KatanaImperfectParryReduction = KATANA_IMPERFECT_PARRY_REDUCTION.get();
        
        PokerCardRetrievalDistance = POKER_CARD_RETRIEVAL_DISTANCE.get();
        PokerCardCooldown = POKER_CARD_COOLDOWN.get();

        DeathScytheAttackDamage = DEATH_SCYTHE_ATTACK_DAMAGE.get();
        DeathScytheEnergyTicks = DEATH_SCYTHE_ENERGY_TICKS.get();
        DeathScytheRightClickCooldown = DEATH_SCYTHE_RIGHT_CLICK_COOLDOWN.get();
        DeathScytheSlashEffectTicks = DEATH_SCYTHE_SLASH_EFFECT_TICKS.get();

        FlagSpearThrowCooldown = FLAG_SPEAR_THROW_COOLDOWN.get();
        FlagSpearBurstRange = FLAG_SPEAR_BURST_RANGE.get();
        FlagSpearBurstInterval = FLAG_SPEAR_BURST_INTERVAL.get();
        FlagSpearGroundDuration = FLAG_SPEAR_GROUND_DURATION.get();

        SpearMobSpawnChance = SPEAR_MOB_SPAWN_CHANCE.get();
        SpearMobGrieferChance = SPEAR_MOB_GRIEFER_CHANCE.get();
        SpearMobDropChance = SPEAR_MOB_DROP_CHANCE.get();
        
        DeathEyeRenderRange = DEATH_EYE_RENDER_RANGE.get();

        QuantumKeyExpiration = QUANTUM_KEY_EXPIRATION.get();
        
        DemonicGestationAttackRange = DEMONIC_GESTATION_ATTACK_RANGE.get();
        DemonicGestationDamage = DEMONIC_GESTATION_DAMAGE.get();
        DemonicGestationAttackCooldown = DEMONIC_GESTATION_ATTACK_COOLDOWN.get();
        DemonicGestationChargeSpeed = DEMONIC_GESTATION_CHARGE_SPEED.get();
        DemonicGestationChargeRange = DEMONIC_GESTATION_CHARGE_RANGE.get();

        SpiritFollowDistance = SPIRIT_FOLLOW_DISTANCE.get();
        SpiritAttackRange = SPIRIT_ATTACK_RANGE.get();
        SpiritDamage = SPIRIT_DAMAGE.get();
        SpiritAttackCooldown = SPIRIT_ATTACK_COOLDOWN.get();
        SpiritMoveSpeed = SPIRIT_MOVE_SPEED.get();

        SurvivalJadeDecayPerSecond = SURVIVAL_JADE_DECAY_PER_SECOND.get();
        SurvivalJadeConversionRatio = SURVIVAL_JADE_CONVERSION_RATIO.get();
        SurvivalJadePhantomCapMode = SURVIVAL_JADE_PHANTOM_CAP_MODE.get();
        SurvivalJadeMaxPhantom = SURVIVAL_JADE_MAX_PHANTOM.get();

        AncestorLetterVirtueChance = ANCESTORS_LETTER_VIRTUE_CHANCE.get();
        AncestorLetterVirtueDamageReduction = ANCESTORS_LETTER_VIRTUE_DAMAGE_REDUCTION.get();
        AncestorLetterVirtueRefuseChance = ANCESTORS_LETTER_VIRTUE_REFUSE_CHANCE.get();
        AncestorLetterVirtueDurationTicks = ANCESTORS_LETTER_VIRTUE_DURATION.get();
        AncestorLetterTormentDamageBonus = ANCESTORS_LETTER_TORMENT_DAMAGE_BONUS.get();
        AncestorLetterTormentDeathChance = ANCESTORS_LETTER_TORMENT_DEATH_CHANCE.get();
        AncestorLetterIconYOffset = ANCESTORS_LETTER_ICON_Y_OFFSET.get();

        SwordSwarmMaxStored = SWORD_SWARM_MAX_STORED.get();
        SwordSwarmRegenIntervalTicks = SWORD_SWARM_REGEN_INTERVAL.get();

        FiendishSodaDurationTicks = FIENDISH_SODA_DURATION.get();
        FiendishDamageMultiplier = FIENDISH_DAMAGE_MULTIPLIER.get();
        HeavyAxeLaunchHorizontal = HEAVY_AXE_LAUNCH_HORIZONTAL.get();
        HeavyAxeLaunchVertical = HEAVY_AXE_LAUNCH_VERTICAL.get();
        HeavyAxeFallAmpDurationTicks = HEAVY_AXE_FALL_AMP_DURATION.get();
        HeavyAxeFallDamageMultiplier = HEAVY_AXE_FALL_DAMAGE_MULTIPLIER.get();
    }
}
