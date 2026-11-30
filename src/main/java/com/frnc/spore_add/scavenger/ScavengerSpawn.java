package com.frnc.spore_add.scavenger;

import java.util.List;

import com.Harbinger.Spore.Sentities.BaseEntities.Infected;
import com.frnc.spore_add.SporeAdd;
import com.frnc.spore_add.SporeAddDebugConfig.Area;
import com.frnc.spore_add.SporeAddFungusConfig;
import com.frnc.spore_add.compat.SporeCompat;
import com.frnc.spore_add.debug.SporeAddDebug;
import com.frnc.spore_add.entity.ModEntities;
import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.Tags;
import net.minecraftforge.common.world.BiomeModifier;
import net.minecraftforge.common.world.ModifiableBiomeInfo;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * 拾荒者的自然生成。
 *
 * <h2>生成分布跟随 Spore</h2>
 * 拾荒者是菌染人类的变体，所以它不自己定义"在哪些群系刷"，而是直接读 Spore 的
 * {@code sporeconfig.toml}：
 * <ul>
 *   <li>{@code dimension_parameters}（「菌染生物生成群系」，默认 {@code minecraft:is_overworld}）——
 *       只有落在其中的群系才会收到生成项；</li>
 *   <li>{@code dimension_blacklist}（「菌染生物的维度黑名单」）——在里面的一律跳过。</li>
 * </ul>
 * 两项都同时接受生物群系 id 与标签。这样玩家改 Spore 的生成范围时，拾荒者自动跟着走，
 * 不会出现「菌染人类全刷到别处了，拾荒者还留在主世界」的割裂。
 *
 * <p><b>为什么是一个自定义 {@code BiomeModifier}，而不是一个 {@code forge:add_spawns} 的 JSON</b>：
 * 后者只能写死群系或标签，读不到另一个模组的配置。为了跟随 Spore 的那两份配置，只能自己实现
 * {@link BiomeModifier} 并在 {@link #modify} 里现取。
 *
 * <h2>生成条件复用 Spore 的判定</h2>
 * 摆放规则（{@link SpawnPlacements}）注册为 {@code ON_GROUND} +
 * {@code MOTION_BLOCKING_NO_LEAVES}，谓词直接转交 {@link Infected#checkMonsterInfectedRules}——
 * 那是 Spore 给全部菌染生物用的同一套判据：和平难度不刷、没有玩家在线不刷、要够黑、
 * 还要过原版的方块生成规则。拾荒者因此与普通菌染人类出现在相同的时间与地点，
 * 而不是一个"大白天也能在沙漠刷出来的异类"。
 *
 * <h2>数量上限</h2>
 * 谓词里还会问 {@link ScavengerPopulation#hasRoom()}：现存达到 {@code scavenger.maxCount}
 * （默认 20）后不再自然刷出。拾荒者被完全排除在消失之外（见 {@code Scavenger}），
 * 没有这道闸门就会无限堆积。刷怪蛋与命令生成不经过这里，所以不受上限约束。
 *
 * <h2>改配置什么时候生效</h2>
 * 权重与群组是生物群系修改器在<b>世界加载时</b>写进生物群系表的，改了要重启游戏才会重建；
 * 而开关与上限在每次生成判定时现读，停用后下一次判定就拦得住。所以
 * {@code naturalSpawnEnabled} 关掉能立即生效，重新打开则要等重启。
 */
@Mod.EventBusSubscriber(modid = SporeAdd.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ScavengerSpawn implements BiomeModifier {

    /** 注册生物群系修改器的序列化器。由 {@link SporeAdd} 在构造期调用。 */
    public static final DeferredRegister<Codec<? extends BiomeModifier>> SERIALIZERS =
            DeferredRegister.create(ForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, SporeAdd.MOD_ID);

    /**
     * 本修改器的序列化器。
     *
     * <p>没有可配字段（群系与权重都在代码/配置里），所以用 {@link Codec#unit}——
     * 数据包里只需要一行 {@code {"type": "spore_add:scavenger_spawns"}}。
     */
    public static final RegistryObject<Codec<? extends BiomeModifier>> SERIALIZER =
            SERIALIZERS.register("scavenger_spawns", () -> Codec.unit(ScavengerSpawn::new));

    /** 给 {@link Codec#unit} 与事件总线用；不要手动 new。 */
    public ScavengerSpawn() {
    }

    /** 注册序列化器。必须在模组构造期调用，早于数据包加载。 */
    public static void register(IEventBus modEventBus) {
        SERIALIZERS.register(modEventBus);
    }

    @Override
    public Codec<? extends BiomeModifier> codec() {
        return SERIALIZER.get();
    }

    @Override
    public void modify(Holder<Biome> biome, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder builder) {
        if (phase != Phase.ADD) {
            return;
        }
        if (!SporeAddFungusConfig.scavengerNaturalSpawnEnabled()) {
            return;
        }
        if (!allowedBySpore(biome)) {
            return;
        }

        // 与 Spore 的 BiomeModification 一致：蘑菇类群系对每条生成项再加一份权重。
        int weight = SporeAddFungusConfig.scavengerNaturalSpawnWeight();
        if (biome.is(Tags.Biomes.IS_MUSHROOM)) {
            weight += SporeAddFungusConfig.scavengerNaturalSpawnMushroomBonus();
        }

        int minGroup = SporeAddFungusConfig.scavengerNaturalSpawnMinGroup();
        int maxGroup = SporeAddFungusConfig.scavengerNaturalSpawnMaxGroup();
        builder.getMobSpawnSettings().getSpawner(MobCategory.MONSTER)
                .add(new MobSpawnSettings.SpawnerData(
                        ModEntities.SCAVENGER.get(), weight, minGroup, maxGroup));

        // 群系修改器只在世界加载时跑一遍，不热，所以直接打；但仍挂在调试分组下，
        // 免得默认配置下一次世界加载刷出一百多行。
        if (SporeAddDebug.on(Area.SCAVENGER)) {
            SporeAddDebug.log(Area.SCAVENGER, "自然生成：群系 {} 加入拾荒者，权重 {}，每组 {}~{}",
                    biome.unwrapKey().map(key -> key.location().toString()).orElse("?"),
                    weight, minGroup, maxGroup);
        }
    }

    /**
     * 这个群系是否在 Spore 的生成范围内。
     *
     * <p>顺序照抄 Spore：先看维度黑名单（命中就排除），再看「生成群系」列表。
     * 列表为空时等同于「哪儿都不刷」——Spore 自己也是这个行为，不额外兜底。
     */
    private static boolean allowedBySpore(Holder<Biome> biome) {
        if (matchesAny(biome, SporeCompat.infectedSpawnDimensionBlacklist())) {
            return false;
        }
        return matchesAny(biome, SporeCompat.infectedSpawnBiomes());
    }

    /** 群系 id 或标签命中列表中的任意一项。写坏的条目跳过，不让一条错配置毁掉整次加载。 */
    private static boolean matchesAny(Holder<Biome> biome, List<? extends String> entries) {
        for (String entry : entries) {
            ResourceLocation id = ResourceLocation.tryParse(entry == null ? "" : entry.trim());
            if (id == null) {
                continue;
            }
            if (biome.is(id) || biome.is(TagKey.create(Registries.BIOME, id))) {
                return true;
            }
        }
        return false;
    }

    /**
     * 注册生成摆放规则。只在新实体上生效，所以用 {@code Operation.AND} 与任何已有规则合并
     * （目前没有）——与 Spore 给自家实体注册时用的是同一个操作。
     */
    @SubscribeEvent
    public static void onRegisterSpawnPlacements(SpawnPlacementRegisterEvent event) {
        event.register(
                ModEntities.SCAVENGER.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                ScavengerSpawn::canSpawn,
                SpawnPlacementRegisterEvent.Operation.AND);
    }

    /** 自然生成的最后一道闸门：开关、数量上限、以及 Spore 的菌染生物生成判定。 */
    private static boolean canSpawn(EntityType<Scavenger> type, ServerLevelAccessor level,
                                    MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (!SporeAddFungusConfig.scavengerNaturalSpawnEnabled()) {
            return false;
        }
        if (!ScavengerPopulation.hasRoom()) {
            return false;
        }
        // 转交 Spore 的判据：和平难度、是否有玩家在线、是否够黑、原版方块规则都在里面。
        // 参数类型是 EntityType<? extends Infected>，而 Scavenger 继承自 InfectedHuman → Infected。
        return Infected.checkMonsterInfectedRules(type, level, reason, pos, random);
    }
}
